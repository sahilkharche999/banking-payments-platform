package com.payments.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@Order(1)
@RequiredArgsConstructor
@Slf4j
public class IdempotencyWebFilter implements WebFilter {

    private static final Duration TTL = Duration.ofHours(24);

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!HttpMethod.POST.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }

        String idempotencyKey = exchange.getRequest().getHeaders().getFirst("Idempotency-Key");
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return chain.filter(exchange);
        }

        String redisKey = "idempotency:" + idempotencyKey;

        return redisTemplate.opsForValue().get(redisKey)
                .flatMap(json -> replayResponse(exchange, json))
                .switchIfEmpty(Mono.defer(() -> captureAndCache(exchange, chain, redisKey)));
    }

    private Mono<Void> replayResponse(ServerWebExchange exchange, String json) {
        try {
            IdempotencyRecord record = objectMapper.readValue(json, IdempotencyRecord.class);
            log.debug("Idempotency cache hit — replaying status={}", record.statusCode());
            ServerHttpResponse response = exchange.getResponse();
            response.setRawStatusCode(record.statusCode());
            response.getHeaders().set("Content-Type", "application/json");
            byte[] bytes = record.body().getBytes(StandardCharsets.UTF_8);
            DataBuffer buffer = response.bufferFactory().wrap(bytes);
            return response.writeWith(Mono.just(buffer));
        } catch (Exception e) {
            log.warn("Failed to deserialize idempotency record", e);
            return Mono.empty();
        }
    }

    private Mono<Void> captureAndCache(ServerWebExchange exchange, WebFilterChain chain, String redisKey) {
        ServerHttpResponse original = exchange.getResponse();
        DataBufferFactory bufferFactory = original.bufferFactory();

        ServerHttpResponseDecorator decorator = new ServerHttpResponseDecorator(original) {
            @Override
            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                if (body instanceof Flux<? extends DataBuffer> fluxBody) {
                    return super.writeWith(fluxBody.collectList().flatMap(buffers -> {
                        // Merge all chunks into a single byte array
                        int totalSize = buffers.stream().mapToInt(DataBuffer::readableByteCount).sum();
                        byte[] bytes = new byte[totalSize];
                        int offset = 0;
                        for (DataBuffer buf : buffers) {
                            int len = buf.readableByteCount();
                            buf.read(bytes, offset, len);
                            DataBufferUtils.release(buf);
                            offset += len;
                        }

                        int statusCode = getStatusCode() != null ? getStatusCode().value() : 200;
                        String bodyStr = new String(bytes, StandardCharsets.UTF_8);

                        try {
                            String json = objectMapper.writeValueAsString(
                                    new IdempotencyRecord(statusCode, bodyStr));
                            return redisTemplate.opsForValue()
                                    .set(redisKey, json, TTL)
                                    .thenReturn(bufferFactory.wrap(bytes));
                        } catch (Exception e) {
                            log.warn("Failed to cache idempotency response", e);
                            return Mono.just(bufferFactory.wrap(bytes));
                        }
                    }));
                }
                return super.writeWith(body);
            }
        };

        return chain.filter(exchange.mutate().response(decorator).build());
    }

    record IdempotencyRecord(int statusCode, String body) {}
}
