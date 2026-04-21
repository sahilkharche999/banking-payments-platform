package com.payments.transfer;

import org.springframework.data.domain.Pageable;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Repository
public interface TransferRepository extends R2dbcRepository<Transfer, UUID> {

    Mono<Transfer> findByIdempotencyKey(String idempotencyKey);

    Flux<Transfer> findBySourceAccountIdOrderByCreatedAtDesc(UUID sourceAccountId);

    Flux<Transfer> findByDestinationAccountIdOrderByCreatedAtDesc(UUID destinationAccountId);

    Flux<Transfer> findByStatus(String status);

    Flux<Transfer> findAllBy(Pageable pageable);
}
