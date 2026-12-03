package com.banking.system2.dto;

import com.banking.system2.entity.Transaction;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
    @JsonProperty("transaction_id") Long transactionId,
    @JsonProperty("card_number") String cardNumber,
    String type,
    BigDecimal amount,
    String status,
    BigDecimal balance,
    @JsonProperty("decline_reason") String declineReason,
    LocalDateTime timestamp
) {
    public static TransactionResponse from(Transaction tx, BigDecimal balance, String rawType) {
        String typeValue = tx.getTransactionType() != null
            ? tx.getTransactionType().name().toLowerCase()
            : rawType;
        return new TransactionResponse(
            tx.getTransactionId(),
            tx.getCardNumber(),
            typeValue,
            tx.getAmount(),
            tx.getStatus().name(),
            balance,
            tx.getDeclineReason(),
            tx.getTimestamp()
        );
    }
}
