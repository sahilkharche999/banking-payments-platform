package com.payments.webhook;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("webhook_registrations")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookRegistration {

    @Id
    private UUID id;

    private UUID userId;

    private String url;

    private String secret;

    @Builder.Default
    private Boolean active = true;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
