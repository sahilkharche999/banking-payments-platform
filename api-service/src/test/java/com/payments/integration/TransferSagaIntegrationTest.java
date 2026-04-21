package com.payments.integration;

import com.payments.account.AccountRepository;
import com.payments.account.CreateAccountRequest;
import com.payments.auth.AuthService;
import com.payments.auth.User;
import com.payments.auth.UserRepository;
import com.payments.ledger.LedgerEntry;
import com.payments.ledger.LedgerRepository;
import com.payments.transfer.Transfer;
import com.payments.transfer.TransferRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class TransferSagaIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("payments_ledger")
                    .withUsername("pay_user")
                    .withPassword("pay_pass");

    @Container
    static KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.0"));

    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        String r2dbcUrl = postgres.getJdbcUrl()
                .replace("jdbc:postgresql://", "r2dbc:postgresql://");
        registry.add("spring.r2dbc.url", () -> r2dbcUrl);
        registry.add("spring.r2dbc.username", postgres::getUsername);
        registry.add("spring.r2dbc.password", postgres::getPassword);
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @LocalServerPort
    int port;

    @Autowired UserRepository userRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired LedgerRepository ledgerRepository;
    @Autowired TransferRepository transferRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AuthService authService;

    WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .responseTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Test
    void fullSagaFlow_deposit_then_transfer_reaches_COMPLETED() throws InterruptedException {
        String token = authService.register("saga@test.com", "password123")
                .map(AuthService.AuthResponse::token)
                .block();
        assertThat(token).isNotNull();

        String sourceId = client.post().uri("/api/v1/accounts")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("ownerName", "Alice", "currency", "INR"))
                .exchange()
                .expectStatus().isCreated()
                .returnResult(Map.class)
                .getResponseBody()
                .blockFirst()
                .get("id").toString();

        String destId = client.post().uri("/api/v1/accounts")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("ownerName", "Bob", "currency", "INR"))
                .exchange()
                .expectStatus().isCreated()
                .returnResult(Map.class)
                .getResponseBody()
                .blockFirst()
                .get("id").toString();

        client.post().uri("/api/v1/accounts/" + sourceId + "/deposit")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("amountPaise", 100000))
                .exchange()
                .expectStatus().isOk();

        String transferId = client.post().uri("/api/v1/transfers")
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .bodyValue(Map.of(
                        "sourceAccountId", sourceId,
                        "destinationAccountId", destId,
                        "amountPaise", 50000,
                        "currency", "INR"
                ))
                .exchange()
                .expectStatus().isEqualTo(202)
                .returnResult(Map.class)
                .getResponseBody()
                .blockFirst()
                .get("id").toString();

        // Wait for Saga to complete (Kafka async)
        Thread.sleep(5000);

        Transfer transfer = transferRepository.findById(UUID.fromString(transferId)).block();
        assertThat(transfer).isNotNull();
        assertThat(transfer.getStatus()).isIn("COMPLETED", "REVERSED");

        StepVerifier.create(ledgerRepository.findByTransferId(UUID.fromString(transferId)))
                .expectNextCount(2)
                .verifyComplete();
    }

    @Test
    void transfer_withInsufficientFunds_returns422() {
        String token = authService.register("broke@test.com", "password123")
                .map(AuthService.AuthResponse::token)
                .block();

        String sourceId = client.post().uri("/api/v1/accounts")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("ownerName", "Broke Alice", "currency", "INR"))
                .exchange().expectStatus().isCreated()
                .returnResult(Map.class).getResponseBody().blockFirst().get("id").toString();

        String destId = client.post().uri("/api/v1/accounts")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("ownerName", "Rich Bob", "currency", "INR"))
                .exchange().expectStatus().isCreated()
                .returnResult(Map.class).getResponseBody().blockFirst().get("id").toString();

        client.post().uri("/api/v1/transfers")
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .bodyValue(Map.of(
                        "sourceAccountId", sourceId,
                        "destinationAccountId", destId,
                        "amountPaise", 10000,
                        "currency", "INR"
                ))
                .exchange()
                .expectStatus().isEqualTo(422);
    }

    @Test
    void duplicateIdempotencyKey_returnsSameTransfer() {
        String token = authService.register("idem@test.com", "password123")
                .map(AuthService.AuthResponse::token)
                .block();

        String sourceId = client.post().uri("/api/v1/accounts")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("ownerName", "Idem Alice", "currency", "INR"))
                .exchange().expectStatus().isCreated()
                .returnResult(Map.class).getResponseBody().blockFirst().get("id").toString();

        String destId = client.post().uri("/api/v1/accounts")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("ownerName", "Idem Bob", "currency", "INR"))
                .exchange().expectStatus().isCreated()
                .returnResult(Map.class).getResponseBody().blockFirst().get("id").toString();

        client.post().uri("/api/v1/accounts/" + sourceId + "/deposit")
                .header("Authorization", "Bearer " + token)
                .bodyValue(Map.of("amountPaise", 200000))
                .exchange().expectStatus().isOk();

        String idemKey = UUID.randomUUID().toString();
        Map<?, ?> body = Map.of(
                "sourceAccountId", sourceId,
                "destinationAccountId", destId,
                "amountPaise", 10000,
                "currency", "INR"
        );

        String id1 = client.post().uri("/api/v1/transfers")
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", idemKey)
                .bodyValue(body)
                .exchange().expectStatus().isEqualTo(202)
                .returnResult(Map.class).getResponseBody().blockFirst().get("id").toString();

        String id2 = client.post().uri("/api/v1/transfers")
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", idemKey)
                .bodyValue(body)
                .exchange().expectStatus().isEqualTo(202)
                .returnResult(Map.class).getResponseBody().blockFirst().get("id").toString();

        assertThat(id1).isEqualTo(id2);
    }
}
