package com.uwu.animex.data.user

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.model.Movie

object AnimeinExtraApi {
    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.num(key: String): Int =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.toIntOrNull()
            ?: runCatching { get(key)?.asInt }.getOrNull()
            ?: 0

    private fun JsonObject.flag(key: String): Boolean {
        val el = get(key) ?: return false
        if (!el.isJsonPrimitive) return false
        val p = el.asJsonPrimitive
        return when {
            p.isBoolean -> p.asBoolean
            p.isNumber -> p.asInt != 0
            else -> p.asString.equals("true", true) || p.asString == "1" || p.asString.equals("Y", true)
        }
    }

    private fun objList(root: JsonObject, vararg keys: String): List<JsonObject> {
        val data = root.get("data")
        val arr =
            when {
                data != null && data.isJsonArray -> data.asJsonArray
                data != null && data.isJsonObject -> {
                    val o = data.asJsonObject
                    keys.firstNotNullOfOrNull { k -> o.get(k)?.takeIf { it.isJsonArray }?.asJsonArray }
                        ?: o.get("list")?.takeIf { it.isJsonArray }?.asJsonArray
                        ?: o.get("data")?.takeIf { it.isJsonArray }?.asJsonArray
                }
                else -> null
            }
                ?: keys.firstNotNullOfOrNull { k -> root.get(k)?.takeIf { it.isJsonArray }?.asJsonArray }
                ?: root.get("list")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: return emptyList()
        return arr.mapNotNull { it.takeIf(JsonElement::isJsonObject)?.asJsonObject }
    }

    // ── 1. Chat, Find User, Unblock, Reply Actions, Contributors ────────

    suspend fun chatList(lowestId: String? = null): List<ChatMessageItem> {
        val q = if (lowestId.isNullOrBlank()) emptyMap() else mapOf("lowest_id" to lowestId)
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.CHAT_DATA),
                query = q,
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "chat", "chats", "messages").map { o ->
            ChatMessageItem(
                id = o.str("id") ?: o.str("id_chat").orEmpty(),
                userId = o.str("id_user") ?: o.str("user_id").orEmpty(),
                username = o.str("username") ?: o.str("name") ?: "User",
                avatar = o.str("image") ?: o.str("avatar"),
                text = o.str("text") ?: o.str("message").orEmpty(),
                date = o.str("date") ?: o.str("created_at").orEmpty(),
                isPro = o.flag("pro") || o.num("data_pro") > 0,
                rankBattle = o.num("data_rank_battle"),
            )
        }
    }

    suspend fun chatSend(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.CHAT_DO),
            form = mapOf("text" to clean),
            multipartForm = true,
            authed = true,
        )
    }

    suspend fun chatEdit(idChat: String, text: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.CHAT_EDIT),
            form = mapOf("id_chat" to idChat, "text" to text.trim()),
            authed = true,
        )
    }

    suspend fun chatDelete(idChat: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.CHAT_DELETE),
            form = mapOf("id_chat" to idChat),
            authed = true,
        )
    }

    suspend fun chatReport(idChat: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.CHAT_REPORT),
            form = mapOf("id_chat" to idChat),
            authed = true,
        )
    }

    suspend fun findUsers(username: String): List<UserSearchResult> {
        val q = username.trim()
        if (q.isEmpty()) return emptyList()
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_FIND),
                query = mapOf("username" to q),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "user", "users").mapNotNull { o ->
            val id = o.str("id") ?: o.str("id_user") ?: return@mapNotNull null
            UserSearchResult(
                id = id,
                username = o.str("username") ?: o.str("name") ?: "User",
                avatar = o.str("image") ?: o.str("avatar"),
                isPro = o.flag("pro") || o.num("data_pro") > 0,
                rankBattle = o.num("data_rank_battle"),
            )
        }
    }

    suspend fun unblockUser(userId: String) {
        val targetId = userId.trim()
        if (targetId.isEmpty()) return
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_REPORT_UN),
            form = mapOf("id_user_report" to targetId),
            authed = true,
        )
    }

    suspend fun replyAction(replyId: String, type: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.REPLY_ACTION),
            form = mapOf("id_comment_replay" to replyId, "type" to type),
            authed = true,
        )
    }

    suspend fun replyEdit(replyId: String, text: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.REPLY_EDIT),
            form = mapOf("id_comment_replay" to replyId, "text" to text.trim()),
            authed = true,
        )
    }

    suspend fun replyDelete(replyId: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.REPLY_DELETE),
            form = mapOf("id_comment_replay" to replyId),
            authed = true,
        )
    }

    suspend fun replyReport(replyId: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.REPLY_REPORT),
            form = mapOf("id_comment_replay" to replyId),
            authed = true,
        )
    }

    suspend fun movieContributors(movieId: String, page: Int = 0): List<UserSearchResult> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MOVIE_CONTRIBUTOR_LIST),
                query = mapOf("id_movie" to movieId, "page" to page.toString()),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "contributor", "contributors", "user").mapNotNull { o ->
            val id = o.str("id_user") ?: o.str("id") ?: return@mapNotNull null
            UserSearchResult(
                id = id,
                username = o.str("username") ?: o.str("name") ?: "Contributor",
                avatar = o.str("image") ?: o.str("avatar"),
                subtitle = o.str("total")?.let { "$it kontribusi" } ?: o.str("role"),
                isPro = o.flag("pro") || o.num("data_pro") > 0,
                rankBattle = o.num("data_rank_battle"),
            )
        }
    }

    // ── 2. Server Notifications, Daily Tasks & Devices ──────────────────

    suspend fun serverNotifications(page: Int = 0): List<ServerNotificationItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_NOTIFICATION_LIST),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        return objList(root, "notification", "notifications").map { o ->
            ServerNotificationItem(
                id = o.str("id") ?: o.str("id_notification").orEmpty(),
                title = o.str("title") ?: o.str("judul") ?: "Notifikasi",
                message = o.str("message") ?: o.str("text") ?: o.str("desc").orEmpty(),
                date = o.str("date") ?: o.str("created_at").orEmpty(),
                claimed = o.flag("is_claim") || o.flag("claimed") || o.flag("is_read"),
            )
        }
    }

    suspend fun claimServerNotification(id: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_NOTIFICATION_CLAIM),
            form = mapOf("id_notification" to id),
            authed = true,
        )
    }

    suspend fun claimAllServerNotifications() {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_NOTIFICATION_CLAIM_ALL),
            form = mapOf("ALL" to "1"),
            authed = true,
        )
    }

    suspend fun dailyTasks(taskCode: String = ""): List<DailyTaskItem> {
        val q = if (taskCode.isBlank()) emptyMap() else mapOf("task_code" to taskCode)
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_TASK_DATA),
                query = q,
                authed = true,
            )
        return objList(root, "task", "tasks").map { o ->
            DailyTaskItem(
                id = o.str("id_task_detail") ?: o.str("id").orEmpty(),
                title = o.str("title") ?: o.str("name") ?: "Misi Harian",
                description = o.str("desc") ?: o.str("description").orEmpty(),
                progress = o.num("progress"),
                target = o.num("target").coerceAtLeast(1),
                completed = o.flag("is_complete") || o.flag("completed") || o.flag("claimed"),
            )
        }
    }

    suspend fun completeDailyTask(idTaskDetail: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_TASK_COMPLETE),
            form = mapOf("id_task_detail" to idTaskDetail),
            authed = true,
        )
    }

    suspend fun userDevices(): List<DeviceSessionItem> {
        val root =
            UserApi.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_AUTH_DEVICE),
                form = emptyMap(),
                authed = true,
            )
        return objList(root, "device", "devices").map { o ->
            DeviceSessionItem(
                id = o.str("id").orEmpty(),
                name = o.str("device") ?: o.str("device_name") ?: o.str("model") ?: "Android",
                lastActive = o.str("last_active") ?: o.str("date") ?: o.str("updated_at").orEmpty(),
                isCurrent = o.flag("is_current") || o.flag("current"),
            )
        }
    }

    suspend fun logoutAllDevices() {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.AUTH_LOGOUT_ALL),
            authed = true,
        )
    }

    // ── 3. Medals, Profile Gallery & Booked Cuplix ──────────────────────

    suspend fun profileMedals(userId: String): List<MedalItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_MEDAL),
                query = mapOf(
                    "id_other" to userId,
                    "id_me" to (UserSession.userId() ?: "0"),
                ),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "medal", "medals").map { o ->
            MedalItem(
                id = o.str("id").orEmpty(),
                name = o.str("name") ?: o.str("title") ?: "Medali",
                description = o.str("desc") ?: o.str("description").orEmpty(),
                image = o.str("image") ?: o.str("icon"),
                unlocked = o.flag("unlocked") || o.flag("has_medal") || !o.str("date").isNullOrBlank(),
            )
        }
    }

    suspend fun calculateMedals() {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_MEDAL_CALCULATE),
            form = emptyMap(),
            authed = true,
        )
    }

    suspend fun profileGallery(userId: String): List<ProfileGalleryItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_GALLERY),
                query = mapOf(
                    "id_other" to userId,
                    "id_me" to (UserSession.userId() ?: "0"),
                ),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "gallery", "poster", "cover").map { o ->
            ProfileGalleryItem(
                id = o.str("id").orEmpty(),
                image = o.str("image") ?: o.str("url").orEmpty(),
                title = o.str("title") ?: o.str("movie_title").orEmpty(),
            )
        }.filter { it.image.isNotBlank() }
    }

    suspend fun cuplixBooked(page: Int = 0): List<CuplixBookedItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_FYP_BOOKED),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        return objList(root, "fyp", "clips").map { o ->
            CuplixBookedItem(
                id = o.str("id_fyp") ?: o.str("id").orEmpty(),
                title = o.str("title") ?: o.str("caption") ?: "Cuplix",
                thumbnail = o.str("thumbnail") ?: o.str("image"),
            )
        }
    }

    suspend fun cuplixDelete(idFyp: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_FYP_DELETE),
            form = mapOf("id_fyp" to idFyp),
            authed = true,
        )
    }

    // ── 4. Episode Report, User Server, Poster Queue & Movie Edit ───────

    suspend fun reportEpisode(episodeId: String, message: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.EPISODE_REPORT),
            form = mapOf("id_episode" to episodeId, "message" to message.trim()),
            authed = true,
        )
    }

    suspend fun useUserServer(episodeServerId: String) {
        UserApi.request(
            method = "GET",
            path = NativeCore.path(NativeCore.STREAM_USE_SERVER_USER),
            query = mapOf("id_episode_server" to episodeServerId),
            authed = UserSession.isLoggedIn(),
        )
    }

    suspend fun posterQueue(movieId: String? = null): List<PosterQueueItem> {
        val q = if (movieId.isNullOrBlank()) emptyMap() else mapOf("id_movie" to movieId)
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MOVIE_POSTER_QUEUE),
                query = q,
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "antrian", "queue", "poster").map { o ->
            PosterQueueItem(
                id = o.str("id").orEmpty(),
                movieTitle = o.str("title") ?: o.str("movie_title") ?: "Poster",
                status = o.str("status") ?: "Menunggu",
                image = o.str("image"),
            )
        }
    }

    suspend fun submitMovieEdit(movieId: String, type: String, value: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.USER_MOVIE_EDIT),
            form = mapOf("id_movie" to movieId, "type" to type, "value" to value.trim()),
            authed = true,
        )
    }

    // ── 5. Manra & Battle / Collections ─────────────────────────────────

    suspend fun manraList(popular: Boolean = false): List<ManraItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_LIST),
                query = mapOf("popular" to if (popular) "1" else "0"),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "manra").map { o ->
            ManraItem(
                id = o.str("id") ?: o.str("id_manra").orEmpty(),
                title = o.str("title") ?: "Manra",
                synopsis = o.str("sinopsis") ?: o.str("synopsis") ?: o.str("desc").orEmpty(),
                cover = o.str("image") ?: o.str("cover"),
                likes = o.num("likes"),
            )
        }
    }

    suspend fun manraChapters(idManra: String): List<ManraChapterItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CHAPTER_LIST),
                query = mapOf("id_manra" to idManra),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "chapter", "chapters").map { o ->
            ManraChapterItem(
                id = o.str("id") ?: o.str("id_manra_chapter").orEmpty(),
                title = o.str("title") ?: "Chapter",
                number = o.str("chapter") ?: o.str("number").orEmpty(),
            )
        }
    }

    suspend fun manraPlayChapter(idChapter: String, lastLineId: String = "0"): ManraPlayState {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_CHAPTER_PLAY),
                query = mapOf("id_manra_chapter" to idChapter, "id_last_line" to lastLineId),
                authed = UserSession.isLoggedIn(),
            )
        val lines = objList(root, "line", "lines").map { o ->
            ManraLineItem(
                id = o.str("id") ?: o.str("id_manra_chapter_line").orEmpty(),
                speaker = o.str("speaker") ?: o.str("npc_name").orEmpty(),
                text = o.str("text") ?: o.str("dialog").orEmpty(),
                choices = objList(o, "choose", "choices").map { c ->
                    ManraChoiceItem(
                        id = c.str("id") ?: c.str("id_manra_chapter_line_choose").orEmpty(),
                        text = c.str("text") ?: c.str("label").orEmpty(),
                    )
                },
            )
        }
        return ManraPlayState(chapterId = idChapter, lines = lines)
    }

    suspend fun manraLike(idManra: String) {
        UserApi.request(
            method = "POST",
            path = NativeCore.path(NativeCore.MANRA_LIKE),
            form = mapOf("id_manra" to idManra),
            authed = true,
        )
    }

    suspend fun battleRanks(): List<BattleRankItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_RANK_LIST),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "rank", "ranks", "user").mapIndexed { idx, o ->
            BattleRankItem(
                rank = o.num("rank").takeIf { it > 0 } ?: (idx + 1),
                userId = o.str("id_user") ?: o.str("id").orEmpty(),
                username = o.str("username") ?: "Player",
                avatar = o.str("image") ?: o.str("avatar"),
                points = o.num("point").takeIf { it > 0 } ?: o.num("score"),
            )
        }
    }

    suspend fun profilePokemon(userId: String, page: Int = 0): List<CollectionCreatureItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_POKEMON),
                query = mapOf("id_other" to userId, "page" to page.toString()),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "pokemon").map { o ->
            CollectionCreatureItem(
                id = o.str("id") ?: o.str("id_pokemon").orEmpty(),
                name = o.str("name") ?: o.str("title") ?: "Pokemon",
                image = o.str("image"),
                subtitle = o.str("level")?.let { "Lv.$it" } ?: o.str("type").orEmpty(),
            )
        }
    }

    suspend fun profileWaifu(userId: String, page: Int = 0): List<CollectionCreatureItem> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_WAIFU),
                query = mapOf("id_other" to userId, "page" to page.toString()),
                authed = UserSession.isLoggedIn(),
            )
        return objList(root, "waifu").map { o ->
            CollectionCreatureItem(
                id = o.str("id").orEmpty(),
                name = o.str("name") ?: o.str("title") ?: "Waifu",
                image = o.str("image"),
                subtitle = o.str("anime") ?: o.str("series").orEmpty(),
            )
        }
    }

    suspend fun loveLopers(): List<UserSearchResult> {
        val root =
            UserApi.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_LOVE_LOPERS),
                authed = true,
            )
        return objList(root, "loper", "lopers", "user").mapNotNull { o ->
            val id = o.str("id_user") ?: o.str("id") ?: return@mapNotNull null
            UserSearchResult(
                id = id,
                username = o.str("username") ?: "User",
                avatar = o.str("image") ?: o.str("avatar"),
                subtitle = o.str("date"),
            )
        }
    }
}

data class ChatMessageItem(
    val id: String,
    val userId: String,
    val username: String,
    val avatar: String? = null,
    val text: String,
    val date: String = "",
    val isPro: Boolean = false,
    val rankBattle: Int = 0,
)

data class UserSearchResult(
    val id: String,
    val username: String,
    val avatar: String? = null,
    val subtitle: String? = null,
    val isPro: Boolean = false,
    val rankBattle: Int = 0,
)

data class ServerNotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val date: String = "",
    val claimed: Boolean = false,
)

data class DailyTaskItem(
    val id: String,
    val title: String,
    val description: String,
    val progress: Int = 0,
    val target: Int = 1,
    val completed: Boolean = false,
)

data class DeviceSessionItem(
    val id: String,
    val name: String,
    val lastActive: String = "",
    val isCurrent: Boolean = false,
)

data class MedalItem(
    val id: String,
    val name: String,
    val description: String = "",
    val image: String? = null,
    val unlocked: Boolean = false,
)

data class ProfileGalleryItem(
    val id: String,
    val image: String,
    val title: String = "",
)

data class CuplixBookedItem(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
)

data class PosterQueueItem(
    val id: String,
    val movieTitle: String,
    val status: String,
    val image: String? = null,
)

data class ManraItem(
    val id: String,
    val title: String,
    val synopsis: String = "",
    val cover: String? = null,
    val likes: Int = 0,
)

data class ManraChapterItem(
    val id: String,
    val title: String,
    val number: String = "",
)

data class ManraChoiceItem(
    val id: String,
    val text: String,
)

data class ManraLineItem(
    val id: String,
    val speaker: String = "",
    val text: String,
    val choices: List<ManraChoiceItem> = emptyList(),
)

data class ManraPlayState(
    val chapterId: String,
    val lines: List<ManraLineItem> = emptyList(),
)

data class BattleRankItem(
    val rank: Int,
    val userId: String,
    val username: String,
    val avatar: String? = null,
    val points: Int = 0,
)

data class CollectionCreatureItem(
    val id: String,
    val name: String,
    val image: String? = null,
    val subtitle: String = "",
)
