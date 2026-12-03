package com.banking.system2.dto;

import jakarta.validation.constraints.NotBlank;

public record AuthRequest(
    @NotBlank(message = "Username is required") String username,
    @NotBlank(message = "Password is required") String password
) {
    @Override
    public String toString() {
        return "AuthRequest{username='" + username + "', password='[PROTECTED]'}";
    }
}
