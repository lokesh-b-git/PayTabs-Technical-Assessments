package com.banking.system1.service;

import com.banking.system1.dto.GatewayTransactionRequest;
import com.banking.system1.dto.System2TransactionResponse;
import java.net.SocketTimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

@Service
public class System2Client {

    private static final Logger log = LoggerFactory.getLogger(System2Client.class);

    private final RestTemplate restTemplate;
    private final String system2BaseUrl;

    public System2Client(
            RestTemplate restTemplate,
            @Value("${system2.base-url}") String system2BaseUrl) {
        this.restTemplate = restTemplate;
        this.system2BaseUrl = system2BaseUrl;
    }

    public System2TransactionResponse processTransaction(GatewayTransactionRequest request) {
        String url = system2BaseUrl + "/process";
        log.info(
            "Forwarding transaction to System 2 for card={} type={} amount={}",
            request.maskedCardNumber(),
            request.type(),
            request.amount()
        );

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getCredentials() instanceof String token && !token.isBlank()) {
                headers.setBearerAuth(token);
            }

            HttpEntity<GatewayTransactionRequest> entity = new HttpEntity<>(request, headers);
            ResponseEntity<System2TransactionResponse> response = restTemplate.postForEntity(
                url,
                entity,
                System2TransactionResponse.class
            );

            System2TransactionResponse body = response.getBody();
            if (body == null || body.status() == null
                    || (!"SUCCESS".equalsIgnoreCase(body.status()) && !"DECLINED".equalsIgnoreCase(body.status()))) {
                log.warn("Invalid response received from System 2 for card={}", request.maskedCardNumber());
                throw new System2UnavailableException(
                    HttpStatus.BAD_GATEWAY,
                    "SYSTEM2_ERROR",
                    "Unexpected response from banking core"
                );
            }
            return body;
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                log.warn("System 2 request timed out for card={}", request.maskedCardNumber());
                throw new System2UnavailableException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "SYSTEM2_TIMEOUT",
                    "Banking core request timed out"
                );
            }
            log.warn("System 2 unavailable for card={}", request.maskedCardNumber());
            throw new System2UnavailableException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "SYSTEM2_UNAVAILABLE",
                "Banking core service is unavailable"
            );
        } catch (RestClientResponseException ex) {
            int statusCode = ex.getStatusCode().value();
            log.warn("System 2 returned HTTP {} for card={}", statusCode, request.maskedCardNumber());
            if (statusCode == HttpStatus.UNAUTHORIZED.value()) {
                throw new System2UnavailableException(
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Authentication required"
                );
            }
            if (statusCode == HttpStatus.FORBIDDEN.value()) {
                throw new System2UnavailableException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN",
                    "Access denied by banking core"
                );
            }
            throw new System2UnavailableException(
                HttpStatus.BAD_GATEWAY,
                "SYSTEM2_ERROR",
                "Unexpected response from banking core"
            );
        } catch (RestClientException ex) {
            log.warn("System 2 communication error for card={}", request.maskedCardNumber());
            throw new System2UnavailableException(
                HttpStatus.BAD_GATEWAY,
                "SYSTEM2_ERROR",
                "Banking core communication failed"
            );
        }
    }

    private boolean isTimeout(ResourceAccessException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof SocketTimeoutException) {
                return true;
            }
            cause = cause.getCause();
        }
        String message = ex.getMessage();
        return message != null && message.toLowerCase().contains("timed out");
    }
}
