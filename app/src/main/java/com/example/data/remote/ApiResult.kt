package com.example.data.remote

sealed class ApiResult<out T> {
    data class Success<out T>(val data: T, val statusCode: Int = 200) : ApiResult<T>()
    data class HttpError(val statusCode: Int, val errorCode: String) : ApiResult<Nothing>()
    data class NetworkError(val exception: Throwable) : ApiResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this !is Success

    fun getOrNull(): T? = (this as? Success)?.data

    fun getOrThrow(): T = when (this) {
        is Success -> data
        is HttpError -> throw IllegalStateException("HTTP $statusCode: $errorCode")
        is NetworkError -> throw exception
    }
}
