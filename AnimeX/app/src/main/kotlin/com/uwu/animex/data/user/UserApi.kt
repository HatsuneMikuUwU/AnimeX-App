package com.uwu.animex.data.user

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.uwu.animex.R
import com.uwu.animex.core.network.ApiException
import com.uwu.animex.core.network.NetworkModule
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toApiException
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

object UserApi {
    const val APK_VER = "5.2.2"

    private val gson = Gson()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val textMedia = "text/plain".toMediaType()
    private val http get() = NetworkModule.apiClient

    private suspend fun domain(): String {
        if (Api.activeDomain.isBlank()) Api.ensureReady()
        val d = Api.activeDomain.trimEnd('/')
        if (d.isBlank()) throw ApiException.Config(AppStrings.get(R.string.str_api_domain_is_not_ready_yet))
        return "$d/"
    }

    private fun JsonObject.str(name: String): String? =
        get(name)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    private fun dataOf(obj: JsonObject?): JsonObject? = obj?.get("data")?.takeIf { it.isJsonObject }?.asJsonObject

    private fun messageOf(obj: JsonObject?): String? = obj?.str("message") ?: dataOf(obj)?.str("message")

    private fun authParams(): Map<String, String> {
        val id = UserSession.userId() ?: return emptyMap()
        val key = UserSession.keyClient() ?: return emptyMap()
        return mapOf("id_user" to id, "key_client" to key, "apk_ver" to APK_VER)
    }

    private suspend fun request(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        form: Map<String, String>? = null,
        jsonBody: Any? = null,
        multipartForm: Boolean = false,
        authed: Boolean = false,
    ): JsonObject =
        withContext(Dispatchers.IO) {
            val creds = if (authed) authParams() else emptyMap()
            val readOnly = method == "GET" || method == "DELETE"
            val finalQuery = if (readOnly) query + creds else query
            val finalForm =
                when {
                    readOnly -> form
                    creds.isNotEmpty() -> form.orEmpty() + creds
                    else -> form
                }

            val body =
                when {
                    jsonBody != null -> gson.toJson(jsonBody).toRequestBody(jsonMedia)
                    multipartForm ->
                        MultipartBody
                            .Builder()
                            .setType(MultipartBody.FORM)
                            .apply {
                                finalForm.orEmpty().forEach { (k, v) ->
                                    addFormDataPart(k, null, v.toRequestBody(textMedia))
                                }
                            }.build()
                    finalForm != null ->
                        FormBody.Builder().apply { finalForm.forEach { (k, v) -> add(k, v) } }.build()
                    method == "POST" || method == "PUT" ->
                        ByteArray(0).toRequestBody(null)
                    else -> null
                }

            fun build(domain: String): Request {
                val url =
                    (domain.trimEnd('/') + "/" + path.trimStart('/'))
                        .toHttpUrl()
                        .newBuilder()
                        .apply { finalQuery.forEach { (k, v) -> addQueryParameter(k, v) } }
                        .build()
                return Request
                    .Builder()
                    .url(url)
                    .method(method, body)
                    .build()
            }

            suspend fun send(domain: String): JsonObject {
                val call = http.newCall(build(domain))
                val handle = currentCoroutineContext().job.invokeOnCompletion { call.cancel() }
                return try {
                    call.execute().use { r ->
                        val text = r.body.string()
                        val obj =
                            runCatching {
                                JsonParser.parseString(text).takeIf { it.isJsonObject }?.asJsonObject
                            }.getOrNull()
                        val errEl = obj?.get("error")
                        val flagged =
                            errEl != null &&
                                errEl.isJsonPrimitive &&
                                (
                                    (errEl.asJsonPrimitive.isBoolean && errEl.asBoolean) ||
                                        errEl.asString.equals("true", ignoreCase = true) ||
                                        errEl.asString == "1"
                                )
                        val message = messageOf(obj)
                        when {
                            !r.isSuccessful && message == null -> throw ApiException.Http(r.code)
                            !r.isSuccessful || flagged -> throw ApiException.Remote(message ?: "API error")
                        }
                        obj ?: throw ApiException.Parse()
                    }
                } catch (e: ApiException) {
                    throw e
                } catch (e: IOException) {
                    throw e.toApiException()
                } finally {
                    handle.dispose()
                }
            }

            val current = domain()
            if (readOnly) Api.withFallback { send(it) } else send(current)
        }

    private fun avatarOf(user: JsonObject): String? {
        val image = user.str("image")
        val name = user.str("image_name")
        return when {
            name != null && image != null -> if (image.endsWith("/")) image + name else "$image/$name"
            image != null && !image.endsWith("/") -> image
            else -> user.str("image_masukotto")
        }
    }

    private suspend fun fetchProfile(
        id: String,
        key: String,
    ): UserProfile {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.USER_PROFILE),
                query = mapOf("id_user" to id, "key_client" to key, "apk_ver" to APK_VER),
            )
        val user =
            dataOf(root)?.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
                ?: throw ApiException.Remote(AppStrings.get(R.string.str_profile_not_found))
        return UserProfile(
            id = user.str("id") ?: id,
            username = user.str("username"),
            email = user.str("email"),
            image = avatarOf(user),
            keyClient = key,
            money = user.str("money_gem")?.toLongOrNull(),
            coin = user.str("money_coin")?.toLongOrNull(),
        )
    }

    private suspend fun sessionFrom(
        root: JsonObject,
        fallbackMessage: String,
    ): UserProfile {
        val user = dataOf(root)?.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
        val id = user?.str("id")
        val key = user?.str("key_client")
        if (id == null || key == null) {
            throw ApiException.Remote(messageOf(root) ?: fallbackMessage)
        }
        return runSuspendCatching { fetchProfile(id, key) }
            .getOrElse { UserProfile(id = id, keyClient = key) }
    }

    suspend fun login(
        usernameOrEmail: String,
        password: String,
    ): UserProfile {
        val root =
            request(
                "POST",
                NativeCore.path(NativeCore.AUTH_LOGIN),
                form = mapOf("username_or_email" to usernameOrEmail, "password" to password),
            )
        return sessionFrom(root, AppStrings.get(R.string.str_invalid_login_credentials))
    }

    data class Discussion(
        @com.google.gson.annotations.SerializedName("id") val id: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "user_id",
            alternate = ["id_user"],
        ) val userId: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "username",
            alternate = ["user_name"],
        ) val username: String? =
            null,
        @com.google.gson.annotations.SerializedName("image") val image: String? = null,
        @com.google.gson.annotations.SerializedName("text") val text: String? = null,
        @com.google.gson.annotations.SerializedName("message") val message: String? = null,
        @com.google.gson.annotations.SerializedName("content") val content: String? = null,
        @com.google.gson.annotations.SerializedName("created_at") val createdAt: String? = null,
        @com.google.gson.annotations.SerializedName(
            value = "time",
            alternate = ["key_time"],
        ) val time: String? = null,
        @com.google.gson.annotations.SerializedName("time_updated") val timeUpdated: String? = null,
        @com.google.gson.annotations.SerializedName("type") val type: String? = null,
        @com.google.gson.annotations.SerializedName("pro") val pro: String? = null,
        @com.google.gson.annotations.SerializedName("rank") val rank: String? = null,
        @com.google.gson.annotations.SerializedName("like") val likeCount: String? = null,
        @com.google.gson.annotations.SerializedName("dislike") val dislikeCount: String? = null,
        @com.google.gson.annotations.SerializedName("replay") val replyCount: String? = null,
        @com.google.gson.annotations.SerializedName("is_like") val reaction: String? = null,
    ) {
        fun body(): String = text ?: message ?: content ?: ""
    }

    suspend fun discussionList(
        movieId: String,
        page: Int = 1,
    ): List<Discussion> {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.DISCUSSION_LIST),
                query =
                    mapOf(
                        "id_movie" to movieId,
                        "page" to page.toString(),
                    ),
                authed = UserSession.isLoggedIn(),
            )
        return parseList(root, Discussion::class.java)
    }

    suspend fun discussionPost(
        movieId: String,
        text: String,
    ): Discussion {
        val root =
            request(
                "POST",
                NativeCore.path(NativeCore.DISCUSSION_POST),
                form = mapOf("text" to text, "id_movie" to movieId),
                multipartForm = true,
                authed = true,
            )
        val data = dataOf(root) ?: root
        return gson.fromJson(data, Discussion::class.java)
    }

    suspend fun discussionDelete(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.DISCUSSION_DELETE),
            form = mapOf("id_movie_discussion" to id),
            authed = true,
        )
    }

    suspend fun discussionEdit(
        movieId: String,
        id: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.DISCUSSION_EDIT),
            form = mapOf("text" to text, "id_movie_discussion" to id, "id_movie" to movieId),
            authed = true,
        )
    }

    suspend fun discussionReport(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.DISCUSSION_REPORT),
            form = mapOf("id_discussion" to id),
            authed = true,
        )
    }

    suspend fun episodeCommentList(
        episodeId: String,
        page: Int = 0,
        sort: String = "new",
    ): List<Discussion> {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.COMMENT_LIST),
                query =
                    mapOf(
                        "id_episode" to episodeId,
                        "page" to page.toString(),
                        "sort" to sort,
                    ),
                authed = UserSession.isLoggedIn(),
            )
        return parseList(root, Discussion::class.java)
    }

    suspend fun episodeCommentPost(
        episodeId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_POST),
            form = mapOf("text" to text, "id_episode" to episodeId),
            multipartForm = true,
            authed = true,
        )
    }

    suspend fun episodeCommentDelete(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_DELETE),
            form = mapOf("id_comment" to id),
            authed = true,
        )
    }

    suspend fun episodeCommentEdit(
        episodeId: String,
        id: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_EDIT),
            form = mapOf("text" to text, "id_comment" to id, "id_episode" to episodeId),
            authed = true,
        )
    }

    suspend fun episodeCommentReport(id: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_REPORT),
            form = mapOf("id_comment" to id),
            authed = true,
        )
    }

    suspend fun cuplixView(clipId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_VIEW),
            form = mapOf("id_fyp" to clipId),
            authed = UserSession.isLoggedIn(),
        )
    }

    suspend fun cuplixLike(
        clipId: String,
        liked: Boolean,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_LIKE),
            form = mapOf("id_fyp" to clipId, "action" to if (liked) "Y" else "N"),
            authed = true,
        )
    }

    suspend fun cuplixCommentList(clipId: String): List<Discussion> {
        val root =
            request(
                "GET",
                NativeCore.path(NativeCore.FYP_COMMENT_LIST),
                query = mapOf("id_fyp" to clipId),
                authed = UserSession.isLoggedIn(),
            )
        return parseList(root, Discussion::class.java)
    }

    suspend fun cuplixCommentPost(
        clipId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_POST),
            form = mapOf("id_fyp" to clipId, "comment" to text),
            authed = true,
        )
    }

    suspend fun cuplixCommentEdit(
        clipId: String,
        commentId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_EDIT),
            form =
                mapOf(
                    "id_fyp" to clipId,
                    "id_fyp_comment" to commentId,
                    "comment" to text,
                ),
            authed = true,
        )
    }

    suspend fun cuplixCommentDelete(commentId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_DELETE),
            form = mapOf("id_fyp_comment" to commentId),
            authed = true,
        )
    }

    suspend fun cuplixCommentReport(commentId: String) {
        request(
            "POST",
            NativeCore.path(NativeCore.FYP_COMMENT_REPORT),
            form = mapOf("id_comment" to commentId),
            authed = true,
        )
    }

    suspend fun episodeCommentAction(
        commentId: String,
        type: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.COMMENT_ACTION),
            form = mapOf("id_comment" to commentId, "type" to type),
            authed = true,
        )
    }

    suspend fun episodeCommentReplies(
        commentId: String,
        page: Int = 1,
        sort: String = "new",
    ): List<Discussion> {
        val root = request(
            "GET",
            NativeCore.path(NativeCore.REPLY_LIST),
            query = mapOf("id_comment" to commentId, "page" to page.toString(), "sort" to sort),
            authed = UserSession.isLoggedIn(),
        )
        return parseList(root, Discussion::class.java)
    }

    suspend fun episodeCommentReply(
        commentId: String,
        text: String,
    ) {
        request(
            "POST",
            NativeCore.path(NativeCore.REPLY_POST),
            form = mapOf("id_comment" to commentId, "text" to text),
            multipartForm = true,
            authed = true,
        )
    }

    private fun <T> parseList(
        root: JsonObject,
        clazz: Class<T>,
    ): List<T> = parseUserApiList(gson, root, clazz)
}

internal fun <T> parseUserApiList(
    gson: Gson,
    root: JsonObject,
    clazz: Class<T>,
): List<T> {
    fun JsonObject.safeArray(key: String) = get(key)?.takeIf { it.isJsonArray }?.asJsonArray

    val data = root.get("data")
    val arr =
        when {
            data == null || data.isJsonNull -> null
            data.isJsonArray -> data.asJsonArray
            data.isJsonObject -> {
                val o = data.asJsonObject
                o.safeArray("list")
                    ?: o.safeArray("data")
                    ?: o.safeArray("items")
                    ?: o.safeArray("discussion")
                    ?: o.safeArray("movie_discussion")
                    ?: o.safeArray("comment")
                    ?: o.safeArray("comment_replay")
            }
            else -> null
        } ?: root.safeArray("list")
    if (arr == null) return emptyList()
    val type = TypeToken.getParameterized(List::class.java, clazz).type
    return runCatching { gson.fromJson<List<T>>(arr, type) }.getOrNull().orEmpty()
}
