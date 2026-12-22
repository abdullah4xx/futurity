package com.example.core.crypto

import org.bouncycastle.crypto.PBEParametersGenerator
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.Argon2Parameters
import org.json.JSONObject
import java.security.SecureRandom
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Implements the wire format with standard library ciphers and Bouncy Castle's Argon2id. */
internal object FuturityCipher {
    private const val AES_GCM = "AES-256-GCM"
    private const val MESSAGE = "futureme-msg-v1"
    private const val VOICE = "futureme-voice-v1"
    private const val KEY = "futureme-key-v1"
    private val voiceHeader = byteArrayOf(70, 77, 86, 49, 1, 0, 0, 0)
    private val random = SecureRandom()

    fun randomBytes(size: Int) = ByteArray(size).also(random::nextBytes)
    fun encoded(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    fun decoded(value: String): ByteArray = Base64.decode(value, Base64.DEFAULT)
    fun urlEncoded(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

    private fun derive(password: CharArray, kdf: JSONObject): ByteArray {
        val salt = decoded(kdf.getString("salt"))
        require(salt.size in 16..32)
        return when (kdf.getString("algo")) {
            "argon2id" -> {
                val m = kdf.getInt("m")
                val t = kdf.getInt("t")
                val p = kdf.getInt("p")
                require(m in 8192..262144 && m % 1024 == 0 && t in 1..10 && p in 1..4)
                val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                    .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                    .withSalt(salt).withMemoryAsKB(m).withIterations(t).withParallelism(p).build()
                ByteArray(32).also { output ->
                    Argon2BytesGenerator().apply { init(params) }.generateBytes(password, output)
                }
            }
            "pbkdf2-sha256" -> {
                val iterations = kdf.getInt("iterations")
                require(iterations in 100000..2000000)
                val bytes = PBEParametersGenerator.PKCS5PasswordToUTF8Bytes(password)
                try {
                    val generator = PKCS5S2ParametersGenerator(SHA256Digest())
                    generator.init(bytes, salt, iterations)
                    (generator.generateDerivedParameters(256) as KeyParameter).key
                } finally { bytes.fill(0) }
            }
            else -> error("Unsupported envelope KDF")
        }
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        doFinal(data)
    }

    // RFC 5869, extract then expand a single 32-byte SHA-256 block for these domains.
    private fun messageKey(mek: ByteArray, salt: ByteArray, domain: String): ByteArray {
        require(mek.size == 32 && salt.size == 16)
        val prk = hmac(salt, mek)
        return try { hmac(prk, domain.toByteArray(Charsets.UTF_8) + byteArrayOf(1)) }
        finally { prk.fill(0) }
    }

    private fun gcm(mode: Int, key: ByteArray, iv: ByteArray, aad: String, input: ByteArray): ByteArray {
        require(key.size == 32 && iv.size == 12)
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            updateAAD(aad.toByteArray(Charsets.UTF_8))
            doFinal(input)
        }
    }

    fun envelope(password: CharArray, username: String, mek: ByteArray): JSONObject {
        require(mek.size == 32)
        val kdf = JSONObject().put("algo", "argon2id").put("salt", encoded(randomBytes(16)))
            .put("m", 65536).put("t", 3).put("p", 1)
        val iv = randomBytes(12)
        val kek = derive(password, kdf)
        val wrapped = try { gcm(Cipher.ENCRYPT_MODE, kek, iv, "$KEY|$username", mek) }
        finally { kek.fill(0) }
        return JSONObject().put("version", 1).put("kdf", kdf)
            .put("wrap", JSONObject().put("algo", AES_GCM).put("iv", encoded(iv)).put("ciphertext", encoded(wrapped)))
            .put("createdAt", System.currentTimeMillis())
    }

    fun unwrap(password: CharArray, username: String, envelope: JSONObject): ByteArray {
        require(envelope.getInt("version") == 1)
        val wrap = envelope.getJSONObject("wrap")
        require(wrap.getString("algo") == AES_GCM)
        val ciphertext = decoded(wrap.getString("ciphertext"))
        require(ciphertext.size == 48)
        val kek = derive(password, envelope.getJSONObject("kdf"))
        return try {
            gcm(Cipher.DECRYPT_MODE, kek, decoded(wrap.getString("iv")), "$KEY|$username", ciphertext)
        } finally { kek.fill(0) }
    }

    fun encryptText(mek: ByteArray, id: String, owner: String, plain: ByteArray): JSONObject {
        val salt = randomBytes(16)
        val iv = randomBytes(12)
        val aad = "$MESSAGE|$id|$owner"
        val key = messageKey(mek, salt, MESSAGE)
        val ciphertext = try { gcm(Cipher.ENCRYPT_MODE, key, iv, aad, plain) } finally { key.fill(0) }
        return JSONObject().put("alg", AES_GCM).put("salt", encoded(salt)).put("iv", encoded(iv))
            .put("aad", aad).put("ciphertext", encoded(ciphertext))
    }

    fun decryptText(mek: ByteArray, id: String, owner: String, enc: JSONObject): ByteArray {
        val aad = "$MESSAGE|$id|$owner"
        require(enc.getString("alg") == AES_GCM && enc.getString("aad") == aad)
        val key = messageKey(mek, decoded(enc.getString("salt")), MESSAGE)
        return try { gcm(Cipher.DECRYPT_MODE, key, decoded(enc.getString("iv")), aad, decoded(enc.getString("ciphertext"))) }
        finally { key.fill(0) }
    }

    fun encryptVoice(mek: ByteArray, id: String, owner: String, plain: ByteArray): ByteArray {
        require(plain.isNotEmpty() && plain.size <= 10 * 1024 * 1024 - 52)
        val salt = randomBytes(16)
        val iv = randomBytes(12)
        val key = messageKey(mek, salt, VOICE)
        val ciphertext = try { gcm(Cipher.ENCRYPT_MODE, key, iv, "$VOICE|$id|$owner", plain) } finally { key.fill(0) }
        return voiceHeader + salt + iv + ciphertext
    }

    fun decryptVoice(mek: ByteArray, id: String, owner: String, container: ByteArray): ByteArray {
        require(container.size in 52..10 * 1024 * 1024 && container.copyOfRange(0, 8).contentEquals(voiceHeader))
        val key = messageKey(mek, container.copyOfRange(8, 24), VOICE)
        return try {
            gcm(Cipher.DECRYPT_MODE, key, container.copyOfRange(24, 36), "$VOICE|$id|$owner", container.copyOfRange(36, container.size))
        } finally { key.fill(0) }
    }
}
