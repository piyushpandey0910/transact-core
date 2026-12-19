
package com.banking.transactcore.dto;

public record IdempotentTransactionResult(
        TransactionResponse response,
        boolean replayed
) {
}
