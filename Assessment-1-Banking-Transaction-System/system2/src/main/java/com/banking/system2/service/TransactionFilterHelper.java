package com.banking.system2.service;

import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import java.util.Locale;

final class TransactionFilterHelper {

    private TransactionFilterHelper() {
    }

    static void validatePagination(int page, int size) {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must be non-negative");
        }
        if (size <= 0 || size > 100) {
            throw new IllegalArgumentException("Page size must be between 1 and 100");
        }
    }

    static TransactionStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return TransactionStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid status filter. Allowed values: SUCCESS, DECLINED");
        }
    }

    static TransactionType parseType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return TransactionType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid type filter. Allowed values: WITHDRAW, TOPUP");
        }
    }
}
