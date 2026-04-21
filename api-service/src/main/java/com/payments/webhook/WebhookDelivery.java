package com.payments.webhook;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("webhook_deliveries")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookDelivery {

    @Id
    private UUID id;

    private UUID webhookId;

    private UUID transferId;

    private String event;

    private String payload;

    @Builder.Default
    private String status = "PENDING";

    @Builder.Default
    private Integer attempts = 0;

    private Instant nextRetryAt;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
