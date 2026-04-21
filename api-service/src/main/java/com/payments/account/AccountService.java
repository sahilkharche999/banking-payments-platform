package com.payments.account;

import com.payments.ledger.LedgerEntry;
import com.payments.ledger.LedgerRepository;
import com.payments.ledger.LedgerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AccountService {

    private final AccountRepository accountRepository;
    private final LedgerRepository ledgerRepository;
    private final LedgerService ledgerService;

    @Transactional
    public Mono<Account> createAccount(CreateAccountRequest request) {
        return currentUserId().flatMap(userId -> {
            Account account = Account.builder()
                    .userId(userId)
                    .ownerName(request.ownerName())
                    .currency(request.currency() != null ? request.currency() : "INR")
                    .status("ACTIVE")
                    .build();
            return accountRepository.save(account)
                    .doOnSuccess(a -> log.info("Created account {} for user={}", a.getId(), userId));
        });
    }

    public Mono<AccountResponse> getAccount(UUID accountId) {
        return currentUserId()
                .flatMap(userId -> accountRepository.findById(accountId)
                        .switchIfEmpty(Mono.error(new AccountNotFoundException(accountId)))
                        .flatMap(account -> {
                            if (!userId.equals(account.getUserId())) {
                                return Mono.error(new AccountNotFoundException(accountId));
                            }
                            return enrichWithBalance(account);
                        }));
    }

    public Flux<AccountResponse> listAccounts() {
        return currentUserId()
                .flatMapMany(userId -> accountRepository.findByUserId(userId)
                        .flatMap(this::enrichWithBalance));
    }

    @Transactional
    public Mono<Account> updateStatus(UUID accountId, String status) {
        return currentUserId()
                .flatMap(userId -> accountRepository.findById(accountId)
                        .switchIfEmpty(Mono.error(new AccountNotFoundException(accountId)))
                        .flatMap(account -> {
                            if (!userId.equals(account.getUserId())) {
                                return Mono.error(new AccountNotFoundException(accountId));
                            }
                            account.setStatus(status);
                            return accountRepository.save(account);
                        }));
    }

    @Transactional
    public Mono<AccountResponse> deposit(UUID accountId, Long amountPaise, String currency) {
        return currentUserId()
                .flatMap(userId -> accountRepository.findById(accountId)
                        .switchIfEmpty(Mono.error(new AccountNotFoundException(accountId)))
                        .flatMap(account -> {
                            if (!userId.equals(account.getUserId())) {
                                return Mono.error(new AccountNotFoundException(accountId));
                            }
                            if (!"ACTIVE".equals(account.getStatus())) {
                                return Mono.error(new IllegalStateException("Account is not active"));
                            }
                            LedgerEntry credit = LedgerEntry.builder()
                                    .accountId(accountId)
                                    .entryType("CREDIT")
                                    .amount(amountPaise)
                                    .currency(currency != null ? currency : account.getCurrency())
                                    .description("External deposit")
                                    .build();
                            return ledgerRepository.save(credit)
                                    .then(ledgerService.evictBalance(accountId))
                                    .doOnSuccess(e -> log.info("Deposited {} paise into account {}", amountPaise, accountId))
                                    .then(enrichWithBalance(account));
                        }));
    }

    private Mono<AccountResponse> enrichWithBalance(Account account) {
        return ledgerService.getBalance(account.getId())
                .map(balance -> new AccountResponse(
                        account.getId(),
                        account.getOwnerName(),
                        account.getCurrency(),
                        account.getStatus(),
                        balance,
                        account.getCreatedAt()
                ));
    }

    private Mono<UUID> currentUserId() {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> UUID.fromString(ctx.getAuthentication().getName()));
    }
}
