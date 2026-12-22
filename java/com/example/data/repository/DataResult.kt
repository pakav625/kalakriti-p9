package com.example.data.repository

/**
 * Typed error model for the centralized Kalakruti data-access layer.
 * Keeps UI and ViewModel logic decoupled from HTTP codes or database drivers.
 */
sealed class DataError(
    val userMessage: String,
    val cause: Throwable? = null,
    val httpStatusCode: Int? = null,
    val serverErrorCode: String? = null
) {
    fun formatCodeLabel(): String = buildList {
        if (httpStatusCode != null) add("HTTP $httpStatusCode")
        if (!serverErrorCode.isNullOrBlank()) add(serverErrorCode)
    }.joinToString(" • ")

    class Unauthorized(
        message: String = "Your session has expired. Please sign in again.",
        cause: Throwable? = null,
        httpStatusCode: Int? = 401,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class Forbidden(
        message: String = "You do not have permission to perform this action.",
        cause: Throwable? = null,
        httpStatusCode: Int? = 403,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class NotFound(
        message: String = "The requested record could not be found.",
        cause: Throwable? = null,
        httpStatusCode: Int? = 404,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class Validation(
        message: String,
        cause: Throwable? = null,
        httpStatusCode: Int? = 400,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class Conflict(
        message: String = "This record conflicts with an existing item.",
        cause: Throwable? = null,
        httpStatusCode: Int? = 409,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class Network(
        message: String = "Network unavailable. Please check your internet connection.",
        cause: Throwable? = null,
        httpStatusCode: Int? = null,
        serverErrorCode: String? = "NETWORK"
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class Server(
        message: String = "Could not complete request on server. Please try again.",
        cause: Throwable? = null,
        httpStatusCode: Int? = null,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)

    class Unknown(
        message: String = "Something went wrong. Please try again.",
        cause: Throwable? = null,
        httpStatusCode: Int? = null,
        serverErrorCode: String? = null
    ) : DataError(message, cause, httpStatusCode, serverErrorCode)
}

sealed interface DataResult<out T> {
    data class Success<T>(val data: T) : DataResult<T>
    data class Error(val error: DataError) : DataResult<Nothing>

    val isSuccess: Boolean get() = this is Success
    val isError: Boolean get() = this is Error

    fun getOrNull(): T? = (this as? Success)?.data
    fun errorOrNull(): DataError? = (this as? Error)?.error

    fun onSuccess(action: (T) -> Unit): DataResult<T> {
        if (this is Success) action(data)
        return this
    }

    fun onError(action: (DataError) -> Unit): DataResult<T> {
        if (this is Error) action(error)
        return this
    }

    fun <R> map(transform: (T) -> R): DataResult<R> = when (this) {
        is Success -> Success(transform(data))
        is Error -> this
    }
}
