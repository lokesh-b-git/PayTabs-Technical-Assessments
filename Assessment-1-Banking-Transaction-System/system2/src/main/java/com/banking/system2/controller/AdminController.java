package com.banking.system2.controller;

import com.banking.system2.dto.AdminDashboardResponse;
import com.banking.system2.dto.AdminTransactionDto;
import com.banking.system2.dto.AdminTransactionPageResponse;
import com.banking.system2.service.AdminMonitoringService;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final AdminMonitoringService adminMonitoringService;

    public AdminController(AdminMonitoringService adminMonitoringService) {
        this.adminMonitoringService = adminMonitoringService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboardResponse> getDashboard() {
        return ResponseEntity.ok(adminMonitoringService.getDashboardSummary());
    }

    @GetMapping("/transactions")
    public ResponseEntity<AdminTransactionPageResponse> getAllTransactions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String cardNumber,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "timestamp") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir) {
        AdminTransactionPageResponse response = adminMonitoringService.getTransactions(
            status, type, cardNumber, startDate, endDate, page, size, sortBy, sortDir
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/transactions/{transactionId}")
    public ResponseEntity<AdminTransactionDto> getTransactionDetails(
            @PathVariable Long transactionId) {
        return ResponseEntity.ok(adminMonitoringService.getTransactionById(transactionId));
    }
}
