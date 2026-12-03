package com.banking.system2.controller;

import com.banking.system2.dto.TransactionRequest;
import com.banking.system2.dto.TransactionResponse;
import com.banking.system2.security.AuthenticatedUser;
import com.banking.system2.service.TransactionProcessingService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransactionController {

    private final TransactionProcessingService transactionProcessingService;

    public TransactionController(TransactionProcessingService transactionProcessingService) {
        this.transactionProcessingService = transactionProcessingService;
    }

    @PostMapping("/process")
    public ResponseEntity<TransactionResponse> process(
            @RequestBody TransactionRequest request,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        TransactionResponse response = transactionProcessingService.processTransaction(request, authenticatedUser);
        return ResponseEntity.ok(response);
    }
}
