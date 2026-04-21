package com.payments.webhook;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Repository
public interface WebhookRegistrationRepository extends ReactiveCrudRepository<WebhookRegistration, UUID> {

    Flux<WebhookRegistration> findByUserIdAndActiveTrue(UUID userId);

    Mono<WebhookRegistration> findByIdAndUserId(UUID id, UUID userId);
}
