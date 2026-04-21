package com.payments.scheduled;

import com.payments.transfer.InitiateTransferRequest;
import com.payments.transfer.TransferService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ScheduledTransferService {

    private final ScheduledTransferRepository scheduledTransferRepository;
    private final TransferService transferService;

    @Transactional
    public Mono<ScheduledTransfer> create(
            UUID sourceAccountId,
            UUID destinationAccountId,
            Long amountPaise,
            String currency,
            String cronExpression) {

        CronExpression.parse(cronExpression);

        Instant nextRunAt = nextOccurrence(cronExpression);
        ScheduledTransfer st = ScheduledTransfer.builder()
                .sourceAccountId(sourceAccountId)
                .destinationAccountId(destinationAccountId)
                .amountPaise(amountPaise)
                .currency(currency != null ? currency : "INR")
                .cronExpression(cronExpression)
                .nextRunAt(nextRunAt)
                .build();

        return scheduledTransferRepository.save(st);
    }

    public Flux<ScheduledTransfer> listForAccount(UUID sourceAccountId) {
        return scheduledTransferRepository.findBySourceAccountId(sourceAccountId);
    }

    @Transactional
    public Mono<ScheduledTransfer> cancel(UUID id) {
        return scheduledTransferRepository.findById(id)
                .flatMap(st -> {
                    st.setStatus("CANCELLED");
                    return scheduledTransferRepository.save(st);
                });
    }

    @Scheduled(fixedDelay = 60_000)
    public void executeDueTransfers() {
        scheduledTransferRepository.findDue(Instant.now())
                .flatMap(this::executeScheduledTransfer)
                .subscribe(
                        null,
                        e -> log.error("Scheduled transfer execution error: {}", e.getMessage())
                );
    }

    private Mono<ScheduledTransfer> executeScheduledTransfer(ScheduledTransfer st) {
        InitiateTransferRequest request = new InitiateTransferRequest(
                st.getSourceAccountId(),
                st.getDestinationAccountId(),
                st.getAmountPaise(),
                st.getCurrency()
        );

        return transferService.initiateTransfer(UUID.randomUUID().toString(), request)
                .doOnSuccess(t -> log.info("Executed scheduled transfer id={} → new transfer={}", st.getId(), t.getId()))
                .flatMap(t -> {
                    st.setNextRunAt(nextOccurrence(st.getCronExpression()));
                    return scheduledTransferRepository.save(st);
                })
                .onErrorResume(e -> {
                    log.warn("Scheduled transfer id={} failed: {} — pausing", st.getId(), e.getMessage());
                    st.setStatus("PAUSED");
                    return scheduledTransferRepository.save(st);
                });
    }

    private Instant nextOccurrence(String cronExpression) {
        CronExpression cron = CronExpression.parse(cronExpression);
        ZonedDateTime next = cron.next(ZonedDateTime.now(ZoneOffset.UTC));
        return next != null ? next.toInstant() : Instant.now().plusSeconds(3600);
    }
}
