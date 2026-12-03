package com.banking.system2.security;

public record AuthenticatedUser(
    String username,
    String role,
    String customerId
) {
    public boolean isSuperAdmin() {
        return "SUPER_ADMIN".equals(role);
    }

    public boolean isCustomer() {
        return "CUSTOMER".equals(role);
    }
}
