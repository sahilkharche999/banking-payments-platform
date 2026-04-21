package com.payments.ratelimit;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Token bucket rate limiter implemented with a Redis Lua script.
 * Enforces per-API-key request limits, rejecting excess with HTTP 429.
 */
@Component
@Order(2)
@RequiredArgsConstructor
@Slf4j
public class RateLimitWebFilter implements WebFilter {

    private static final String LUA_SCRIPT = """
            local key        = KEYS[1]
            local max_tokens = tonumber(ARGV[1])
            local now        = tonumber(ARGV[2])
            local window     = tonumber(ARGV[3])
            local data       = redis.call('HMGET', key, 'tokens', 'last_refill')
            local tokens     = tonumber(data[1]) or max_tokens
            local last_refill= tonumber(data[2]) or now
            local elapsed    = now - last_refill
            local refill     = math.floor(elapsed * max_tokens / window)
            tokens           = math.min(max_tokens, tokens + refill)
            last_refill      = now
            if tokens > 0 then
              tokens = tokens - 1
              redis.call('HMSET', key, 'tokens', tokens, 'last_refill', last_refill)
              redis.call('EXPIRE', key, window)
              return 1
            else
              redis.call('HMSET', key, 'tokens', tokens, 'last_refill', last_refill)
              redis.call('EXPIRE', key, window)
              return 0
            end
            """;

    private final ReactiveRedisTemplate<String, String> redisTemplate;

    @Value("${rate-limit.max-tokens:100}")
    private int maxTokens;

    @Value("${rate-limit.window-seconds:60}")
    private int windowSeconds;

    private DefaultRedisScript<Long> script;

    @PostConstruct
    public void init() {
        script = new DefaultRedisScript<>();
        script.setScriptText(LUA_SCRIPT);
        script.setResultType(Long.class);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");
        if (apiKey == null || apiKey.isBlank()) {
            return chain.filter(exchange);
        }

        long now = System.currentTimeMillis() / 1000;
        String redisKey = "ratelimit:" + apiKey;

        return redisTemplate.execute(
                        script,
                        List.of(redisKey),
                        List.of(String.valueOf(maxTokens), String.valueOf(now), String.valueOf(windowSeconds)))
                .next()
                .defaultIfEmpty(1L)
                .flatMap(allowed -> {
                    if (allowed == 0L) {
                        log.warn("Rate limit exceeded for api-key={}", apiKey);
                        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        exchange.getResponse().getHeaders().set("Retry-After", String.valueOf(windowSeconds));
                        return exchange.getResponse().setComplete();
                    }
                    return chain.filter(exchange);
                });
    }
}
