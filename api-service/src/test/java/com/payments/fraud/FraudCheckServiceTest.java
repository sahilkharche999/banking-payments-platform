package com.payments.fraud;

import com.payments.account.Account;
import com.payments.account.AccountRepository;
import com.payments.ledger.LedgerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FraudCheckServiceTest {

    @Mock AccountRepository accountRepository;
    @Mock LedgerRepository ledgerRepository;
    @InjectMocks FraudCheckService fraudCheckService;

    private Account activeAccount(long perTx, long daily) {
        return Account.builder()
                .id(UUID.randomUUID())
                .ownerName("Test")
                .status("ACTIVE")
                .perTxLimitPaise(perTx)
                .dailyLimitPaise(daily)
                .build();
    }

    @Test
    void checkTransfer_withinLimits_passes() {
        Account account = activeAccount(500_000L, 1_000_000L);
        when(accountRepository.findById(account.getId())).thenReturn(Mono.just(account));
        when(ledgerRepository.sumDebitsAfter(eq(account.getId()), any(Instant.class)))
                .thenReturn(Mono.just(100_000L));

        StepVerifier.create(fraudCheckService.checkTransfer(account.getId(), 200_000L))
                .verifyComplete();
    }

    @Test
    void checkTransfer_exceedsPerTxLimit_rejectsWithException() {
        Account account = activeAccount(500_000L, 1_000_000L);
        when(accountRepository.findById(account.getId())).thenReturn(Mono.just(account));

        StepVerifier.create(fraudCheckService.checkTransfer(account.getId(), 600_000L))
                .expectError(TransactionLimitExceededException.class)
                .verify();
    }

    @Test
    void checkTransfer_exceedsDailyLimit_rejectsWithException() {
        Account account = activeAccount(500_000L, 1_000_000L);
        when(accountRepository.findById(account.getId())).thenReturn(Mono.just(account));
        when(ledgerRepository.sumDebitsAfter(eq(account.getId()), any(Instant.class)))
                .thenReturn(Mono.just(900_000L)); // already spent 9000 today

        // Adding 200_000 would hit the 1_000_000 daily limit
        StepVerifier.create(fraudCheckService.checkTransfer(account.getId(), 200_000L))
                .expectError(TransactionLimitExceededException.class)
                .verify();
    }

    @Test
    void checkTransfer_exactlyAtDailyLimit_passes() {
        Account account = activeAccount(500_000L, 1_000_000L);
        when(accountRepository.findById(account.getId())).thenReturn(Mono.just(account));
        when(ledgerRepository.sumDebitsAfter(eq(account.getId()), any(Instant.class)))
                .thenReturn(Mono.just(500_000L));

        StepVerifier.create(fraudCheckService.checkTransfer(account.getId(), 500_000L))
                .verifyComplete();
    }
}
