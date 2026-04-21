package com.payments.scheduled;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

import java.time.Instant;
import java.util.UUID;

@Repository
public interface ScheduledTransferRepository extends ReactiveCrudRepository<ScheduledTransfer, UUID> {

    @Query("SELECT * FROM scheduled_transfers WHERE status = 'ACTIVE' AND next_run_at <= :now")
    Flux<ScheduledTransfer> findDue(Instant now);

    Flux<ScheduledTransfer> findBySourceAccountId(UUID sourceAccountId);
}
