package com.mediasieve.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object PinHasher {
    private val random = SecureRandom()

    // Unambiguous Crockford-like alphabet (omits 0, O, 1, I, L)
    private const val RECOVERY_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"

    fun generateSaltHex(byteCount: Int = 16): String {
        val bytes = ByteArray(byteCount)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        return sha256Hex("$saltHex:$pin:MediaSieveVaultV1")
    }

    fun verifyPin(pin: String, saltHex: String, expectedHash: String): Boolean {
        if (saltHex.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPin(pin, saltHex)
        return constantTimeEquals(actual, expectedHash)
    }

    /**
     * Normalizes a security question answer (trims leading/trailing spaces,
     * collapses internal whitespace, case-insensitive) and hashes with salt.
     */
    fun hashSecurityAnswer(answer: String, saltHex: String): String {
        val normalized = normalizeAnswer(answer)
        return sha256Hex("$saltHex:$normalized:MediaSieveSecQA1")
    }

    fun verifySecurityAnswer(answer: String, saltHex: String, expectedHash: String): Boolean {
        if (answer.isBlank() || saltHex.isBlank() || expectedHash.isBlank()) return false
        val actual = hashSecurityAnswer(answer, saltHex)
        return constantTimeEquals(actual, expectedHash)
    }

    /**
     * Generates a readable 12-character grouped recovery code like "MS7K-9Q2P-4X8V".
     */
    fun generateRecoveryCode(): String {
        val chars = CharArray(12) {
            RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)]
        }
        return "${String(chars, 0, 4)}-${String(chars, 4, 4)}-${String(chars, 8, 4)}"
    }

    fun hashRecoveryCode(code: String, saltHex: String): String {
        val normalized = normalizeRecoveryCode(code)
        return sha256Hex("$saltHex:$normalized:MediaSieveRecovery1")
    }

    fun verifyRecoveryCode(code: String, saltHex: String, expectedHash: String): Boolean {
        val normalized = normalizeRecoveryCode(code)
        if (normalized.length < 8 || saltHex.isBlank() || expectedHash.isBlank()) return false
        val actual = sha256Hex("$saltHex:$normalized:MediaSieveRecovery1")
        return constantTimeEquals(actual, expectedHash)
    }

    fun normalizeAnswer(answer: String): String {
        return answer.trim()
            .replace(Regex("\\s+"), " ")
            .lowercase(Locale.ROOT)
    }

    fun normalizeRecoveryCode(code: String): String {
        return code.uppercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }
    }

    private fun sha256Hex(payload: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(payload.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(Charsets.UTF_8),
            b.toByteArray(Charsets.UTF_8)
        )
    }
}
