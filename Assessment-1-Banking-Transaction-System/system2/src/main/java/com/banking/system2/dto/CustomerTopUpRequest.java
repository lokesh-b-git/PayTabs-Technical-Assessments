package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record CustomerTopUpRequest(
    @JsonProperty("card_number") String cardNumber,
    String pin,
    BigDecimal amount
) {
    @Override
    public String toString() {
        return "CustomerTopUpRequest{"
            + "cardNumber='" + AdminTransactionDto.maskCardNumber(cardNumber) + '\''
            + ", pin='[PROTECTED]'"
            + ", amount=" + amount
            + '}';
    }
}
