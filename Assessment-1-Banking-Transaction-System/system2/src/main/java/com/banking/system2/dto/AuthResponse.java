package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthResponse(
    String token,
    @JsonProperty("token_type") String tokenType,
    String username,
    String role,
    @JsonProperty("customer_id") String customerId
) {
}
