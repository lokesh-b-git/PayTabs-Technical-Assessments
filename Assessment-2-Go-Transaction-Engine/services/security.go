package services

import (
	"crypto/sha256"
	"crypto/subtle"
	"encoding/hex"
)

// HashPIN computes and returns the SHA-256 hash of a plaintext PIN as a hexadecimal string.
func HashPIN(pin string) string {
	hash := sha256.Sum256([]byte(pin))
	return hex.EncodeToString(hash[:])
}

// VerifyPIN compares a plaintext PIN against a stored SHA-256 hash using constant-time comparison.
func VerifyPIN(pin, hashedPIN string) bool {
	computedHash := HashPIN(pin)
	return subtle.ConstantTimeCompare([]byte(computedHash), []byte(hashedPIN)) == 1
}
