package com.mediasieve.app

import com.mediasieve.app.security.PinHasher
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
}
