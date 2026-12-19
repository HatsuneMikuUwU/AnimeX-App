package com.uwu.animex.data.battle

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.user.UserApiCore
import java.util.Locale

object MiniBattleApi {
    fun spriteUrl(
        folder: String,
        fileOrNo: String,
    ): String {
        val clean = fileOrNo.trim()
        if (clean.isEmpty()) return ""
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val base = NativeCore.path(NativeCore.BATTLE_ASSETS_BASE).trimEnd('/')
        if (base.isEmpty()) return ""
        val normalizedFile =
            if (clean.contains('.')) {
                clean.trimStart('/')
            } else {
                "$clean.png"
            }
        val normalizedFolder = folder.trim('/')
        return "$base/battle/$normalizedFolder/$normalizedFile"
    }

    fun avatarUrl(noOrFile: String): String = spriteUrl("ava", noOrFile)

    fun frontUrl(noOrFile: String): String = spriteUrl("fnt", noOrFile)

    fun pokemonGifUrl(no: String): String {
        val clean = no.trim()
        if (clean.isEmpty()) return ""
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val num = clean.toIntOrNull()
        if (num == null || num < 0) return avatarUrl(clean)
        val base = NativeCore.path(NativeCore.BATTLE_POKEMON_GIF_BASE).trimEnd('/')
        if (base.isEmpty()) return avatarUrl(clean)
        val padded = String.format(Locale.US, "%03d", num)
        return "$base/pk_$padded.gif"
    }

    private fun JsonObject.str(name: String): String? =
        get(name)
            ?.takeIf { it.isJsonPrimitive }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    private fun JsonObject.firstStr(vararg keys: String): String? {
        for (key in keys) {
            str(key)?.let { return it }
        }
        return null
    }

    private fun JsonObject.intVal(
        name: String,
        default: Int = 0,
    ): Int {
        val prim = get(name)?.takeIf { it.isJsonPrimitive } ?: return default
        return try {
            prim.asInt
        } catch (_: Exception) {
            prim.asString.trim().toIntOrNull() ?: default
        }
    }

    private fun JsonObject.boolVal(
        name: String,
        default: Boolean = false,
    ): Boolean {
        val prim = get(name)?.takeIf { it.isJsonPrimitive } ?: return default
        return try {
            prim.asBoolean
        } catch (_: Exception) {
            when (prim.asString.trim().lowercase(Locale.ROOT)) {
                "1", "true", "yes" -> true
                "0", "false", "no" -> false
                else -> default
            }
        }
    }

    private fun JsonObject.obj(name: String): JsonObject? =
        get(name)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.arr(vararg keys: String): JsonArray? {
        for (key in keys) {
            val found = get(key)?.takeIf { it.isJsonArray }?.asJsonArray
            if (found != null) return found
        }
        return null
    }

    private fun resolveTeamImage(raw: String?): String? {
        val clean = raw?.trim()?.takeIf { it.isNotEmpty() && it != "0" } ?: return null
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        if (clean.toIntOrNull() != null) return pokemonGifUrl(clean)
        return Api.absUrl(clean) ?: pokemonGifUrl(clean)
    }

    suspend fun getSliders(): List<BattleSliderItem> {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_SLIDER_LIST),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("slider", "list", "data") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val rawImg = obj.str("image") ?: continue
                val img = Api.absUrl(rawImg) ?: rawImg
                add(
                    BattleSliderItem(
                        id = obj.str("id") ?: img,
                        image = img,
                        type = obj.str("type").orEmpty(),
                        link = obj.str("link").orEmpty(),
                    ),
                )
            }
        }
    }

    suspend fun getInfo(): BattleInfo {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_INFO),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val banned =
            buildList {
                parseBanned(data.obj("pokemon_banned_1"))?.let(::add)
                parseBanned(data.obj("pokemon_banned_2"))?.let(::add)
                parseBanned(data.obj("pokemon_banned_votes"))?.let(::add)
            }
        return BattleInfo(
            rank = data.str("rank") ?: "0",
            ranking = data.str("ranking") ?: "-",
            rankInfo = data.str("rank_info").orEmpty(),
            win = data.str("win") ?: "0",
            lose = data.str("lose") ?: "0",
            coin = data.str("coin") ?: "0",
            limitMessage = data.str("battle_pokemon_limit_type_message").orEmpty(),
            slot1 = parseSlot(1, data.obj("pokemon_slot_1")),
            slot2 = parseSlot(2, data.obj("pokemon_slot_2")),
            slot3 = parseSlot(3, data.obj("pokemon_slot_3")),
            banned = banned,
        )
    }

    suspend fun saveSlots(
        slot1Id: String,
        mode1: Int,
        slot2Id: String,
        mode2: Int,
        slot3Id: String,
        mode3: Int,
    ): String {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.BATTLE_SLOT_SAVE),
                form =
                    mapOf(
                        "slot_1" to slot1Id.ifBlank { "0" },
                        "mode_1" to mode1.toString(),
                        "slot_2" to slot2Id.ifBlank { "0" },
                        "mode_2" to mode2.toString(),
                        "slot_3" to slot3Id.ifBlank { "0" },
                        "mode_3" to mode3.toString(),
                    ),
                authed = true,
            )
        return root.str("message").orEmpty()
    }

    suspend fun getPokemonList(page: Int = 1): List<BattlePokemon> {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_POKEMON_LIST),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("pokemon", "list", "data") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                parsePokemon(obj)?.let(::add)
            }
        }
    }

    suspend fun statusUp(
        userPokemonId: String,
        upHp: Int,
        upAtk: Int,
        upDef: Int,
        upSpd: Int,
    ): BattlePokemon? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.BATTLE_POKEMON_STATUS_UP),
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
        val data = UserApiCore.dataOf(root) ?: root
        return parsePokemon(data.obj("pokemon") ?: data)
    }

    suspend fun statusUpgrade(userPokemonId: String): BattlePokemon? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.BATTLE_POKEMON_STATUS_UPGRADE),
                form = mapOf("id_user_pokemon" to userPokemonId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        return parsePokemon(data.obj("pokemon") ?: data)
    }

    suspend fun statusReset(userPokemonId: String): BattlePokemon? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.BATTLE_POKEMON_STATUS_RESET),
                form = mapOf("id_user_pokemon" to userPokemonId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        return parsePokemon(data.obj("pokemon") ?: data)
    }

    suspend fun getRankList(page: Int = 1): List<BattleRankEntry> {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_RANK_LIST),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("rank", "list", "data") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val uid = obj.firstStr("id_user", "id").orEmpty()
                val username = obj.str("username").orEmpty()
                if (username.isBlank()) continue
                val images =
                    listOfNotNull(
                        resolveTeamImage(obj.str("image_pk_1")),
                        resolveTeamImage(obj.str("image_pk_2")),
                        resolveTeamImage(obj.str("image_pk_3")),
                    )
                add(
                    BattleRankEntry(
                        userId = uid,
                        username = username,
                        rank = obj.str("rank") ?: "-",
                        bp = obj.str("bp") ?: "0",
                        pro = obj.str("pro").orEmpty(),
                        teamImages = images,
                    ),
                )
            }
        }
    }

    suspend fun getHistory(page: Int = 1): List<BattleHistoryEntry> {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_HISTORY),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("history", "list", "data") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                val images =
                    listOfNotNull(
                        resolveTeamImage(obj.str("image_pk_1")),
                        resolveTeamImage(obj.str("image_pk_2")),
                        resolveTeamImage(obj.str("image_pk_3")),
                    )
                add(
                    BattleHistoryEntry(
                        userId = obj.firstStr("id_user", "id").orEmpty(),
                        username = obj.str("username") ?: "-",
                        rank = obj.str("rank") ?: "-",
                        status = obj.str("status").orEmpty(),
                        type = obj.str("type").orEmpty(),
                        time = obj.str("time").orEmpty(),
                        pro = obj.str("pro").orEmpty(),
                        teamImages = images,
                    ),
                )
            }
        }
    }

    suspend fun getBannedNow(): List<BattleBannedPokemon> = parseBannedEndpoint(NativeCore.BATTLE_BANNED_NOW)

    suspend fun getBannedNext(): List<BattleBannedPokemon> = parseBannedEndpoint(NativeCore.BATTLE_BANNED_NEXT)

    suspend fun getBannedList(page: Int = 1): List<BattleBannedPokemon> {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_BANNED_LIST),
                query = mapOf("page" to page.toString()),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("pokemon", "list", "data") ?: return emptyList()
        return buildList {
            for (el in arr) {
                val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                parseBanned(obj)?.let(::add)
            }
        }
    }

    suspend fun voteBanned(pokemonId: String): String {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.BATTLE_BANNED_DO),
                form = mapOf("id_pokemon" to pokemonId),
                authed = true,
            )
        return root.str("message").orEmpty()
    }

    suspend fun startRankMatch(): String = startMatch(NativeCore.BATTLE_REALTIME_RANK, emptyMap())

    suspend fun startTrainingMatch(): String = startMatch(NativeCore.BATTLE_REALTIME_TRAINING, emptyMap())

    suspend fun startVsMatch(username: String): String =
        startMatch(NativeCore.BATTLE_REALTIME_VS, mapOf("username" to username.trim()))

    suspend fun getRoomInfo(roomId: String): BattleRoomInfo {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.BATTLE_REALTIME_ROOM_INFO),
                query = mapOf("id_room" to roomId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val room = data.obj("room") ?: data
        return BattleRoomInfo(
            roomId = room.firstStr("id_room", "roomId") ?: roomId,
            userId = room.str("user_id").orEmpty(),
            userName = room.str("user_name").orEmpty(),
            userRank = room.str("user_rank").orEmpty(),
            userPro = room.str("user_pro").orEmpty(),
            enemyId = room.str("enemy_id").orEmpty(),
            enemyName = room.str("enemy_name").orEmpty(),
            enemyRank = room.str("enemy_rank").orEmpty(),
            enemyPro = room.str("enemy_pro").orEmpty(),
        )
    }

    private suspend fun startMatch(
        endpointId: Int,
        form: Map<String, String>,
    ): String {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(endpointId),
                form = form,
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val roomObj = data.obj("room")
        val roomId =
            roomObj?.firstStr("id_room", "room", "id")
                ?: data.firstStr("room", "id_room")
                ?: ""
        if (roomId.isBlank() || roomId == "0") {
            val msg = data.str("message") ?: root.str("message") ?: "Failed to create battle room"
            error(msg)
        }
        return roomId
    }

    private suspend fun parseBannedEndpoint(endpointId: Int): List<BattleBannedPokemon> {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(endpointId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr = data.arr("pokemon", "banned", "list", "data")
        if (arr != null) {
            return buildList {
                for (el in arr) {
                    val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    parseBanned(obj)?.let(::add)
                }
            }
        }
        return buildList {
            parseBanned(data.obj("pokemon_banned_1"))?.let(::add)
            parseBanned(data.obj("pokemon_banned_2"))?.let(::add)
            parseBanned(data.obj("pokemon_banned_votes"))?.let(::add)
        }
    }

    private fun parseSlot(
        index: Int,
        obj: JsonObject?,
    ): BattleSlot {
        if (obj == null) return BattleSlot(index = index)
        val id = obj.str("id").orEmpty()
        if (id.isBlank() || id == "0") return BattleSlot(index = index)
        return BattleSlot(
            index = index,
            id = id,
            no = obj.str("no").orEmpty(),
            name = obj.str("name").orEmpty(),
            lv = obj.intVal("battle_lv", obj.intVal("lv", 0)),
            mode = obj.intVal("battle_mode", obj.intVal("mode", 0)),
        )
    }

    private fun parseBanned(obj: JsonObject?): BattleBannedPokemon? {
        if (obj == null) return null
        val id = obj.str("id").orEmpty()
        val name = obj.str("name").orEmpty()
        if (id.isBlank() && name.isBlank()) return null
        return BattleBannedPokemon(
            id = id,
            no = obj.str("no").orEmpty(),
            name = name,
            votes = obj.intVal("votes_banned", obj.intVal("votes", 0)),
        )
    }

    private fun parsePokemon(obj: JsonObject): BattlePokemon? {
        val id = obj.str("id").orEmpty()
        val name = obj.str("name").orEmpty()
        if (id.isBlank() || name.isBlank()) return null
        return BattlePokemon(
            id = id,
            no = obj.str("no").orEmpty(),
            name = name,
            lv = obj.intVal("battle_lv", 1),
            mode = obj.intVal("battle_mode", 0),
            exp = obj.intVal("battle_exp", 0),
            expMax = obj.intVal("battle_exp_max", 100).coerceAtLeast(1),
            point = obj.intVal("battle_point", 0),
            upgradeCost = obj.intVal("battle_upgrade", 0),
            cp = obj.intVal("battle_cp", 0),
            cpUp = obj.intVal("battle_cp_up", 0),
            hp = obj.intVal("battle_hp", 0),
            hpUp = obj.intVal("battle_hp_up", 0),
            hpMax = obj.intVal("battle_hp_max", 1).coerceAtLeast(1),
            atk = obj.intVal("battle_atk", 0),
            atkUp = obj.intVal("battle_atk_up", 0),
            atkMax = obj.intVal("battle_atk_max", 1).coerceAtLeast(1),
            def = obj.intVal("battle_def", 0),
            defUp = obj.intVal("battle_def_up", 0),
            defMax = obj.intVal("battle_def_max", 1).coerceAtLeast(1),
            spd = obj.intVal("battle_spd", 0),
            spdUp = obj.intVal("battle_spd_up", 0),
            spdMax = obj.intVal("battle_spd_max", 1).coerceAtLeast(1),
        )
    }

    fun parseLoadingAssets(data: JsonObject): List<BattleAssetPlayer> =
        buildList {
            for (key in data.keySet()) {
                val playerObj = data.obj(key) ?: continue
                val isBot = playerObj.boolVal("is_bot", false)
                val rawName = playerObj.str("name").orEmpty()
                val displayName = if (isBot && !rawName.startsWith("[BOT]")) "[BOT] $rawName" else rawName
                val pokemons =
                    buildList {
                        val arr = playerObj.arr("pokemon")
                        if (arr != null) {
                            for (el in arr) {
                                val pk = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                                val id = pk.str("id").orEmpty()
                                val no = pk.str("no").orEmpty()
                                val anim = pk.obj("anim")
                                add(
                                    BattleAssetPokemon(
                                        id = id,
                                        no = no,
                                        name = pk.str("name").orEmpty(),
                                        lv = pk.intVal("lv", 1),
                                        exp = pk.intVal("exp", 0),
                                        expMax = pk.intVal("exp_max", 100).coerceAtLeast(1),
                                        upgrade = pk.intVal("upgrade", 0),
                                        avaUrl = spriteUrl("ava", anim?.str("ava") ?: no),
                                        fntUrl = spriteUrl("fnt", anim?.str("fnt") ?: no),
                                        bckUrl = spriteUrl("bck", anim?.str("bck") ?: no),
                                        wlkUrl = spriteUrl("wlk", anim?.str("wlk") ?: no),
                                        atkUrl = spriteUrl("atk", anim?.str("atk") ?: no),
                                    ),
                                )
                            }
                        }
                    }
                add(
                    BattleAssetPlayer(
                        userId = key,
                        name = displayName,
                        rank = playerObj.str("rank").orEmpty(),
                        pro = playerObj.str("pro").orEmpty(),
                        isBot = isBot,
                        pokemons = pokemons,
                    ),
                )
            }
        }
}
