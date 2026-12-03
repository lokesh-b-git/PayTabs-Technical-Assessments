package com.banking.system1.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

public record GatewayTransactionRequest(
    @JsonProperty("card_number")
    @NotBlank(message = "Card number is required")
    String cardNumber,

    @NotBlank(message = "PIN is required")
    String pin,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    BigDecimal amount,

    @NotBlank(message = "Transaction type is required")
    @Pattern(regexp = "(?i)^(withdraw|topup)$", message = "Transaction type must be either 'withdraw' or 'topup'")
    String type
) {
    public String maskedCardNumber() {
        if (cardNumber == null || cardNumber.isBlank()) {
            return "****";
        }
        String trimmed = cardNumber.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "****" + trimmed.substring(trimmed.length() - 4);
    }

    @Override
    public String toString() {
        return "GatewayTransactionRequest{"
            + "cardNumber='" + maskedCardNumber() + '\''
            + ", pin='[PROTECTED]'"
            + ", amount=" + amount
            + ", type='" + type + '\''
            + '}';
    }
}
