package com.banking.system2.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.system2.dto.TransactionRequest;
import com.banking.system2.dto.TransactionResponse;
import com.banking.system2.entity.Card;
import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.repository.CardRepository;
import com.banking.system2.repository.TransactionRepository;
import com.banking.system2.security.JwtService;
import com.banking.system2.service.TransactionProcessingService;
import com.banking.system2.util.PinHashUtil;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
class TransactionControllerTest {

    private static final String TEST_CARD = "4222222222222222";
    private static final String TEST_PIN = "2468";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private TransactionProcessingService transactionProcessingService;

    @Autowired
    private JwtService jwtService;

    private String customerToken;

    @BeforeEach
    void setUp() {
        customerToken = jwtService.generateToken("testuser", "CUSTOMER", "CUST-TEST");
        transactionRepository.deleteAll();
        cardRepository.findByCardNumber(TEST_CARD).ifPresentOrElse(
            card -> {
                card.setBalance(new BigDecimal("1000.00"));
                card.setHashedPin(PinHashUtil.hashPin(TEST_PIN));
                cardRepository.save(card);
            },
            () -> cardRepository.save(new Card(
                TEST_CARD,
                PinHashUtil.hashPin(TEST_PIN),
                "Test Customer",
                new BigDecimal("1000.00"),
                "CUST-TEST"
            ))
        );
    }

    @Test
    void shouldProcessSuccessfulWithdrawal() throws Exception {
        String payload = """
            {
              "card_number": "4222222222222222",
              "pin": "2468",
              "amount": 250.00,
              "type": "withdraw"
            }
            """;

        MvcResult result = mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUCCESS"))
            .andExpect(jsonPath("$.type").value("withdraw"))
            .andExpect(jsonPath("$.amount").value(250.00))
            .andExpect(jsonPath("$.balance").value(750.00))
            .andExpect(jsonPath("$.decline_reason").isEmpty())
            .andExpect(jsonPath("$.transaction_id").isNumber())
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain(TEST_PIN);
        assertThat(body).doesNotContain("hashedPin");

        Card updated = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(updated.getBalance()).isEqualByComparingTo("750.00");

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc(TEST_CARD);
        assertThat(txs).hasSize(1);
        assertThat(txs.get(0).getStatus()).isEqualTo(TransactionStatus.SUCCESS);
    }

    @Test
    void shouldProcessSuccessfulTopup() throws Exception {
        String payload = """
            {
              "card_number": "4222222222222222",
              "pin": "2468",
              "amount": 300.00,
              "type": "topup"
            }
            """;

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUCCESS"))
            .andExpect(jsonPath("$.type").value("topup"))
            .andExpect(jsonPath("$.balance").value(1300.00))
            .andExpect(jsonPath("$.decline_reason").isEmpty());

        Card updated = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(updated.getBalance()).isEqualByComparingTo("1300.00");

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc(TEST_CARD);
        assertThat(txs).hasSize(1);
        assertThat(txs.get(0).getStatus()).isEqualTo(TransactionStatus.SUCCESS);
    }

    @Test
    void shouldDeclineInvalidCard() throws Exception {
        String payload = """
            {
              "card_number": "4999999999999999",
              "pin": "2468",
              "amount": 100.00,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_CARD"));

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc("4999999999999999");
        assertThat(txs).hasSize(1);
        assertThat(txs.get(0).getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(txs.get(0).getDeclineReason()).isEqualTo("INVALID_CARD");
    }

    @Test
    void shouldDeclineIncorrectPinAndLeaveBalanceUnchanged() throws Exception {
        String payload = """
            {
              "card_number": "4222222222222222",
              "pin": "9999",
              "amount": 100.00,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_PIN"))
            .andExpect(jsonPath("$.balance").value(1000.00));

        Card unchanged = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(unchanged.getBalance()).isEqualByComparingTo("1000.00");

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc(TEST_CARD);
        assertThat(txs).hasSize(1);
        assertThat(txs.get(0).getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(txs.get(0).getDeclineReason()).isEqualTo("INVALID_PIN");
    }

    @Test
    void shouldDeclineInsufficientBalanceAndLeaveBalanceUnchanged() throws Exception {
        String payload = """
            {
              "card_number": "4222222222222222",
              "pin": "2468",
              "amount": 1500.00,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INSUFFICIENT_BALANCE"))
            .andExpect(jsonPath("$.balance").value(1000.00));

        Card unchanged = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(unchanged.getBalance()).isEqualByComparingTo("1000.00");

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc(TEST_CARD);
        assertThat(txs).hasSize(1);
        assertThat(txs.get(0).getDeclineReason()).isEqualTo("INSUFFICIENT_BALANCE");
    }

    @Test
    void shouldDeclineZeroAndNegativeAmountAndLeaveBalanceUnchanged() throws Exception {
        String zeroPayload = """
            {
              "card_number": "4222222222222222",
              "pin": "2468",
              "amount": 0,
              "type": "withdraw"
            }
            """;
        String negativePayload = """
            {
              "card_number": "4222222222222222",
              "pin": "2468",
              "amount": -50,
              "type": "topup"
            }
            """;

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(zeroPayload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_AMOUNT"));

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(negativePayload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_AMOUNT"));

        Card unchanged = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(unchanged.getBalance()).isEqualByComparingTo("1000.00");

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc(TEST_CARD);
        assertThat(txs).hasSize(2);
        assertThat(txs).allMatch(tx -> tx.getStatus() == TransactionStatus.DECLINED);
        assertThat(txs).allMatch(tx -> "INVALID_AMOUNT".equals(tx.getDeclineReason()));
    }

    @Test
    void shouldDeclineInvalidTransactionTypeAndLeaveBalanceUnchanged() throws Exception {
        String payload = """
            {
              "card_number": "4222222222222222",
              "pin": "2468",
              "amount": 100.00,
              "type": "transfer"
            }
            """;

        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_TRANSACTION_TYPE"));

        Card unchanged = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(unchanged.getBalance()).isEqualByComparingTo("1000.00");

        List<Transaction> txs = transactionRepository.findByCardNumberOrderByTimestampDesc(TEST_CARD);
        assertThat(txs).hasSize(1);
        assertThat(txs.get(0).getStatus()).isEqualTo(TransactionStatus.DECLINED);
        assertThat(txs.get(0).getDeclineReason()).isEqualTo("INVALID_TRANSACTION_TYPE");
    }

    @Test
    void shouldPreventOverdraftUnderConcurrentWithdrawals() throws Exception {
        int threadCount = 5;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        List<Callable<TransactionResponse>> tasks = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            tasks.add(() -> {
                readyLatch.countDown();
                startLatch.await();
                return transactionProcessingService.processTransaction(
                    new TransactionRequest(TEST_CARD, TEST_PIN, new BigDecimal("400.00"), "withdraw")
                );
            });
        }

        List<Future<TransactionResponse>> futures = new ArrayList<>();
        for (Callable<TransactionResponse> task : tasks) {
            futures.add(executor.submit(task));
        }

        readyLatch.await();
        startLatch.countDown();

        int successCount = 0;
        int declinedCount = 0;
        for (Future<TransactionResponse> future : futures) {
            TransactionResponse response = future.get();
            if ("SUCCESS".equals(response.status())) {
                successCount++;
            } else if ("DECLINED".equals(response.status())) {
                declinedCount++;
            }
        }
        executor.shutdown();

        // Starting balance is 1000.00; each withdrawal is 400.00 -> at most 2 can succeed.
        assertThat(successCount).isEqualTo(2);
        assertThat(declinedCount).isEqualTo(3);

        Card finalCard = cardRepository.findByCardNumber(TEST_CARD).orElseThrow();
        assertThat(finalCard.getBalance()).isEqualByComparingTo("200.00");
    }
}
