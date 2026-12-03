package com.banking.system2.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import com.banking.system2.repository.TransactionRepository;
import com.banking.system2.security.JwtService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AdminMonitoringControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String customerToken;
    private Long savedWithdrawId;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        adminToken = jwtService.generateToken("admin", "SUPER_ADMIN", null);
        customerToken = jwtService.generateToken("alice", "CUSTOMER", "CUST-1001");

        Transaction t1 = new Transaction(
            "4111111111111111",
            TransactionType.WITHDRAW,
            new BigDecimal("500.00"),
            TransactionStatus.SUCCESS,
            LocalDateTime.of(2026, 12, 1, 10, 0),
            null
        );
        Transaction t2 = new Transaction(
            "4111111111111111",
            TransactionType.TOPUP,
            new BigDecimal("1200.00"),
            TransactionStatus.SUCCESS,
            LocalDateTime.of(2026, 12, 2, 12, 0),
            null
        );
        Transaction t3 = new Transaction(
            "5500000000000002",
            TransactionType.WITHDRAW,
            new BigDecimal("9000.00"),
            TransactionStatus.DECLINED,
            LocalDateTime.of(2026, 12, 3, 14, 0),
            "INSUFFICIENT_BALANCE"
        );
        Transaction t4 = new Transaction(
            "5500000000000002",
            TransactionType.TOPUP,
            new BigDecimal("300.00"),
            TransactionStatus.DECLINED,
            LocalDateTime.of(2026, 12, 3, 16, 0),
            "INVALID_PIN"
        );

        List<Transaction> saved = transactionRepository.saveAll(List.of(t1, t2, t3, t4));
        savedWithdrawId = saved.get(0).getTransactionId();
    }

    @Test
    void shouldReturnAdminDashboardSummary() throws Exception {
        mockMvc.perform(get("/admin/dashboard")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_transactions").value(4))
            .andExpect(jsonPath("$.successful_transactions").value(2))
            .andExpect(jsonPath("$.declined_transactions").value(2))
            .andExpect(jsonPath("$.total_withdrawal_amount").value(500.00))
            .andExpect(jsonPath("$.total_topup_amount").value(1200.00))
            .andExpect(jsonPath("$.registered_customers").value(2));
    }

    @Test
    void shouldHandleEmptyTransactionsInDashboard() throws Exception {
        transactionRepository.deleteAll();

        mockMvc.perform(get("/admin/dashboard")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_transactions").value(0))
            .andExpect(jsonPath("$.successful_transactions").value(0))
            .andExpect(jsonPath("$.declined_transactions").value(0))
            .andExpect(jsonPath("$.total_withdrawal_amount").value(0))
            .andExpect(jsonPath("$.total_topup_amount").value(0));
    }

    @Test
    void shouldReturnAllTransactionsWithMaskedCardNumbersAndNoPins() throws Exception {
        MvcResult result = mockMvc.perform(get("/admin/transactions")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(4))
            .andExpect(jsonPath("$.content.length()").value(4))
            .andExpect(jsonPath("$.content[0].card_number").value("****0002"))
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("4111111111111111");
        assertThat(body).doesNotContain("5500000000000002");
        assertThat(body).doesNotContain("hashedPin");
        assertThat(body).doesNotContain("1234");
    }

    @Test
    void shouldFilterByStatusSuccessAndDeclined() throws Exception {
        mockMvc.perform(get("/admin/transactions")
                .param("status", "SUCCESS")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(2))
            .andExpect(jsonPath("$.content[0].status").value("SUCCESS"))
            .andExpect(jsonPath("$.content[1].status").value("SUCCESS"));

        mockMvc.perform(get("/admin/transactions")
                .param("status", "DECLINED")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(2))
            .andExpect(jsonPath("$.content[0].status").value("DECLINED"))
            .andExpect(jsonPath("$.content[1].status").value("DECLINED"));
    }

    @Test
    void shouldFilterByTypeWithdrawAndTopupAndCardNumber() throws Exception {
        mockMvc.perform(get("/admin/transactions")
                .param("type", "WITHDRAW")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(2))
            .andExpect(jsonPath("$.content[0].type").value("withdraw"));

        mockMvc.perform(get("/admin/transactions")
                .param("type", "TOPUP")
                .param("cardNumber", "4111111111111111")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(1))
            .andExpect(jsonPath("$.content[0].type").value("topup"))
            .andExpect(jsonPath("$.content[0].card_number").value("****1111"));
    }

    @Test
    void shouldFilterByDateRange() throws Exception {
        mockMvc.perform(get("/admin/transactions")
                .param("startDate", "2026-12-02T00:00:00")
                .param("endDate", "2026-12-03T15:00:00")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(2));
    }

    @Test
    void shouldSupportPaginationAndSorting() throws Exception {
        mockMvc.perform(get("/admin/transactions")
                .param("page", "0")
                .param("size", "2")
                .param("sortBy", "amount")
                .param("sortDir", "asc")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.total_elements").value(4))
            .andExpect(jsonPath("$.total_pages").value(2))
            .andExpect(jsonPath("$.last").value(false))
            .andExpect(jsonPath("$.content[0].amount").value(300.00))
            .andExpect(jsonPath("$.content[1].amount").value(500.00));
    }

    @Test
    void shouldReturnTransactionDetailsByIdAnd404WhenUnknown() throws Exception {
        mockMvc.perform(get("/admin/transactions/{id}", savedWithdrawId)
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.transaction_id").value(savedWithdrawId))
            .andExpect(jsonPath("$.card_number").value("****1111"))
            .andExpect(jsonPath("$.type").value("withdraw"))
            .andExpect(jsonPath("$.amount").value(500.00))
            .andExpect(jsonPath("$.status").value("SUCCESS"));

        mockMvc.perform(get("/admin/transactions/{id}", 999999L)
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value("NOT_FOUND"));
    }

    @Test
    void shouldDenyCustomerAndUnauthenticatedAccessToAdminEndpoints() throws Exception {
        // Customer -> 403 Forbidden
        mockMvc.perform(get("/admin/dashboard")
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/transactions")
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/transactions/{id}", savedWithdrawId)
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isForbidden());

        // Unauthenticated -> 401 Unauthorized
        mockMvc.perform(get("/admin/dashboard"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/admin/transactions"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/admin/transactions/{id}", savedWithdrawId))
            .andExpect(status().isUnauthorized());
    }
}
