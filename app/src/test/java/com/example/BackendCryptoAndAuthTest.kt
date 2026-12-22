package com.example

import com.example.data.crypto.EnvelopeCrypto
import com.example.data.mock.InMemoryKeyValueStore
import com.example.data.mock.LocalMockDataStore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackendCryptoAndAuthTest {

    @Test
    fun testMekGenerationAndWrappingCycle() {
        val mek = EnvelopeCrypto.generateMek()
        assertEquals(32, mek.size)

        val password = "correct horse battery staple"
        val username = "abdullah"

        val envelopeJson = EnvelopeCrypto.wrapMek(
            mek = mek,
            password = password,
            usernameLower = username.lowercase(),
            iterations = 10000
        )
        assertNotNull(envelopeJson)
        assertTrue(envelopeJson.contains("pbkdf2-sha256"))
        assertTrue(envelopeJson.contains("AES-256-GCM"))

        val unwrappedMek = EnvelopeCrypto.unwrapMek(
            envelopeJson = envelopeJson,
            password = password,
            usernameLower = username.lowercase()
        )
        assertArrayEquals(mek, unwrappedMek)
    }

    @Test
    fun testHkdfSha256Derivation() {
        val ikm = ByteArray(32) { 0x1f }
        val salt = ByteArray(16) { 0x01 }
        val info = "futureme-msg-v1"

        val key1 = EnvelopeCrypto.hkdfSha256(ikm, salt, info, 32)
        val key2 = EnvelopeCrypto.hkdfSha256(ikm, salt, info, 32)

        assertEquals(32, key1.size)
        assertArrayEquals(key1, key2)
    }

    @Test
    fun testLocalFallbackSignInPreserved() {
        val store = LocalMockDataStore(InMemoryKeyValueStore())
        val result = store.signIn("abdullah", "futureme")
        assertTrue(result.isSuccess)
        assertEquals("abdullah", result.getOrNull()?.username)
    }
}
