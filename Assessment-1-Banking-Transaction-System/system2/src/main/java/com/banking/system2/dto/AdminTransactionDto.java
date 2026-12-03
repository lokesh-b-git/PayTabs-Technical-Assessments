package com.banking.system2.dto;

import com.banking.system2.entity.Transaction;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminTransactionDto(
    @JsonProperty("transaction_id") Long transactionId,
    @JsonProperty("card_number") String cardNumber,
    String type,
    BigDecimal amount,
    String status,
    @JsonProperty("decline_reason") String declineReason,
    LocalDateTime timestamp
) {
    public static AdminTransactionDto from(Transaction tx) {
        String type = tx.getTransactionType() != null ? tx.getTransactionType().name().toLowerCase() : null;
        return new AdminTransactionDto(
            tx.getTransactionId(),
            maskCardNumber(tx.getCardNumber()),
            type,
            tx.getAmount(),
            tx.getStatus().name(),
            tx.getDeclineReason(),
            tx.getTimestamp()
        );
    }

    public static String maskCardNumber(String cardNumber) {
        if (cardNumber == null || cardNumber.isBlank()) {
            return "****";
        }
        String trimmed = cardNumber.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "****" + trimmed.substring(trimmed.length() - 4);
    }
}
