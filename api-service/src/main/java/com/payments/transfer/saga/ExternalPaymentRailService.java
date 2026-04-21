package com.payments.transfer.saga;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Mock external payment rail with simulated latency and occasional failures.
 * In production this would call Razorpay, NEFT/RTGS, or a card network.
 */
@Service
@Slf4j
public class ExternalPaymentRailService {

    public record PaymentRailResponse(String status, String railTransactionId) {}

    public Mono<PaymentRailResponse> processPayment(UUID transferId, Long amount) {
        return Mono.fromCallable(() -> {
            log.info("Calling external payment rail for transfer={} amount={}", transferId, amount);

            // Simulate 10% failure rate for circuit breaker demonstration
            if (ThreadLocalRandom.current().nextInt(10) == 0) {
                throw new RuntimeException("Payment rail temporarily unavailable");
            }

            return new PaymentRailResponse("SUCCESS", UUID.randomUUID().toString());
        });
    }
}
