package com.payments.transfer;

import java.util.UUID;

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(UUID accountId, long balance, long required) {
        super(String.format("Insufficient funds in account %s: balance=%d, required=%d",
                accountId, balance, required));
    }
}
