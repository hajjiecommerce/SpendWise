package com.example.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes and verifies the user's app lock PIN using a per-PIN random salt so
 * plaintext PIN digits are never persisted in local DataStore preferences.
 */
object PinSecurityHelper {
    private const val PREFIX_PBKDF2 = "v1:"
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256

    fun hasConfiguredPin(storedValue: String): Boolean {
        if (storedValue.isBlank()) return false
        return storedValue.startsWith(PREFIX_PBKDF2) || storedValue.length == 4
    }

    fun hashPin(pin: String): String {
        if (pin.isBlank()) return ""
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val digest = deriveKey(pin, salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(digest, Base64.NO_WRAP)
        return "$PREFIX_PBKDF2$saltB64:$hashB64"
    }

    fun verifyPin(candidatePin: String, storedValue: String): Boolean {
        if (candidatePin.isBlank() || storedValue.isBlank()) return false
        if (!storedValue.startsWith(PREFIX_PBKDF2)) {
            return MessageDigest.isEqual(
                candidatePin.toByteArray(Charsets.UTF_8),
                storedValue.toByteArray(Charsets.UTF_8)
            )
        }
        val parts = storedValue.removePrefix(PREFIX_PBKDF2).split(":")
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expectedHash = Base64.decode(parts[1], Base64.NO_WRAP)
            val candidateHash = deriveKey(candidatePin, salt)
            MessageDigest.isEqual(candidateHash, expectedHash)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    private fun deriveKey(pin: String, salt: ByteArray): ByteArray {
        return try {
            val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_: Exception) {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(salt)
            md.digest(pin.toByteArray(Charsets.UTF_8))
        }
    }
}
