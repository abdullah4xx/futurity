package com.example.data

import com.example.core.crypto.FuturityCipher
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FuturityCipherTest {
    private val mek = "1f0e2d3c4b5a69788796a5b4c3d2e1f00f1e2d3c4b5a69788796a5b4c3d2e1f0".chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private val id = "msg_01JQ8Z3K4M5N6P7Q8R9S0T2V3W"
    private val user = "u_9f2c1a77b3e04d58"

    @Test fun unwrapsBothDocumentedEnvelopeFormats() {
        val password = "correct horse battery staple".toCharArray()
        val salt = "nywad7PgTVihssPU5fYHGA=="
        val pbkdf = JSONObject().put("algo", "pbkdf2-sha256").put("salt", salt).put("iterations", 600000)
        val argon = JSONObject().put("algo", "argon2id").put("salt", salt).put("m", 65536).put("t", 3).put("p", 1)
        listOf(pbkdf to "wUIyPsckVWAc4iyuAbvG0hWDu4IqcH4z5i7vMEBssQSnKA2sLUAPi5IOrugRlWHO", argon to "O5kTZLt1OtRsG9y0D2gnbkAcMLgYNJl1aHDqYSFuXJiP5AaqggduHekAd70XXFDu").forEach { (kdf, ciphertext) ->
            val wrapped = JSONObject().put("algo", "AES-256-GCM").put("iv", "obLD1OX2BxgpOktc").put("ciphertext", ciphertext)
            val envelope = JSONObject().put("version", 1).put("kdf", kdf).put("wrap", wrapped)
            assertArrayEquals(mek, FuturityCipher.unwrap(password, "abdullah", envelope))
        }
    }

    @Test fun decryptsPublishedTextBytes() {
        val enc = JSONObject().put("alg", "AES-256-GCM").put("salt", "ABEiM0RVZneImaq7zN3u/w==")
            .put("iv", "Dx4tPEtaaXiHlqW0").put("aad", "futureme-msg-v1|$id|$user")
            .put("ciphertext", "imv3CHOegmlisP/QJ5Sdk5ZLkSesPwPB+xpPFlSBWkLyaU9NcXKkGheyIr70Ely6jkswVzEoZiXqNJ5ywE12pBYE/QAKLyLp1N7a3WfqNEqdkm1mqZtRiwwGgVEfvV8umqvrdhde1rZI732h")
        assertArrayEquals(FuturityCipher.decoded("eyJ0aXRsZSI6ICLYsdiz2KfZhNipINmE2YbZgdiz2Yog2KjYudivINiz2YbYqSIsICJib2R5IjogItij2YjZhCDYsdiz2KfZhNipINmB2YogRnV0dXJlTWUuIn0="), FuturityCipher.decryptText(mek, id, user, enc))
    }

    @Test fun voiceIsCompatibleWithFmv1Container() {
        val plain = ByteArray(128) { it.toByte() }
        assertArrayEquals(plain, FuturityCipher.decryptVoice(mek, id, user, FuturityCipher.encryptVoice(mek, id, user, plain)))
    }
}
