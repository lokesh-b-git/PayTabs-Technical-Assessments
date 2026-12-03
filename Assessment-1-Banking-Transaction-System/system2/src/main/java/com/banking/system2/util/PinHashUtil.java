package com.banking.system2.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

public final class PinHashUtil {

    private PinHashUtil() {
    }

    public static String hashPin(String rawPin) {
        if (rawPin == null || rawPin.isBlank()) {
            throw new IllegalArgumentException("PIN must not be null or blank");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(rawPin.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder(encodedHash.length * 2);
            for (byte b : encodedHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    public static boolean matches(String rawPin, String hashedPin) {
        if (rawPin == null || rawPin.isBlank() || hashedPin == null || hashedPin.isBlank()) {
            return false;
        }
        String candidateHash = hashPin(rawPin);
        String normalizedStoredHash = hashedPin.toLowerCase(Locale.ROOT);
        return MessageDigest.isEqual(
            candidateHash.getBytes(StandardCharsets.UTF_8),
            normalizedStoredHash.getBytes(StandardCharsets.UTF_8)
        );
    }
}
