package com.banking.system1.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GatewayTransactionResponse(
    @JsonProperty("transaction_id") Long transactionId,
    @JsonProperty("card_number") String cardNumber,
    String type,
    BigDecimal amount,
    String status,
    BigDecimal balance,
    @JsonProperty("decline_reason") String declineReason,
    String message,
    Map<String, String> errors,
    LocalDateTime timestamp
) {
    public static GatewayTransactionResponse fromSystem2(System2TransactionResponse response) {
        String message = "SUCCESS".equalsIgnoreCase(response.status())
            ? "Transaction processed successfully"
            : "Transaction declined by banking core";
        return new GatewayTransactionResponse(
            response.transactionId(),
            response.cardNumber(),
            response.type(),
            response.amount(),
            response.status(),
            response.balance(),
            response.declineReason(),
            message,
            null,
            response.timestamp()
        );
    }

    public static GatewayTransactionResponse declined(
            GatewayTransactionRequest request,
            String declineReason,
            String message) {
        return new GatewayTransactionResponse(
            null,
            request.cardNumber().trim(),
            request.type().trim().toLowerCase(),
            request.amount(),
            "DECLINED",
            null,
            declineReason,
            message,
            null,
            LocalDateTime.now()
        );
    }

    public static GatewayTransactionResponse validationError(Map<String, String> errors) {
        return new GatewayTransactionResponse(
            null,
            null,
            null,
            null,
            "REJECTED",
            null,
            "VALIDATION_ERROR",
            "Request validation failed",
            errors,
            LocalDateTime.now()
        );
    }

    public static GatewayTransactionResponse error(String errorCode, String message) {
        return new GatewayTransactionResponse(
            null,
            null,
            null,
            null,
            "ERROR",
            null,
            errorCode,
            message,
            null,
            LocalDateTime.now()
        );
    }
}
