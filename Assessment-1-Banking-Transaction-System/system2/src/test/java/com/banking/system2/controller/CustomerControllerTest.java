package com.banking.system2.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.system2.dto.CustomerTopUpRequest;
import com.banking.system2.entity.Card;
import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import com.banking.system2.repository.CardRepository;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class CustomerControllerTest {

    private static final String ALICE_CARD = "4111111111111111";
    private static final String BOB_CARD = "5500000000000002";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private JwtService jwtService;

    private String aliceToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        aliceToken = jwtService.generateToken("alice", "CUSTOMER", "CUST-1001");
        adminToken = jwtService.generateToken("admin", "SUPER_ADMIN", null);

        Card aliceCard = cardRepository.findByCardNumber(ALICE_CARD).orElseThrow();
        aliceCard.setBalance(new BigDecimal("5000.00"));
        cardRepository.save(aliceCard);

        Card bobCard = cardRepository.findByCardNumber(BOB_CARD).orElseThrow();
        bobCard.setBalance(new BigDecimal("1500.00"));
        cardRepository.save(bobCard);

        transactionRepository.deleteAll();
        transactionRepository.saveAll(List.of(
            new Transaction(ALICE_CARD, TransactionType.WITHDRAW, new BigDecimal("200.00"),
                TransactionStatus.SUCCESS, LocalDateTime.of(2026, 12, 1, 9, 0), null),
            new Transaction(ALICE_CARD, TransactionType.TOPUP, new BigDecimal("500.00"),
                TransactionStatus.SUCCESS, LocalDateTime.of(2026, 12, 2, 10, 0), null),
            new Transaction(ALICE_CARD, TransactionType.WITHDRAW, new BigDecimal("9000.00"),
                TransactionStatus.DECLINED, LocalDateTime.of(2026, 12, 3, 11, 0), "INSUFFICIENT_BALANCE"),
            new Transaction(BOB_CARD, TransactionType.TOPUP, new BigDecimal("100.00"),
                TransactionStatus.SUCCESS, LocalDateTime.of(2026, 12, 3, 12, 0), null)
        ));
    }

    @Test
    void shouldReturnCustomerAccountDetailsWithMaskedCardNumber() throws Exception {
        MvcResult result = mockMvc.perform(get("/customer/account")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customer_id").value("CUST-1001"))
            .andExpect(jsonPath("$.customer_name").value("Alice Johnson"))
            .andExpect(jsonPath("$.card_number").value("****1111"))
            .andExpect(jsonPath("$.current_balance").value(5000.00))
            .andExpect(jsonPath("$.account_status").value("ACTIVE"))
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("hashedPin");
        assertThat(body).doesNotContain("1234");
    }

    @Test
    void shouldReturnOnlyAuthenticatedCustomerTransactionsWithPaginationAndFilters() throws Exception {
        // Alice has 3 transactions; Bob's transaction must not appear
        MvcResult allResult = mockMvc.perform(get("/customer/transactions")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(3))
            .andExpect(jsonPath("$.content.length()").value(3))
            .andExpect(jsonPath("$.content[0].card_number").value("****1111"))
            .andReturn();

        String body = allResult.getResponse().getContentAsString();
        assertThat(body).doesNotContain(ALICE_CARD);
        assertThat(body).doesNotContain(BOB_CARD);
        assertThat(body).doesNotContain("****0002");

        // Filter by status=SUCCESS and type=TOPUP
        mockMvc.perform(get("/customer/transactions")
                .param("status", "SUCCESS")
                .param("type", "TOPUP")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_elements").value(1))
            .andExpect(jsonPath("$.content[0].type").value("topup"))
            .andExpect(jsonPath("$.content[0].amount").value(500.00));

        // Pagination and ascending timestamp sort
        mockMvc.perform(get("/customer/transactions")
                .param("page", "0")
                .param("size", "2")
                .param("sortDir", "asc")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.total_elements").value(3))
            .andExpect(jsonPath("$.total_pages").value(2))
            .andExpect(jsonPath("$.last").value(false))
            .andExpect(jsonPath("$.content[0].amount").value(200.00));
    }

    @Test
    void shouldProcessSuccessfulCustomerTopUpEvenFromZeroBalance() throws Exception {
        Card aliceCard = cardRepository.findByCardNumber(ALICE_CARD).orElseThrow();
        aliceCard.setBalance(BigDecimal.ZERO);
        cardRepository.save(aliceCard);

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 500
            }
            """;

        MvcResult result = mockMvc.perform(post("/customer/topup")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUCCESS"))
            .andExpect(jsonPath("$.type").value("topup"))
            .andExpect(jsonPath("$.card_number").value("****1111"))
            .andExpect(jsonPath("$.amount").value(500))
            .andExpect(jsonPath("$.balance").value(500.00))
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain(ALICE_CARD);
        assertThat(body).doesNotContain("1234");
        assertThat(body).doesNotContain("hashedPin");

        Card updated = cardRepository.findByCardNumber(ALICE_CARD).orElseThrow();
        assertThat(updated.getBalance()).isEqualByComparingTo("500.00");
    }

    @Test
    void shouldDeclineCustomerTopUpForInvalidPinInvalidCardAndInvalidAmount() throws Exception {
        String invalidPin = """
            {
              "card_number": "4111111111111111",
              "pin": "9999",
              "amount": 250
            }
            """;
        mockMvc.perform(post("/customer/topup")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidPin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_PIN"))
            .andExpect(jsonPath("$.balance").value(5000.00));

        String invalidCard = """
            {
              "card_number": "4999999999999999",
              "pin": "1234",
              "amount": 250
            }
            """;
        mockMvc.perform(post("/customer/topup")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidCard))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_CARD"));

        String zeroAmount = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 0
            }
            """;
        mockMvc.perform(post("/customer/topup")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(zeroAmount))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_AMOUNT"));

        String negativeAmount = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": -100
            }
            """;
        mockMvc.perform(post("/customer/topup")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(negativeAmount))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_AMOUNT"));

        Card unchanged = cardRepository.findByCardNumber(ALICE_CARD).orElseThrow();
        assertThat(unchanged.getBalance()).isEqualByComparingTo("5000.00");
    }

    @Test
    void shouldForbidUsingAnotherCustomersCardAndEnforceRoleAccess() throws Exception {
        String bobCardTopup = """
            {
              "card_number": "5500000000000002",
              "pin": "5678",
              "amount": 100
            }
            """;
        mockMvc.perform(post("/customer/topup")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(bobCardTopup))
            .andExpect(status().isForbidden());

        // Customer cannot access admin endpoints
        mockMvc.perform(get("/admin/dashboard")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/transactions")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isForbidden());

        // Unauthenticated requests return 401
        mockMvc.perform(get("/customer/account")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/customer/transactions")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/customer/topup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(bobCardTopup))
            .andExpect(status().isUnauthorized());

        // Super Admin retains access to admin APIs
        mockMvc.perform(get("/admin/dashboard")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total_transactions").value(4));
    }

    @Test
    void shouldRedactPinAndMaskCardInTopUpRequestToString() {
        CustomerTopUpRequest request = new CustomerTopUpRequest(ALICE_CARD, "1234", new BigDecimal("500"));
        String formatted = request.toString();

        assertThat(formatted).contains("****1111");
        assertThat(formatted).contains("[PROTECTED]");
        assertThat(formatted).doesNotContain(ALICE_CARD);
        assertThat(formatted).doesNotContain("1234");
    }
}
