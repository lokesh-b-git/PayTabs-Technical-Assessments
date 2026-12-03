package storage

import (
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"sync"

	"transaction-processing-engine/models"
)

var (
	// ErrCardNotFound is returned when a card cannot be found in storage.
	ErrCardNotFound = errors.New("card not found")
	// ErrCardBlocked is returned when operations are attempted on a blocked card.
	ErrCardBlocked = errors.New("card is blocked")
	// ErrInsufficientFunds is returned when an account has inadequate balance for a withdrawal.
	ErrInsufficientFunds = errors.New("insufficient balance")
	// ErrInvalidAmount is returned when a transaction amount is non-positive or invalid.
	ErrInvalidAmount = errors.New("invalid transaction amount")
)

// MemoryStore manages in-memory data for cards and transactions with thread-safe concurrency control.
type MemoryStore struct {
	mu           sync.RWMutex
	cards        map[string]*models.Card
	transactions []models.Transaction
}

// NewMemoryStore creates and returns an initialized MemoryStore preloaded with sample cards.
func NewMemoryStore() *MemoryStore {
	store := NewEmptyMemoryStore()
	store.seedSampleCards()
	return store
}

// NewEmptyMemoryStore creates and returns an empty MemoryStore without seeded sample cards.
func NewEmptyMemoryStore() *MemoryStore {
	return &MemoryStore{
		cards:        make(map[string]*models.Card),
		transactions: make([]models.Transaction, 0),
	}
}

// hashPIN computes the SHA-256 hash of a plaintext PIN for internal initialization.
func hashPIN(pin string) string {
	hash := sha256.Sum256([]byte(pin))
	return hex.EncodeToString(hash[:])
}

// seedSampleCards preloads sample cards with distinct balances and SHA-256 hashed PINs.
func (s *MemoryStore) seedSampleCards() {
	sampleCards := []struct {
		cardNumber string
		cardHolder string
		pin        string
		balance    float64
		status     models.CardStatus
	}{
		{
			cardNumber: "4532750012345678",
			cardHolder: "Alice Smith",
			pin:        "1234",
			balance:    1500.00,
			status:     models.StatusActive,
		},
		{
			cardNumber: "5425230087654321",
			cardHolder: "Bob Johnson",
			pin:        "9876",
			balance:    450.75,
			status:     models.StatusActive,
		},
		{
			cardNumber: "4000123456789010",
			cardHolder: "Charlie Davis",
			pin:        "4321",
			balance:    100.00,
			status:     models.StatusBlocked,
		},
	}

	for _, sample := range sampleCards {
		s.cards[sample.cardNumber] = &models.Card{
			CardNumber: sample.cardNumber,
			CardHolder: sample.cardHolder,
			PINHash:    hashPIN(sample.pin),
			Balance:    sample.balance,
			Status:     sample.status,
		}
	}
}

// GetCard retrieves a copy of the card by its card number under a read lock.
func (s *MemoryStore) GetCard(cardNumber string) (*models.Card, error) {
	s.mu.RLock()
	defer s.mu.RUnlock()

	card, exists := s.cards[cardNumber]
	if !exists {
		return nil, ErrCardNotFound
	}

	cardCopy := *card
	return &cardCopy, nil
}

// SaveCard adds or updates a card record in memory storage under a write lock.
func (s *MemoryStore) SaveCard(card *models.Card) error {
	if card == nil {
		return errors.New("card cannot be nil")
	}

	s.mu.Lock()
	defer s.mu.Unlock()

	cardCopy := *card
	s.cards[card.CardNumber] = &cardCopy
	return nil
}

// UpdateBalance updates the balance of an existing card under a write lock.
func (s *MemoryStore) UpdateBalance(cardNumber string, newBalance float64) error {
	s.mu.Lock()
	defer s.mu.Unlock()

	card, exists := s.cards[cardNumber]
	if !exists {
		return ErrCardNotFound
	}

	card.Balance = newBalance
	return nil
}

// SaveTransaction appends a new transaction record to in-memory history under a write lock.
func (s *MemoryStore) SaveTransaction(tx models.Transaction) error {
	s.mu.Lock()
	defer s.mu.Unlock()

	s.transactions = append(s.transactions, tx)
	return nil
}

// ExecuteTransactionAtomic atomically checks balance, performs balance updates, and appends the transaction record.
// This ensures that two simultaneous operations on the same card cannot race or double-spend available balance.
func (s *MemoryStore) ExecuteTransactionAtomic(
	cardNumber string,
	tx models.Transaction,
	updateFn func(currentBalance float64) (newBalance float64, err error),
) (float64, error) {
	s.mu.Lock()
	defer s.mu.Unlock()

	card, exists := s.cards[cardNumber]
	if !exists {
		return 0, ErrCardNotFound
	}

	newBalance, err := updateFn(card.Balance)
	if err != nil {
		tx.Status = models.StatusFailed
		s.transactions = append(s.transactions, tx)
		return card.Balance, err
	}

	card.Balance = newBalance
	tx.Status = models.StatusSuccess
	s.transactions = append(s.transactions, tx)
	return newBalance, nil
}

// GetTransactionsByCard returns all transactions associated with a given card number.
// An empty slice is returned if no transactions exist.
func (s *MemoryStore) GetTransactionsByCard(cardNumber string) ([]models.Transaction, error) {
	s.mu.RLock()
	defer s.mu.RUnlock()

	result := make([]models.Transaction, 0)
	for _, tx := range s.transactions {
		if tx.CardNumber == cardNumber {
			result = append(result, tx)
		}
	}
	return result, nil
}

// GetAllTransactions returns a copy of all stored transactions.
func (s *MemoryStore) GetAllTransactions() []models.Transaction {
	s.mu.RLock()
	defer s.mu.RUnlock()

	result := make([]models.Transaction, len(s.transactions))
	copy(result, s.transactions)
	return result
}

// GetAllCards returns a list of copies of all stored cards.
func (s *MemoryStore) GetAllCards() []models.Card {
	s.mu.RLock()
	defer s.mu.RUnlock()

	result := make([]models.Card, 0, len(s.cards))
	for _, card := range s.cards {
		result = append(result, *card)
	}
	return result
}
