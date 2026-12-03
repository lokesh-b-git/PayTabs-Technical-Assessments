package com.banking.system1.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.system1.dto.GatewayTransactionRequest;
import com.banking.system1.security.JwtService;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionControllerTest {

    private static final String SYSTEM2_URL = "http://localhost:8082/process";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private JwtService jwtService;

    private MockRestServiceServer mockServer;
    private String customerToken;

    @BeforeEach
    void setUp() {
        mockServer = MockRestServiceServer.createServer(restTemplate);
        customerToken = jwtService.generateToken("alice", "CUSTOMER", "CUST-1001");
    }

    @Test
    void shouldRouteSuccessfulWithdrawalThroughSystem2() throws Exception {
        String system2Json = """
            {
              "transaction_id": 101,
              "card_number": "4111111111111111",
              "type": "withdraw",
              "amount": 500.00,
              "status": "SUCCESS",
              "balance": 4500.00,
              "decline_reason": null,
              "timestamp": "2026-12-02T20:55:00"
            }
            """;

        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Bearer " + customerToken))
            .andExpect(MockRestRequestMatchers.jsonPath("$.card_number").value("4111111111111111"))
            .andExpect(MockRestRequestMatchers.jsonPath("$.pin").value("1234"))
            .andExpect(MockRestRequestMatchers.jsonPath("$.amount").value(500))
            .andExpect(MockRestRequestMatchers.jsonPath("$.type").value("withdraw"))
            .andRespond(withSuccess(system2Json, MediaType.APPLICATION_JSON));

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 500,
              "type": "withdraw"
            }
            """;

        MvcResult result = mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.transaction_id").value(101))
            .andExpect(jsonPath("$.card_number").value("4111111111111111"))
            .andExpect(jsonPath("$.type").value("withdraw"))
            .andExpect(jsonPath("$.amount").value(500.00))
            .andExpect(jsonPath("$.balance").value(4500.00))
            .andExpect(jsonPath("$.status").value("SUCCESS"))
            .andExpect(jsonPath("$.timestamp").value("2026-12-02T20:55:00"))
            .andExpect(jsonPath("$.decline_reason").doesNotExist())
            .andReturn();

        mockServer.verify();
        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("1234");
        assertThat(body).doesNotContain("pin");
    }

    @Test
    void shouldRouteSuccessfulTopupThroughSystem2() throws Exception {
        String system2Json = """
            {
              "transaction_id": 102,
              "card_number": "4111111111111111",
              "type": "topup",
              "amount": 250.00,
              "status": "SUCCESS",
              "balance": 5250.00,
              "decline_reason": null,
              "timestamp": "2026-12-02T20:56:00"
            }
            """;

        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(MockRestRequestMatchers.jsonPath("$.type").value("topup"))
            .andRespond(withSuccess(system2Json, MediaType.APPLICATION_JSON));

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 250,
              "type": "topup"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.transaction_id").value(102))
            .andExpect(jsonPath("$.type").value("topup"))
            .andExpect(jsonPath("$.balance").value(5250.00))
            .andExpect(jsonPath("$.status").value("SUCCESS"));

        mockServer.verify();
    }

    @Test
    void shouldReturnDeclinedForIncorrectPinFromSystem2() throws Exception {
        String system2Json = """
            {
              "transaction_id": 103,
              "card_number": "4111111111111111",
              "type": "withdraw",
              "amount": 100.00,
              "status": "DECLINED",
              "balance": 5000.00,
              "decline_reason": "INVALID_PIN",
              "timestamp": "2026-12-02T20:57:00"
            }
            """;

        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andRespond(withSuccess(system2Json, MediaType.APPLICATION_JSON));

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "9999",
              "amount": 100,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_PIN"))
            .andExpect(jsonPath("$.balance").value(5000.00));

        mockServer.verify();
    }

    @Test
    void shouldReturnDeclinedForInvalidCardFromSystem2() throws Exception {
        String system2Json = """
            {
              "transaction_id": 104,
              "card_number": "4999999999999999",
              "type": "withdraw",
              "amount": 100.00,
              "status": "DECLINED",
              "balance": null,
              "decline_reason": "INVALID_CARD",
              "timestamp": "2026-12-02T20:57:30"
            }
            """;

        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andRespond(withSuccess(system2Json, MediaType.APPLICATION_JSON));

        String payload = """
            {
              "card_number": "4999999999999999",
              "pin": "1234",
              "amount": 100,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INVALID_CARD"));

        mockServer.verify();
    }

    @Test
    void shouldReturnDeclinedForInsufficientBalanceFromSystem2() throws Exception {
        String system2Json = """
            {
              "transaction_id": 105,
              "card_number": "4111111111111111",
              "type": "withdraw",
              "amount": 9000.00,
              "status": "DECLINED",
              "balance": 5000.00,
              "decline_reason": "INSUFFICIENT_BALANCE",
              "timestamp": "2026-12-02T20:58:00"
            }
            """;

        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andRespond(withSuccess(system2Json, MediaType.APPLICATION_JSON));

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 9000,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("INSUFFICIENT_BALANCE"))
            .andExpect(jsonPath("$.balance").value(5000.00));

        mockServer.verify();
    }

    @Test
    void shouldDeclineUnsupportedCardRangeWithoutCallingSystem2() throws Exception {
        mockServer.expect(never(), requestTo(SYSTEM2_URL));

        String payload = """
            {
              "card_number": "5500000000000002",
              "pin": "5678",
              "amount": 200,
              "type": "topup"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("DECLINED"))
            .andExpect(jsonPath("$.decline_reason").value("CARD_RANGE_NOT_SUPPORTED"));

        mockServer.verify();
    }

    @Test
    void shouldRejectInvalidAmountWithoutCallingSystem2() throws Exception {
        mockServer.expect(never(), requestTo(SYSTEM2_URL));

        String zeroPayload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 0,
              "type": "withdraw"
            }
            """;
        String negativePayload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": -25,
              "type": "topup"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(zeroPayload))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.errors.amount").exists());

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(negativePayload))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.errors.amount").exists());

        mockServer.verify();
    }

    @Test
    void shouldHandleSystem2UnavailableGracefully() throws Exception {
        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andRespond(request -> {
                throw new ResourceAccessException(
                    "I/O error on POST request",
                    new ConnectException("Connection refused")
                );
            });

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 100,
              "type": "withdraw"
            }
            """;

        MvcResult result = mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.status").value("ERROR"))
            .andExpect(jsonPath("$.decline_reason").value("SYSTEM2_UNAVAILABLE"))
            .andReturn();

        mockServer.verify();
        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("Exception");
        assertThat(body).doesNotContain("1234");
    }

    @Test
    void shouldHandleSystem2TimeoutGracefully() throws Exception {
        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andRespond(request -> {
                throw new ResourceAccessException(
                    "I/O error on POST request",
                    new SocketTimeoutException("Read timed out")
                );
            });

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 100,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isGatewayTimeout())
            .andExpect(jsonPath("$.status").value("ERROR"))
            .andExpect(jsonPath("$.decline_reason").value("SYSTEM2_TIMEOUT"));

        mockServer.verify();
    }

    @Test
    void shouldHandleUnexpectedHttpResponseFromSystem2() throws Exception {
        mockServer.expect(once(), requestTo(SYSTEM2_URL))
            .andRespond(withServerError());

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 100,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isBadGateway())
            .andExpect(jsonPath("$.status").value("ERROR"))
            .andExpect(jsonPath("$.decline_reason").value("SYSTEM2_ERROR"));

        mockServer.verify();
    }

    @Test
    void shouldRejectMissingAndInvalidFieldsWithoutCallingSystem2() throws Exception {
        mockServer.expect(never(), requestTo(SYSTEM2_URL));

        String invalidTypePayload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 100,
              "type": "transfer"
            }
            """;
        String missingFieldsPayload = """
            {
              "card_number": "4111111111111111"
            }
            """;

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidTypePayload))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.errors.type").exists());

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + customerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(missingFieldsPayload))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.errors.pin").exists())
            .andExpect(jsonPath("$.errors.amount").exists())
            .andExpect(jsonPath("$.errors.type").exists());

        mockServer.verify();
    }

    @Test
    void shouldRedactPinAndMaskCardNumberInToString() {
        GatewayTransactionRequest request = new GatewayTransactionRequest(
            "4111111111111111",
            "9876",
            new BigDecimal("500.00"),
            "withdraw"
        );

        String formatted = request.toString();
        assertThat(formatted).contains("****1111");
        assertThat(formatted).contains("[PROTECTED]");
        assertThat(formatted).doesNotContain("411111111111");
        assertThat(formatted).doesNotContain("9876");
    }

    @Test
    void shouldRejectMissingInvalidAndExpiredTokensWithoutCallingSystem2() throws Exception {
        mockServer.expect(never(), requestTo(SYSTEM2_URL));

        String payload = """
            {
              "card_number": "4111111111111111",
              "pin": "1234",
              "amount": 100,
              "type": "withdraw"
            }
            """;

        mockMvc.perform(post("/transaction")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer invalid.jwt.token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isUnauthorized());

        String expiredToken = jwtService.generateToken("alice", "CUSTOMER", "CUST-1001", -1000L);
        mockMvc.perform(post("/transaction")
                .header("Authorization", "Bearer " + expiredToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isUnauthorized());

        // Customer role cannot access admin paths
        mockMvc.perform(get("/admin/transactions")
                .header("Authorization", "Bearer " + customerToken))
            .andExpect(status().isForbidden());

        mockServer.verify();
    }
}
