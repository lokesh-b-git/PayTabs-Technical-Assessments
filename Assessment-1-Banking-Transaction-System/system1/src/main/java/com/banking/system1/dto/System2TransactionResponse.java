package com.banking.system1.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record System2TransactionResponse(
    @JsonProperty("transaction_id") Long transactionId,
    @JsonProperty("card_number") String cardNumber,
    String type,
    BigDecimal amount,
    String status,
    BigDecimal balance,
    @JsonProperty("decline_reason") String declineReason,
    LocalDateTime timestamp
) {
}
