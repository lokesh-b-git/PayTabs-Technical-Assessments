package com.banking.system2.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import org.springframework.data.domain.Page;

public record AdminTransactionPageResponse(
    List<AdminTransactionDto> content,
    int page,
    int size,
    @JsonProperty("total_elements") long totalElements,
    @JsonProperty("total_pages") int totalPages,
    boolean last
) {
    public static AdminTransactionPageResponse from(Page<AdminTransactionDto> pageData) {
        return new AdminTransactionPageResponse(
            pageData.getContent(),
            pageData.getNumber(),
            pageData.getSize(),
            pageData.getTotalElements(),
            pageData.getTotalPages(),
            pageData.isLast()
        );
    }
}
