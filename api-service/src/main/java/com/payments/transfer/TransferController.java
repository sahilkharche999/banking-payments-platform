package com.payments.transfer;

import com.payments.common.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Mono<Transfer> initiateTransfer(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody InitiateTransferRequest request) {
        return transferService.initiateTransfer(idempotencyKey, request);
    }

    @GetMapping("/{id}")
    public Mono<Transfer> getTransfer(@PathVariable UUID id) {
        return transferService.getTransfer(id);
    }

    @GetMapping
    public Mono<PageResponse<Transfer>> listTransfers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        Sort sort = sortDir.equalsIgnoreCase("asc")
                ? Sort.by(sortBy).ascending()
                : Sort.by(sortBy).descending();
        PageRequest pageable = PageRequest.of(page, size, sort);
        return transferService.listTransfersPaged(pageable);
    }

    @GetMapping("/account/{accountId}")
    public Flux<Transfer> getTransfersForAccount(@PathVariable UUID accountId) {
        return transferService.getTransfersForAccount(accountId);
    }
}
