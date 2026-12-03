package com.banking.system2.controller;

import com.banking.system2.dto.AdminTransactionPageResponse;
import com.banking.system2.dto.CustomerAccountResponse;
import com.banking.system2.dto.CustomerTopUpRequest;
import com.banking.system2.dto.TransactionResponse;
import com.banking.system2.security.AuthenticatedUser;
import com.banking.system2.service.CustomerService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/customer")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @GetMapping("/account")
    public ResponseEntity<CustomerAccountResponse> getOwnAccount(
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(customerService.getAccountDetails(user));
    }

    @GetMapping("/{customerId}/account")
    public ResponseEntity<CustomerAccountResponse> getCustomerAccount(
            @PathVariable String customerId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        if (user == null || user.customerId() == null || !user.customerId().equals(customerId)) {
            throw new AccessDeniedException("Access denied: cannot view another customer's account");
        }
        return ResponseEntity.ok(customerService.getAccountDetails(user));
    }

    @GetMapping("/transactions")
    public ResponseEntity<AdminTransactionPageResponse> getTransactionHistory(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "desc") String sortDir) {
        return ResponseEntity.ok(
            customerService.getTransactionHistory(user, status, type, page, size, sortDir)
        );
    }

    @PostMapping("/topup")
    public ResponseEntity<TransactionResponse> topUp(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody CustomerTopUpRequest request) {
        return ResponseEntity.ok(customerService.processTopUp(user, request));
    }
}
