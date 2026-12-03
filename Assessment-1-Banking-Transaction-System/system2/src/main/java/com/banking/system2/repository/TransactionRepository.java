package com.banking.system2.repository;

import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    List<Transaction> findByCardNumberOrderByTimestampDesc(String cardNumber);

    List<Transaction> findByStatus(TransactionStatus status);

    long countByStatus(TransactionStatus status);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t "
        + "WHERE t.status = com.banking.system2.entity.TransactionStatus.SUCCESS "
        + "AND t.transactionType = :type")
    BigDecimal sumSuccessfulAmountByType(@Param("type") TransactionType type);
}
