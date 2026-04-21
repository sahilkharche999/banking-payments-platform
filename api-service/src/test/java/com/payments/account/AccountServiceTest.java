package com.payments.account;

import com.payments.ledger.LedgerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private LedgerRepository ledgerRepository;

    @InjectMocks
    private AccountService accountService;

    @Test
    void createAccount_savesAndReturnsAccount() {
        Account saved = Account.builder()
                .id(UUID.randomUUID())
                .ownerName("Alice")
                .currency("INR")
                .status("ACTIVE")
                .build();

        when(accountRepository.save(any(Account.class))).thenReturn(Mono.just(saved));

        StepVerifier.create(accountService.createAccount(new CreateAccountRequest("Alice", "INR")))
                .expectNextMatches(a -> "Alice".equals(a.getOwnerName()) && "ACTIVE".equals(a.getStatus()))
                .verifyComplete();
    }

    @Test
    void getAccount_notFound_emitsError() {
        UUID id = UUID.randomUUID();
        when(accountRepository.findById(id)).thenReturn(Mono.empty());

        StepVerifier.create(accountService.getAccount(id))
                .expectError(AccountNotFoundException.class)
                .verify();
    }

    @Test
    void getAccount_computesBalanceFromLedger() {
        UUID id = UUID.randomUUID();
        Account account = Account.builder().id(id).ownerName("Bob").currency("INR").status("ACTIVE").build();

        when(accountRepository.findById(id)).thenReturn(Mono.just(account));
        when(ledgerRepository.computeBalance(id)).thenReturn(Mono.just(50000L));

        StepVerifier.create(accountService.getAccount(id))
                .expectNextMatches(r -> r.balancePaise() == 50000L && "Bob".equals(r.ownerName()))
                .verifyComplete();
    }
}
