package com.payments.scheduled;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/scheduled-transfers")
@RequiredArgsConstructor
public class ScheduledTransferController {

    private final ScheduledTransferService scheduledTransferService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<ScheduledTransfer> create(@Valid @RequestBody CreateScheduledTransferRequest request) {
        return scheduledTransferService.create(
                request.sourceAccountId(),
                request.destinationAccountId(),
                request.amountPaise(),
                request.currency(),
                request.cronExpression()
        );
    }

    @GetMapping("/account/{sourceAccountId}")
    public Flux<ScheduledTransfer> listForAccount(@PathVariable UUID sourceAccountId) {
        return scheduledTransferService.listForAccount(sourceAccountId);
    }

    @DeleteMapping("/{id}")
    public Mono<ScheduledTransfer> cancel(@PathVariable UUID id) {
        return scheduledTransferService.cancel(id);
    }

    record CreateScheduledTransferRequest(
            @NotNull UUID sourceAccountId,
            @NotNull UUID destinationAccountId,
            @NotNull @Min(1) Long amountPaise,
            String currency,
            @NotBlank String cronExpression
    ) {}
}
