package com.uwu.animex.data.user

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api

data class WaifuItem(
    val id: String,
    val name: String,
    val nameFull: String = "",
    val image: String? = null,
    val isVisible: Boolean = true,
) {
    val displayName: String
        get() = nameFull.ifBlank { name }.ifBlank { id }
}

data class WaifuCollection(
    val ownerId: Int = 0,
    val revision: String = "",
    val items: List<WaifuItem> = emptyList(),
)

data class ExploreCharacter(
    val id: String,
    val name: String,
    val nameFull: String = "",
    val description: String = "",
    val image: String? = null,
    val keyStatus: String = "",
) {
    val displayName: String
        get() = nameFull.ifBlank { name }.ifBlank { id }
}

data class NpcTalkChoice(
    val flag: String,
    val text: String,
    val affectionPoint: Int = 0,
)

data class NpcTalkLine(
    val id: String = "",
    val sceneId: String = "",
    val sequence: Int = 0,
    val type: String = "NPC_DIALOG",
    val text: String = "",
    val poseId: String = "",
    val imageBg: String? = null,
    val npcPoseName: String = "",
    val npcImage: String? = null,
    val npcId: String = "",
    val npcName: String = "",
    val npcNameFull: String = "",
    val flagRequired: List<String> = emptyList(),
    val choices: List<NpcTalkChoice> = emptyList(),
) {
    val speakerName: String
        get() = npcNameFull.ifBlank { npcName }
}

data class NpcTalkSession(
    val canTalk: Boolean = false,
    val heartLevel: Int = 0,
    val maxHeartUserId: String = "",
    val maxHeartUsername: String = "",
    val eventId: String = "",
    val lines: List<NpcTalkLine> = emptyList(),
)

internal object UserApiWaifu {
    private fun JsonObject.str(name: String): String? = with(UserApiCore) { str(name) }

    private fun JsonObject.intVal(name: String): Int =
        get(name)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
        } ?: 0

    private fun JsonObject.boolVal(
        name: String,
        default: Boolean = false,
    ): Boolean {
        val elem = get(name)?.takeIf { it.isJsonPrimitive } ?: return default
        return runCatching { elem.asBoolean }.getOrNull()
            ?: when (elem.asString.trim().lowercase()) {
                "1", "true", "yes" -> true
                "0", "false", "no" -> false
                else -> default
            }
    }

    private fun JsonObject.arrayOf(vararg keys: String): JsonArray? {
        for (k in keys) {
            val arr = get(k)?.takeIf { it.isJsonArray }?.asJsonArray
            if (arr != null) return arr
        }
        return null
    }

    private fun resolveImg(raw: String?): String? {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return Api.absUrl(clean) ?: clean
    }

    private fun parseWaifuList(arr: JsonArray?): List<WaifuItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val id = obj.str("id").orEmpty()
                if (id.isBlank()) continue
                add(
                    WaifuItem(
                        id = id,
                        name = obj.str("name").orEmpty(),
                        nameFull = obj.str("name_full").orEmpty(),
                        image = resolveImg(obj.str("image")),
                        isVisible = obj.boolVal("is_visible", default = true),
                    ),
                )
            }
        }
    }

    private fun parseWaifuCollection(root: JsonObject): WaifuCollection {
        val data = UserApiCore.dataOf(root) ?: root
        return WaifuCollection(
            ownerId = data.intVal("owner_id"),
            revision = data.str("revision").orEmpty(),
            items = parseWaifuList(data.arrayOf("waifu", "character")),
        )
    }

    private fun parseTalkLines(arr: JsonArray?): List<NpcTalkLine> {
        if (arr == null) return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val choices =
                    buildList {
                        val rawChoices = obj.arrayOf("choose_list")
                        if (rawChoices != null) {
                            for (c in rawChoices) {
                                val cObj = c.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                                val flag = cObj.str("flag").orEmpty()
                                val text = cObj.str("text").orEmpty()
                                if (flag.isBlank() && text.isBlank()) continue
                                add(
                                    NpcTalkChoice(
                                        flag = flag,
                                        text = text,
                                        affectionPoint = cObj.intVal("affection_point"),
                                    ),
                                )
                            }
                        }
                    }
                val flags =
                    buildList {
                        val rawFlags = obj.arrayOf("flag_required")
                        if (rawFlags != null) {
                            for (f in rawFlags) {
                                val s = f.takeIf { it.isJsonPrimitive }?.asString?.trim()
                                if (!s.isNullOrEmpty()) add(s)
                            }
                        }
                    }
                add(
                    NpcTalkLine(
                        id = obj.str("id").orEmpty(),
                        sceneId = obj.str("id_manra_npc_scene").orEmpty(),
                        sequence = obj.intVal("sequence"),
                        type = obj.str("type")?.uppercase() ?: "NPC_DIALOG",
                        text = obj.str("text").orEmpty(),
                        poseId = obj.str("id_manra_npc_pose").orEmpty(),
                        imageBg = resolveImg(obj.str("image_bg")),
                        npcPoseName = obj.str("npc_pose_name").orEmpty(),
                        npcImage = resolveImg(obj.str("npc_image")),
                        npcId = obj.str("npc_id").orEmpty(),
                        npcName = obj.str("npc_name").orEmpty(),
                        npcNameFull = obj.str("npc_name_full").orEmpty(),
                        flagRequired = flags,
                        choices = choices,
                    ),
                )
            }
        }
    }

    private fun parseTalkSession(
        root: JsonObject,
        fallback: NpcTalkSession? = null,
    ): NpcTalkSession {
        val data = UserApiCore.dataOf(root) ?: root
        val eventObj = data.get("event")?.takeIf { it.isJsonObject }?.asJsonObject
        val eventId = eventObj?.str("id") ?: data.str("id_manra_user_npc_event") ?: fallback?.eventId.orEmpty()
        val canTalk =
            if (data.has("can_talk")) {
                data.boolVal("can_talk", default = false)
            } else {
                fallback?.canTalk ?: false
            }
        val talkObj = data.get("talk")?.takeIf { it.isJsonObject }?.asJsonObject
        val heartLevel =
            when {
                data.has("heart_lv") -> data.intVal("heart_lv")
                talkObj?.has("heart_lv") == true -> talkObj.intVal("heart_lv")
                else -> fallback?.heartLevel ?: 0
            }
        val maxHeartUserId = data.str("user_max_heart_id") ?: fallback?.maxHeartUserId.orEmpty()
        val maxHeartUsername = data.str("user_max_heart_username") ?: fallback?.maxHeartUsername.orEmpty()
        val rawLines =
            data.arrayOf("line", "lines")
                ?: talkObj?.arrayOf("line", "lines")
                ?: data.arrayOf("talk")
        val lines = parseTalkLines(rawLines)
        return NpcTalkSession(
            canTalk = canTalk,
            heartLevel = heartLevel,
            maxHeartUserId = maxHeartUserId,
            maxHeartUsername = maxHeartUsername,
            eventId = eventId,
            lines = lines,
        )
    }

    suspend fun userWaifu(): WaifuCollection {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_WAIFU),
                authed = true,
            )
        return parseWaifuCollection(root)
    }

    suspend fun updateUserWaifu(collection: WaifuCollection): WaifuCollection {
        val waifuArray =
            JsonArray().apply {
                for (item in collection.items) {
                    add(
                        JsonObject().apply {
                            addProperty("id", item.id)
                            addProperty("is_visible", item.isVisible)
                        },
                    )
                }
            }
        val payload =
            JsonObject().apply {
                addProperty("expected_user_id", collection.ownerId)
                addProperty("revision", collection.revision)
                add("waifu", waifuArray)
            }
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_WAIFU_UPDATE),
                jsonBody = payload,
                authed = true,
            )
        val parsed = parseWaifuCollection(root)
        return if (parsed.revision.isNotBlank() || parsed.items.isNotEmpty()) parsed else userWaifu()
    }

    suspend fun otherProfileWaifu(
        userId: String,
        page: Int = 0,
    ): List<WaifuItem> {
        val query =
            buildMap {
                put("id_other", userId.trim())
                if (page > 0) put("page", page.toString())
            }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.PROFILE_WAIFU),
                query = query,
                authed = UserSession.isLoggedIn(),
                includeGuestToken = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        return parseWaifuList(data.arrayOf("character", "waifu"))
    }

    suspend fun exploreCharacters(page: Int = 0): List<ExploreCharacter> {
        val query = if (page > 0) mapOf("page" to page.toString()) else emptyMap()
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.EXPLORE_MANRA_NPC),
                query = query,
                authed = UserSession.isLoggedIn(),
                includeGuestToken = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arrayOf("character", "characters") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val id = obj.str("id").orEmpty()
                if (id.isBlank()) continue
                add(
                    ExploreCharacter(
                        id = id,
                        name = obj.str("name").orEmpty(),
                        nameFull = obj.str("name_full").orEmpty(),
                        description = obj.str("description").orEmpty(),
                        image = resolveImg(obj.str("image")),
                        keyStatus = obj.str("key_status").orEmpty(),
                    ),
                )
            }
        }
    }

    suspend fun npcTalkInit(npcId: String): NpcTalkSession {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.MANRA_NPC_TALK_INIT),
                query = mapOf("id_manra_npc" to npcId.trim()),
                authed = true,
            )
        return parseTalkSession(root)
    }

    suspend fun npcTalkSend(
        npcId: String,
        eventId: String,
        text: String,
        current: NpcTalkSession? = null,
    ): NpcTalkSession {
        val form =
            buildMap {
                put("id_manra_npc", npcId.trim())
                if (eventId.isNotBlank()) put("id_manra_user_npc_event", eventId.trim())
                put("text", text.trim())
            }
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_NPC_TALK_SEND),
                form = form,
                authed = true,
            )
        return parseTalkSession(root, fallback = current)
    }

    suspend fun npcTalkChoose(
        npcId: String,
        eventId: String,
        flag: String,
        current: NpcTalkSession? = null,
    ): NpcTalkSession {
        val form =
            buildMap {
                put("id_manra_npc", npcId.trim())
                if (eventId.isNotBlank()) put("id_manra_user_npc_event", eventId.trim())
                put("flag", flag.trim())
            }
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.MANRA_NPC_TALK_CHOOSE),
                form = form,
                authed = true,
            )
        return parseTalkSession(root, fallback = current)
    }
}
