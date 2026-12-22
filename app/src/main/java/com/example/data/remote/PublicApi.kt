package com.example.data.remote

import org.json.JSONObject

class PublicApi(private val apiClient: ApiClient) {

    fun login(username: String, password: String, platform: String = "app"): ApiResult<LoginResponseDto> {
        val json = JSONObject().apply {
            put("username", username.trim())
            put("password", password)
            put("platform", platform)
        }
        val url = "${apiClient.getPublicBaseUrl()}/auth/login"
        val rawResult = apiClient.executeJson(url, "POST", json.toString())

        return when (rawResult) {
            is ApiResult.Success -> {
                try {
                    val root = JSONObject(rawResult.data)
                    val userObj = root.getJSONObject("user")
                    val userDto = UserDto(
                        id = userObj.getString("id"),
                        username = userObj.getString("username"),
                        displayName = userObj.optString("displayName", userObj.getString("username")),
                        createdAt = userObj.optLong("createdAt", System.currentTimeMillis())
                    )
                    val token = root.getString("token")
                    val keysObj = root.optJSONObject("keys")
                    val keysDto = if (keysObj != null) {
                        KeysDto(
                            version = keysObj.optInt("version", 1),
                            envelope = keysObj.optJSONObject("envelope")?.toString().orEmpty()
                        )
                    } else null

                    val sessionObj = root.optJSONObject("session")
                    val sessionDto = SessionDto(
                        createdAt = sessionObj?.optLong("createdAt") ?: System.currentTimeMillis(),
                        expiresAt = sessionObj?.optLong("expiresAt") ?: (System.currentTimeMillis() + 30L * 86400000L),
                        platform = sessionObj?.optString("platform", "app") ?: "app"
                    )

                    ApiResult.Success(LoginResponseDto(userDto, token, keysDto, sessionDto), rawResult.statusCode)
                } catch (e: Exception) {
                    ApiResult.NetworkError(e)
                }
            }
            is ApiResult.HttpError -> ApiResult.HttpError(rawResult.statusCode, rawResult.errorCode)
            is ApiResult.NetworkError -> ApiResult.NetworkError(rawResult.exception)
        }
    }

    fun me(token: String): ApiResult<LoginResponseDto> {
        val url = "${apiClient.getPublicBaseUrl()}/auth/me"
        val rawResult = apiClient.executeJson(url, "GET", token = token)

        return when (rawResult) {
            is ApiResult.Success -> {
                try {
                    val root = JSONObject(rawResult.data)
                    val userObj = root.getJSONObject("user")
                    val userDto = UserDto(
                        id = userObj.getString("id"),
                        username = userObj.getString("username"),
                        displayName = userObj.optString("displayName", userObj.getString("username")),
                        createdAt = userObj.optLong("createdAt", System.currentTimeMillis())
                    )
                    val keysObj = root.optJSONObject("keys")
                    val keysDto = if (keysObj != null) {
                        KeysDto(
                            version = keysObj.optInt("version", 1),
                            envelope = keysObj.optJSONObject("envelope")?.toString().orEmpty()
                        )
                    } else null

                    val sessionObj = root.optJSONObject("session")
                    val sessionDto = SessionDto(
                        createdAt = sessionObj?.optLong("createdAt") ?: System.currentTimeMillis(),
                        expiresAt = sessionObj?.optLong("expiresAt") ?: (System.currentTimeMillis() + 30L * 86400000L),
                        platform = sessionObj?.optString("platform", "app") ?: "app"
                    )

                    ApiResult.Success(LoginResponseDto(userDto, token, keysDto, sessionDto), rawResult.statusCode)
                } catch (e: Exception) {
                    ApiResult.NetworkError(e)
                }
            }
            is ApiResult.HttpError -> ApiResult.HttpError(rawResult.statusCode, rawResult.errorCode)
            is ApiResult.NetworkError -> ApiResult.NetworkError(rawResult.exception)
        }
    }

    fun logout(token: String, all: Boolean = false): ApiResult<Boolean> {
        val json = JSONObject().apply {
            put("all", all)
        }
        val url = "${apiClient.getPublicBaseUrl()}/auth/logout"
        val rawResult = apiClient.executeJson(url, "POST", json.toString(), token = token)
        return when (rawResult) {
            is ApiResult.Success -> ApiResult.Success(true)
            is ApiResult.HttpError -> ApiResult.HttpError(rawResult.statusCode, rawResult.errorCode)
            is ApiResult.NetworkError -> ApiResult.NetworkError(rawResult.exception)
        }
    }

    fun config(): ApiResult<ConfigDto> {
        val url = "${apiClient.getPublicBaseUrl()}/config"
        val rawResult = apiClient.executeJson(url, "GET")
        return when (rawResult) {
            is ApiResult.Success -> {
                try {
                    val root = JSONObject(rawResult.data)
                    val dto = ConfigDto(
                        privateBaseUrl = root.getString("privateBaseUrl"),
                        minAppVersion = root.optString("minAppVersion", "1.0.0")
                    )
                    apiClient.updateBaseUrls(null, dto.privateBaseUrl)
                    ApiResult.Success(dto)
                } catch (e: Exception) {
                    ApiResult.NetworkError(e)
                }
            }
            is ApiResult.HttpError -> ApiResult.HttpError(rawResult.statusCode, rawResult.errorCode)
            is ApiResult.NetworkError -> ApiResult.NetworkError(rawResult.exception)
        }
    }

    fun putKeys(token: String, currentPassword: String, keyEnvelopeJson: String): ApiResult<Boolean> {
        val json = JSONObject().apply {
            put("current", currentPassword)
            put("keyEnvelope", JSONObject(keyEnvelopeJson))
        }
        val url = "${apiClient.getPublicBaseUrl()}/auth/keys"
        val rawResult = apiClient.executeJson(url, "PUT", json.toString(), token = token)
        return when (rawResult) {
            is ApiResult.Success -> ApiResult.Success(true)
            is ApiResult.HttpError -> ApiResult.HttpError(rawResult.statusCode, rawResult.errorCode)
            is ApiResult.NetworkError -> ApiResult.NetworkError(rawResult.exception)
        }
    }
}
