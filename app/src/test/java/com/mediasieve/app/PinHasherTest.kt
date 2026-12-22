package com.mediasieve.app

import com.mediasieve.app.security.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `salted SHA-256 PIN hashing verifies correctly and uses unique salts`() {
        val salt1 = PinHasher.generateSaltHex()
        val salt2 = PinHasher.generateSaltHex()
        assertNotEquals(salt1, salt2)

        val hash1 = PinHasher.hashPin("2580", salt1)
        val hash2 = PinHasher.hashPin("2580", salt2)
        assertNotEquals(hash1, hash2)

        assertTrue(PinHasher.verifyPin("2580", salt1, hash1))
        assertFalse(PinHasher.verifyPin("0000", salt1, hash1))
        assertFalse(PinHasher.verifyPin("2580", salt2, hash1))
    }

    @Test
    fun `security question answer verification normalizes whitespace and case`() {
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashSecurityAnswer("  Frieren   Elf ", salt)

        assertTrue(PinHasher.verifySecurityAnswer("frieren elf", salt, hash))
        assertTrue(PinHasher.verifySecurityAnswer("FRIEREN   ELF", salt, hash))
        assertFalse(PinHasher.verifySecurityAnswer("Himmel", salt, hash))
        assertFalse(PinHasher.verifySecurityAnswer("   ", salt, hash))
    }

    @Test
    fun `recovery code generates 12-char grouped format and verifies ignoring dashes or case`() {
        val code = PinHasher.generateRecoveryCode()
        assertTrue("Format should be XXXX-XXXX-XXXX, got $code", Regex("^[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}-[2-9A-HJ-NP-Z]{4}$").matches(code))
        assertEquals(14, code.length)

        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashRecoveryCode(code, salt)

        assertTrue(PinHasher.verifyRecoveryCode(code, salt, hash))
        assertTrue(PinHasher.verifyRecoveryCode(code.lowercase().replace("-", ""), salt, hash))
        assertTrue(PinHasher.verifyRecoveryCode("  ${code.replace("-", " ")}  ", salt, hash))
        assertFalse(PinHasher.verifyRecoveryCode("AAAA-BBBB-CCCC", salt, hash))
    }
}
