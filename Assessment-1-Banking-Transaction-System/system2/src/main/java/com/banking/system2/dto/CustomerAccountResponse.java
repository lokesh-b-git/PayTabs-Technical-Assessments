package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

public record CustomerAccountResponse(
    @JsonProperty("customer_id") String customerId,
    @JsonProperty("customer_name") String customerName,
    @JsonProperty("card_number") String cardNumber,
    @JsonProperty("current_balance") BigDecimal currentBalance,
    @JsonProperty("account_status") String accountStatus,
    List<CardSummaryDto> cards,
    List<AdminTransactionDto> transactions
) {
}
