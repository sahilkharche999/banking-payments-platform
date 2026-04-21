package com.payments.auth;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public Mono<AuthResponse> register(String email, String rawPassword) {
        return userRepository.findByEmail(email)
                .flatMap(existing -> Mono.<AuthResponse>error(
                        new IllegalArgumentException("Email already registered: " + email)))
                .switchIfEmpty(Mono.defer(() -> {
                    User user = User.builder()
                            .email(email)
                            .passwordHash(passwordEncoder.encode(rawPassword))
                            .build();
                    return userRepository.save(user)
                            .map(saved -> new AuthResponse(jwtTokenProvider.generateToken(saved.getId()), saved.getId().toString(), saved.getEmail()));
                }));
    }

    public Mono<AuthResponse> login(String email, String rawPassword) {
        return userRepository.findByEmail(email)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Invalid email or password")))
                .flatMap(user -> {
                    if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
                        return Mono.error(new IllegalArgumentException("Invalid email or password"));
                    }
                    return Mono.just(new AuthResponse(
                            jwtTokenProvider.generateToken(user.getId()),
                            user.getId().toString(),
                            user.getEmail()));
                });
    }

    public record AuthResponse(String token, String userId, String email) {}
}
