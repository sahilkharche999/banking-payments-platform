package com.payments.transfer;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("transfers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transfer {

    @Id
    private UUID id;

    private String idempotencyKey;

    private UUID sourceAccountId;

    private UUID destinationAccountId;

    /** Amount in paise/cents — BIGINT, never float */
    private Long amount;

    @Builder.Default
    private String currency = "INR";

    @Builder.Default
    private String status = "PENDING";

    private String failureReason;

    @Builder.Default
    private Instant createdAt = Instant.now();

    @Builder.Default
    private Instant updatedAt = Instant.now();
}
