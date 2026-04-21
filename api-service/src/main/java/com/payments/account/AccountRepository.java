package com.payments.account;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

import java.util.UUID;

@Repository
public interface AccountRepository extends ReactiveCrudRepository<Account, UUID> {

    Flux<Account> findByUserId(UUID userId);

    Flux<Account> findByUserIdAndStatus(UUID userId, String status);
}
