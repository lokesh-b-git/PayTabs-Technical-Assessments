package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record AdminDashboardResponse(
    @JsonProperty("total_transactions") long totalTransactions,
    @JsonProperty("successful_transactions") long successfulTransactions,
    @JsonProperty("declined_transactions") long declinedTransactions,
    @JsonProperty("total_withdrawal_amount") BigDecimal totalWithdrawalAmount,
    @JsonProperty("total_topup_amount") BigDecimal totalTopupAmount,
    @JsonProperty("registered_customers") long registeredCustomers
) {
}
