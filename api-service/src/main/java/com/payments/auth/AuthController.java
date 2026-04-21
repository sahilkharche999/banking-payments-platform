package com.payments.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<AuthService.AuthResponse> register(@Valid @RequestBody AuthRequest request) {
        return authService.register(request.email(), request.password());
    }

    @PostMapping("/login")
    public Mono<AuthService.AuthResponse> login(@Valid @RequestBody AuthRequest request) {
        return authService.login(request.email(), request.password());
    }

    record AuthRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8) String password
    ) {}
}
