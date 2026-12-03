package com.banking.system2.service;

import com.banking.system2.dto.AdminDashboardResponse;
import com.banking.system2.dto.AdminTransactionDto;
import com.banking.system2.dto.AdminTransactionPageResponse;
import com.banking.system2.entity.Role;
import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import com.banking.system2.repository.TransactionRepository;
import com.banking.system2.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminMonitoringService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
        "timestamp", "amount", "status", "transactionType", "transactionId"
    );

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    public AdminMonitoringService(
            TransactionRepository transactionRepository,
            UserRepository userRepository) {
        this.transactionRepository = transactionRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse getDashboardSummary() {
        long totalTransactions = transactionRepository.count();
        long successfulTransactions = transactionRepository.countByStatus(TransactionStatus.SUCCESS);
        long declinedTransactions = transactionRepository.countByStatus(TransactionStatus.DECLINED);
        BigDecimal totalWithdrawalAmount = transactionRepository.sumSuccessfulAmountByType(TransactionType.WITHDRAW);
        BigDecimal totalTopupAmount = transactionRepository.sumSuccessfulAmountByType(TransactionType.TOPUP);
        long registeredCustomers = userRepository.countByRole(Role.CUSTOMER);

        return new AdminDashboardResponse(
            totalTransactions,
            successfulTransactions,
            declinedTransactions,
            totalWithdrawalAmount != null ? totalWithdrawalAmount : BigDecimal.ZERO,
            totalTopupAmount != null ? totalTopupAmount : BigDecimal.ZERO,
            registeredCustomers
        );
    }

    @Transactional(readOnly = true)
    public AdminTransactionPageResponse getTransactions(
            String status,
            String type,
            String cardNumber,
            LocalDateTime startDate,
            LocalDateTime endDate,
            int page,
            int size,
            String sortBy,
            String sortDir) {
        TransactionFilterHelper.validatePagination(page, size);
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }

        TransactionStatus parsedStatus = TransactionFilterHelper.parseStatus(status);
        TransactionType parsedType = TransactionFilterHelper.parseType(type);
        String resolvedSortField = ALLOWED_SORT_FIELDS.contains(sortBy) ? sortBy : "timestamp";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, resolvedSortField));

        Specification<Transaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (parsedStatus != null) {
                predicates.add(cb.equal(root.get("status"), parsedStatus));
            }
            if (parsedType != null) {
                predicates.add(cb.equal(root.get("transactionType"), parsedType));
            }
            if (cardNumber != null && !cardNumber.isBlank()) {
                predicates.add(cb.equal(root.get("cardNumber"), cardNumber.trim()));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), endDate));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<AdminTransactionDto> resultPage = transactionRepository
            .findAll(spec, pageable)
            .map(AdminTransactionDto::from);

        return AdminTransactionPageResponse.from(resultPage);
    }

    @Transactional(readOnly = true)
    public AdminTransactionDto getTransactionById(Long transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
            .orElseThrow(() -> new ResourceNotFoundException(
                "Transaction not found with ID: " + transactionId
            ));
        return AdminTransactionDto.from(tx);
    }
}
