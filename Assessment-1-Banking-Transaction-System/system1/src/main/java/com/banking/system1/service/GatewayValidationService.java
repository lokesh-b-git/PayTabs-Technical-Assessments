package com.banking.system1.service;

import com.banking.system1.dto.GatewayTransactionRequest;
import com.banking.system1.dto.GatewayTransactionResponse;
import com.banking.system1.dto.System2TransactionResponse;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class GatewayValidationService {

    private static final Logger log = LoggerFactory.getLogger(GatewayValidationService.class);
    private static final String SUPPORTED_CARD_PREFIX = "4";

    private final System2Client system2Client;

    public GatewayValidationService(System2Client system2Client) {
        this.system2Client = system2Client;
    }

    public GatewayTransactionResponse validateAndAccept(GatewayTransactionRequest request) {
        if (!isSupportedCardRange(request.cardNumber())) {
            log.info(
                "Declined transaction for card={} type={} amount={} reason=CARD_RANGE_NOT_SUPPORTED",
                request.maskedCardNumber(),
                request.type(),
                request.amount()
            );
            return GatewayTransactionResponse.declined(
                request,
                "CARD_RANGE_NOT_SUPPORTED",
                "Only cards starting with '4' are supported"
            );
        }

        GatewayTransactionRequest prepared = prepareForRouting(request);
        System2TransactionResponse system2Response = system2Client.processTransaction(prepared);

        log.info(
            "Received System 2 result for card={} status={} transactionId={}",
            prepared.maskedCardNumber(),
            system2Response.status(),
            system2Response.transactionId()
        );
        return GatewayTransactionResponse.fromSystem2(system2Response);
    }

    public boolean isSupportedCardRange(String cardNumber) {
        if (cardNumber == null) {
            return false;
        }
        String trimmed = cardNumber.trim();
        return !trimmed.isEmpty() && trimmed.startsWith(SUPPORTED_CARD_PREFIX);
    }

    public GatewayTransactionRequest prepareForRouting(GatewayTransactionRequest request) {
        return new GatewayTransactionRequest(
            request.cardNumber().trim(),
            request.pin(),
            request.amount(),
            request.type().trim().toLowerCase(Locale.ROOT)
        );
    }
}
