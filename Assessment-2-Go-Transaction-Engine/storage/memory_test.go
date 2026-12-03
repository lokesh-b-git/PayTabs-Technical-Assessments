package storage_test

import (
	"testing"
	"time"

	"transaction-processing-engine/models"
	"transaction-processing-engine/storage"
)

func TestMemoryStoreBasics(t *testing.T) {
	store := storage.NewMemoryStore()

	// Verify sample cards
	cards := store.GetAllCards()
	if len(cards) < 2 {
		t.Errorf("expected at least 2 seeded cards, got %d", len(cards))
	}

	card, err := store.GetCard("4532750012345678")
	if err != nil {
		t.Fatalf("failed to retrieve seeded card: %v", err)
	}
	if card.CardHolder != "Alice Smith" {
		t.Errorf("expected Alice Smith, got %s", card.CardHolder)
	}

	// Nonexistent card
	_, err = store.GetCard("nonexistent")
	if err != storage.ErrCardNotFound {
		t.Errorf("expected ErrCardNotFound, got %v", err)
	}

	// UpdateBalance
	err = store.UpdateBalance("4532750012345678", 2000.0)
	if err != nil {
		t.Fatalf("failed to update balance: %v", err)
	}
	updated, _ := store.GetCard("4532750012345678")
	if updated.Balance != 2000.0 {
		t.Errorf("expected balance 2000, got %f", updated.Balance)
	}

	// SaveTransaction & GetTransactionsByCard
	tx := models.Transaction{
		TransactionID: "tx_test_123",
		CardNumber:    "4532750012345678",
		Type:          models.TypeTopup,
		Amount:        500.0,
		Status:        models.StatusSuccess,
		Timestamp:     time.Now().UTC(),
	}
	_ = store.SaveTransaction(tx)

	history, err := store.GetTransactionsByCard("4532750012345678")
	if err != nil {
		t.Fatalf("failed to get transactions: %v", err)
	}
	if len(history) != 1 {
		t.Fatalf("expected 1 transaction, got %d", len(history))
	}
	if history[0].TransactionID != "tx_test_123" {
		t.Errorf("expected tx_test_123, got %s", history[0].TransactionID)
	}
}
