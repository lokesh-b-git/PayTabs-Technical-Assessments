package com.banking.system2.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.banking.system2.entity.Card;
import com.banking.system2.repository.CardRepository;
import com.banking.system2.util.PinHashUtil;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class DataInitializerTest {

    @Autowired
    private CardRepository cardRepository;

    @Test
    void shouldSeedSampleCardsWithHashedPins() {
        assertThat(cardRepository.count()).isGreaterThanOrEqualTo(2);

        Optional<Card> aliceCard = cardRepository.findByCardNumber("4111111111111111");
        Optional<Card> bobCard = cardRepository.findByCardNumber("5500000000000002");

        assertThat(aliceCard).isPresent();
        assertThat(aliceCard.get().getBalance()).isEqualByComparingTo("5000.00");
        assertThat(aliceCard.get().getHashedPin()).isNotEqualTo("1234");
        assertThat(aliceCard.get().getHashedPin()).matches("^[a-fA-F0-9]{64}$");
        assertThat(PinHashUtil.matches("1234", aliceCard.get().getHashedPin())).isTrue();

        assertThat(bobCard).isPresent();
        assertThat(bobCard.get().getBalance()).isEqualByComparingTo("1500.00");
        assertThat(bobCard.get().getHashedPin()).isNotEqualTo("5678");
        assertThat(bobCard.get().getHashedPin()).matches("^[a-fA-F0-9]{64}$");
        assertThat(PinHashUtil.matches("5678", bobCard.get().getHashedPin())).isTrue();
    }
}
