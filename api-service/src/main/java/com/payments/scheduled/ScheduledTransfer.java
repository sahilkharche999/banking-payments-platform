package com.payments.scheduled;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("scheduled_transfers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduledTransfer {

    @Id
    private UUID id;

    private UUID sourceAccountId;

    private UUID destinationAccountId;

    /** Amount in paise/cents — never float */
    private Long amountPaise;

    @Builder.Default
    private String currency = "INR";

    private String cronExpression;

    private Instant nextRunAt;

    @Builder.Default
    private String status = "ACTIVE";

    @Builder.Default
    private Instant createdAt = Instant.now();
}
