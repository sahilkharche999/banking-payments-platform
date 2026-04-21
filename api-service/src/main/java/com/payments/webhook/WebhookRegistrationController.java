package com.payments.webhook;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookRegistrationController {

    private final WebhookRegistrationRepository registrationRepository;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<WebhookRegistration> register(@Valid @RequestBody RegisterRequest request) {
        return currentUserId().flatMap(userId -> {
            WebhookRegistration reg = WebhookRegistration.builder()
                    .userId(userId)
                    .url(request.url())
                    .secret(request.secret())
                    .build();
            return registrationRepository.save(reg);
        });
    }

    @GetMapping
    public Flux<WebhookRegistration> list() {
        return currentUserId().flatMapMany(registrationRepository::findByUserIdAndActiveTrue);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deactivate(@PathVariable UUID id) {
        return currentUserId().flatMap(userId ->
                registrationRepository.findByIdAndUserId(id, userId)
                        .switchIfEmpty(Mono.error(new RuntimeException("Webhook not found")))
                        .flatMap(reg -> {
                            reg.setActive(false);
                            return registrationRepository.save(reg);
                        })
        ).then();
    }

    private Mono<UUID> currentUserId() {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> UUID.fromString(ctx.getAuthentication().getName()));
    }

    record RegisterRequest(@NotBlank String url, String secret) {}
}
