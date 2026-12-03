package utils

import (
	"encoding/json"
	"net/http"
)

// Standard assessment response codes.
const (
	CodeSuccess             = "00"
	CodeMethodNotAllowed    = "01"
	CodeInvalidRequest      = "02"
	CodeInvalidCard         = "05"
	CodeInvalidPIN          = "06"
	CodeInsufficientBalance = "99"
)

// Standard assessment response messages.
const (
	MsgTransactionSuccess     = "Transaction successful"
	MsgInvalidCard            = "Invalid card"
	MsgInvalidPIN             = "Invalid PIN"
	MsgInsufficientBalance    = "Insufficient balance"
	MsgMethodNotAllowed       = "Method not allowed"
	MsgInvalidJSON            = "Invalid JSON payload"
	MsgMissingFields          = "Missing required fields"
	MsgInvalidTransactionType = "Invalid transaction type"
	MsgInvalidAmount          = "Invalid transaction amount"
	MsgBalanceSuccess         = "Balance inquiry successful"
)

// APIResponse represents the standard JSON response envelope.
type APIResponse struct {
	Code       string   `json:"code"`
	Message    string   `json:"message"`
	Balance    *float64 `json:"balance,omitempty"`
	CardNumber string   `json:"cardNumber,omitempty"`
}

// WriteJSON sends any serialized JSON data with Content-Type header and given status code.
func WriteJSON(w http.ResponseWriter, statusCode int, data interface{}) error {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(statusCode)
	return json.NewEncoder(w).Encode(data)
}

// WriteAPIResponse writes a structured APIResponse with the specified code, message, and optional fields.
func WriteAPIResponse(w http.ResponseWriter, statusCode int, code, message string, balance *float64, cardNumber string) error {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(statusCode)
	resp := APIResponse{
		Code:       code,
		Message:    message,
		Balance:    balance,
		CardNumber: cardNumber,
	}
	return json.NewEncoder(w).Encode(resp)
}

// WriteSuccessResponse writes a successful transaction response (code 00).
func WriteSuccessResponse(w http.ResponseWriter, balance float64) error {
	return WriteAPIResponse(w, http.StatusOK, CodeSuccess, MsgTransactionSuccess, &balance, "")
}

// WriteBalanceResponse writes a successful balance inquiry response.
func WriteBalanceResponse(w http.ResponseWriter, cardNumber string, balance float64) error {
	return WriteAPIResponse(w, http.StatusOK, CodeSuccess, MsgBalanceSuccess, &balance, cardNumber)
}

// WriteErrorCode writes an assessment-compliant error response with code and message.
func WriteErrorCode(w http.ResponseWriter, statusCode int, code, message string) error {
	return WriteAPIResponse(w, statusCode, code, message, nil, "")
}
