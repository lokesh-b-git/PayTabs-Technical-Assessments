package com.banking.system2.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Entity
@Table(name = "cards")
public class Card {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "card_id")
    private Long cardId;

    @NotBlank(message = "Card number is required")
    @Pattern(regexp = "^[0-9]{16}$", message = "Card number must be 16 digits")
    @Column(name = "card_number", nullable = false, unique = true, length = 16)
    private String cardNumber;

    @JsonIgnore
    @NotBlank(message = "Hashed PIN is required")
    @Pattern(regexp = "^[a-fA-F0-9]{64}$", message = "Hashed PIN must be a valid 64-character SHA-256 hex digest")
    @Column(name = "hashed_pin", nullable = false, length = 64)
    private String hashedPin;

    @NotBlank(message = "Cardholder name is required")
    @Size(max = 100, message = "Cardholder name must not exceed 100 characters")
    @Column(name = "cardholder_name", nullable = false, length = 100)
    private String cardholderName;

    @NotNull(message = "Balance is required")
    @DecimalMin(value = "0.00", message = "Balance cannot be negative")
    @Column(name = "balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @NotBlank(message = "Customer ID is required")
    @Size(max = 50, message = "Customer ID must not exceed 50 characters")
    @Column(name = "customer_id", nullable = false, length = 50)
    private String customerId;

    public Card() {
    }

    public Card(String cardNumber, String hashedPin, String cardholderName, BigDecimal balance, String customerId) {
        this.cardNumber = cardNumber;
        this.hashedPin = hashedPin;
        this.cardholderName = cardholderName;
        this.balance = balance;
        this.customerId = customerId;
    }

    public Long getCardId() {
        return cardId;
    }

    public void setCardId(Long cardId) {
        this.cardId = cardId;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public String getHashedPin() {
        return hashedPin;
    }

    public void setHashedPin(String hashedPin) {
        this.hashedPin = hashedPin;
    }

    public String getCardholderName() {
        return cardholderName;
    }

    public void setCardholderName(String cardholderName) {
        this.cardholderName = cardholderName;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    @Override
    public String toString() {
        String maskedCard = (cardNumber != null && cardNumber.length() >= 4)
            ? "****" + cardNumber.substring(cardNumber.length() - 4)
            : "****";
        return "Card{"
            + "cardId=" + cardId
            + ", cardNumber='" + maskedCard + '\''
            + ", cardholderName='" + cardholderName + '\''
            + ", balance=" + balance
            + ", customerId='" + customerId + '\''
            + ", hashedPin='[PROTECTED]'"
            + '}';
    }
}
