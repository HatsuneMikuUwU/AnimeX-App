package com.uwu.animex.data.user

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.uwu.animex.core.cache.AnimeinProfileCache
import com.uwu.animex.core.cache.UserDiskCache
import com.uwu.animex.core.security.NativeCore
import com.uwu.animex.ui.common.PokemonAvatar
import java.text.NumberFormat
import java.util.Locale

data class PokemonShopItem(
    val id: String,
    val no: String,
    val name: String,
    val imageGif: String = "",
    val priceCoin: Int = 0,
    val priceGem: Int = 0,
    val noPokemonEvo: String = "",
    val discountGem: String = "",
) {
    val spriteUrl: String?
        get() = PokemonAvatar.resolveUrl(imageGif.ifBlank { no })

    val evoSpriteUrl: String?
        get() = noPokemonEvo.takeIf { it.isNotBlank() && it != "0" }?.let { PokemonAvatar.resolveUrl(it) }

    val formattedNo: String
        get() {
            val n = no.trim().toIntOrNull()
            return if (n != null) "#%03d".format(n) else "#${no.trim()}"
        }

    fun canAfford(
        moneyCoin: Int,
        moneyGem: Int,
    ): Boolean = moneyCoin >= priceCoin && moneyGem >= priceGem
}

data class PokemonShopData(
    val moneyCoin: Int = 0,
    val moneyGem: Int = 0,
    val moneyCoinText: String = "0",
    val moneyGemText: String = "0",
    val infoReset: String = "",
    val items: List<PokemonShopItem> = emptyList(),
)

data class CoinPackage(
    val id: String,
    val playstoreId: String = "",
    val name: String,
    val description: String = "",
    val currency: String = "",
    val price: String = "",
    val strikePrice: String = "",
    val coins: String = "0",
    val image: String = "",
) {
    val formattedPrice: String
        get() = formatCoinAmount(price, currency)

    val formattedStrikePrice: String
        get() = formatCoinAmount(strikePrice, currency)

    companion object {
        private fun formatCoinAmount(
            raw: String,
            currency: String,
        ): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            // If server already includes a currency prefix/symbol, return as-is.
            if (trimmed.any { it.isLetter() || it == '$' || it == '€' || it == '£' || it == '¥' }) {
                return trimmed
            }
            val normalized = trimmed.replace(",", "")
            val amount = normalized.toDoubleOrNull() ?: return trimmed
            val code = currency.trim().uppercase(Locale.ROOT)
            return when (code) {
                "IDR", "RP" -> {
                    val nf = NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID"))
                    "Rp${nf.format(amount.toLong())}"
                }
                "USD" -> String.format(Locale.US, "$%.2f", amount)
                "MYR" -> String.format(Locale.US, "RM %.2f", amount)
                "SGD" -> String.format(Locale.US, "S$%.2f", amount)
                "" -> {
                    if (amount % 1.0 == 0.0) {
                        NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(amount.toLong())
                    } else {
                        String.format(Locale.US, "%.2f", amount)
                    }
                }
                else -> {
                    if (amount % 1.0 == 0.0) {
                        "$code ${NumberFormat.getIntegerInstance(Locale.US).format(amount.toLong())}"
                    } else {
                        String.format(Locale.US, "%s %.2f", code, amount)
                    }
                }
            }
        }
    }
}

internal object UserApiShop {
    private fun JsonObject.str(name: String): String? = with(UserApiCore) { str(name) }

    private fun JsonObject.intVal(name: String): Int =
        get(name)?.takeIf { it.isJsonPrimitive }?.let { prim ->
            runCatching { prim.asInt }.getOrNull()
                ?: prim.asString
                    .trim()
                    .replace(",", "")
                    .replace(".", "")
                    .toIntOrNull()
        } ?: 0

    private fun parseShop(root: JsonObject): PokemonShopData {
        val data = UserApiCore.dataOf(root) ?: root
        val userObj = data.get("user")?.takeIf { it.isJsonObject }?.asJsonObject
        val coinText = userObj?.str("money_coin")?.trim()?.takeIf { it.isNotEmpty() } ?: "0"
        val gemText = userObj?.str("money_gem")?.trim()?.takeIf { it.isNotEmpty() } ?: "0"
        val coinVal = userObj?.intVal("money_coin") ?: coinText.replace(",", "").replace(".", "").toIntOrNull() ?: 0
        val gemVal = userObj?.intVal("money_gem") ?: gemText.replace(",", "").replace(".", "").toIntOrNull() ?: 0
        val infoReset = data
            .str("info_reset")
            ?.trim()
            .orEmpty()
            .takeIf { it != "-" }
            .orEmpty()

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
                            PokemonShopItem(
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
                                discountGem = obj.str("discount_gem").orEmpty().trim(),
                            ),
                        )
                    }
                }
            }

        return PokemonShopData(
            moneyCoin = coinVal,
            moneyGem = gemVal,
            moneyCoinText = coinText,
            moneyGemText = gemText,
            infoReset = infoReset,
            items = items,
        )
    }

    suspend fun shopPokemon(forceRefresh: Boolean = false): PokemonShopData {
        val cacheKey = UserSession.userId()?.takeIf { it.isNotBlank() } ?: "0"
        if (!forceRefresh) {
            UserDiskCache.getPokemonShop(cacheKey)?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.USER_SHOP_POKEMON),
                authed = true,
            )
        val parsed = parseShop(root)
        UserDiskCache.putPokemonShop(cacheKey, parsed)
        return parsed
    }

    suspend fun buyPokemon(pokemonId: String): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_SHOP_BUY),
                form = mapOf("id_pokemon" to pokemonId),
                authed = true,
            )
        UserDiskCache.clearPokemonBag()
        UserDiskCache.clearPokemonShop()
        UserDiskCache.clearBattleCaches()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root)
    }

    suspend fun exchangeCoinToGem(): String? {
        val root =
            UserApiCore.request(
                method = "POST",
                path = NativeCore.path(NativeCore.USER_PROFILE_MONEY),
                form = emptyMap(),
                authed = true,
            )
        UserDiskCache.clearBattleCaches()
        AnimeinProfileCache.clear()
        return UserApiCore.messageOf(root)
    }

    suspend fun coinPackages(
        countryCode: String = Locale.getDefault().country.ifBlank { "ID" },
        forceRefresh: Boolean = false,
    ): List<CoinPackage> {
        val cacheKey = countryCode.trim().uppercase(Locale.ROOT).ifBlank { "ID" }
        if (!forceRefresh) {
            UserDiskCache.getCoinPackages(cacheKey)?.let { return it }
        }
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.COIN_LIST),
                query = mapOf("country_code" to countryCode),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val arr: JsonArray? = data.get("coin")?.takeIf { it.isJsonArray }?.asJsonArray
        val list = buildList {
            if (arr != null) {
                for (el in arr) {
                    val obj = el.takeIf { it.isJsonObject }?.asJsonObject ?: continue
                    val id = obj.str("id").orEmpty().trim()
                    val name = obj.str("name").orEmpty().trim()
                    if (id.isBlank() && name.isBlank()) continue
                    add(
                        CoinPackage(
                            id = id,
                            playstoreId = obj.str("id_playstore").orEmpty().trim(),
                            name = name.ifBlank { "Coin #$id" },
                            description = obj.str("description").orEmpty().trim(),
                            currency =
                                obj.str("currency")?.trim()?.takeIf { it.isNotEmpty() }
                                    ?: if (countryCode.equals("ID", ignoreCase = true)) "IDR" else "",
                            price =
                                obj.str("price_country")?.trim()?.takeIf { it.isNotEmpty() }
                                    ?: obj.str("price").orEmpty().trim(),
                            strikePrice = obj
                                .str(
                                    "price_coret",
                                ).orEmpty()
                                .trim()
                                .takeIf { it != "0" && it != "-" }
                                .orEmpty(),
                            coins = obj
                                .str("coins")
                                .orEmpty()
                                .trim()
                                .ifBlank { "0" },
                            image = obj
                                .str(
                                    "image",
                                ).orEmpty()
                                .trim()
                                .takeIf { !it.equals("null", ignoreCase = true) }
                                .orEmpty(),
                        ),
                    )
                }
            }
        }
        if (list.isNotEmpty()) {
            UserDiskCache.putCoinPackages(cacheKey, list)
        }
        return list
    }

    suspend fun createCoinPaymentLink(coinId: String): String {
        val root =
            UserApiCore.request(
                method = "GET",
                path = NativeCore.path(NativeCore.TRANSACTION_EXTERNAL_CREATE),
                query = mapOf("type" to "coin", "coin" to coinId),
                authed = true,
            )
        val data = UserApiCore.dataOf(root) ?: root
        val tx = data.get("transaction")?.takeIf { it.isJsonObject }?.asJsonObject ?: data
        return tx.str("payment_link").orEmpty().trim()
    }
}
