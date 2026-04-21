package com.payments.transfer;

import com.payments.account.AccountNotFoundException;
import com.payments.account.AccountRepository;
import com.payments.config.KafkaConfig;
import com.payments.fraud.FraudCheckService;
import com.payments.ledger.LedgerService;
import com.payments.transfer.saga.TransferEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.payments.common.PageResponse;
import org.springframework.data.domain.PageRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransferService {

    private final com.payments.transfer.TransferRepository transferRepository;
    private final AccountRepository accountRepository;
    private final LedgerService ledgerService;
    private final FraudCheckService fraudCheckService;
    private final KafkaTemplate<String, TransferEvent> kafkaTemplate;

    @Transactional
    public Mono<Transfer> initiateTransfer(String idempotencyKey, InitiateTransferRequest request) {
        return transferRepository.findByIdempotencyKey(idempotencyKey)
                .switchIfEmpty(createNewTransfer(idempotencyKey, request));
    }

    private Mono<Transfer> createNewTransfer(String idempotencyKey, InitiateTransferRequest request) {
        return Mono.zip(
                accountRepository.findById(request.sourceAccountId())
                        .switchIfEmpty(Mono.error(new AccountNotFoundException(request.sourceAccountId()))),
                accountRepository.findById(request.destinationAccountId())
                        .switchIfEmpty(Mono.error(new AccountNotFoundException(request.destinationAccountId())))
        )
        .flatMap(accounts -> {
            var source = accounts.getT1();
            var dest   = accounts.getT2();

            if (!"ACTIVE".equals(source.getStatus())) {
                return Mono.error(new IllegalStateException("Source account is not active"));
            }
            if (!"ACTIVE".equals(dest.getStatus())) {
                return Mono.error(new IllegalStateException("Destination account is not active"));
            }

            // Fraud / limit check before balance check
            return fraudCheckService.checkTransfer(request.sourceAccountId(), request.amountPaise())
                    .then(ledgerService.getBalance(request.sourceAccountId()))
                    .flatMap(balance -> {
                        if (balance < request.amountPaise()) {
                            return Mono.error(new InsufficientFundsException(
                                    request.sourceAccountId(), balance, request.amountPaise()));
                        }

                        Transfer transfer = Transfer.builder()
                                .idempotencyKey(idempotencyKey)
                                .sourceAccountId(request.sourceAccountId())
                                .destinationAccountId(request.destinationAccountId())
                                .amount(request.amountPaise())
                                .currency(request.currency() != null ? request.currency() : "INR")
                                .status("PENDING")
                                .build();

                        return transferRepository.save(transfer)
                                .doOnSuccess(t -> publishSagaEvent(t));
                    });
        });
    }

    private void publishSagaEvent(Transfer transfer) {
        TransferEvent event = new TransferEvent(
                transfer.getId(),
                transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(),
                transfer.getAmount(),
                transfer.getCurrency()
        );
        kafkaTemplate.send(KafkaConfig.TOPIC_DEBIT_SOURCE, transfer.getId().toString(), event);
        log.info("Published DEBIT_SOURCE event for transfer={}", transfer.getId());
    }

    public Mono<Transfer> getTransfer(UUID transferId) {
        return transferRepository.findById(transferId)
                .switchIfEmpty(Mono.error(new RuntimeException("Transfer not found: " + transferId)));
    }

    public Flux<Transfer> getTransfersForAccount(UUID accountId) {
        return transferRepository.findBySourceAccountIdOrderByCreatedAtDesc(accountId)
                .mergeWith(transferRepository.findByDestinationAccountIdOrderByCreatedAtDesc(accountId))
                .distinct(Transfer::getId);
    }

    public Flux<Transfer> listTransfers() {
        return transferRepository.findAll();
    }

    public Mono<PageResponse<Transfer>> listTransfersPaged(PageRequest pageable) {
        return Mono.zip(
                transferRepository.findAllBy(pageable).collectList(),
                transferRepository.count()
        ).map(t -> {
            int totalPages = (int) Math.ceil((double) t.getT2() / pageable.getPageSize());
            return new PageResponse<>(t.getT1(), t.getT2(), pageable.getPageNumber(), pageable.getPageSize(), totalPages);
        });
    }

    @Transactional
    public Mono<Transfer> updateStatus(UUID transferId, String status, String failureReason) {
        return transferRepository.findById(transferId)
                .flatMap(transfer -> {
                    transfer.setStatus(status);
                    transfer.setFailureReason(failureReason);
                    return transferRepository.save(transfer);
                });
    }
}
