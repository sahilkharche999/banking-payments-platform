package com.payments.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ResilienceConfig {

    @Bean
    public CircuitBreaker paymentRailCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker("payment-rail");
    }
}
