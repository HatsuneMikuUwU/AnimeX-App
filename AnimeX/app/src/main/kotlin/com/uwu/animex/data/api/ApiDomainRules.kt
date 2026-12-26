package com.uwu.animex.data.api

import com.google.gson.JsonParser
import com.uwu.animex.R
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.UrlSecurity
import com.uwu.animex.data.local.AppStrings
import kotlinx.coroutines.CancellationException

object ApiDomainConfig {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        val candidate = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
        val schemeEnd = candidate.indexOf("://")
        if (schemeEnd <= 0 || candidate.substring(0, schemeEnd).lowercase() !in setOf("http", "https")) {
            throw ApiException.Config(AppStrings.get(R.string.str_invalid_api_domain_use_a_valid))
        }

        val afterScheme = candidate.substring(schemeEnd + 3)
        val authority = afterScheme.substringBefore('/')
        if ('@' in authority) {
            throw ApiException.Config(AppStrings.get(R.string.str_invalid_api_domain_use_a_valid))
        }
        if (afterScheme.any { it.isWhitespace() || it == '\\' }) {
            throw ApiException.Config(AppStrings.get(R.string.str_invalid_api_domain_use_a_valid))
        }
        if ('?' in afterScheme || '#' in afterScheme) {
            throw ApiException.Config(AppStrings.get(R.string.str_api_domain_must_not_contain_a))
        }

        val secured = UrlSecurity.secureOrNull(candidate)
            ?: throw ApiException.Config(AppStrings.get(R.string.str_invalid_api_domain_use_a_valid))
        return secured.trimEnd('/') + "/"
    }
}

enum class ApiDomainChannel(
    val prefValue: String,
) {
    STANDARD("standard"),
    ALPHA("alpha"),
    ;

    companion object {
        fun fromPref(value: String?): ApiDomainChannel =
            entries.firstOrNull { it.prefValue.equals(value, ignoreCase = true) } ?: STANDARD
    }
}

object ApiDomainPolicy {
    fun resolveOrder(
        channel: ApiDomainChannel,
        standardDomain: String?,
        alphaDomain: String?,
    ): Pair<String, String> {
        val cleanStandard = standardDomain?.takeIf { it.isNotBlank() }
        val cleanAlpha = alphaDomain?.takeIf { it.isNotBlank() }
        val primary =
            when (channel) {
                ApiDomainChannel.STANDARD -> cleanStandard ?: cleanAlpha
                ApiDomainChannel.ALPHA -> cleanAlpha ?: cleanStandard
            }.orEmpty()
        val secondary =
            when (channel) {
                ApiDomainChannel.STANDARD -> cleanAlpha
                ApiDomainChannel.ALPHA -> cleanStandard
            }?.takeIf { it != primary }.orEmpty()
        return primary to secondary
    }

    fun fallbackDomain(
        currentDomain: String,
        mainDomain: String,
        alphaDomain: String,
        failure: Throwable,
    ): String? {
        if (!isDomainDown(failure)) return null
        val alternative = if (currentDomain == alphaDomain) mainDomain else alphaDomain
        return alternative.takeIf { it.isNotBlank() && it != currentDomain }
    }

    fun restoreMainDomain(
        currentDomain: String,
        mainDomain: String,
        alphaDomain: String,
        fallbackAt: Long,
        now: Long,
        retryAfterMs: Long,
    ): String =
        if (
            currentDomain.isNotBlank() &&
            currentDomain == alphaDomain &&
            mainDomain.isNotBlank() &&
            currentDomain != mainDomain &&
            now - fallbackAt >= retryAfterMs
        ) {
            mainDomain
        } else {
            currentDomain
        }

    fun isDomainDown(failure: Throwable): Boolean =
        when (failure) {
            is ApiException.Unreachable, is ApiException.Timeout, is ApiException.Tls -> true
            is ApiException.Http -> failure.code >= 500
            is CancellationException -> false
            else -> false
        }
}

enum class AuthRetryAction {
    NONE,
    REFRESH_GUEST,
    REFRESH_ACCESS,
    REFRESH_BOTH,
}

object ApiAuthPolicy {
    const val HEADER_AUTH_ERROR = "X-Auth-Error"
    const val CODE_GUEST_TOKEN_REQUIRED = "GUEST_TOKEN_REQUIRED"
    const val CODE_INVALID_GUEST_TOKEN = "INVALID_GUEST_TOKEN"
    const val CODE_INVALID_ACCESS_TOKEN = "INVALID_ACCESS_TOKEN"
    const val CODE_INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN"
    const val CODE_AUTH_REQUIRED = "AUTH_REQUIRED"

    private val PUBLIC_NO_AUTH_PATHS =
        setOf(
            "data/setup/data",
            "data/apk/update",
            "data/apk/update_community",
            "3/2/apk/setup",
            "bad",
            "maintenance",
        )

    private val REFRESH_LOGOUT_KEYWORDS =
        listOf(
            "refresh_token",
            "refresh token",
            "sesi tidak valid",
            "invalid session",
            "invalid token",
            "kedaluwarsa",
            "expired",
            "revoked",
            "unauthorized",
        )

    fun isPublicNoAuthPath(path: String): Boolean {
        val normalized = path
            .trim()
            .substringBefore('?')
            .trimStart('/')
            .trimEnd('/')
        return normalized in PUBLIC_NO_AUTH_PATHS
    }

    fun resolveAuthErrorCode(
        headerCode: String?,
        bodyCode: String?,
    ): String? =
        headerCode?.trim()?.takeIf { it.isNotEmpty() }
            ?: bodyCode?.trim()?.takeIf { it.isNotEmpty() }

    fun extractErrorCode(rawJson: String?): String? {
        val text = rawJson?.trim().orEmpty()
        if (text.isEmpty()) return null
        return runCatching {
            val root = JsonParser.parseString(text).takeIf { it.isJsonObject }?.asJsonObject ?: return@runCatching null
            root
                .get("code")
                ?.takeIf { it.isJsonPrimitive }
                ?.asString
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: root
                    .get("data")
                    ?.takeIf { it.isJsonObject }
                    ?.asJsonObject
                    ?.get("code")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun parseRetryAfterMs(
        headerValue: String?,
        maxMs: Long = 300_000L,
    ): Long? {
        val seconds = headerValue?.trim()?.toLongOrNull() ?: return null
        if (seconds <= 0L) return null
        return (seconds * 1_000L).coerceAtMost(maxMs)
    }

    fun decide401Retry(
        authErrorCode: String?,
        hasBearer: Boolean,
        hasRefreshToken: Boolean,
        canUseGuest: Boolean,
    ): AuthRetryAction {
        val code = authErrorCode?.trim().orEmpty()
        return when {
            code.equals(CODE_GUEST_TOKEN_REQUIRED, ignoreCase = true) ||
                code.equals(CODE_INVALID_GUEST_TOKEN, ignoreCase = true) ->
                if (canUseGuest) AuthRetryAction.REFRESH_GUEST else AuthRetryAction.NONE
            code.equals(CODE_INVALID_ACCESS_TOKEN, ignoreCase = true) ->
                if (hasBearer && hasRefreshToken) AuthRetryAction.REFRESH_ACCESS else AuthRetryAction.NONE
            code.equals(CODE_AUTH_REQUIRED, ignoreCase = true) -> AuthRetryAction.NONE
            hasBearer && hasRefreshToken && canUseGuest -> AuthRetryAction.REFRESH_BOTH
            hasBearer && hasRefreshToken -> AuthRetryAction.REFRESH_ACCESS
            canUseGuest -> AuthRetryAction.REFRESH_GUEST
            else -> AuthRetryAction.NONE
        }
    }

    private val ALPHA_HINT_STATUSES = setOf(403, 404, 405, 410)

    fun needsAlphaDomainHint(
        channel: ApiDomainChannel,
        httpStatus: Int,
        authErrorCode: String? = null,
        isPrivateEndpoint: Boolean = false,
        isLoggedIn: Boolean = false,
    ): Boolean {
        if (channel == ApiDomainChannel.ALPHA) return false
        if (httpStatus in ALPHA_HINT_STATUSES || httpStatus in 500..599) return true
        if (httpStatus != 401) return false
        val code = authErrorCode?.trim().orEmpty()
        if (code.equals(CODE_GUEST_TOKEN_REQUIRED, ignoreCase = true) ||
            code.equals(CODE_INVALID_GUEST_TOKEN, ignoreCase = true)
        ) {
            return true
        }
        if (code.equals(CODE_AUTH_REQUIRED, ignoreCase = true) && isPrivateEndpoint && !isLoggedIn) {
            return false
        }
        return !isPrivateEndpoint || isLoggedIn
    }

    fun shouldClearSessionOnRefreshFailure(
        httpStatus: Int?,
        errorCode: String?,
        errorMessage: String?,
    ): Boolean {
        val code = errorCode?.trim().orEmpty()
        if (code.equals(CODE_INVALID_REFRESH_TOKEN, ignoreCase = true)) return true
        if (httpStatus == 401) return code.isEmpty()
        if (httpStatus == 403) return false
        val msg = errorMessage?.trim().orEmpty()
        return msg.isNotEmpty() && REFRESH_LOGOUT_KEYWORDS.any { msg.contains(it, ignoreCase = true) }
    }
}
