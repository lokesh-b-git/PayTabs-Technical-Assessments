package handlers

import (
	"errors"
	"net/http"
	"strings"

	"transaction-processing-engine/services"
	"transaction-processing-engine/utils"
)

// HistoryHandler handles HTTP requests for retrieving card transaction history.
type HistoryHandler struct {
	txService *services.TransactionService
}

// NewHistoryHandler creates a new HistoryHandler instance.
func NewHistoryHandler(txService *services.TransactionService) *HistoryHandler {
	return &HistoryHandler{
		txService: txService,
	}
}

// HandleHistory handles card transaction history inquiries: GET /api/card/transactions/{cardNumber}
func (h *HistoryHandler) HandleHistory(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		utils.WriteErrorCode(w, http.StatusMethodNotAllowed, utils.CodeMethodNotAllowed, utils.MsgMethodNotAllowed)
		return
	}

	// Extract cardNumber from path (Go 1.22+ PathValue or URL path fallback)
	cardNumber := r.PathValue("cardNumber")
	if cardNumber == "" {
		cardNumber = strings.TrimPrefix(r.URL.Path, "/api/card/transactions/")
	}
	cardNumber = strings.TrimSpace(cardNumber)

	if cardNumber == "" {
		utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidRequest, "Card number is required")
		return
	}

	transactions, err := h.txService.GetTransactionHistory(cardNumber)
	if err != nil {
		switch {
		case errors.Is(err, services.ErrCardNotFound):
			utils.WriteErrorCode(w, http.StatusNotFound, utils.CodeInvalidCard, utils.MsgInvalidCard)
		default:
			utils.WriteErrorCode(w, http.StatusInternalServerError, utils.CodeInvalidRequest, "Failed to retrieve transaction history")
		}
		return
	}

	// Returns an empty JSON array [] if no transactions exist, or array of transactions
	utils.WriteJSON(w, http.StatusOK, transactions)
}
