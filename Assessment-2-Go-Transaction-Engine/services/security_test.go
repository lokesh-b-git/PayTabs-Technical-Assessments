package services_test

import (
	"testing"

	"transaction-processing-engine/services"
)

func TestHashAndVerifyPIN(t *testing.T) {
	pin := "1234"
	hash := services.HashPIN(pin)

	if len(hash) != 64 {
		t.Errorf("expected 64 character hex string for SHA-256 hash, got %d", len(hash))
	}

	// Deterministic
	if hash != services.HashPIN(pin) {
		t.Error("expected SHA-256 hashing to be deterministic")
	}

	// Correct PIN verification
	if !services.VerifyPIN(pin, hash) {
		t.Error("expected VerifyPIN to return true for matching PIN")
	}

	// Wrong PIN verification
	if services.VerifyPIN("9999", hash) {
		t.Error("expected VerifyPIN to return false for incorrect PIN")
	}
}
