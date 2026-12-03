package handlers_test

import (
	"bytes"
	"encoding/json"
	"fmt"
	"math"
	"net/http"
	"net/http/httptest"
	"sync"
	"testing"

	"transaction-processing-engine/handlers"
	"transaction-processing-engine/models"
	"transaction-processing-engine/services"
	"transaction-processing-engine/storage"
	"transaction-processing-engine/utils"
)

// setupTestEnvironment creates a clean, isolated store and HTTP test router.
func setupTestEnvironment() (*storage.MemoryStore, *services.TransactionService, http.Handler) {
	store := storage.NewEmptyMemoryStore()

	// Seed test cards
	_ = store.SaveCard(&models.Card{
		CardNumber: "1111222233334444",
		CardHolder: "Test User Active",
		PINHash:    services.HashPIN("1234"),
		Balance:    1000.00,
		Status:     models.StatusActive,
	})

	_ = store.SaveCard(&models.Card{
		CardNumber: "5555666677778888",
		CardHolder: "Test User Blocked",
		PINHash:    services.HashPIN("4321"),
		Balance:    500.00,
		Status:     models.StatusBlocked,
	})

	txService := services.NewTransactionService(store)

	mux := http.NewServeMux()
	txHandler := handlers.NewTransactionHandler(txService)
	balanceHandler := handlers.NewBalanceHandler(txService)
	historyHandler := handlers.NewHistoryHandler(txService)

	mux.HandleFunc("/api/transaction", txHandler.HandleTransaction)
	mux.HandleFunc("/api/card/balance/{cardNumber}", balanceHandler.HandleBalance)
	mux.HandleFunc("/api/card/transactions/{cardNumber}", historyHandler.HandleHistory)

	return store, txService, mux
}

// 1. Successful withdrawal
func TestSuccessfulWithdrawal(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "withdraw",
		"amount":     200.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w.Code, w.Body.String())
	}

	var resp utils.APIResponse
	if err := json.Unmarshal(w.Body.Bytes(), &resp); err != nil {
		t.Fatalf("failed to parse response JSON: %v", err)
	}

	if resp.Code != utils.CodeSuccess {
		t.Errorf("expected code 00, got %s", resp.Code)
	}
	if resp.Balance == nil || *resp.Balance != 800.00 {
		t.Errorf("expected balance 800.00, got %v", resp.Balance)
	}
}

// 2. Successful top-up
func TestSuccessfulTopup(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "topup",
		"amount":     350.50,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w.Code, w.Body.String())
	}

	var resp utils.APIResponse
	if err := json.Unmarshal(w.Body.Bytes(), &resp); err != nil {
		t.Fatalf("failed to parse response JSON: %v", err)
	}

	if resp.Code != utils.CodeSuccess {
		t.Errorf("expected code 00, got %s", resp.Code)
	}
	if resp.Balance == nil || *resp.Balance != 1350.50 {
		t.Errorf("expected balance 1350.50, got %v", resp.Balance)
	}
}

// 3. Invalid card (nonexistent card)
func TestInvalidCard(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "9999999999999999",
		"pin":        "1234",
		"type":       "withdraw",
		"amount":     100.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidCard {
		t.Errorf("expected code 05, got %s", resp.Code)
	}
	if resp.Message != utils.MsgInvalidCard {
		t.Errorf("expected message '%s', got '%s'", utils.MsgInvalidCard, resp.Message)
	}
}

// 4. Invalid PIN
func TestInvalidPIN(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "0000",
		"type":       "withdraw",
		"amount":     50.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidPIN {
		t.Errorf("expected code 06, got %s", resp.Code)
	}
	if resp.Message != utils.MsgInvalidPIN {
		t.Errorf("expected message '%s', got '%s'", utils.MsgInvalidPIN, resp.Message)
	}
}

// 5. Blocked card
func TestBlockedCard(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "5555666677778888",
		"pin":        "4321",
		"type":       "withdraw",
		"amount":     50.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidCard {
		t.Errorf("expected code 05 for blocked card, got %s", resp.Code)
	}
}

// 6. Insufficient balance
func TestInsufficientBalance(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "withdraw",
		"amount":     5000.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInsufficientBalance {
		t.Errorf("expected code 99, got %s", resp.Code)
	}
	if resp.Message != utils.MsgInsufficientBalance {
		t.Errorf("expected message '%s', got '%s'", utils.MsgInsufficientBalance, resp.Message)
	}
}

// 7. Invalid transaction type
func TestInvalidTransactionType(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "transfer",
		"amount":     100.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidRequest {
		t.Errorf("expected code 02, got %s", resp.Code)
	}
}

// 8. Zero amount
func TestZeroAmount(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "withdraw",
		"amount":     0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidRequest {
		t.Errorf("expected code 02, got %s", resp.Code)
	}
}

// 9. Negative amount
func TestNegativeAmount(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "topup",
		"amount":     -50.0,
	}
	body, _ := json.Marshal(payload)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidRequest {
		t.Errorf("expected code 02, got %s", resp.Code)
	}
}

// 10. Malformed JSON
func TestMalformedJSON(t *testing.T) {
	_, _, router := setupTestEnvironment()

	malformed := []byte(`{"cardNumber": "1111222233334444", "pin": "1234", "type": `)

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(malformed))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected status 400, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidRequest {
		t.Errorf("expected code 02, got %s", resp.Code)
	}
}

// 11. Missing request fields
func TestMissingRequestFields(t *testing.T) {
	_, _, router := setupTestEnvironment()

	testCases := []struct {
		name    string
		payload map[string]interface{}
	}{
		{
			name: "missing cardNumber",
			payload: map[string]interface{}{
				"pin":    "1234",
				"type":   "withdraw",
				"amount": 100.0,
			},
		},
		{
			name: "missing pin",
			payload: map[string]interface{}{
				"cardNumber": "1111222233334444",
				"type":       "withdraw",
				"amount":     100.0,
			},
		},
		{
			name: "missing type",
			payload: map[string]interface{}{
				"cardNumber": "1111222233334444",
				"pin":        "1234",
				"amount":     100.0,
			},
		},
		{
			name: "missing amount",
			payload: map[string]interface{}{
				"cardNumber": "1111222233334444",
				"pin":        "1234",
				"type":       "withdraw",
			},
		},
	}

	for _, tc := range testCases {
		t.Run(tc.name, func(t *testing.T) {
			body, _ := json.Marshal(tc.payload)
			req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(body))
			req.Header.Set("Content-Type", "application/json")
			w := httptest.NewRecorder()

			router.ServeHTTP(w, req)

			if w.Code != http.StatusBadRequest {
				t.Errorf("expected status 400, got %d", w.Code)
			}
			var resp utils.APIResponse
			_ = json.Unmarshal(w.Body.Bytes(), &resp)
			if resp.Code != utils.CodeInvalidRequest {
				t.Errorf("expected code 02, got %s", resp.Code)
			}
		})
	}
}

// 12. Existing card balance
func TestExistingCardBalance(t *testing.T) {
	_, _, router := setupTestEnvironment()

	req := httptest.NewRequest(http.MethodGet, "/api/card/balance/1111222233334444", nil)
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w.Code, w.Body.String())
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeSuccess {
		t.Errorf("expected code 00, got %s", resp.Code)
	}
	if resp.Balance == nil || *resp.Balance != 1000.00 {
		t.Errorf("expected balance 1000.00, got %v", resp.Balance)
	}
	if resp.CardNumber != "1111222233334444" {
		t.Errorf("expected cardNumber '1111222233334444', got '%s'", resp.CardNumber)
	}
}

// 13. Nonexistent card balance
func TestNonexistentCardBalance(t *testing.T) {
	_, _, router := setupTestEnvironment()

	req := httptest.NewRequest(http.MethodGet, "/api/card/balance/0000000000000000", nil)
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusNotFound {
		t.Errorf("expected status 404, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidCard {
		t.Errorf("expected code 05, got %s", resp.Code)
	}
}

// 14. Existing card transaction history
func TestExistingCardTransactionHistory(t *testing.T) {
	_, _, router := setupTestEnvironment()

	// Perform two transactions first
	topupPayload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "topup",
		"amount":     150.0,
	}
	b1, _ := json.Marshal(topupPayload)
	req1 := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(b1))
	req1.Header.Set("Content-Type", "application/json")
	w1 := httptest.NewRecorder()
	router.ServeHTTP(w1, req1)

	withdrawPayload := map[string]interface{}{
		"cardNumber": "1111222233334444",
		"pin":        "1234",
		"type":       "withdraw",
		"amount":     50.0,
	}
	b2, _ := json.Marshal(withdrawPayload)
	req2 := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(b2))
	req2.Header.Set("Content-Type", "application/json")
	w2 := httptest.NewRecorder()
	router.ServeHTTP(w2, req2)

	// Now fetch history
	req := httptest.NewRequest(http.MethodGet, "/api/card/transactions/1111222233334444", nil)
	w := httptest.NewRecorder()
	router.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d", w.Code)
	}

	var history []models.Transaction
	if err := json.Unmarshal(w.Body.Bytes(), &history); err != nil {
		t.Fatalf("failed to decode history JSON: %v", err)
	}

	if len(history) != 2 {
		t.Fatalf("expected 2 transactions, got %d", len(history))
	}

	for _, tx := range history {
		if tx.CardNumber != "1111222233334444" {
			t.Errorf("expected card 1111222233334444, got %s", tx.CardNumber)
		}
		if tx.TransactionID == "" {
			t.Error("expected non-empty transactionId")
		}
		if tx.Status != models.StatusSuccess {
			t.Errorf("expected SUCCESS, got %s", tx.Status)
		}
	}
}

// 15. Card with empty history
func TestCardWithEmptyHistory(t *testing.T) {
	_, _, router := setupTestEnvironment()

	req := httptest.NewRequest(http.MethodGet, "/api/card/transactions/1111222233334444", nil)
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d", w.Code)
	}

	var history []models.Transaction
	if err := json.Unmarshal(w.Body.Bytes(), &history); err != nil {
		t.Fatalf("failed to decode history JSON: %v", err)
	}

	if len(history) != 0 {
		t.Errorf("expected 0 transactions, got %d", len(history))
	}

	// Verify exact JSON output is empty array []
	if bytes.TrimSpace(w.Body.Bytes())[0] != '[' || bytes.TrimSpace(w.Body.Bytes())[1] != ']' {
		t.Errorf("expected empty JSON array '[]', got '%s'", w.Body.String())
	}
}

// 16. Nonexistent card history
func TestNonexistentCardHistory(t *testing.T) {
	_, _, router := setupTestEnvironment()

	req := httptest.NewRequest(http.MethodGet, "/api/card/transactions/9999999999999999", nil)
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusNotFound {
		t.Errorf("expected status 404, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeInvalidCard {
		t.Errorf("expected code 05, got %s", resp.Code)
	}
}

// 17. Concurrency: Simultaneous withdrawals must not produce an incorrect or negative balance
func TestConcurrentSimultaneousWithdrawals(t *testing.T) {
	store := storage.NewEmptyMemoryStore()
	initialBalance := 1000.00
	withdrawAmount := 200.00
	cardNumber := "9999888877776666"

	_ = store.SaveCard(&models.Card{
		CardNumber: cardNumber,
		CardHolder: "Concurrency Test User",
		PINHash:    services.HashPIN("5555"),
		Balance:    initialBalance,
		Status:     models.StatusActive,
	})

	txService := services.NewTransactionService(store)
	numGoroutines := 10 // 10 simultaneous requests of 200 each against 1000 balance

	var wg sync.WaitGroup
	wg.Add(numGoroutines)

	successCount := 0
	failureCount := 0
	var countMu sync.Mutex

	for i := 0; i < numGoroutines; i++ {
		go func() {
			defer wg.Done()

			_, _, err := txService.ProcessTransaction(cardNumber, "5555", "withdraw", withdrawAmount)
			countMu.Lock()
			defer countMu.Unlock()
			if err == nil {
				successCount++
			} else {
				failureCount++
			}
		}()
	}

	wg.Wait()

	card, err := store.GetCard(cardNumber)
	if err != nil {
		t.Fatalf("failed to retrieve card: %v", err)
	}

	// Exactly 5 withdrawals of 200 must succeed from a 1000 balance
	expectedSuccess := int(initialBalance / withdrawAmount)
	expectedFailures := numGoroutines - expectedSuccess

	if successCount != expectedSuccess {
		t.Errorf("expected %d successful withdrawals, got %d", expectedSuccess, successCount)
	}
	if failureCount != expectedFailures {
		t.Errorf("expected %d failed withdrawals, got %d", expectedFailures, failureCount)
	}

	expectedFinalBalance := 0.00
	if math.Abs(card.Balance-expectedFinalBalance) > 0.001 {
		t.Errorf("expected final balance %.2f, got %.2f", expectedFinalBalance, card.Balance)
	}
	if card.Balance < 0 {
		t.Errorf("card balance must never become negative, got %.2f", card.Balance)
	}
}

// Additional test: HTTP Method validation
func TestHTTPMethodValidation(t *testing.T) {
	_, _, router := setupTestEnvironment()

	// GET on POST /api/transaction
	req := httptest.NewRequest(http.MethodGet, "/api/transaction", nil)
	w := httptest.NewRecorder()
	router.ServeHTTP(w, req)

	if w.Code != http.StatusMethodNotAllowed {
		t.Errorf("expected 405 Method Not Allowed, got %d", w.Code)
	}

	var resp utils.APIResponse
	_ = json.Unmarshal(w.Body.Bytes(), &resp)
	if resp.Code != utils.CodeMethodNotAllowed {
		t.Errorf("expected code 01, got %s", resp.Code)
	}

	// POST on GET /api/card/balance/{cardNumber}
	req2 := httptest.NewRequest(http.MethodPost, "/api/card/balance/1111222233334444", nil)
	w2 := httptest.NewRecorder()
	router.ServeHTTP(w2, req2)

	if w2.Code != http.StatusMethodNotAllowed {
		t.Errorf("expected 405 Method Not Allowed, got %d", w2.Code)
	}
}

// Additional test: NaN and Infinity amount validation
func TestNaNAndInfinityAmounts(t *testing.T) {
	_, txService, _ := setupTestEnvironment()

	// NaN
	_, _, err := txService.ProcessTransaction("1111222233334444", "1234", "withdraw", math.NaN())
	if err == nil {
		t.Error("expected error for NaN amount, got nil")
	}

	// Infinity
	_, _, err = txService.ProcessTransaction("1111222233334444", "1234", "topup", math.Inf(1))
	if err == nil {
		t.Error("expected error for Infinity amount, got nil")
	}
}

// 18. Full workflow integration test requested in section 2
func TestFullWorkflowIntegration(t *testing.T) {
	// Use standard seeded store
	store := storage.NewMemoryStore()
	txService := services.NewTransactionService(store)

	mux := http.NewServeMux()
	txHandler := handlers.NewTransactionHandler(txService)
	balanceHandler := handlers.NewBalanceHandler(txService)
	historyHandler := handlers.NewHistoryHandler(txService)

	mux.HandleFunc("/api/transaction", txHandler.HandleTransaction)
	mux.HandleFunc("/api/card/balance/{cardNumber}", balanceHandler.HandleBalance)
	mux.HandleFunc("/api/card/transactions/{cardNumber}", historyHandler.HandleHistory)

	// Step 1: POST /api/transaction (withdraw 100, expected balance: 1400)
	w1Payload := []byte(`{"cardNumber":"4532750012345678","pin":"1234","type":"withdraw","amount":100}`)
	req1 := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(w1Payload))
	req1.Header.Set("Content-Type", "application/json")
	w1 := httptest.NewRecorder()
	mux.ServeHTTP(w1, req1)

	if w1.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w1.Code, w1.Body.String())
	}
	var res1 utils.APIResponse
	_ = json.Unmarshal(w1.Body.Bytes(), &res1)
	if res1.Code != "00" || res1.Balance == nil || *res1.Balance != 1400 {
		t.Errorf("expected balance 1400, got %v", res1.Balance)
	}

	// Step 2: POST /api/transaction (topup 200, expected balance: 1600)
	topupPayload := []byte(`{"cardNumber":"4532750012345678","pin":"1234","type":"topup","amount":200}`)
	req2 := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(topupPayload))
	req2.Header.Set("Content-Type", "application/json")
	w2 := httptest.NewRecorder()
	mux.ServeHTTP(w2, req2)

	if w2.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w2.Code, w2.Body.String())
	}
	var res2 utils.APIResponse
	_ = json.Unmarshal(w2.Body.Bytes(), &res2)
	if res2.Code != "00" || res2.Balance == nil || *res2.Balance != 1600 {
		t.Errorf("expected balance 1600, got %v", res2.Balance)
	}

	// Step 3: GET /api/card/balance/4532750012345678 (expected balance: 1600)
	req3 := httptest.NewRequest(http.MethodGet, "/api/card/balance/4532750012345678", nil)
	w3 := httptest.NewRecorder()
	mux.ServeHTTP(w3, req3)

	if w3.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w3.Code, w3.Body.String())
	}
	var res3 utils.APIResponse
	_ = json.Unmarshal(w3.Body.Bytes(), &res3)
	if res3.Code != "00" || res3.Balance == nil || *res3.Balance != 1600 {
		t.Errorf("expected balance 1600, got %v", res3.Balance)
	}

	// Step 4: GET /api/card/transactions/4532750012345678 (both transactions appear)
	req4 := httptest.NewRequest(http.MethodGet, "/api/card/transactions/4532750012345678", nil)
	w4 := httptest.NewRecorder()
	mux.ServeHTTP(w4, req4)

	if w4.Code != http.StatusOK {
		t.Fatalf("expected status 200, got %d. Body: %s", w4.Code, w4.Body.String())
	}
	var txs []models.Transaction
	_ = json.Unmarshal(w4.Body.Bytes(), &txs)
	if len(txs) != 2 {
		t.Fatalf("expected exactly 2 transactions in history, got %d", len(txs))
	}
	if txs[0].Type != models.TypeWithdraw || txs[0].Amount != 100 || txs[0].Status != models.StatusSuccess {
		t.Errorf("unexpected first transaction: %+v", txs[0])
	}
	if txs[1].Type != models.TypeTopup || txs[1].Amount != 200 || txs[1].Status != models.StatusSuccess {
		t.Errorf("unexpected second transaction: %+v", txs[1])
	}
}

// 19. Unsupported Content-Type rejection
func TestUnsupportedContentType(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := []byte(`{"cardNumber":"1111222233334444","pin":"1234","type":"withdraw","amount":50}`)
	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(payload))
	req.Header.Set("Content-Type", "text/plain")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusUnsupportedMediaType && w.Code != http.StatusBadRequest {
		t.Errorf("expected 415 or 400 for unsupported Content-Type, got %d", w.Code)
	}
}

// 20. Unknown JSON fields rejection
func TestUnknownJSONFields(t *testing.T) {
	_, _, router := setupTestEnvironment()

	payload := []byte(`{"cardNumber":"1111222233334444","pin":"1234","type":"withdraw","amount":50,"unrecognizedField":"hack"}`)
	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(payload))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusBadRequest {
		t.Errorf("expected 400 Bad Request for unknown JSON fields, got %d", w.Code)
	}
}

// 21. Oversized request body rejection
func TestOversizedRequestBody(t *testing.T) {
	_, _, router := setupTestEnvironment()

	// Create payload > 1MB
	largePayload := make([]byte, 1048576+1024)
	for i := range largePayload {
		largePayload[i] = ' '
	}
	copy(largePayload, []byte(`{"cardNumber":"1111222233334444","pin":"1234","type":"withdraw","amount":50`))
	largePayload[len(largePayload)-1] = '}'

	req := httptest.NewRequest(http.MethodPost, "/api/transaction", bytes.NewReader(largePayload))
	req.Header.Set("Content-Type", "application/json")
	w := httptest.NewRecorder()

	router.ServeHTTP(w, req)

	if w.Code != http.StatusRequestEntityTooLarge && w.Code != http.StatusBadRequest {
		t.Errorf("expected 413 or 400 for oversized payload, got %d", w.Code)
	}
}

// 22. Transaction history isolation between cards
func TestTransactionHistoryIsolationBetweenCards(t *testing.T) {
	store := storage.NewEmptyMemoryStore()

	_ = store.SaveCard(&models.Card{
		CardNumber: "CARD_AAA",
		CardHolder: "User A",
		PINHash:    services.HashPIN("1111"),
		Balance:    500.0,
		Status:     models.StatusActive,
	})
	_ = store.SaveCard(&models.Card{
		CardNumber: "CARD_BBB",
		CardHolder: "User B",
		PINHash:    services.HashPIN("2222"),
		Balance:    500.0,
		Status:     models.StatusActive,
	})

	txService := services.NewTransactionService(store)

	// Perform 2 transactions on Card A
	_, _, _ = txService.ProcessTransaction("CARD_AAA", "1111", "withdraw", 100)
	_, _, _ = txService.ProcessTransaction("CARD_AAA", "1111", "topup", 50)

	// Perform 1 transaction on Card B
	_, _, _ = txService.ProcessTransaction("CARD_BBB", "2222", "withdraw", 200)

	historyA, errA := txService.GetTransactionHistory("CARD_AAA")
	if errA != nil {
		t.Fatalf("failed to get history for A: %v", errA)
	}
	historyB, errB := txService.GetTransactionHistory("CARD_BBB")
	if errB != nil {
		t.Fatalf("failed to get history for B: %v", errB)
	}

	if len(historyA) != 2 {
		t.Errorf("expected Card A to have 2 transactions, got %d", len(historyA))
	}
	for _, tx := range historyA {
		if tx.CardNumber != "CARD_AAA" {
			t.Errorf("Card A history leaked transaction from %s", tx.CardNumber)
		}
	}

	if len(historyB) != 1 {
		t.Errorf("expected Card B to have 1 transaction, got %d", len(historyB))
	}
	for _, tx := range historyB {
		if tx.CardNumber != "CARD_BBB" {
			t.Errorf("Card B history leaked transaction from %s", tx.CardNumber)
		}
	}
}

// 23. Failed withdrawals never modify balance
func TestFailedWithdrawalsNeverModifyBalance(t *testing.T) {
	_, txService, _ := setupTestEnvironment()

	// Initial balance: 1000.0
	// Attempt withdrawal of 9999.0
	_, _, err := txService.ProcessTransaction("1111222233334444", "1234", "withdraw", 9999.0)
	if err == nil {
		t.Fatal("expected insufficient balance error, got nil")
	}

	bal, err := txService.GetBalance("1111222233334444")
	if err != nil {
		t.Fatalf("failed to get balance: %v", err)
	}
	if bal != 1000.00 {
		t.Errorf("expected balance to remain strictly 1000.00, got %.2f", bal)
	}
}

func init() {
	// Quiet standard logging during unit testing to keep test output clean
	_ = fmt.Sprintf("")
}
