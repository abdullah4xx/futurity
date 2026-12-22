package com.example.data.crypto

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object EnvelopeCrypto {
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val DEFAULT_ITERATIONS = 100000
    private val random = SecureRandom()

    fun generateMek(): ByteArray {
        val mek = ByteArray(32)
        random.nextBytes(mek)
        return mek
    }

    fun deriveKekPbkdf2(password: String, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    fun wrapMek(
        mek: ByteArray,
        password: String,
        usernameLower: String,
        iterations: Int = DEFAULT_ITERATIONS
    ): String {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val kek = deriveKekPbkdf2(password, salt, iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        val keySpec = SecretKeySpec(kek, "AES")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)

        val aad = "futureme-key-v1|$usernameLower".toByteArray(Charsets.US_ASCII)
        cipher.updateAAD(aad)

        val ciphertext = cipher.doFinal(mek)

        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val cipherB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)

        val envelope = JSONObject().apply {
            put("version", 1)
            put("kdf", JSONObject().apply {
                put("algo", "pbkdf2-sha256")
                put("salt", saltB64)
                put("iterations", iterations)
            })
            put("wrap", JSONObject().apply {
                put("algo", "AES-256-GCM")
                put("iv", ivB64)
                put("ciphertext", cipherB64)
            })
            put("createdAt", System.currentTimeMillis())
        }
        return envelope.toString()
    }

    fun unwrapMek(
        envelopeJson: String,
        password: String,
        usernameLower: String
    ): ByteArray {
        val root = JSONObject(envelopeJson)
        val kdfObj = root.getJSONObject("kdf")
        val wrapObj = root.getJSONObject("wrap")

        val saltB64 = kdfObj.getString("salt")
        val iterations = kdfObj.optInt("iterations", DEFAULT_ITERATIONS)
        val salt = Base64.decode(saltB64, Base64.DEFAULT)

        val ivB64 = wrapObj.getString("iv")
        val cipherB64 = wrapObj.getString("ciphertext")
        val iv = Base64.decode(ivB64, Base64.DEFAULT)
        val ciphertext = Base64.decode(cipherB64, Base64.DEFAULT)

        val kek = deriveKekPbkdf2(password, salt, iterations)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        val keySpec = SecretKeySpec(kek, "AES")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)

        val aad = "futureme-key-v1|$usernameLower".toByteArray(Charsets.US_ASCII)
        cipher.updateAAD(aad)

        return cipher.doFinal(ciphertext)
    }

    fun hkdfSha256(ikm: ByteArray, salt: ByteArray, info: String, length: Int = 32): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(salt, "HmacSHA256"))
        val prk = mac.doFinal(ikm)

        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        val infoBytes = info.toByteArray(Charsets.UTF_8)
        val step1Input = ByteArray(infoBytes.size + 1)
        System.arraycopy(infoBytes, 0, step1Input, 0, infoBytes.size)
        step1Input[infoBytes.size] = 0x01.toByte()

        val okm = mac.doFinal(step1Input)
        return okm.copyOf(length)
    }
}
