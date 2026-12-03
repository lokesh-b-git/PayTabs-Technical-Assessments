package com.banking.system2.service;

import com.banking.system2.dto.TransactionRequest;
import com.banking.system2.dto.TransactionResponse;
import com.banking.system2.entity.Card;
import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import com.banking.system2.repository.CardRepository;
import com.banking.system2.repository.TransactionRepository;
import com.banking.system2.security.AuthenticatedUser;
import com.banking.system2.util.PinHashUtil;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionProcessingService {

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;

    public TransactionProcessingService(
            CardRepository cardRepository,
            TransactionRepository transactionRepository) {
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public TransactionResponse processTransaction(TransactionRequest request) {
        return processTransaction(request, null);
    }

    @Transactional
    public TransactionResponse processTransaction(
            TransactionRequest request,
            AuthenticatedUser authenticatedUser) {
        String safeCardNumber = (request.cardNumber() == null || request.cardNumber().isBlank())
            ? "UNKNOWN"
            : request.cardNumber().trim();
        BigDecimal safeAmount = request.amount() != null ? request.amount() : BigDecimal.ZERO;

        TransactionType txType = parseTransactionType(request.type());
        if (txType == null) {
            return recordDeclined(
                safeCardNumber, null, safeAmount, null, "INVALID_TRANSACTION_TYPE", request.type()
            );
        }

        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return recordDeclined(
                safeCardNumber, txType, safeAmount, null, "INVALID_AMOUNT", request.type()
            );
        }

        if (request.cardNumber() == null || request.cardNumber().isBlank()) {
            return recordDeclined(
                safeCardNumber, txType, safeAmount, null, "INVALID_CARD", request.type()
            );
        }

        Optional<Card> cardOpt = cardRepository.findByCardNumberForUpdate(safeCardNumber);
        if (cardOpt.isEmpty()) {
            return recordDeclined(
                safeCardNumber, txType, safeAmount, null, "INVALID_CARD", request.type()
            );
        }

        Card card = cardOpt.get();
        if (authenticatedUser != null && authenticatedUser.isCustomer()
                && (authenticatedUser.customerId() == null
                    || !authenticatedUser.customerId().equals(card.getCustomerId()))) {
            throw new AccessDeniedException("Access denied: card does not belong to authenticated customer");
        }

        if (!PinHashUtil.matches(request.pin(), card.getHashedPin())) {
            return recordDeclined(
                card.getCardNumber(), txType, safeAmount, card.getBalance(), "INVALID_PIN", request.type()
            );
        }

        if (txType == TransactionType.WITHDRAW) {
            if (card.getBalance().compareTo(safeAmount) < 0) {
                return recordDeclined(
                    card.getCardNumber(), txType, safeAmount, card.getBalance(), "INSUFFICIENT_BALANCE", request.type()
                );
            }
            card.setBalance(card.getBalance().subtract(safeAmount));
        } else {
            card.setBalance(card.getBalance().add(safeAmount));
        }

        cardRepository.save(card);

        Transaction successTx = new Transaction(
            card.getCardNumber(),
            txType,
            safeAmount,
            TransactionStatus.SUCCESS,
            LocalDateTime.now(),
            null
        );
        Transaction saved = transactionRepository.save(successTx);
        return TransactionResponse.from(saved, card.getBalance(), request.type());
    }

    private TransactionType parseTransactionType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return null;
        }
        return switch (rawType.trim().toLowerCase(Locale.ROOT)) {
            case "withdraw" -> TransactionType.WITHDRAW;
            case "topup" -> TransactionType.TOPUP;
            default -> null;
        };
    }

    private TransactionResponse recordDeclined(
            String cardNumber,
            TransactionType txType,
            BigDecimal amount,
            BigDecimal currentBalance,
            String declineReason,
            String rawType) {
        Transaction declinedTx = new Transaction(
            cardNumber,
            txType,
            amount,
            TransactionStatus.DECLINED,
            LocalDateTime.now(),
            declineReason
        );
        Transaction saved = transactionRepository.save(declinedTx);
        return TransactionResponse.from(saved, currentBalance, rawType);
    }
}
