package com.uwu.animex.data.user

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.uwu.animex.core.cache.AnimeinProfileCache
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.ui.common.PokemonAvatar

data class BattleSlot(
    val id: String = "",
    val no: String = "",
    val name: String = "",
    val lv: Int = 1,
    val mode: Int = 0,
) {
    val spriteUrl: String?
        get() = no.takeIf { it.isNotBlank() && it != "0" }?.let { PokemonAvatar.resolveUrl(it) }
}

data class BattleBannedPokemon(
    val id: String = "",
    val no: String = "",
    val name: String = "",
    val votes: Int = 0,
) {
    val spriteUrl: String?
        get() = no.takeIf { it.isNotBlank() && it != "0" }?.let { PokemonAvatar.resolveUrl(it) }
}

data class BattleSliderItem(
    val id: String = "",
    val image: String = "",
    val type: String = "",
    val link: String = "",
)

data class BattleInfo(
    val rank: String = "",
    val rankInfo: String = "",
    val ranking: String = "",
    val win: Int = 0,
    val lose: Int = 0,
    val coin: String = "0",
    val limitMessage: String = "",
    val slots: List<BattleSlot?> = listOf(null, null, null),
    val banned: List<BattleBannedPokemon> = emptyList(),
)

data class BattlePokemon(
    val id: String = "",
    val no: String = "",
    val name: String = "",
    val battleLv: Int = 1,
    val battleMode: Int = 0,
    val battlePoint: Int = 0,
    val battleExp: Int = 0,
    val battleExpMax: Int = 100,
    val battleCp: Int = 0,
    val battleCpUp: Int = 0,
    val battleUpgrade: Int = 0,
    val hp: Int = 0,
    val hpMax: Int = 100,
    val hpUp: Int = 0,
    val atk: Int = 0,
    val atkMax: Int = 100,
    val atkUp: Int = 0,
    val def: Int = 0,
    val defMax: Int = 100,
    val defUp: Int = 0,
    val spd: Int = 0,
    val spdMax: Int = 100,
    val spdUp: Int = 0,
) {
    val spriteUrl: String?
        get() = no.takeIf { it.isNotBlank() && it != "0" }?.let { PokemonAvatar.resolveUrl(it) }

    val formattedNo: String
        get() {
            val n = no.trim().toIntOrNull()
            return if (n != null) "#%03d".format(n) else "#${no.trim()}"
        }
}

data class BattleRankEntry(
    val userId: String = "",
    val username: String = "",
    val rank: String = "",
    val bp: String = "0",
    val pro: String = "",
    val pk1: String = "",
    val pk2: String = "",
    val pk3: String = "",
) {
    val pokemonUrls: List<String>
        get() = listOf(pk1, pk2, pk3).mapNotNull { raw ->
            raw.takeIf { it.isNotBlank() }?.let(PokemonAvatar::resolveUrl)
        }
}

data class BattleHistoryEntry(
    val userId: String = "",
    val username: String = "",
    val rank: String = "",
    val status: String = "",
    val type: String = "",
    val time: String = "",
    val pro: String = "",
    val pk1: String = "",
    val pk2: String = "",
    val pk3: String = "",
) {
    val isWin: Boolean
        get() =
            status.equals("win", ignoreCase = true) ||
                status.equals("menang", ignoreCase = true) ||
                status == "1"

    val isLose: Boolean
        get() =
            status.equals("lose", ignoreCase = true) ||
                status.equals("loss", ignoreCase = true) ||
                status.equals("kalah", ignoreCase = true) ||
                status == "-1" ||
                status == "2"

    val isDraw: Boolean
        get() =
            status.equals("draw", ignoreCase = true) ||
                status.equals("seri", ignoreCase = true) ||
                status == "0"

    val pokemonUrls: List<String>
        get() = listOf(pk1, pk2, pk3).mapNotNull { raw ->
            raw.takeIf { it.isNotBlank() }?.let(PokemonAvatar::resolveUrl)
        }
}

internal object UserApiBattle {
    private fun JsonObject.str(name: String): String? = with(UserApiCore) { str(name) }

    private fun JsonObject.intVal(name: String): Int =
        get(name)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asInt }.getOrNull() ?: prim.asString.trim().toIntOrNull()
        } ?: 0

    private fun parseSlot(obj: JsonObject?): BattleSlot? {
        if (obj == null) return null
        val id = obj.str("id").orEmpty().trim()
        val no = obj.str("no").orEmpty().trim()
        if (id.isBlank() && no.isBlank()) return null
        return BattleSlot(
            id = id.ifBlank { no },
            no = no,
            name = obj
                .str("name")
                .orEmpty()
                .trim()
                .ifBlank { "#$no" },
            lv = obj.intVal("battle_lv").coerceAtLeast(1),
            mode = obj.intVal("battle_mode"),
        )
    }

    private fun parseBanned(obj: JsonObject?): BattleBannedPokemon? {
        if (obj == null) return null
        val id = obj.str("id").orEmpty().trim()
        val no = obj.str("no").orEmpty().trim()
        if (id.isBlank() && no.isBlank()) return null
        return BattleBannedPokemon(
            id = id.ifBlank { no },
            no = no,
            name = obj
                .str("name")
                .orEmpty()
                .trim()
                .ifBlank { "#$no" },
            votes = obj.intVal("votes_banned"),
        )
    }

    private fun parseBannedGroup(data: JsonObject?): List<BattleBannedPokemon> {
        if (data == null) return emptyList()
        val fromSlots =
            listOfNotNull(
                parseBanned(data.get("pokemon_banned_1")?.takeIf { it.isJsonObject }?.asJsonObject),
                parseBanned(data.get("pokemon_banned_2")?.takeIf { it.isJsonObject }?.asJsonObject),
                parseBanned(data.get("pokemon_banned_votes")?.takeIf { it.isJsonObject }?.asJsonObject),
            )
        if (fromSlots.isNotEmpty()) return fromSlots
        val arr = firstArray(data, "pokemon", "banned", "list")
        if (arr != null) {
            return buildList {
                for (el in arr) {
                    val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    parseBanned(obj)?.let(::add)
                }
            }
        }
        return emptyList()
    }

    internal fun parsePokemon(obj: JsonObject): BattlePokemon? {
        val id = obj.str("id").orEmpty().trim()
        val no = obj.str("no").orEmpty().trim()
        if (id.isBlank() && no.isBlank()) return null
        return BattlePokemon(
            id = id.ifBlank { no },
            no = no,
            name = obj
                .str("name")
                .orEmpty()
                .trim()
                .ifBlank { "#$no" },
            battleLv = obj.intVal("battle_lv").coerceAtLeast(1),
            battleMode = obj.intVal("battle_mode"),
            battlePoint = obj.intVal("battle_point"),
            battleExp = obj.intVal("battle_exp"),
            battleExpMax = obj.intVal("battle_exp_max").coerceAtLeast(1),
            battleCp = obj.intVal("battle_cp"),
            battleCpUp = obj.intVal("battle_cp_up"),
            battleUpgrade = obj.intVal("battle_upgrade"),
            hp = obj.intVal("battle_hp"),
            hpMax = obj.intVal("battle_hp_max").coerceAtLeast(1),
            hpUp = obj.intVal("battle_hp_up"),
            atk = obj.intVal("battle_atk"),
            atkMax = obj.intVal("battle_atk_max").coerceAtLeast(1),
            atkUp = obj.intVal("battle_atk_up"),
            def = obj.intVal("battle_def"),
            defMax = obj.intVal("battle_def_max").coerceAtLeast(1),
            defUp = obj.intVal("battle_def_up"),
            spd = obj.intVal("battle_spd"),
            spdMax = obj.intVal("battle_spd_max").coerceAtLeast(1),
            spdUp = obj.intVal("battle_spd_up"),
        )
    }

    private fun firstArray(
        data: JsonObject,
        vararg keys: String,
    ): JsonArray? {
        for (k in keys) {
            data
                .get(k)
                ?.takeIf { it.isJsonArray }
                ?.asJsonArray
                ?.let { return it }
        }
        return null
    }

    suspend fun battleInfo(forceRefresh: Boolean = false): BattleInfo {
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        if (!forceRefresh) {
            UserDiskCache.getBattleInfo(cacheKey)?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_INFO),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val slots =
            listOf(
                parseSlot(data.get("pokemon_slot_1")?.takeIf { it.isJsonObject }?.asJsonObject),
                parseSlot(data.get("pokemon_slot_2")?.takeIf { it.isJsonObject }?.asJsonObject),
                parseSlot(data.get("pokemon_slot_3")?.takeIf { it.isJsonObject }?.asJsonObject),
            )
        val infoBanned = parseBannedGroup(data)
        val banned =
            infoBanned.ifEmpty {
                runSuspendCatching { battleBannedNow() }.getOrDefault(emptyList())
            }
        val info =
            BattleInfo(
                rank = data.str("rank").orEmpty().trim(),
                rankInfo = data.str("rank_info").orEmpty().trim(),
                ranking = data.str("ranking").orEmpty().trim(),
                win = data.intVal("win"),
                lose = data.intVal("lose"),
                coin = data
                    .str("coin")
                    .orEmpty()
                    .trim()
                    .ifBlank { "0" },
                limitMessage = data.str("battle_pokemon_limit_type_message").orEmpty().trim(),
                slots = slots,
                banned = banned,
            )
        UserDiskCache.putBattleInfo(cacheKey, info)
        return info
    }

    suspend fun battlePokemonList(forceRefresh: Boolean = false): List<BattlePokemon> {
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        if (!forceRefresh) {
            UserDiskCache.getBattlePokemonList(cacheKey)?.let { return it }
        }
        val items = mutableListOf<BattlePokemon>()
        val seenIds = HashSet<String>()
        for (page in 1..20) {
            val root =
                UserApiCore.request(
                    method = "GET",
                    path = NativeCore.path(NativeCore.USER_BATTLE_POKEMON_LIST),
                    query = mapOf("page" to page.toString()),
                    authed = true,
                )
            val data = UserApiCore.dataOf(root) ?: root
            val arr = firstArray(data, "pokemon", "list", "data")
            if (arr == null || arr.size() == 0) break
            var addedThisPage = 0
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val parsed = parsePokemon(obj) ?: continue
                if (seenIds.add(parsed.id)) {
                    items += parsed
                    addedThisPage++
                }
            }
            if (addedThisPage == 0) break
        }
        UserDiskCache.putBattlePokemonList(cacheKey, items)
        return items
    }

    suspend fun battleSaveSlots(
        slot1Id: String,
        slot2Id: String,
        slot3Id: String,
        mode1: Int = 0,
        mode2: Int = 0,
        mode3: Int = 0,
    ): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_SLOT_SAVE),
                form =
                    mapOf(
                        "slot_1" to slot1Id.ifBlank { "0" },
                        "slot_2" to slot2Id.ifBlank { "0" },
                        "slot_3" to slot3Id.ifBlank { "0" },
                        "mode_1" to mode1.toString(),
                        "mode_2" to mode2.toString(),
                        "mode_3" to mode3.toString(),
                    ),
                authed = true,
            )
        UserDiskCache.clearBattleCaches()
        return UserApiCore.messageOf(root)
    }

    suspend fun battleStatusUp(
        userPokemonId: String,
        upHp: Int = 0,
        upAtk: Int = 0,
        upDef: Int = 0,
        upSpd: Int = 0,
    ): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_STATUS_UP),
                form =
                    mapOf(
                        "id_user_pokemon" to userPokemonId,
                        "up_hp" to upHp.toString(),
                        "up_atk" to upAtk.toString(),
                        "up_def" to upDef.toString(),
                        "up_spd" to upSpd.toString(),
                    ),
                authed = true,
            )
        UserDiskCache.clearBattleCaches()
        return UserApiCore.messageOf(root)
    }

    suspend fun battleStatusUpgrade(userPokemonId: String): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_STATUS_UPGRADE),
                form = mapOf("id_user_pokemon" to userPokemonId),
                authed = true,
            )
        UserDiskCache.clearBattleCaches()
        UserDiskCache.clearPokemonShop()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root)
    }

    suspend fun battleStatusReset(userPokemonId: String): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_STATUS_RESET),
                form = mapOf("id_user_pokemon" to userPokemonId),
                authed = true,
            )
        UserDiskCache.clearBattleCaches()
        UserDiskCache.clearPokemonShop()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root)
    }

    suspend fun battleRankList(forceRefresh: Boolean = false): List<BattleRankEntry> {
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        if (!forceRefresh) {
            UserDiskCache.getBattleRankList(cacheKey)?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_RANK_LIST),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = firstArray(data, "rank", "rank_list", "list", "user")
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val username = obj.str("username").orEmpty().trim()
                        if (username.isBlank()) continue
                        add(
                            BattleRankEntry(
                                userId = obj
                                    .str("id_user")
                                    .orEmpty()
                                    .trim()
                                    .ifBlank { obj.str("id").orEmpty().trim() },
                                username = username,
                                rank = obj.str("rank").orEmpty().trim(),
                                bp = obj
                                    .str("bp")
                                    .orEmpty()
                                    .trim()
                                    .ifBlank { "0" },
                                pro = obj.str("pro").orEmpty().trim(),
                                pk1 = obj.str("image_pk_1").orEmpty().trim(),
                                pk2 = obj.str("image_pk_2").orEmpty().trim(),
                                pk3 = obj.str("image_pk_3").orEmpty().trim(),
                            ),
                        )
                    }
                }
            }
        UserDiskCache.putBattleRankList(cacheKey, items)
        return items
    }

    suspend fun battleHistory(forceRefresh: Boolean = false): List<BattleHistoryEntry> {
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        if (!forceRefresh) {
            UserDiskCache.getBattleHistory(cacheKey)?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_HISTORY),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = firstArray(data, "history", "list", "battle")
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val username = obj.str("username").orEmpty().trim()
                        if (username.isBlank()) continue
                        add(
                            BattleHistoryEntry(
                                userId = obj
                                    .str("id_user")
                                    .orEmpty()
                                    .trim()
                                    .ifBlank { obj.str("id").orEmpty().trim() },
                                username = username,
                                rank = obj.str("rank").orEmpty().trim(),
                                status = obj.str("status").orEmpty().trim(),
                                type = obj.str("type").orEmpty().trim(),
                                time = obj.str("time").orEmpty().trim(),
                                pro = obj.str("pro").orEmpty().trim(),
                                pk1 = obj.str("image_pk_1").orEmpty().trim(),
                                pk2 = obj.str("image_pk_2").orEmpty().trim(),
                                pk3 = obj.str("image_pk_3").orEmpty().trim(),
                            ),
                        )
                    }
                }
            }
        UserDiskCache.putBattleHistory(cacheKey, items)
        return items
    }

    suspend fun battleBannedNow(forceRefresh: Boolean = false): List<BattleBannedPokemon> {
        if (!forceRefresh) {
            UserDiskCache.getBattleBanned("now")?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_BANNED_NOW),
                authed = true,
            )
        val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        val items = parseBannedGroup(data).ifEmpty { parseBannedGroup(root) }
        UserDiskCache.putBattleBanned("now", items)
        return items
    }

    suspend fun battleBannedNext(forceRefresh: Boolean = false): List<BattleBannedPokemon> {
        if (!forceRefresh) {
            UserDiskCache.getBattleBanned("next")?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_BANNED_NEXT),
                authed = true,
            )
        val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        val items = parseBannedGroup(data).ifEmpty { parseBannedGroup(root) }
        UserDiskCache.putBattleBanned("next", items)
        return items
    }

    suspend fun battleBannedList(
        page: Int = 1,
        forceRefresh: Boolean = false,
    ): List<BattleBannedPokemon> {
        if (page == 1 && !forceRefresh) {
            UserDiskCache.getBattleBanned("list_p1")?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_BANNED_LIST),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = firstArray(data, "pokemon", "banned", "list")
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        parseBanned(obj)?.let(::add)
                    }
                }
            }
        if (page == 1) {
            UserDiskCache.putBattleBanned("list_p1", items)
        }
        return items
    }

    suspend fun battleVoteBanned(pokemonId: String): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_BANNED_DO),
                form = mapOf("id_pokemon" to pokemonId),
                authed = true,
            )
        UserDiskCache.clearBattleCaches()
        return UserApiCore.messageOf(root)
    }

    fun battleAssetUrl(subPath: String?): String? {
        val clean = subPath?.trim()?.trimStart('/')?.takeIf { it.isNotBlank() } ?: return null
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val base = Api.activeDomain.trimEnd('/').takeIf { it.isNotBlank() } ?: return null
        return "$base/assets/images/$clean"
    }

    private fun extractRoomId(root: JsonObject): String {
        val data = root.get("data")?.takeIf { it.isJsonObject }?.asJsonObject
        val roomId =
            data?.str("room")
                ?: data?.str("id_room")
                ?: data?.str("roomId")
                ?: data?.str("room_id")
                ?: root.str("room")
                ?: root.str("id_room")
                ?: root.str("roomId")
                ?: root.str("room_id")
                ?: root
                    .get("data")
                    ?.takeIf { it.isJsonPrimitive }
                    ?.asString
                    ?.trim()
                ?: ""
        if (roomId.isBlank() || roomId == "0") {
            throw IllegalStateException(UserApiCore.messageOf(root) ?: "Room battle tidak tersedia")
        }
        return roomId
    }

    suspend fun startBattleRank(): String {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_REALTIME_RANK),
                form = emptyMap(),
                authed = true,
            )
        return extractRoomId(root)
    }

    suspend fun startBattleTraining(): String {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_REALTIME_TRAINING),
                form = emptyMap(),
                authed = true,
            )
        return extractRoomId(root)
    }

    suspend fun startBattleVs(username: String): String {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BATTLE_REALTIME_VS),
                form = mapOf("username" to username.trim()),
                authed = true,
            )
        return extractRoomId(root)
    }

    suspend fun battleSliders(forceRefresh: Boolean = false): List<BattleSliderItem> {
        if (!forceRefresh) {
            UserDiskCache.getBattleSliders()?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BATTLE_SLIDER),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = firstArray(data, "slider", "list")
        val items =
            buildList<BattleSliderItem> {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val image = obj.str("image").orEmpty().trim()
                        if (image.isBlank()) continue
                        add(
                            BattleSliderItem(
                                id = obj.str("id").orEmpty(),
                                image = image,
                                type = obj.str("type").orEmpty(),
                                link = obj.str("link").orEmpty(),
                            ),
                        )
                    }
                }
            }
        UserDiskCache.putBattleSliders(items)
        return items
    }
}
