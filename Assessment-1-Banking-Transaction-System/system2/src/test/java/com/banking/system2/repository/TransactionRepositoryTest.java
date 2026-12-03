package com.banking.system2.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.banking.system2.entity.Transaction;
import com.banking.system2.entity.TransactionStatus;
import com.banking.system2.entity.TransactionType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

@DataJpaTest
class TransactionRepositoryTest {

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldSaveAndRetrieveTransaction() {
        Transaction tx = new Transaction(
            "4111111111111111",
            TransactionType.TOPUP,
            new BigDecimal("250.00"),
            TransactionStatus.SUCCESS,
            LocalDateTime.now(),
            null
        );

        Transaction saved = transactionRepository.saveAndFlush(tx);
        entityManager.clear();

        List<Transaction> results = transactionRepository.findByCardNumberOrderByTimestampDesc("4111111111111111");
        assertThat(saved.getTransactionId()).isNotNull();
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getTransactionType()).isEqualTo(TransactionType.TOPUP);
        assertThat(results.get(0).getAmount()).isEqualByComparingTo("250.00");
        assertThat(results.get(0).getStatus()).isEqualTo(TransactionStatus.SUCCESS);
    }

    @Test
    void shouldAutoPopulateTimestampAndStoreDeclineReason() {
        Transaction declinedTx = new Transaction(
            "5500000000000002",
            TransactionType.WITHDRAW,
            new BigDecimal("9999.00"),
            TransactionStatus.DECLINED,
            null,
            "Insufficient funds"
        );

        Transaction saved = transactionRepository.saveAndFlush(declinedTx);
        entityManager.clear();

        List<Transaction> declined = transactionRepository.findByStatus(TransactionStatus.DECLINED);
        assertThat(saved.getTimestamp()).isNotNull();
        assertThat(declined).hasSize(1);
        assertThat(declined.get(0).getDeclineReason()).isEqualTo("Insufficient funds");
    }
}
