package com.banking.system2.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.banking.system2.dto.AuthRequest;
import com.banking.system2.entity.User;
import com.banking.system2.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthAndAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;

    private String loginAndExtractToken(String username, String password) throws Exception {
        String payload = objectMapper.writeValueAsString(new AuthRequest(username, password));
        MvcResult result = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    @Test
    void shouldLoginSuperAdminSuccessfullyWithoutExposingPassword() throws Exception {
        String payload = """
            {
              "username": "admin",
              "password": "admin123"
            }
            """;

        MvcResult result = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.token_type").value("Bearer"))
            .andExpect(jsonPath("$.username").value("admin"))
            .andExpect(jsonPath("$.role").value("SUPER_ADMIN"))
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("admin123");
        assertThat(body).doesNotContain("passwordHash");
    }

    @Test
    void shouldLoginCustomerSuccessfully() throws Exception {
        String payload = """
            {
              "username": "alice",
              "password": "alice123"
            }
            """;

        MvcResult result = mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.username").value("alice"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.customer_id").value("CUST-1001"))
            .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("alice123");
        assertThat(body).doesNotContain("passwordHash");
    }

    @Test
    void shouldRejectIncorrectPasswordAndUnknownUsername() throws Exception {
        String wrongPassword = """
            {
              "username": "admin",
              "password": "wrong-password"
            }
            """;
        String unknownUser = """
            {
              "username": "nonexistent",
              "password": "password123"
            }
            """;

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(wrongPassword))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value("UNAUTHORIZED"));

        mockMvc.perform(post("/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(unknownUser))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value("UNAUTHORIZED"));
    }

    @Test
    void shouldRejectMissingInvalidAndExpiredTokens() throws Exception {
        String expiredToken = jwtService.generateToken("alice", "CUSTOMER", "CUST-1001", -1000L);

        mockMvc.perform(get("/admin/transactions"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/customer/account"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/customer/account")
                .header("Authorization", "Bearer invalid.jwt.token"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/customer/account")
                .header("Authorization", "Bearer " + expiredToken))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldPreventCustomerFromAccessingOtherCustomerOrAdminEndpoints() throws Exception {
        String aliceToken = loginAndExtractToken("alice", "alice123");

        // Customer accessing own account -> 200 OK
        mockMvc.perform(get("/customer/account")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.customer_id").value("CUST-1001"))
            .andExpect(jsonPath("$.cards[0].cardNumber").value("4111111111111111"));

        // Customer accessing another customer's account -> 403 Forbidden
        mockMvc.perform(get("/customer/CUST-1002/account")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isForbidden());

        // Customer attempting to process transaction on Bob's card -> 403 Forbidden
        String bobCardPayload = """
            {
              "card_number": "5500000000000002",
              "pin": "5678",
              "amount": 50,
              "type": "withdraw"
            }
            """;
        mockMvc.perform(post("/process")
                .header("Authorization", "Bearer " + aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(bobCardPayload))
            .andExpect(status().isForbidden());

        // Customer attempting to access admin endpoint -> 403 Forbidden
        mockMvc.perform(get("/admin/transactions")
                .header("Authorization", "Bearer " + aliceToken))
            .andExpect(status().isForbidden());
    }

    @Test
    void shouldAllowSuperAdminToAccessAdminEndpoints() throws Exception {
        String adminToken = loginAndExtractToken("admin", "admin123");

        mockMvc.perform(get("/admin/transactions")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void shouldRedactPasswordsInDtosAndEntitySerialization() throws Exception {
        AuthRequest authRequest = new AuthRequest("admin", "secretPass123");
        assertThat(authRequest.toString()).doesNotContain("secretPass123");
        assertThat(authRequest.toString()).contains("[PROTECTED]");

        User admin = userRepository.findByUsername("admin").orElseThrow();
        assertThat(admin.getPasswordHash()).isNotEqualTo("admin123");
        assertThat(admin.getPasswordHash()).startsWith("$2");
        assertThat(admin.toString()).doesNotContain(admin.getPasswordHash());
        assertThat(admin.toString()).contains("[PROTECTED]");

        String userJson = objectMapper.writeValueAsString(admin);
        assertThat(userJson).doesNotContain("passwordHash");
        assertThat(userJson).doesNotContain(admin.getPasswordHash());
    }
}
