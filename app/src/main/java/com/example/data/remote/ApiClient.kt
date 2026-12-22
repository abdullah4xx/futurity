package com.example.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiClient(
    private var publicBaseUrl: String = DEFAULT_PUBLIC_URL,
    private var privateBaseUrl: String = DEFAULT_PRIVATE_URL
) {
    companion object {
        const val DEFAULT_PUBLIC_URL = "https://futurity.abdullah684u.workers.dev"
        const val DEFAULT_PRIVATE_URL = "https://futurity-private.abdullah684u.workers.dev"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun updateBaseUrls(publicUrl: String?, privateUrl: String?) {
        if (!publicUrl.isNullOrBlank()) {
            this.publicBaseUrl = publicUrl.trimEnd('/')
        }
        if (!privateUrl.isNullOrBlank()) {
            this.privateBaseUrl = privateUrl.trimEnd('/')
        }
    }

    fun getPublicBaseUrl(): String = publicBaseUrl
    fun getPrivateBaseUrl(): String = privateBaseUrl

    fun executeJson(
        url: String,
        method: String,
        jsonBody: String? = null,
        token: String? = null
    ): ApiResult<String> {
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "futurity-android/1.0")

        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        when (method.uppercase()) {
            "GET" -> requestBuilder.get()
            "DELETE" -> requestBuilder.delete()
            "POST" -> {
                val body = (jsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE)
                requestBuilder.post(body)
            }
            "PUT" -> {
                val body = (jsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE)
                requestBuilder.put(body)
            }
            "PATCH" -> {
                val body = (jsonBody ?: "{}").toRequestBody(JSON_MEDIA_TYPE)
                requestBuilder.patch(body)
            }
            else -> throw IllegalArgumentException("Unsupported HTTP method: $method")
        }

        return try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    ApiResult.Success(bodyString, response.code)
                } else {
                    val errorCode = parseErrorCode(bodyString, response.code)
                    ApiResult.HttpError(response.code, errorCode)
                }
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    private fun parseErrorCode(bodyString: String, httpCode: Int): String {
        return try {
            val json = JSONObject(bodyString)
            json.optString("error", "http_$httpCode")
        } catch (_: Exception) {
            "http_$httpCode"
        }
    }
}
