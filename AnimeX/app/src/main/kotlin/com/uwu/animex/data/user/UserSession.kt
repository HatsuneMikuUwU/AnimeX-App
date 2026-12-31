package com.uwu.animex.data.user

import android.content.Context
import android.content.SharedPreferences
import android.webkit.CookieManager
import android.webkit.WebStorage
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.uwu.animex.core.security.SecureStore
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserProfile(
    @SerializedName("id") val id: String? = null,
    @SerializedName("username") val username: String? = null,
    @SerializedName("email") val email: String? = null,
    @SerializedName("image") val image: String? = null,
    @SerializedName("key_client") val keyClient: String? = null,
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("refresh_token") val refreshToken: String? = null,
    @SerializedName("token_expires_at") val tokenExpiresAt: Long = 0L,
    @SerializedName("token_refresh_at") val tokenRefreshAt: Long = 0L,
    @SerializedName("refresh_token_expires_at") val refreshTokenExpiresAt: Long = 0L,
    @SerializedName("views") val views: Long? = null,
    @SerializedName("likes") val likes: Long? = null,
    @SerializedName("contribs") val contribs: Long? = null,
    @SerializedName("money_coin") val moneyCoin: Long? = null,
    @SerializedName("money_gem") val moneyGem: Long? = null,
    @SerializedName("date_join") val dateJoin: String? = null,
    @SerializedName("data_rank_battle") val rankBattle: Int = 0,
    @SerializedName("flag_movie") val shareFavorites: Boolean = false,
    @SerializedName("default_account") val isDefaultAccount: Boolean = false,
) {
    val isAuthenticated: Boolean
        get() = !accessToken.isNullOrBlank()
}

object UserSession {
    private val gson = Gson()
    private var prefs: SharedPreferences? = null

    private val _user = MutableStateFlow<UserProfile?>(null)
    val user: StateFlow<UserProfile?> = _user.asStateFlow()

    private val _loggedIn = MutableStateFlow(false)
    val loggedIn: StateFlow<Boolean> = _loggedIn.asStateFlow()

    fun isLoggedIn(): Boolean = _loggedIn.value

    fun userId(): String? = _user.value?.id?.takeIf { it.isNotBlank() }

    fun keyClient(): String? = _user.value?.keyClient?.takeIf { it.isNotBlank() }

    fun accessToken(): String? = _user.value?.accessToken?.takeIf { it.isNotBlank() }

    fun refreshToken(): String? = _user.value?.refreshToken?.takeIf { it.isNotBlank() }

    fun needsTokenRefresh(nowMs: Long = System.currentTimeMillis()): Boolean {
        val current = _user.value ?: return false
        if (current.accessToken.isNullOrBlank() || current.refreshToken.isNullOrBlank()) return false
        val threshold =
            when {
                current.tokenRefreshAt > 0L -> current.tokenRefreshAt
                current.tokenExpiresAt > 0L -> current.tokenExpiresAt - 60_000L
                else -> return false
            }
        return nowMs >= threshold
    }

    fun isRefreshTokenExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = _user.value?.refreshTokenExpiresAt ?: 0L
        return exp > 0L && nowMs >= exp
    }

    @Synchronized
    fun updateTokens(
        accessToken: String,
        refreshToken: String? = null,
        expiresAtMs: Long = 0L,
        refreshAtMs: Long = 0L,
        refreshExpiresAtMs: Long = 0L,
    ) {
        val cur = _user.value ?: return
        save(
            cur.copy(
                accessToken = accessToken,
                refreshToken = refreshToken?.takeIf { it.isNotBlank() } ?: cur.refreshToken,
                tokenExpiresAt = if (expiresAtMs > 0L) expiresAtMs else cur.tokenExpiresAt,
                tokenRefreshAt = if (refreshAtMs > 0L) refreshAtMs else cur.tokenRefreshAt,
                refreshTokenExpiresAt = if (refreshExpiresAtMs > 0L) refreshExpiresAtMs else cur.refreshTokenExpiresAt,
            ),
        )
    }

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PrefKeys.UserSession.FILE, Context.MODE_PRIVATE)
        prefs = p
        val raw = p.getString(PrefKeys.UserSession.USER, null)
        val saved =
            runCatching {
                gson.fromJson(SecureStore.decrypt(raw), UserProfile::class.java)
            }.getOrNull()
        if (saved != null && saved.isAuthenticated) {
            _user.value = saved
            _loggedIn.value = true
            if (raw != null && !SecureStore.isEncrypted(raw)) {
                SecureStore.encrypt(raw)?.let {
                    p.edit().putString(PrefKeys.UserSession.USER, it).apply()
                }
            }
        } else {
            _user.value = null
            _loggedIn.value = false
        }
    }

    @Synchronized
    fun save(profile: UserProfile) {
        _user.value = profile
        _loggedIn.value = profile.isAuthenticated
        SecureStore.encrypt(gson.toJson(profile))?.let {
            prefs?.edit()?.putString(PrefKeys.UserSession.USER, it)?.apply()
        }
    }

    @Synchronized
    fun update(block: (UserProfile) -> UserProfile) {
        val cur = _user.value ?: return
        save(block(cur))
    }

    @Synchronized
    fun clear() {
        _user.value = null
        _loggedIn.value = false
        prefs?.edit()?.remove(PrefKeys.UserSession.USER)?.apply()
        clearWebViewSession()
    }

    fun clearWebViewSession() {
        val _ = runCatching {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
        }
        val _ = runCatching { WebStorage.getInstance().deleteAllData() }
    }
}
