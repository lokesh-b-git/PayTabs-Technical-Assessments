package handlers

import (
	"encoding/json"
	"errors"
	"net/http"
	"strings"

	"transaction-processing-engine/services"
	"transaction-processing-engine/utils"
)

// TransactionRequest represents the incoming JSON payload for /api/transaction.
type TransactionRequest struct {
	CardNumber *string  `json:"cardNumber"`
	PIN        *string  `json:"pin"`
	Type       *string  `json:"type"`
	Amount     *float64 `json:"amount"`
}

// TransactionHandler handles HTTP requests related to card transactions (withdraw and topup).
type TransactionHandler struct {
	txService *services.TransactionService
}

// NewTransactionHandler creates a new TransactionHandler instance.
func NewTransactionHandler(txService *services.TransactionService) *TransactionHandler {
	return &TransactionHandler{
		txService: txService,
	}
}

// HandleTransaction handles transaction processing following the strict validation sequence.
func (h *TransactionHandler) HandleTransaction(w http.ResponseWriter, r *http.Request) {
	// 1. Request method must be POST
	if r.Method != http.MethodPost {
		utils.WriteErrorCode(w, http.StatusMethodNotAllowed, utils.CodeMethodNotAllowed, utils.MsgMethodNotAllowed)
		return
	}

	// Basic HTTP protection: Content-Type validation
	contentType := r.Header.Get("Content-Type")
	if contentType != "" && !strings.HasPrefix(strings.ToLower(contentType), "application/json") {
		utils.WriteErrorCode(w, http.StatusUnsupportedMediaType, utils.CodeInvalidRequest, "Unsupported Content-Type")
		return
	}

	// Basic HTTP protection: Request body size limit (1MB max)
	r.Body = http.MaxBytesReader(w, r.Body, 1048576)

	// 2. Request body must contain valid JSON (disallow unknown fields)
	var req TransactionRequest
	decoder := json.NewDecoder(r.Body)
	decoder.DisallowUnknownFields()
	if err := decoder.Decode(&req); err != nil {
		var maxBytesErr *http.MaxBytesError
		if errors.As(err, &maxBytesErr) {
			utils.WriteErrorCode(w, http.StatusRequestEntityTooLarge, utils.CodeInvalidRequest, "Request body exceeds size limit")
			return
		}
		utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidRequest, utils.MsgInvalidJSON)
		return
	}

	// Check missing request fields
	if req.CardNumber == nil || strings.TrimSpace(*req.CardNumber) == "" ||
		req.PIN == nil || strings.TrimSpace(*req.PIN) == "" ||
		req.Type == nil || strings.TrimSpace(*req.Type) == "" ||
		req.Amount == nil {
		utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidRequest, utils.MsgMissingFields)
		return
	}

	cardNumber := strings.TrimSpace(*req.CardNumber)
	pin := strings.TrimSpace(*req.PIN)
	txType := strings.TrimSpace(*req.Type)
	amount := *req.Amount

	// Execute service validation sequence (steps 3-8)
	newBalance, _, err := h.txService.ProcessTransaction(cardNumber, pin, txType, amount)
	if err != nil {
		switch {
		case errors.Is(err, services.ErrCardNotFound) || errors.Is(err, services.ErrCardBlocked):
			// 3. Card number must exist & 4. Card status must be ACTIVE
			utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidCard, utils.MsgInvalidCard)
		case errors.Is(err, services.ErrInvalidPIN):
			// 5. PIN must match stored SHA-256 hash
			utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidPIN, utils.MsgInvalidPIN)
		case errors.Is(err, services.ErrInvalidType):
			// 6. Transaction type must be withdraw or topup
			utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidRequest, utils.MsgInvalidTransactionType)
		case errors.Is(err, services.ErrInvalidAmount) || errors.Is(err, services.ErrBalanceOverflow):
			// 7. Amount must be greater than zero and valid
			utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidRequest, utils.MsgInvalidAmount)
		case errors.Is(err, services.ErrInsufficientBalance):
			// 8. Withdrawal must not exceed available balance
			utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInsufficientBalance, utils.MsgInsufficientBalance)
		default:
			utils.WriteErrorCode(w, http.StatusInternalServerError, utils.CodeInvalidRequest, "Transaction processing failed")
		}
		return
	}

	// Success response: code 00
	utils.WriteSuccessResponse(w, newBalance)
}
