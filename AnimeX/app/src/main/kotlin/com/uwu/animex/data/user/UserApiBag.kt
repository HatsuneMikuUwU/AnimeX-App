package com.uwu.animex.data.user

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.uwu.animex.core.cache.AnimeinProfileCache
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.ui.common.PokemonAvatar

data class PokemonBagItem(
    val id: String,
    val no: String,
    val name: String,
    val imageGif: String = "",
    val priceCoin: Int = 0,
    val priceGem: Int = 0,
    val noPokemonEvo: String = "",
    val isOwn: Boolean = false,
) {
    val spriteUrl: String?
        get() = PokemonAvatar.resolveUrl(imageGif.ifBlank { no })

    val evoSpriteUrl: String?
        get() = noPokemonEvo.takeIf { it.isNotBlank() && it != "0" }?.let { PokemonAvatar.resolveUrl(it) }

    val canEvolve: Boolean
        get() = isOwn && noPokemonEvo.isNotBlank() && noPokemonEvo != "0"

    val formattedNo: String
        get() {
            val n = no.trim().toIntOrNull()
            return if (n != null) "#%03d".format(n) else "#${no.trim()}"
        }
}

data class PokemonBagData(
    val activeNo: String = "",
    val items: List<PokemonBagItem> = emptyList(),
) {
    val activeItem: PokemonBagItem?
        get() {
            val clean = activeNo.trim()
            if (clean.isEmpty()) return null
            val activeInt = clean.toIntOrNull()
            return items.firstOrNull { item ->
                val itemClean = item.no.trim()
                itemClean == clean || (activeInt != null && itemClean.toIntOrNull() == activeInt)
            }
        }

    val ownedCount: Int
        get() = items.count { it.isOwn }
}

internal object UserApiBag {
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

    private fun parseBag(root: JsonObject): PokemonBagData {
        val data = UserApiCore.dataOf(root) ?: root
        val userObj = data.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
        val activeNo = userObj?.str("no").orEmpty().trim()
        val arr: JsonArray? = data.get("pokemon")?.takeIf { it.isJsonArray }?.asJsonArray
        val items =
            buildList {
                if (arr != null) {
                    for (el in arr) {
                        val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                        val id = obj.str("id").orEmpty().trim()
                        val no = obj.str("no").orEmpty().trim()
                        if (id.isBlank() && no.isBlank()) continue
                        add(
                            PokemonBagItem(
                                id = id.ifBlank { no },
                                no = no,
                                name = obj
                                    .str("name")
                                    .orEmpty()
                                    .trim()
                                    .ifBlank { "#$no" },
                                imageGif = obj.str("image_gif").orEmpty().trim(),
                                priceCoin = obj.intVal("price_coin"),
                                priceGem = obj.intVal("price_gem"),
                                noPokemonEvo = obj.str("no_pokemon_evo").orEmpty().trim(),
                                isOwn = obj.boolVal("is_own", default = false),
                            ),
                        )
                    }
                }
            }
        return PokemonBagData(activeNo = activeNo, items = items)
    }

    suspend fun bagPokemon(forceRefresh: Boolean = false): PokemonBagData {
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        if (!forceRefresh) {
            UserDiskCache.getPokemonBag(cacheKey)?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_BAG_POKEMON),
                authed = true,
            )
        return parseBag(root).also { UserDiskCache.putPokemonBag(cacheKey, it) }
    }

    suspend fun usePokemon(
        pokemonId: String,
        pokemonNo: String,
    ): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BAG_USE),
                form = mapOf("id_pokemon" to pokemonId),
                authed = true,
            )
        UserApiCore.clearActivePokemonCache()
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        val cached = UserDiskCache.getPokemonBag(cacheKey)
        if (cached != null) {
            UserDiskCache.putPokemonBag(cacheKey, cached.copy(activeNo = pokemonNo))
        } else {
            UserDiskCache.clearPokemonBag()
        }
        PokemonAvatar.resolveUrl(pokemonNo)?.let { url ->
            UserSession.update { it.copy(image = url) }
        }
        return UserApiCore.messageOf(root)
    }

    suspend fun evolvePokemon(pokemonId: String): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_BAG_EVO),
                form = mapOf("id_pokemon" to pokemonId),
                authed = true,
            )
        UserApiCore.clearActivePokemonCache()
        UserDiskCache.clearPokemonBag()
        UserDiskCache.clearBattleCaches()
        UserDiskCache.clearPokemonShop()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root)
    }
}
