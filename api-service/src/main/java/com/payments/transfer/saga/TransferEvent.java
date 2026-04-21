package com.payments.transfer.saga;

import java.util.UUID;

public record TransferEvent(
        UUID transferId,
        UUID sourceAccountId,
        UUID destinationAccountId,
        Long amount,
        String currency
) {}
