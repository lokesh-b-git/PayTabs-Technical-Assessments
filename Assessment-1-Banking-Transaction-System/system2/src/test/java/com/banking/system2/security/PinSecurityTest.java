package com.banking.system2.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.banking.system2.dto.CardSummaryDto;
import com.banking.system2.entity.Card;
import com.banking.system2.repository.CardRepository;
import com.banking.system2.util.PinHashUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PinSecurityTest {

    @Autowired
    private CardRepository cardRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void correctPinMatchesStoredHashAndIncorrectPinIsRejected() {
        String storedHash = PinHashUtil.hashPin("4321");

        assertThat(PinHashUtil.matches("4321", storedHash)).isTrue();
        assertThat(PinHashUtil.matches("0000", storedHash)).isFalse();
        assertThat(PinHashUtil.matches("", storedHash)).isFalse();
        assertThat(PinHashUtil.matches("   ", storedHash)).isFalse();
        assertThat(PinHashUtil.matches(null, storedHash)).isFalse();
        assertThat(PinHashUtil.matches("4321", null)).isFalse();
    }

    @Test
    void samePinProducesExpectedSha256Hash() {
        String expectedSha256Of1234 = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4";

        String firstHash = PinHashUtil.hashPin("1234");
        String secondHash = PinHashUtil.hashPin("1234");

        assertThat(firstHash).isEqualTo(expectedSha256Of1234);
        assertThat(secondHash).isEqualTo(firstHash);
        assertThat(firstHash).hasSize(64);
    }

    @Test
    void plaintextPinCannotBeStoredAsHashedPin() {
        Card invalidCard = new Card(
            "4000123456789099",
            "1234",
            "Plaintext Attempt",
            new BigDecimal("100.00"),
            "CUST-9999"
        );

        assertThatThrownBy(() -> cardRepository.saveAndFlush(invalidCard))
            .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void existingSampleCardPinHashesCanBeVerified() {
        Card aliceCard = cardRepository.findByCardNumber("4111111111111111").orElseThrow();
        Card bobCard = cardRepository.findByCardNumber("5500000000000002").orElseThrow();

        assertThat(PinHashUtil.matches("1234", aliceCard.getHashedPin())).isTrue();
        assertThat(PinHashUtil.matches("5678", aliceCard.getHashedPin())).isFalse();

        assertThat(PinHashUtil.matches("5678", bobCard.getHashedPin())).isTrue();
        assertThat(PinHashUtil.matches("1234", bobCard.getHashedPin())).isFalse();
    }

    @Test
    void pinValuesAreNeverReturnedInCustomerFacingCardData() throws Exception {
        Card aliceCard = cardRepository.findByCardNumber("4111111111111111").orElseThrow();

        String cardJson = objectMapper.writeValueAsString(aliceCard);
        assertThat(cardJson).doesNotContain("hashedPin");
        assertThat(cardJson).doesNotContain(aliceCard.getHashedPin());
        assertThat(cardJson).doesNotContain("1234");

        CardSummaryDto dto = CardSummaryDto.from(aliceCard);
        String dtoJson = objectMapper.writeValueAsString(dto);
        assertThat(dtoJson).doesNotContain("hashedPin");
        assertThat(dtoJson).doesNotContain("pin");
        assertThat(dtoJson).doesNotContain(aliceCard.getHashedPin());

        assertThat(aliceCard.toString()).doesNotContain(aliceCard.getHashedPin());
        assertThat(aliceCard.toString()).contains("[PROTECTED]");
    }
}
