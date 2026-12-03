package handlers

import (
	"errors"
	"net/http"
	"strings"

	"transaction-processing-engine/services"
	"transaction-processing-engine/utils"
)

// BalanceHandler handles HTTP requests for querying card balance.
type BalanceHandler struct {
	txService *services.TransactionService
}

// NewBalanceHandler creates a new BalanceHandler instance.
func NewBalanceHandler(txService *services.TransactionService) *BalanceHandler {
	return &BalanceHandler{
		txService: txService,
	}
}

// HandleBalance handles card balance inquiries: GET /api/card/balance/{cardNumber}
func (h *BalanceHandler) HandleBalance(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodGet {
		utils.WriteErrorCode(w, http.StatusMethodNotAllowed, utils.CodeMethodNotAllowed, utils.MsgMethodNotAllowed)
		return
	}

	// Extract cardNumber from path (Go 1.22+ PathValue or URL path fallback)
	cardNumber := r.PathValue("cardNumber")
	if cardNumber == "" {
		cardNumber = strings.TrimPrefix(r.URL.Path, "/api/card/balance/")
	}
	cardNumber = strings.TrimSpace(cardNumber)

	if cardNumber == "" {
		utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidRequest, "Card number is required")
		return
	}

	balance, err := h.txService.GetBalance(cardNumber)
	if err != nil {
		switch {
		case errors.Is(err, services.ErrCardNotFound):
			utils.WriteErrorCode(w, http.StatusNotFound, utils.CodeInvalidCard, utils.MsgInvalidCard)
		case errors.Is(err, services.ErrCardBlocked):
			utils.WriteErrorCode(w, http.StatusBadRequest, utils.CodeInvalidCard, utils.MsgInvalidCard)
		default:
			utils.WriteErrorCode(w, http.StatusInternalServerError, utils.CodeInvalidRequest, "Failed to retrieve balance")
		}
		return
	}

	utils.WriteBalanceResponse(w, cardNumber, balance)
}
