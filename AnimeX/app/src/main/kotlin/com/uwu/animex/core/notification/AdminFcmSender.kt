package com.uwu.animex.core.notification

import android.content.Context
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.uwu.animex.BuildConfig
import com.uwu.animex.core.network.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class AdminNotifyType(
    val fcmType: String,
    val topic: String,
) {
    DEV_ANNOUNCEMENT("dev_announcement", FcmTopics.DEV_ANNOUNCEMENT),
    APP_UPDATE_STABLE("app_update", FcmTopics.APP_STABLE),
    APP_UPDATE_DEV("app_update", FcmTopics.APP_DEV),
}

data class AdminServiceAccount(
    val projectId: String,
    val clientEmail: String,
    val privateKey: String,
    val tokenUri: String,
)

data class AdminFcmConfig(
    val projectId: String = "",
    val serviceAccountJson: String = "",
    val clientEmail: String = "",
) {
    val isConfigured: Boolean
        get() = projectId.isNotBlank() && serviceAccountJson.isNotBlank() && clientEmail.isNotBlank()
}

data class AdminNotifyPayload(
    val type: AdminNotifyType,
    val title: String = "",
    val body: String = "",
    val url: String = "",
    val version: String = "",
)

object AdminFcmSender {
    private const val PREFS_NAME = "animex_admin_fcm"
    private const val KEY_PROJECT_ID = "project_id"
    private const val KEY_SA_JSON = "service_account_json"
    private const val KEY_CLIENT_EMAIL = "client_email"
    private const val FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging"
    private const val VAULT_PREFIX = "v1"
    private const val PBKDF2_ITERATIONS = 120_000
    private const val AES_KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasEmbeddedVault(): Boolean = BuildConfig.ADMIN_FCM_VAULT.isNotBlank()

    fun loadConfig(context: Context): AdminFcmConfig {
        val p = prefs(context)
        return AdminFcmConfig(
            projectId = p.getString(KEY_PROJECT_ID, "").orEmpty(),
            serviceAccountJson = p.getString(KEY_SA_JSON, "").orEmpty(),
            clientEmail = p.getString(KEY_CLIENT_EMAIL, "").orEmpty(),
        )
    }

    fun isConfigured(context: Context): Boolean = loadConfig(context).isConfigured

    suspend fun unlockVault(
        context: Context,
        code: String,
    ): Result<AdminFcmConfig> =
        withContext(Dispatchers.Default) {
            runCatching {
                val trimmedCode = code.trim()
                if (trimmedCode.isEmpty()) {
                    throw IllegalArgumentException("Kode akses wajib diisi")
                }
                val vault = BuildConfig.ADMIN_FCM_VAULT.trim()
                if (vault.isEmpty()) {
                    throw IllegalStateException("Vault kredensial belum ditanam pada build ini")
                }
                val parts = vault.split(":")
                if (parts.size != 4 || parts[0] != VAULT_PREFIX) {
                    throw IllegalStateException("Format vault tidak dikenali")
                }
                val salt = Base64.decode(parts[1], Base64.DEFAULT)
                val iv = Base64.decode(parts[2], Base64.DEFAULT)
                val cipherBytes = Base64.decode(parts[3], Base64.DEFAULT)

                val keySpec = PBEKeySpec(trimmedCode.toCharArray(), salt, PBKDF2_ITERATIONS, AES_KEY_BITS)
                val keyBytes =
                    try {
                        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(keySpec).encoded
                    } finally {
                        keySpec.clearPassword()
                    }
                val secretKey = SecretKeySpec(keyBytes, "AES")
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

                val plain =
                    try {
                        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
                    } catch (_: AEADBadTagException) {
                        throw IllegalArgumentException("Kode akses salah")
                    }
                val splitIdx = plain.indexOf('\n')
                if (splitIdx <= 0) {
                    throw IllegalStateException("Isi vault rusak")
                }
                val projectId = plain.substring(0, splitIdx).trim()
                val saJson = plain.substring(splitIdx + 1).trim()
                saveServiceAccount(context, saJson, projectId).getOrThrow()
            }
        }

    fun saveServiceAccount(
        context: Context,
        rawJsonOrBase64: String,
        projectIdOverride: String = "",
    ): Result<AdminFcmConfig> {
        val parsed = parseServiceAccount(rawJsonOrBase64).getOrElse { return Result.failure(it) }
        val resolvedProject = projectIdOverride.trim().ifEmpty { parsed.projectId }
        if (resolvedProject.isBlank()) {
            return Result.failure(IllegalArgumentException("project_id tidak ditemukan di JSON"))
        }
        runCatching { decodePrivateKey(parsed.privateKey) }.onFailure {
            return Result.failure(IllegalArgumentException("private_key tidak valid: ${it.message}"))
        }
        val normalized = normalizeJson(rawJsonOrBase64)
        prefs(context)
            .edit()
            .putString(KEY_PROJECT_ID, resolvedProject)
            .putString(KEY_SA_JSON, normalized)
            .putString(KEY_CLIENT_EMAIL, parsed.clientEmail)
            .apply()
        return Result.success(
            AdminFcmConfig(
                projectId = resolvedProject,
                serviceAccountJson = normalized,
                clientEmail = parsed.clientEmail,
            ),
        )
    }

    fun updateProjectId(
        context: Context,
        projectId: String,
    ) {
        prefs(context).edit().putString(KEY_PROJECT_ID, projectId.trim()).apply()
    }

    fun clearConfig(context: Context) {
        prefs(context).edit().clear().apply()
    }

    fun lock(context: Context) {
        clearConfig(context)
    }

    fun parseServiceAccount(rawJsonOrBase64: String): Result<AdminServiceAccount> =
        runCatching {
            val jsonStr = normalizeJson(rawJsonOrBase64)
            val obj =
                gson.fromJson(jsonStr, JsonObject::class.java)
                    ?: throw IllegalArgumentException("Format JSON tidak valid")
            val clientEmail = obj.stringField("client_email")
            val privateKey = obj.stringField("private_key")
            val tokenUri = obj.stringField("token_uri")
            val projectId = obj.optionalString("project_id")
            AdminServiceAccount(
                projectId = projectId,
                clientEmail = clientEmail,
                privateKey = privateKey,
                tokenUri = tokenUri,
            )
        }

    suspend fun send(
        context: Context,
        payload: AdminNotifyPayload,
        projectIdOverride: String = "",
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cfg = loadConfig(context)
                if (cfg.serviceAccountJson.isBlank()) {
                    throw IllegalStateException("Akses admin masih terkunci")
                }
                val sa = parseServiceAccount(cfg.serviceAccountJson).getOrThrow()
                val projectId =
                    projectIdOverride
                        .trim()
                        .ifEmpty { cfg.projectId.trim() }
                        .ifEmpty { sa.projectId.trim() }
                if (projectId.isBlank()) {
                    throw IllegalStateException("Project ID Firebase belum diisi")
                }

                val data = buildDataMap(payload)
                val accessToken = fetchAccessToken(sa)
                val messageBody =
                    mapOf(
                        "message" to
                            mapOf(
                                "topic" to payload.type.topic,
                                "data" to data,
                                "android" to mapOf("priority" to "high"),
                            ),
                    )
                val url = "https://fcm.googleapis.com/v1/projects/$projectId/messages:send"
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .header("Authorization", "Bearer $accessToken")
                        .post(gson.toJson(messageBody).toRequestBody(jsonMedia))
                        .build()

                NetworkModule.client.newCall(request).execute().use { resp ->
                    val respText = resp.body.string()
                    if (!resp.isSuccessful) {
                        val errMsg = extractFcmError(respText) ?: "HTTP ${resp.code}"
                        throw IllegalStateException("FCM gagal (${resp.code}): $errMsg")
                    }
                    val respObj = runCatching { gson.fromJson(respText, JsonObject::class.java) }.getOrNull()
                    respObj?.optionalString("name").orEmpty().ifBlank { payload.type.topic }
                }
            }
        }

    private fun buildDataMap(payload: AdminNotifyPayload): Map<String, String> =
        when (payload.type) {
            AdminNotifyType.DEV_ANNOUNCEMENT -> {
                val body = payload.body.trim()
                if (body.isEmpty()) throw IllegalArgumentException("Isi pesan wajib diisi")
                buildMap {
                    put("type", payload.type.fcmType)
                    val title = payload.title.trim()
                    if (title.isNotEmpty()) put("title", title)
                    put("body", body)
                    val url = payload.url.trim()
                    if (url.isNotEmpty()) {
                        if (!url.startsWith("https://", ignoreCase = true) &&
                            !url.startsWith("http://", ignoreCase = true)
                        ) {
                            throw IllegalArgumentException("URL harus diawali https:// atau http://")
                        }
                        put("url", url)
                    }
                }
            }
            AdminNotifyType.APP_UPDATE_STABLE,
            AdminNotifyType.APP_UPDATE_DEV,
            -> {
                val version = payload.version
                    .trim()
                    .removePrefix("v")
                    .removePrefix("V")
                if (version.isEmpty()) throw IllegalArgumentException("Versi aplikasi wajib diisi")
                mapOf(
                    "type" to payload.type.fcmType,
                    "version" to version,
                )
            }
        }

    private fun fetchAccessToken(sa: AdminServiceAccount): String {
        val now = System.currentTimeMillis() / 1000L
        val header = b64Url(gson.toJson(mapOf("alg" to "RS256", "typ" to "JWT")).toByteArray(Charsets.UTF_8))
        val claims =
            b64Url(
                gson
                    .toJson(
                        mapOf(
                            "iss" to sa.clientEmail,
                            "sub" to sa.clientEmail,
                            "aud" to sa.tokenUri,
                            "iat" to now,
                            "exp" to (now + 3600L),
                            "scope" to FCM_SCOPE,
                        ),
                    ).toByteArray(Charsets.UTF_8),
            )
        val signingInput = "$header.$claims"
        val privateKey = decodePrivateKey(sa.privateKey)
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(signingInput.toByteArray(Charsets.UTF_8))
        val assertion = "$signingInput.${b64Url(sig.sign())}"

        val form =
            FormBody
                .Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer")
                .add("assertion", assertion)
                .build()
        val req = Request
            .Builder()
            .url(sa.tokenUri)
            .post(form)
            .build()
        NetworkModule.client.newCall(req).execute().use { resp ->
            val text = resp.body.string()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gagal mendapatkan OAuth2 token (HTTP ${resp.code})")
            }
            val obj = gson.fromJson(text, JsonObject::class.java)
            return obj?.optionalString("access_token")?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("access_token tidak ditemukan pada respons OAuth2")
        }
    }

    private fun decodePrivateKey(pem: String): PrivateKey {
        val clean =
            pem
                .replace("\\n", "\n")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replace("\\s+".toRegex(), "")
        val der = Base64.decode(clean, Base64.DEFAULT)
        return KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(der))
    }

    private fun normalizeJson(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return trimmed
        val decoded = String(Base64.decode(trimmed, Base64.DEFAULT), Charsets.UTF_8).trim()
        if (decoded.startsWith("{")) return decoded
        throw IllegalArgumentException("Input bukan JSON maupun Base64 JSON yang valid")
    }

    private fun b64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun JsonObject.stringField(key: String): String =
        optionalString(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Service Account JSON tidak memiliki field '$key'")

    private fun JsonObject.optionalString(key: String): String =
        get(key)
            ?.takeIf { !it.isJsonNull }
            ?.asString
            ?.trim()
            .orEmpty()

    private fun extractFcmError(body: String): String? =
        runCatching {
            val root = gson.fromJson(body, JsonObject::class.java)
            root?.getAsJsonObject("error")?.optionalString("message")?.takeIf { it.isNotBlank() }
        }.getOrNull()
}
