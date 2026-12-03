package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record TransactionRequest(
    @JsonProperty("card_number") String cardNumber,
    String pin,
    BigDecimal amount,
    String type
) {
    @Override
    public String toString() {
        String maskedCard = (cardNumber != null && cardNumber.length() >= 4)
            ? "****" + cardNumber.substring(cardNumber.length() - 4)
            : "****";
        return "TransactionRequest{"
            + "cardNumber='" + maskedCard + '\''
            + ", pin='[PROTECTED]'"
            + ", amount=" + amount
            + ", type='" + type + '\''
            + '}';
    }
}
