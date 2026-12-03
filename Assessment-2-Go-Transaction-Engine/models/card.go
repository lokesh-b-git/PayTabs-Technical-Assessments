package models

// CardStatus represents the operational status of a card.
type CardStatus string

const (
	// StatusActive indicates the card is active and can perform transactions.
	StatusActive CardStatus = "ACTIVE"
	// StatusBlocked indicates the card is blocked and transactions must be rejected.
	StatusBlocked CardStatus = "BLOCKED"
)

// Card represents a payment card entity.
type Card struct {
	CardNumber string     `json:"cardNumber"`
	CardHolder string     `json:"cardHolder"`
	PINHash    string     `json:"pinHash"`
	Balance    float64    `json:"balance"`
	Status     CardStatus `json:"status"`
}
