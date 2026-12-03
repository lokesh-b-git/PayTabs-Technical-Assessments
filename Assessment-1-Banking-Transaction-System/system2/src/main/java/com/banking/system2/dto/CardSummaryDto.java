package com.banking.system2.dto;

import com.banking.system2.entity.Card;
import java.math.BigDecimal;

public record CardSummaryDto(
    Long cardId,
    String cardNumber,
    String cardholderName,
    BigDecimal balance,
    String customerId
) {
    public static CardSummaryDto from(Card card) {
        return new CardSummaryDto(
            card.getCardId(),
            card.getCardNumber(),
            card.getCardholderName(),
            card.getBalance(),
            card.getCustomerId()
        );
    }
}
