package com.banking.system2.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banking.system2.entity.Card;
import com.banking.system2.util.PinHashUtil;
import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class CardRepositoryTest {

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void shouldSaveAndRetrieveCard() {
        String hashedPin = PinHashUtil.hashPin("4321");
        Card card = new Card(
            "4000123456789010",
            hashedPin,
            "Test User",
            new BigDecimal("2500.00"),
            "CUST-2001"
        );

        Card saved = cardRepository.saveAndFlush(card);
        entityManager.clear();

        Optional<Card> byCardNumber = cardRepository.findByCardNumber("4000123456789010");
        List<Card> byCustomerId = cardRepository.findByCustomerId("CUST-2001");

        assertThat(saved.getCardId()).isNotNull();
        assertThat(byCardNumber).isPresent();
        assertThat(byCardNumber.get().getCardholderName()).isEqualTo("Test User");
        assertThat(byCardNumber.get().getBalance()).isEqualByComparingTo("2500.00");
        assertThat(byCustomerId).hasSize(1);
    }

    @Test
    void shouldStoreHashedPinAndNotPlaintext() {
        String rawPin = "9876";
        String hashedPin = PinHashUtil.hashPin(rawPin);
        Card card = new Card(
            "4000123456789011",
            hashedPin,
            "Security Check User",
            new BigDecimal("1000.00"),
            "CUST-2002"
        );

        Card saved = cardRepository.saveAndFlush(card);
        entityManager.clear();

        Card retrieved = cardRepository.findByCardNumber("4000123456789011").orElseThrow();
        assertThat(retrieved.getHashedPin()).isNotEqualTo(rawPin);
        assertThat(retrieved.getHashedPin()).matches("^[a-fA-F0-9]{64}$");
        assertThat(PinHashUtil.matches(rawPin, retrieved.getHashedPin())).isTrue();
    }

    @Test
    void shouldRejectPlaintextPinValidation() {
        Card invalidCard = new Card(
            "4000123456789012",
            "1234",
            "Invalid Pin User",
            new BigDecimal("500.00"),
            "CUST-2003"
        );

        assertThatThrownBy(() -> cardRepository.saveAndFlush(invalidCard))
            .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void shouldRejectDuplicateCardNumber() {
        Card first = new Card(
            "4000123456789013",
            PinHashUtil.hashPin("1111"),
            "First User",
            new BigDecimal("100.00"),
            "CUST-2004"
        );
        Card duplicate = new Card(
            "4000123456789013",
            PinHashUtil.hashPin("2222"),
            "Duplicate User",
            new BigDecimal("200.00"),
            "CUST-2005"
        );

        cardRepository.saveAndFlush(first);

        assertThatThrownBy(() -> cardRepository.saveAndFlush(duplicate))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}
