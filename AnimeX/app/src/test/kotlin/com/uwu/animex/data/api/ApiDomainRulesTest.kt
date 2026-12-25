package com.uwu.animex.data.api

import com.uwu.animex.core.network.ApiException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiDomainRulesTest {
    @Test
    fun normalizesSchemeHostAndBasePath() {
        assertEquals("https://api.example.test/", ApiDomainConfig.normalize("http://api.example.test///"))
        assertEquals("https://api.example.test/v2/", ApiDomainConfig.normalize("http://api.example.test/v2/"))
        assertEquals("https://api.example.test/", ApiDomainConfig.normalize(" //api.example.test/ "))
    }

    @Test
    fun rejectsQueryFragmentsAndInvalidDomains() {
        assertThrows(ApiException.Config::class.java) {
            ApiDomainConfig.normalize("https://api.example.test/path?token=secret")
        }
        assertThrows(ApiException.Config::class.java) {
            ApiDomainConfig.normalize("https://api.example.test/path#fragment")
        }
        assertThrows(ApiException.Config::class.java) {
            ApiDomainConfig.normalize("https://user:pass@api.example.test/")
        }
        assertThrows(ApiException.Config::class.java) {
            ApiDomainConfig.normalize("ftp://api.example.test/")
        }
    }

    @Test
    fun selectsOtherDomainOnlyForRetryableFailures() {
        assertEquals(
            "https://alpha.example.test/",
            ApiDomainPolicy.fallbackDomain(
                currentDomain = "https://main.example.test/",
                mainDomain = "https://main.example.test/",
                alphaDomain = "https://alpha.example.test/",
                failure = ApiException.Unreachable(),
            ),
        )
        assertEquals(
            "https://main.example.test/",
            ApiDomainPolicy.fallbackDomain(
                currentDomain = "https://alpha.example.test/",
                mainDomain = "https://main.example.test/",
                alphaDomain = "https://alpha.example.test/",
                failure = ApiException.Http(503),
            ),
        )
        assertNull(
            ApiDomainPolicy.fallbackDomain(
                currentDomain = "https://main.example.test/",
                mainDomain = "https://main.example.test/",
                alphaDomain = "https://alpha.example.test/",
                failure = ApiException.Http(404),
            ),
        )
        assertNull(
            ApiDomainPolicy.fallbackDomain(
                currentDomain = "https://main.example.test/",
                mainDomain = "https://main.example.test/",
                alphaDomain = "",
                failure = ApiException.Timeout(),
            ),
        )
    }

    @Test
    fun restoresMainDomainOnlyAfterCooldown() {
        assertEquals(
            "https://alpha.example.test/",
            ApiDomainPolicy.restoreMainDomain(
                currentDomain = "https://alpha.example.test/",
                mainDomain = "https://main.example.test/",
                alphaDomain = "https://alpha.example.test/",
                fallbackAt = 1_000,
                now = 10_999,
                retryAfterMs = 10_000,
            ),
        )
        assertEquals(
            "https://main.example.test/",
            ApiDomainPolicy.restoreMainDomain(
                currentDomain = "https://alpha.example.test/",
                mainDomain = "https://main.example.test/",
                alphaDomain = "https://alpha.example.test/",
                fallbackAt = 1_000,
                now = 11_000,
                retryAfterMs = 10_000,
            ),
        )
    }

    @Test
    fun resolvesPrimaryAndFallbackOrderBySelectedChannel() {
        assertEquals(
            "https://api.example.test/" to "https://alpha.example.test/",
            ApiDomainPolicy.resolveOrder(
                channel = ApiDomainChannel.STANDARD,
                standardDomain = "https://api.example.test/",
                alphaDomain = "https://alpha.example.test/",
            ),
        )
        assertEquals(
            "https://alpha.example.test/" to "https://api.example.test/",
            ApiDomainPolicy.resolveOrder(
                channel = ApiDomainChannel.ALPHA,
                standardDomain = "https://api.example.test/",
                alphaDomain = "https://alpha.example.test/",
            ),
        )
        assertEquals(
            "https://alpha.example.test/" to "",
            ApiDomainPolicy.resolveOrder(
                channel = ApiDomainChannel.STANDARD,
                standardDomain = null,
                alphaDomain = "https://alpha.example.test/",
            ),
        )
        assertEquals(
            ApiDomainChannel.STANDARD,
            ApiDomainChannel.fromPref(null),
        )
        assertEquals(
            ApiDomainChannel.ALPHA,
            ApiDomainChannel.fromPref("alpha"),
        )
    }

    @Test
    fun treatsOnlyConnectivityAndServerErrorsAsDomainDown() {
        assertEquals(true, ApiDomainPolicy.isDomainDown(ApiException.Unreachable()))
        assertEquals(true, ApiDomainPolicy.isDomainDown(ApiException.Timeout()))
        assertEquals(true, ApiDomainPolicy.isDomainDown(ApiException.Tls()))
        assertEquals(true, ApiDomainPolicy.isDomainDown(ApiException.Http(503)))
        assertEquals(false, ApiDomainPolicy.isDomainDown(ApiException.Http(404)))
        assertEquals(false, ApiDomainPolicy.isDomainDown(ApiException.Remote("x")))
        assertEquals(false, ApiDomainPolicy.isDomainDown(ApiException.Offline()))
    }

    @Test
    fun identifiesPublicNoAuthPaths() {
        assertTrue(ApiAuthPolicy.isPublicNoAuthPath("data/setup/data"))
        assertTrue(ApiAuthPolicy.isPublicNoAuthPath("/3/2/apk/setup?apk_ver=5.3.1"))
        assertTrue(ApiAuthPolicy.isPublicNoAuthPath("/maintenance"))
        assertFalse(ApiAuthPolicy.isPublicNoAuthPath("3/2/home/list"))
        assertFalse(ApiAuthPolicy.isPublicNoAuthPath("3/2/user/profile"))
    }

    @Test
    fun decidesSelective401RetryByAuthErrorCode() {
        assertEquals(
            AuthRetryAction.REFRESH_GUEST,
            ApiAuthPolicy.decide401Retry(
                authErrorCode = ApiAuthPolicy.CODE_GUEST_TOKEN_REQUIRED,
                hasBearer = true,
                hasRefreshToken = true,
                canUseGuest = true,
            ),
        )
        assertEquals(
            AuthRetryAction.REFRESH_GUEST,
            ApiAuthPolicy.decide401Retry(
                authErrorCode = ApiAuthPolicy.CODE_INVALID_GUEST_TOKEN,
                hasBearer = true,
                hasRefreshToken = true,
                canUseGuest = true,
            ),
        )
        assertEquals(
            AuthRetryAction.REFRESH_ACCESS,
            ApiAuthPolicy.decide401Retry(
                authErrorCode = ApiAuthPolicy.CODE_INVALID_ACCESS_TOKEN,
                hasBearer = true,
                hasRefreshToken = true,
                canUseGuest = true,
            ),
        )
        assertEquals(
            AuthRetryAction.NONE,
            ApiAuthPolicy.decide401Retry(
                authErrorCode = ApiAuthPolicy.CODE_AUTH_REQUIRED,
                hasBearer = false,
                hasRefreshToken = false,
                canUseGuest = true,
            ),
        )
        assertEquals(
            AuthRetryAction.REFRESH_BOTH,
            ApiAuthPolicy.decide401Retry(
                authErrorCode = null,
                hasBearer = true,
                hasRefreshToken = true,
                canUseGuest = true,
            ),
        )
    }

    @Test
    fun clearsSessionOnlyOnInvalidRefreshTokenNotTransient403() {
        assertTrue(
            ApiAuthPolicy.shouldClearSessionOnRefreshFailure(
                httpStatus = 401,
                errorCode = ApiAuthPolicy.CODE_INVALID_REFRESH_TOKEN,
                errorMessage = "Refresh token invalid",
            ),
        )
        assertFalse(
            ApiAuthPolicy.shouldClearSessionOnRefreshFailure(
                httpStatus = 403,
                errorCode = null,
                errorMessage = "Forbidden",
            ),
        )
        assertFalse(
            ApiAuthPolicy.shouldClearSessionOnRefreshFailure(
                httpStatus = 401,
                errorCode = ApiAuthPolicy.CODE_INVALID_GUEST_TOKEN,
                errorMessage = "Guest token invalid",
            ),
        )
        assertTrue(
            ApiAuthPolicy.shouldClearSessionOnRefreshFailure(
                httpStatus = 401,
                errorCode = null,
                errorMessage = null,
            ),
        )
    }

    @Test
    fun suggestsAlphaDomainForStandardChannelErrorsExceptUnauthenticatedPrivate401() {
        assertTrue(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.STANDARD,
                httpStatus = 404,
            ),
        )
        assertTrue(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.STANDARD,
                httpStatus = 403,
            ),
        )
        assertTrue(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.STANDARD,
                httpStatus = 502,
            ),
        )
        assertTrue(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.STANDARD,
                httpStatus = 401,
                authErrorCode = ApiAuthPolicy.CODE_GUEST_TOKEN_REQUIRED,
                isPrivateEndpoint = false,
                isLoggedIn = false,
            ),
        )
        assertTrue(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.STANDARD,
                httpStatus = 401,
                isPrivateEndpoint = true,
                isLoggedIn = true,
            ),
        )
        assertFalse(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.STANDARD,
                httpStatus = 401,
                authErrorCode = ApiAuthPolicy.CODE_AUTH_REQUIRED,
                isPrivateEndpoint = true,
                isLoggedIn = false,
            ),
        )
        assertFalse(
            ApiAuthPolicy.needsAlphaDomainHint(
                channel = ApiDomainChannel.ALPHA,
                httpStatus = 404,
            ),
        )
    }

    @Test
    fun extractsErrorCodeFromTopLevelAndNestedData() {
        assertEquals(
            ApiAuthPolicy.CODE_INVALID_ACCESS_TOKEN,
            ApiAuthPolicy.extractErrorCode("""{"code":"invalid_access_token","message":"expired"}"""),
        )
        assertEquals(
            ApiAuthPolicy.CODE_INVALID_GUEST_TOKEN,
            ApiAuthPolicy.extractErrorCode("""{"status":401,"data":{"code":"INVALID_GUEST_TOKEN"}}"""),
        )
        assertNull(ApiAuthPolicy.extractErrorCode("not-json"))
        assertNull(ApiAuthPolicy.extractErrorCode(null))
    }

    @Test
    fun parsesRetryAfterSecondsWithSafeUpperBound() {
        assertEquals(30_000L, ApiAuthPolicy.parseRetryAfterMs("30"))
        assertEquals(300_000L, ApiAuthPolicy.parseRetryAfterMs("9999", maxMs = 300_000L))
        assertEquals(0L, ApiAuthPolicy.parseRetryAfterMs("0"))
        assertEquals(0L, ApiAuthPolicy.parseRetryAfterMs("-5"))
        assertEquals(0L, ApiAuthPolicy.parseRetryAfterMs("Wed, 21 Oct 2026 07:28:00 GMT"))
        assertEquals(0L, ApiAuthPolicy.parseRetryAfterMs(null))
    }
}
