package com.uwu.animex.data.battle

import androidx.compose.runtime.Immutable

enum class BattleMode(
    val wireValue: String,
) {
    RANK("RANK"),
    TRAINING("TRAINING"),
    VS("VS"),
    STREAM("STREAM"),
    ;

    companion object {
        fun fromWire(raw: String?): BattleMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: RANK
    }
}

enum class BattleSkill(
    val wireKey: String,
) {
    WEAK_POINT("BOOST_CRIT"),
    INSTINCT("BOOST_ENEMY_GRAZE"),
    FULL_RESTORE("HEAL_ALL"),
    MANA_BREAK("RESET_ENEMY_MP"),
    ;

    companion object {
        fun fromWire(raw: String?): BattleSkill? =
            entries.firstOrNull { it.wireKey.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class BattleResult {
    WIN,
    LOSE,
    DRAW,
}

@Immutable
data class BattleSlot(
    val index: Int,
    val id: String = "",
    val no: String = "",
    val name: String = "",
    val lv: Int = 0,
    val mode: Int = 0,
) {
    val isEmpty: Boolean get() = id.isBlank() || id == "0"
    val isDefense: Boolean get() = mode == 1
}

@Immutable
data class BattleSliderItem(
    val id: String,
    val image: String,
    val type: String = "",
    val link: String = "",
)

@Immutable
data class BattleBannedPokemon(
    val id: String,
    val no: String,
    val name: String,
    val votes: Int = 0,
)

@Immutable
data class BattleInfo(
    val rank: String = "0",
    val ranking: String = "-",
    val rankInfo: String = "",
    val win: String = "0",
    val lose: String = "0",
    val coin: String = "0",
    val limitMessage: String = "",
    val slot1: BattleSlot = BattleSlot(1),
    val slot2: BattleSlot = BattleSlot(2),
    val slot3: BattleSlot = BattleSlot(3),
    val banned: List<BattleBannedPokemon> = emptyList(),
) {
    val slots: List<BattleSlot> get() = listOf(slot1, slot2, slot3)
}

@Immutable
data class BattlePokemon(
    val id: String,
    val no: String,
    val name: String,
    val lv: Int = 1,
    val mode: Int = 0,
    val exp: Int = 0,
    val expMax: Int = 100,
    val point: Int = 0,
    val upgradeCost: Int = 0,
    val cp: Int = 0,
    val cpUp: Int = 0,
    val hp: Int = 0,
    val hpUp: Int = 0,
    val hpMax: Int = 1,
    val atk: Int = 0,
    val atkUp: Int = 0,
    val atkMax: Int = 1,
    val def: Int = 0,
    val defUp: Int = 0,
    val defMax: Int = 1,
    val spd: Int = 0,
    val spdUp: Int = 0,
    val spdMax: Int = 1,
)

@Immutable
data class BattleRankEntry(
    val userId: String,
    val username: String,
    val rank: String,
    val bp: String,
    val pro: String = "",
    val teamImages: List<String> = emptyList(),
)

@Immutable
data class BattleHistoryEntry(
    val userId: String,
    val username: String,
    val rank: String,
    val status: String,
    val type: String,
    val time: String,
    val pro: String = "",
    val teamImages: List<String> = emptyList(),
)

@Immutable
data class BattleRoomInfo(
    val roomId: String,
    val userId: String = "",
    val userName: String = "",
    val userRank: String = "",
    val userPro: String = "",
    val enemyId: String = "",
    val enemyName: String = "",
    val enemyRank: String = "",
    val enemyPro: String = "",
)

@Immutable
data class BattleAssetPokemon(
    val id: String,
    val no: String,
    val name: String,
    val lv: Int = 1,
    val exp: Int = 0,
    val expMax: Int = 100,
    val upgrade: Int = 0,
    val avaUrl: String = "",
    val fntUrl: String = "",
    val bckUrl: String = "",
    val wlkUrl: String = "",
    val atkUrl: String = "",
)

@Immutable
data class BattleAssetPlayer(
    val userId: String,
    val name: String,
    val rank: String,
    val pro: String,
    val isBot: Boolean,
    val pokemons: List<BattleAssetPokemon>,
)

@Immutable
data class BattlePokemonTick(
    val id: String,
    val cp: Int,
    val hp: Int,
    val maxHp: Int,
    val mp: Int,
    val maxMp: Int,
    val position: Int,
    val isPlay: Boolean,
    val isLose: Boolean,
)

@Immutable
data class BattlePlayerTick(
    val userId: String,
    val mp: Int,
    val maxMp: Int,
    val isEnemy: Boolean,
    val pokemons: List<BattlePokemonTick>,
)

@Immutable
data class BattleDamageEvent(
    val id: Long,
    val pokemonId: String,
    val damage: Int,
    val isCrit: Boolean,
    val isGraze: Boolean,
    val isMiss: Boolean,
)

@Immutable
data class BattleEmojiEvent(
    val id: Long,
    val userId: String,
    val emojiIndex: Int,
)

@Immutable
data class BattleSkillEvent(
    val id: Long,
    val userId: String,
    val skill: BattleSkill,
)
