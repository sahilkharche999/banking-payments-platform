package com.payments.account;

import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String ownerName,
        String currency,
        String status,
        Long balancePaise,
        Instant createdAt
) {}
