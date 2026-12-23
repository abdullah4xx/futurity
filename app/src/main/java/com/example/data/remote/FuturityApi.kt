package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

internal class ApiFailure(val status: Int, val code: String, val retryAfterSeconds: Long?) : IOException("HTTP $status: $code")

internal class FuturityApi {
    companion object {
        const val PUBLIC_BASE = "https://futurity.abdullah684u.workers.dev"
        private const val PRIVATE_HOST = "futurity-private.abdullah684u.workers.dev"
        private val jsonType = "application/json; charset=utf-8".toMediaType()
        private val binaryType = "application/octet-stream".toMediaType()
        // The methods OkHttp will not send without a body.
        private val BODY_METHODS = setOf("POST", "PUT", "PATCH")
    }

    private val client = OkHttpClient.Builder()
        .followRedirects(false).followSslRedirects(false).callTimeout(40, TimeUnit.SECONDS).build()

    fun trustedPrivateBase(raw: String): String {
        val url = raw.toHttpUrl()
        require(url.scheme == "https" && url.port == 443 && url.host == PRIVATE_HOST &&
            url.encodedPath == "/" && url.username.isEmpty() && url.password.isEmpty() &&
            url.query == null && url.fragment == null)
        return url.toString().trimEnd('/')
    }

    suspend fun json(base: String, path: String, method: String = "GET", token: String? = null,
                     body: JSONObject? = null): JSONObject = JSONObject(
        call(base, path, method, token, jsonRequestBody(method, body), emptyMap(), 4 * 1024 * 1024)
            .toString(Charsets.UTF_8)
    )

    /**
     * The body for a JSON call. OkHttp refuses to build a POST, PUT or PATCH with no body at all
     * ("method POST must have a request body"), so a write with nothing to say sends `{}` instead of
     * failing on the device before the request leaves it. Reads and DELETEs stay bodyless.
     */
    internal fun jsonRequestBody(method: String, body: JSONObject?): RequestBody? {
        val payload = body ?: if (method.uppercase(Locale.ROOT) in BODY_METHODS) JSONObject() else return null
        return payload.toString().toRequestBody(jsonType)
    }

    suspend fun uploadVoice(base: String, path: String, token: String, meta: String, voice: ByteArray): JSONObject =
        JSONObject(call(base, path, "PUT", token, voice.toRequestBody(binaryType),
            mapOf("X-FutureMe-Meta" to meta), 512 * 1024).toString(Charsets.UTF_8))

    suspend fun downloadVoice(base: String, path: String, token: String): ByteArray =
        call(base, path, "GET", token, null, emptyMap(), 10 * 1024 * 1024)

    /** Unauthenticated GET probe for /health and /config against an HTTPS server base URL. */
    suspend fun probePublicJson(base: String, path: String): JSONObject = withContext(Dispatchers.IO) {
        val clean = base.trim().trimEnd('/').toHttpUrl()
        require(clean.scheme == "https" && clean.username.isEmpty() && clean.password.isEmpty())
        require(path.startsWith('/') && !path.startsWith("//"))
        val request = Request.Builder()
            .url(clean.toString().trimEnd('/') + path)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.source()
            if (payload != null && payload.request(64 * 1024L + 1)) throw IOException("Oversized response")
            val bytes = payload?.readByteArray() ?: ByteArray(0)
            if (!response.isSuccessful) {
                throw ApiFailure(response.code, "probe_failed", null)
            }
            JSONObject(bytes.toString(Charsets.UTF_8))
        }
    }

    private suspend fun call(base: String, path: String, method: String, token: String?, body: RequestBody?,
                             headers: Map<String, String>, maxBytes: Int): ByteArray = withContext(Dispatchers.IO) {
        val root = if (base == PUBLIC_BASE) base else trustedPrivateBase(base)
        require(path.startsWith('/') && !path.startsWith("//"))
        val request = Request.Builder().url(root + path).method(method, body).apply {
            if (token != null) header("Authorization", "Bearer $token")
            headers.forEach { (name, value) -> header(name, value) }
        }.build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.source()
            val limit = if (response.isSuccessful) maxBytes else 64 * 1024
            if (payload != null && payload.request(limit.toLong() + 1)) throw IOException("Oversized response")
            val bytes = payload?.readByteArray() ?: ByteArray(0)
            if (!response.isSuccessful) {
                val candidate = runCatching { JSONObject(bytes.toString(Charsets.UTF_8)).optString("error") }.getOrDefault("")
                val code = candidate.takeIf { it.matches(Regex("[a-z0-9_]{1,48}")) } ?: "request_failed"
                throw ApiFailure(response.code, code, response.header("Retry-After")?.toLongOrNull())
            }
            bytes
        }
    }
}
