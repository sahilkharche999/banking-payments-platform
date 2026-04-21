package com.payments.ledger;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LedgerService {

    private static final Duration BALANCE_TTL = Duration.ofSeconds(60);

    private final LedgerRepository ledgerRepository;
    private final ReactiveRedisTemplate<String, String> redisTemplate;

    @Transactional
    public Mono<Void> recordDoubleEntry(
            UUID transferId,
            UUID sourceAccountId,
            UUID destinationAccountId,
            Long amount,
            String currency) {

        LedgerEntry debit = LedgerEntry.builder()
                .accountId(sourceAccountId)
                .transferId(transferId)
                .entryType("DEBIT")
                .amount(amount)
                .currency(currency)
                .description("Transfer debit to " + destinationAccountId)
                .build();

        LedgerEntry credit = LedgerEntry.builder()
                .accountId(destinationAccountId)
                .transferId(transferId)
                .entryType("CREDIT")
                .amount(amount)
                .currency(currency)
                .description("Transfer credit from " + sourceAccountId)
                .build();

        return ledgerRepository.save(debit)
                .then(ledgerRepository.save(credit))
                .then(evictBalance(sourceAccountId))
                .then(evictBalance(destinationAccountId))
                .doOnSuccess(v -> log.info("Recorded double-entry for transfer={} amount={}", transferId, amount));
    }

    @Transactional
    public Mono<Void> recordReversal(UUID transferId, UUID sourceAccountId, Long amount, String currency) {
        LedgerEntry reversal = LedgerEntry.builder()
                .accountId(sourceAccountId)
                .transferId(transferId)
                .entryType("CREDIT")
                .amount(amount)
                .currency(currency)
                .description("Reversal credit for failed transfer " + transferId)
                .build();

        return ledgerRepository.save(reversal)
                .then(evictBalance(sourceAccountId))
                .doOnSuccess(v -> log.warn("Recorded reversal for transfer={}", transferId));
    }

    public Flux<LedgerEntry> getEntriesForAccount(UUID accountId) {
        return ledgerRepository.findByAccountIdOrderByCreatedAtDesc(accountId);
    }

    /** Reads from Redis cache (60s TTL); falls back to DB on miss. */
    public Mono<Long> getBalance(UUID accountId) {
        String key = balanceKey(accountId);
        return redisTemplate.opsForValue().get(key)
                .map(Long::parseLong)
                .switchIfEmpty(
                        ledgerRepository.computeBalance(accountId)
                                .defaultIfEmpty(0L)
                                .flatMap(bal -> redisTemplate.opsForValue()
                                        .set(key, bal.toString(), BALANCE_TTL)
                                        .thenReturn(bal))
                );
    }

    public Mono<Void> evictBalance(UUID accountId) {
        return redisTemplate.delete(balanceKey(accountId)).then();
    }

    private String balanceKey(UUID accountId) {
        return "balance:" + accountId;
    }
}
