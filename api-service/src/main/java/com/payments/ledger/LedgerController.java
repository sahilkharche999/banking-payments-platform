package com.payments.ledger;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ledger")
@RequiredArgsConstructor
public class LedgerController {

    private final LedgerService ledgerService;

    @GetMapping("/accounts/{accountId}/entries")
    public Flux<LedgerEntry> getEntries(@PathVariable UUID accountId) {
        return ledgerService.getEntriesForAccount(accountId);
    }

    @GetMapping("/accounts/{accountId}/balance")
    public Mono<BalanceResponse> getBalance(@PathVariable UUID accountId) {
        return ledgerService.getBalance(accountId)
                .map(balance -> new BalanceResponse(accountId, balance));
    }

    record BalanceResponse(UUID accountId, Long balancePaise) {}
}
