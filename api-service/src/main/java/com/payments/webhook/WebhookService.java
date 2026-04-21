package com.payments.webhook;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.payments.account.AccountRepository;
import com.payments.transfer.saga.TransferEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {

    private final WebhookRegistrationRepository registrationRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final AccountRepository accountRepository;
    private final ObjectMapper objectMapper;

    private final WebClient webClient = WebClient.builder()
            .codecs(c -> c.defaultCodecs().maxInMemorySize(256 * 1024))
            .build();

    public Mono<Void> notifyTransferCompleted(TransferEvent event) {
        return accountRepository.findById(event.sourceAccountId())
                .flatMapMany(account -> registrationRepository.findByUserIdAndActiveTrue(account.getUserId()))
                .flatMap(reg -> dispatchToRegistration(reg, event))
                .then();
    }

    private Mono<Void> dispatchToRegistration(WebhookRegistration reg, TransferEvent event) {
        Map<String, Object> payloadMap = Map.of(
                "event", "transfer.completed",
                "transferId", event.transferId().toString(),
                "sourceAccountId", event.sourceAccountId().toString(),
                "destinationAccountId", event.destinationAccountId().toString(),
                "amount", event.amount(),
                "currency", event.currency()
        );

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payloadMap);
        } catch (Exception e) {
            return Mono.error(e);
        }

        WebhookDelivery delivery = WebhookDelivery.builder()
                .webhookId(reg.getId())
                .transferId(event.transferId())
                .event("transfer.completed")
                .payload(payloadJson)
                .status("PENDING")
                .build();

        return deliveryRepository.save(delivery)
                .flatMap(saved -> postWithRetry(saved, reg.getUrl(), payloadJson));
    }

    private Mono<Void> postWithRetry(WebhookDelivery delivery, String url, String payload) {
        return webClient.post()
                .uri(url)
                .header("Content-Type", "application/json")
                .header("X-Webhook-Delivery-Id", delivery.getId().toString())
                .bodyValue(payload)
                .retrieve()
                .toBodilessEntity()
                .timeout(Duration.ofSeconds(10))
                .flatMap(response -> {
                    delivery.setStatus("DELIVERED");
                    delivery.setAttempts(delivery.getAttempts() + 1);
                    return deliveryRepository.save(delivery).then();
                })
                .onErrorResume(e -> {
                    int attempts = delivery.getAttempts() + 1;
                    delivery.setAttempts(attempts);
                    delivery.setStatus("FAILED");
                    // Exponential backoff: 2^attempts minutes, max 5 attempts
                    delivery.setNextRetryAt(Instant.now().plus(Duration.ofMinutes((long) Math.pow(2, attempts))));
                    log.warn("Webhook delivery failed for url={} attempt={}: {}", url, attempts, e.getMessage());
                    return deliveryRepository.save(delivery).then();
                });
    }

    /** Retries failed deliveries with exhausted first-attempt — runs every 30s */
    @Scheduled(fixedDelay = 30_000)
    public void retryFailedDeliveries() {
        deliveryRepository.findRetryable(Instant.now())
                .flatMap(delivery ->
                        registrationRepository.findById(delivery.getWebhookId())
                                .flatMap(reg -> postWithRetry(delivery, reg.getUrl(), delivery.getPayload()))
                )
                .subscribe(
                        null,
                        e -> log.error("Error during webhook retry sweep: {}", e.getMessage())
                );
    }
}
