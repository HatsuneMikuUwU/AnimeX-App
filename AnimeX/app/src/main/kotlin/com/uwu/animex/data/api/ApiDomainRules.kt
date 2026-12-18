package com.uwu.animex.data.api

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
