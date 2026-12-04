package com.uwu.animex.core.network

import com.google.gson.JsonParseException
import com.uwu.animex.sync.HttpException
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException
import javax.net.ssl.SSLException

sealed class ApiException(
    message: String,
    cause: Throwable? = null,
) : IOException(message, cause) {
    class Offline(
        cause: Throwable? = null,
    ) : ApiException("Offline", cause)

    class Timeout(
        cause: Throwable? = null,
    ) : ApiException("Timeout", cause)

    class Unreachable(
        cause: Throwable? = null,
    ) : ApiException("Unreachable", cause)

    class Blocked(
        cause: Throwable? = null,
    ) : ApiException("Cleartext blocked", cause)

    class Tls(
        cause: Throwable? = null,
    ) : ApiException("TLS error", cause)

    class Http(
        val code: Int,
    ) : ApiException("HTTP $code")

    class Parse(
        cause: Throwable? = null,
    ) : ApiException("Parse error", cause)

    class Remote(
        message: String,
    ) : ApiException(message)

    class Config(
        message: String,
    ) : ApiException(message)
}

fun IOException.toApiException(): ApiException =
    when {
        this is ApiException -> this
        this is UnknownServiceException -> ApiException.Blocked(this)
        !ConnectivityMonitor.isOnline() -> ApiException.Offline(this)
        this is SocketTimeoutException -> ApiException.Timeout(this)
        this is SSLException -> ApiException.Tls(this)
        this is UnknownHostException || this is ConnectException -> ApiException.Unreachable(this)
        else -> ApiException.Unreachable(this)
    }

fun Throwable.toUserMessage(): String =
    when (this) {
        is ApiException.Offline -> "You are offline. Check your internet connection."
        is ApiException.Timeout -> "The connection is slow, the server took too long."
        is ApiException.Unreachable -> "Could not reach the server. Try again in a moment."
        is ApiException.Blocked -> "This server only supports HTTP (not secure), so it is blocked."
        is ApiException.Tls -> "The server certificate is invalid, connection cancelled."
        is ApiException.Parse -> "The data from the server is malformed, try again later."
        is ApiException.Http -> httpMessage(code)
        is HttpException -> httpMessage(code)
        is ApiException.Remote -> message ?: "The server returned an error."
        is ApiException.Config -> message ?: "The app configuration is incomplete."
        is JsonParseException -> "The data from the server is malformed, try again later."
        is IOException -> "Network problem, try again."
        else -> message?.takeIf { it.isNotBlank() } ?: "Something went wrong"
    }

private fun httpMessage(code: Int): String =
    when {
        code == 404 -> "The data was not found (404)."
        code == 429 -> "The server is very busy, try again in a moment."
        code in 500..599 -> "The server is having problems (HTTP $code)."
        else -> "The server rejected the request (HTTP $code)."
    }

inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
