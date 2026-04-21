package com.payments.fraud;

import com.payments.account.AccountRepository;
import com.payments.ledger.LedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class FraudCheckService {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;

    public Mono<Void> checkTransfer(UUID sourceAccountId, Long amountPaise) {
        return accountRepository.findById(sourceAccountId)
                .flatMap(account -> {
                    if (amountPaise > account.getPerTxLimitPaise()) {
                        return Mono.error(new TransactionLimitExceededException(
                                String.format("Amount %d exceeds per-transaction limit of %d paise",
                                        amountPaise, account.getPerTxLimitPaise())));
                    }

                    Instant startOfDay = ZonedDateTime.now(ZoneOffset.UTC)
                            .toLocalDate()
                            .atStartOfDay(ZoneOffset.UTC)
                            .toInstant();

                    return ledgerRepository.sumDebitsAfter(sourceAccountId, startOfDay)
                            .defaultIfEmpty(0L)
                            .flatMap(dailySpend -> {
                                if (dailySpend + amountPaise > account.getDailyLimitPaise()) {
                                    return Mono.error(new TransactionLimitExceededException(
                                            String.format("Transfer would exceed daily limit of %d paise (spent=%d, requested=%d)",
                                                    account.getDailyLimitPaise(), dailySpend, amountPaise)));
                                }
                                log.debug("Fraud check passed: account={} amount={} dailySpend={}", sourceAccountId, amountPaise, dailySpend);
                                return Mono.empty();
                            });
                })
                .then();
    }
}
