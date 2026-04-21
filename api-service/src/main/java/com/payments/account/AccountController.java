package com.payments.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Account> createAccount(@Valid @RequestBody CreateAccountRequest request) {
        return accountService.createAccount(request);
    }

    @GetMapping("/{id}")
    public Mono<AccountResponse> getAccount(@PathVariable UUID id) {
        return accountService.getAccount(id);
    }

    @GetMapping
    public Flux<AccountResponse> listAccounts() {
        return accountService.listAccounts();
    }

    @PatchMapping("/{id}/status")
    public Mono<Account> updateStatus(
            @PathVariable UUID id,
            @RequestParam String status) {
        return accountService.updateStatus(id, status);
    }

    @PostMapping("/{id}/deposit")
    public Mono<AccountResponse> deposit(
            @PathVariable UUID id,
            @Valid @RequestBody DepositRequest request) {
        return accountService.deposit(id, request.amountPaise(), request.currency());
    }

    record DepositRequest(@NotNull @Min(1) Long amountPaise, String currency) {}
}
