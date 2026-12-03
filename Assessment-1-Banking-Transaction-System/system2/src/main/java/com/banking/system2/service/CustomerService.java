package com.banking.system2.service;

import com.banking.system2.dto.AdminTransactionDto;
import com.banking.system2.dto.AdminTransactionPageResponse;
import com.banking.system2.dto.CardSummaryDto;
import com.banking.system2.dto.CustomerAccountResponse;
import com.banking.system2.dto.CustomerTopUpRequest;
import com.banking.system2.dto.TransactionRequest;
import com.banking.system2.dto.TransactionResponse;
import com.banking.system2.entity.Card;
import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import com.banking.system2.repository.CardRepository;
import com.banking.system2.repository.TransactionRepository;
import com.banking.system2.security.AuthenticatedUser;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CardRepository cardRepository;
    private final TransactionRepository transactionRepository;
    private final TransactionProcessingService transactionProcessingService;

    public CustomerService(
            CardRepository cardRepository,
            TransactionRepository transactionRepository,
            TransactionProcessingService transactionProcessingService) {
        this.cardRepository = cardRepository;
        this.transactionRepository = transactionRepository;
        this.transactionProcessingService = transactionProcessingService;
    }

    @Transactional(readOnly = true)
    public CustomerAccountResponse getAccountDetails(AuthenticatedUser user) {
        String customerId = requireCustomerId(user);
        List<Card> cards = cardRepository.findByCustomerId(customerId);

        String customerName = cards.isEmpty() ? user.username() : cards.get(0).getCardholderName();
        String maskedCardNumber = cards.isEmpty()
            ? "****"
            : AdminTransactionDto.maskCardNumber(cards.get(0).getCardNumber());
        BigDecimal currentBalance = cards.stream()
            .map(Card::getBalance)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        String accountStatus = cards.isEmpty() ? "INACTIVE" : "ACTIVE";

        List<CardSummaryDto> cardSummaries = cards.stream()
            .map(CardSummaryDto::from)
            .toList();

        List<AdminTransactionDto> transactions = cards.stream()
            .flatMap(card -> transactionRepository
                .findByCardNumberOrderByTimestampDesc(card.getCardNumber())
                .stream())
            .map(AdminTransactionDto::from)
            .toList();

        return new CustomerAccountResponse(
            customerId,
            customerName,
            maskedCardNumber,
            currentBalance,
            accountStatus,
            cardSummaries,
            transactions
        );
    }

    @Transactional(readOnly = true)
    public AdminTransactionPageResponse getTransactionHistory(
            AuthenticatedUser user,
            String status,
            String type,
            int page,
            int size,
            String sortDir) {
        String customerId = requireCustomerId(user);
        TransactionFilterHelper.validatePagination(page, size);

        TransactionStatus parsedStatus = TransactionFilterHelper.parseStatus(status);
        TransactionType parsedType = TransactionFilterHelper.parseType(type);

        List<String> cardNumbers = cardRepository.findByCustomerId(customerId).stream()
            .map(Card::getCardNumber)
            .toList();

        if (cardNumbers.isEmpty()) {
            return new AdminTransactionPageResponse(List.of(), page, size, 0L, 0, true);
        }

        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, "timestamp"));

        Specification<Transaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("cardNumber").in(cardNumbers));
            if (parsedStatus != null) {
                predicates.add(cb.equal(root.get("status"), parsedStatus));
            }
            if (parsedType != null) {
                predicates.add(cb.equal(root.get("transactionType"), parsedType));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<AdminTransactionDto> resultPage = transactionRepository
            .findAll(spec, pageable)
            .map(AdminTransactionDto::from);

        return AdminTransactionPageResponse.from(resultPage);
    }

    public TransactionResponse processTopUp(AuthenticatedUser user, CustomerTopUpRequest request) {
        requireCustomerId(user);
        TransactionRequest txRequest = new TransactionRequest(
            request.cardNumber(),
            request.pin(),
            request.amount(),
            "topup"
        );
        TransactionResponse result = transactionProcessingService.processTransaction(txRequest, user);
        return new TransactionResponse(
            result.transactionId(),
            AdminTransactionDto.maskCardNumber(result.cardNumber()),
            result.type(),
            result.amount(),
            result.status(),
            result.balance(),
            result.declineReason(),
            result.timestamp()
        );
    }

    private String requireCustomerId(AuthenticatedUser user) {
        if (user == null || user.customerId() == null || user.customerId().isBlank()) {
            throw new AccessDeniedException("Access denied: customer identity not found");
        }
        return user.customerId();
    }
}
