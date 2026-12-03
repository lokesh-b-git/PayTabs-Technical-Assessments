package services

import (
	"crypto/rand"
	"encoding/hex"
	"errors"
	"fmt"
	"log"
	"math"
	"time"

	"transaction-processing-engine/models"
	"transaction-processing-engine/storage"
)

var (
	// ErrCardNotFound indicates the specified card does not exist in storage.
	ErrCardNotFound = errors.New("invalid card")
	// ErrCardBlocked indicates the card is inactive or blocked.
	ErrCardBlocked = errors.New("card is blocked")
	// ErrInvalidPIN indicates the provided PIN does not match the stored hash.
	ErrInvalidPIN = errors.New("invalid PIN")
	// ErrInvalidType indicates an unsupported transaction type.
	ErrInvalidType = errors.New("invalid transaction type")
	// ErrInvalidAmount indicates non-positive, NaN, infinite, or overflow amount.
	ErrInvalidAmount = errors.New("invalid transaction amount")
	// ErrInsufficientBalance indicates withdrawal exceeds available card balance.
	ErrInsufficientBalance = errors.New("insufficient balance")
	// ErrBalanceOverflow indicates top-up would exceed maximum balance limit.
	ErrBalanceOverflow = errors.New("balance overflow")
)

// TransactionService coordinates card validations, security checks, and financial operations.
type TransactionService struct {
	store *storage.MemoryStore
}

// NewTransactionService constructs a new TransactionService instance.
func NewTransactionService(store *storage.MemoryStore) *TransactionService {
	return &TransactionService{
		store: store,
	}
}

// GenerateTransactionID creates a unique, cryptographically-secure transaction identifier.
func GenerateTransactionID() string {
	b := make([]byte, 12)
	_, err := rand.Read(b)
	if err != nil {
		return fmt.Sprintf("tx_%d", time.Now().UnixNano())
	}
	return "tx_" + hex.EncodeToString(b)
}

// ProcessTransaction executes the full validation sequence and atomic balance update.
// Validations are performed in the required order:
// 3. Card number must exist.
// 4. Card status must be ACTIVE.
// 5. PIN must match the stored SHA-256 hash.
// 6. Transaction type must be withdraw or topup.
// 7. Amount must be greater than zero (and valid finite number).
// 8. Withdrawal must not exceed available balance.
func (s *TransactionService) ProcessTransaction(cardNumber, pin, rawType string, amount float64) (float64, *models.Transaction, error) {
	txID := GenerateTransactionID()
	now := time.Now().UTC()

	// 3. Card number must exist
	card, err := s.store.GetCard(cardNumber)
	if err != nil {
		log.Printf("[FAILED] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: FAILED | Reason: Invalid card",
			txID, cardNumber, rawType, amount)
		return 0, nil, ErrCardNotFound
	}

	// 4. Card status must be ACTIVE
	if card.Status != models.StatusActive {
		log.Printf("[FAILED] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: FAILED | Reason: Blocked card",
			txID, cardNumber, rawType, amount)
		return 0, nil, ErrCardBlocked
	}

	// 5. PIN must match the stored SHA-256 hash
	if !VerifyPIN(pin, card.PINHash) {
		// Log failed attempt without exposing PIN or PIN hash
		log.Printf("[FAILED] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: FAILED | Reason: Invalid PIN",
			txID, cardNumber, rawType, amount)

		// Record failed transaction attempt
		failedTx := models.Transaction{
			TransactionID: txID,
			CardNumber:    cardNumber,
			Type:          models.TransactionType(rawType),
			Amount:        amount,
			Status:        models.StatusFailed,
			Timestamp:     now,
		}
		_ = s.store.SaveTransaction(failedTx)

		return 0, &failedTx, ErrInvalidPIN
	}

	// 6. Transaction type must be withdraw or topup
	var txType models.TransactionType
	switch rawType {
	case string(models.TypeWithdraw):
		txType = models.TypeWithdraw
	case string(models.TypeTopup):
		txType = models.TypeTopup
	default:
		log.Printf("[FAILED] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: FAILED | Reason: Invalid transaction type",
			txID, cardNumber, rawType, amount)
		return 0, nil, ErrInvalidType
	}

	// 7. Amount must be greater than zero and a valid finite number (prevent NaN, Inf, negative, zero)
	if math.IsNaN(amount) || math.IsInf(amount, 0) || amount <= 0 {
		log.Printf("[FAILED] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: FAILED | Reason: Invalid transaction amount",
			txID, cardNumber, rawType, amount)
		return 0, nil, ErrInvalidAmount
	}

	tx := models.Transaction{
		TransactionID: txID,
		CardNumber:    cardNumber,
		Type:          txType,
		Amount:        amount,
		Timestamp:     now,
	}

	// 8. Atomic balance check, update, and transaction logging
	newBalance, err := s.store.ExecuteTransactionAtomic(cardNumber, tx, func(currentBalance float64) (float64, error) {
		switch txType {
		case models.TypeWithdraw:
			if currentBalance < amount {
				return currentBalance, ErrInsufficientBalance
			}
			return currentBalance - amount, nil

		case models.TypeTopup:
			// Prevent float64 overflow
			if currentBalance > math.MaxFloat64-amount || math.IsInf(currentBalance+amount, 0) {
				return currentBalance, ErrBalanceOverflow
			}
			return currentBalance + amount, nil

		default:
			return currentBalance, ErrInvalidType
		}
	})

	if err != nil {
		tx.Status = models.StatusFailed
		log.Printf("[FAILED] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: FAILED | Reason: %s",
			txID, cardNumber, rawType, amount, err.Error())
		return currentBalanceOrZero(s, cardNumber), &tx, err
	}

	tx.Status = models.StatusSuccess
	log.Printf("[SUCCESS] TxID: %s | Card: %s | Type: %s | Amount: %.2f | Status: SUCCESS | NewBalance: %.2f",
		txID, cardNumber, rawType, amount, newBalance)

	return newBalance, &tx, nil
}

func currentBalanceOrZero(s *TransactionService, cardNumber string) float64 {
	card, err := s.store.GetCard(cardNumber)
	if err != nil {
		return 0
	}
	return card.Balance
}

// GetBalance retrieves the card balance for the requested card.
// Rejects nonexistent or blocked cards.
func (s *TransactionService) GetBalance(cardNumber string) (float64, error) {
	card, err := s.store.GetCard(cardNumber)
	if err != nil {
		return 0, ErrCardNotFound
	}

	if card.Status != models.StatusActive {
		return 0, ErrCardBlocked
	}

	return card.Balance, nil
}

// GetTransactionHistory retrieves all transactions recorded for the given card.
// Rejects nonexistent cards. Returns an empty slice if no transactions exist.
func (s *TransactionService) GetTransactionHistory(cardNumber string) ([]models.Transaction, error) {
	_, err := s.store.GetCard(cardNumber)
	if err != nil {
		return nil, ErrCardNotFound
	}

	return s.store.GetTransactionsByCard(cardNumber)
}
