package com.payments.webhook;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.UUID;

@Repository
public interface WebhookDeliveryRepository extends ReactiveCrudRepository<WebhookDelivery, UUID> {

    @Query("SELECT * FROM webhook_deliveries WHERE status = 'FAILED' AND next_retry_at <= :now AND attempts < 5")
    Flux<WebhookDelivery> findRetryable(Instant now);
}
