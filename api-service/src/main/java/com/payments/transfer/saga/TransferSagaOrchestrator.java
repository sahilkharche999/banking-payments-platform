package com.payments.transfer.saga;

import com.payments.config.KafkaConfig;
import com.payments.ledger.LedgerService;
import com.payments.transfer.Transfer;
import com.payments.transfer.TransferService;
import com.payments.webhook.WebhookService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransferSagaOrchestrator {

    private final LedgerService ledgerService;
    private final TransferService transferService;
    private final WebhookService webhookService;
    private final KafkaTemplate<String, TransferEvent> kafkaTemplate;
    private final CircuitBreaker paymentRailCircuitBreaker;
    private final ExternalPaymentRailService externalPaymentRailService;

    // .block() is intentional: Kafka listeners run on a dedicated thread pool, not the reactor scheduler.
    @KafkaListener(topics = KafkaConfig.TOPIC_DEBIT_SOURCE, groupId = "saga-debit-source")
    public void handleDebitSource(TransferEvent event) {
        log.info("debit-source transfer={}", event.transferId());
        try {
            transferService.updateStatus(event.transferId(), "PROCESSING", null)
                    .then(ledgerService.recordDoubleEntry(
                            event.transferId(),
                            event.sourceAccountId(),
                            event.destinationAccountId(),
                            event.amount(),
                            event.currency()))
                    .block();

            kafkaTemplate.send(KafkaConfig.TOPIC_CREDIT_DESTINATION, event.transferId().toString(), event);
        } catch (Exception e) {
            log.error("debit-source failed transfer={} reason={}", event.transferId(), e.getMessage());
            transferService.updateStatus(event.transferId(), "FAILED", e.getMessage()).block();
        }
    }

    @KafkaListener(topics = KafkaConfig.TOPIC_CREDIT_DESTINATION, groupId = "saga-credit-destination")
    public void handleCreditDestination(TransferEvent event) {
        log.info("credit-destination transfer={}", event.transferId());
        try {
            ExternalPaymentRailService.PaymentRailResponse result =
                    externalPaymentRailService.processPayment(event.transferId(), event.amount())
                            .transformDeferred(CircuitBreakerOperator.of(paymentRailCircuitBreaker))
                            .block();

            if (result != null && "SUCCESS".equals(result.status())) {
                transferService.updateStatus(event.transferId(), "COMPLETED", null).block();
                kafkaTemplate.send(KafkaConfig.TOPIC_NOTIFY_WEBHOOK, event.transferId().toString(), event);
                log.info("credit-destination completed transfer={}", event.transferId());
            } else {
                String reason = result != null ? "Payment rail rejected: " + result.status() : "No response from payment rail";
                triggerCompensation(event, reason);
            }
        } catch (Exception e) {
            log.error("credit-destination failed transfer={} reason={}", event.transferId(), e.getMessage());
            triggerCompensation(event, e.getMessage());
        }
    }

    @KafkaListener(topics = KafkaConfig.TOPIC_NOTIFY_WEBHOOK, groupId = "saga-notify-webhook")
    public void handleNotifyWebhook(TransferEvent event) {
        webhookService.notifyTransferCompleted(event).block();
    }

    @KafkaListener(topics = KafkaConfig.TOPIC_DEBIT_REVERSED, groupId = "saga-debit-reversed")
    public void handleDebitReversed(TransferEvent event) {
        log.warn("debit-reversed (compensation) transfer={}", event.transferId());
        try {
            ledgerService.recordReversal(
                    event.transferId(),
                    event.sourceAccountId(),
                    event.amount(),
                    event.currency()
            ).then(transferService.updateStatus(event.transferId(), "REVERSED", "Compensating transaction applied"))
             .block();
        } catch (Exception e) {
            log.error("compensation failed transfer={} reason={}", event.transferId(), e.getMessage());
        }
    }

    private void triggerCompensation(TransferEvent event, String reason) {
        kafkaTemplate.send(KafkaConfig.TOPIC_DEBIT_REVERSED, event.transferId().toString(), event);
        transferService.updateStatus(event.transferId(), "FAILED", reason).block();
        log.warn("Published DEBIT_REVERSED for transfer={} reason={}", event.transferId(), reason);
    }
}
