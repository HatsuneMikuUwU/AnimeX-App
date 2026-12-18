package com.uwu.animex.core.network

import com.google.gson.JsonParseException
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.sync.HttpException
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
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
        val requiresAlphaDomain: Boolean = false,
    ) : ApiException("HTTP $code")

    class Parse(
        cause: Throwable? = null,
    ) : ApiException("Parse error", cause)

    class Remote(
        message: String,
        val requiresAlphaDomain: Boolean = false,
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
        this is SocketTimeoutException || this is InterruptedIOException -> ApiException.Timeout(this)
        this is SSLException -> ApiException.Tls(this)
        else -> ApiException.Unreachable(this)
    }

fun Throwable.toUserMessage(): String =
    when (this) {
        is ApiException.Offline -> AppStrings.get(R.string.str_you_re_offline_please_check_your)
        is ApiException.Timeout -> AppStrings.get(R.string.str_connection_timeout_slow)
        is ApiException.Unreachable -> AppStrings.get(R.string.str_cannot_connect_to_server_please_try)
        is ApiException.Blocked -> AppStrings.get(R.string.str_this_server_only_supports_insecure_http)
        is ApiException.Tls -> AppStrings.get(R.string.str_server_security_certificate_error_connection_can)
        is ApiException.Parse -> AppStrings.get(R.string.str_invalid_data_from_server_please_try)
        is ApiException.Http -> httpMessage(code).withAlphaDomainHint(requiresAlphaDomain)
        is HttpException -> httpMessage(code)
        is ApiException.Remote ->
            (message ?: AppStrings.get(R.string.str_server_returned_error))
                .withAlphaDomainHint(requiresAlphaDomain)
        is ApiException.Config -> message ?: AppStrings.get(R.string.str_app_configuration_is_incomplete)
        is JsonParseException -> AppStrings.get(R.string.str_invalid_data_from_server_please_try)
        is IOException -> AppStrings.get(R.string.str_network_error_please_try_again)
        else -> message?.takeIf { it.isNotBlank() } ?: AppStrings.get(R.string.str_oops_something_went_wrong)
    }

private fun String.withAlphaDomainHint(show: Boolean): String =
    if (show) "$this\n${AppStrings.get(R.string.str_alpha_domain_required_hint)}" else this

private fun httpMessage(code: Int): String =
    when {
        code == 401 -> AppStrings.get(R.string.str_auth_required_401)
        code == 403 -> AppStrings.get(R.string.str_access_denied_403)
        code == 404 -> AppStrings.get(R.string.str_data_not_found_404)
        code == 429 -> AppStrings.get(R.string.str_server_is_very_busy_please_try)
        code in 500..599 -> AppStrings.get(R.string.fmt_server_error_http, code)
        else -> AppStrings.get(R.string.fmt_server_rejected_http, code)
    }

inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
