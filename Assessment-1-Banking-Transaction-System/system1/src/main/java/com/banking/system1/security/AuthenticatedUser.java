package com.banking.system1.security;

public record AuthenticatedUser(
    String username,
    String role,
    String customerId
) {
}
