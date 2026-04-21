package com.payments.account;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("accounts")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Account {

    @Id
    private UUID id;

    private String ownerName;

    @Builder.Default
    private String currency = "INR";

    @Builder.Default
    private String status = "ACTIVE";

    private UUID userId;

    @Builder.Default
    private Long dailyLimitPaise = 1_000_000L;

    @Builder.Default
    private Long perTxLimitPaise = 500_000L;

    @Version
    private Long version;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
