package com.payments.ledger;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

@Table("ledger_entries")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LedgerEntry {

    @Id
    private UUID id;

    private UUID accountId;

    /** Null for external deposits/credits that have no corresponding internal transfer. */
    private UUID transferId;

    /** DEBIT or CREDIT */
    private String entryType;

    /** Amount in smallest currency unit (paise/cents) — never FLOAT */
    private Long amount;

    private String currency;

    private String description;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
