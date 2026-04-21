package com.payments.ledger;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.UUID;

@Repository
public interface LedgerRepository extends ReactiveCrudRepository<LedgerEntry, UUID> {

    Flux<LedgerEntry> findByAccountIdOrderByCreatedAtDesc(UUID accountId);

    Flux<LedgerEntry> findByTransferId(UUID transferId);

    /**
     * Balance = sum(CREDIT amounts) - sum(DEBIT amounts).
     * Never stored as a column — always recomputed from the immutable ledger.
     */
    @Query("""
            SELECT COALESCE(
              SUM(CASE WHEN entry_type = 'CREDIT' THEN amount ELSE -amount END), 0
            )
            FROM ledger_entries
            WHERE account_id = :accountId
            """)
    Mono<Long> computeBalance(UUID accountId);

    @Query("""
            SELECT COALESCE(SUM(amount), 0)
            FROM ledger_entries
            WHERE account_id = :accountId
              AND entry_type = 'DEBIT'
              AND created_at >= :since
            """)
    Mono<Long> sumDebitsAfter(UUID accountId, Instant since);
}
