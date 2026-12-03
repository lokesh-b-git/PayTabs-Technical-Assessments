package com.banking.system1.controller;

import com.banking.system1.dto.GatewayTransactionRequest;
import com.banking.system1.dto.GatewayTransactionResponse;
import com.banking.system1.service.GatewayValidationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransactionController {

    private final GatewayValidationService gatewayValidationService;

    public TransactionController(GatewayValidationService gatewayValidationService) {
        this.gatewayValidationService = gatewayValidationService;
    }

    @PostMapping("/transaction")
    public ResponseEntity<GatewayTransactionResponse> submitTransaction(
            @Valid @RequestBody GatewayTransactionRequest request) {
        GatewayTransactionResponse response = gatewayValidationService.validateAndAccept(request);
        return ResponseEntity.ok(response);
    }
}
