@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattleCombatPopup
import com.uwu.animex.data.user.BattlePhase
import com.uwu.animex.data.user.BattleRealtimeClient
import com.uwu.animex.data.user.BattleRealtimeState
import com.uwu.animex.data.user.BattleTrainerSkill
import com.uwu.animex.data.user.RealtimePlayerState
import com.uwu.animex.data.user.RealtimePokemonState
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bolt
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.ForbiddenCircle
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.SmileCircle
import io.github.wolfeleo2.solaricons.lineduotone.Star
import java.util.Calendar
import kotlinx.coroutines.delay

private val BATTLE_QUICK_EMOJIS = listOf("GG", "!", "?", "OK")

@Composable
fun PokemonBattleArenaScreen(
    roomId: String,
    mode: String,
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val client = remember(roomId, mode) { BattleRealtimeClient(roomId = roomId, mode = mode) }
    val state by client.state.collectAsStateWithLifecycle()

    DisposableEffect(client) {
        client.connect()
        onDispose {
            client.disconnect()
        }
    }

    LaunchedEffect(state.phase) {
        if (state.phase == BattlePhase.BATTLING) {
            while (true) {
                delay(5_000L)
                client.sendPing()
            }
        }
    }

    LaunchedEffect(state.noticeMessage) {
        val msg = state.noticeMessage ?: return@LaunchedEffect
        snackbar.show(this, msg)
        client.clearNotice()
    }

    Scaffold(
        containerColor = screenContainerColor(),
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
    ) { _ ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
        ) {
            when (state.phase) {
                BattlePhase.CONNECTING,
                BattlePhase.WAITING,
                BattlePhase.LOADING,
                -> {
                    BattleMatchmakingView(
                        state = state,
                        onCancel = {
                            client.cancelMatch()
                            onBack()
                        },
                    )
                }

                BattlePhase.BATTLING -> {
                    BattleLiveArenaContent(
                        state = state,
                        onSummon = { pkId -> client.summonPokemon(pkId) },
                        onUseSkill = { skill -> client.useSkill(skill) },
                        onSendEmoji = { idx -> client.sendEmoji(idx) },
                        onExit = {
                            client.cancelMatch()
                            onBack()
                        },
                    )
                }

                BattlePhase.DONE -> {
                    BattleDoneView(
                        state = state,
                        onFinish = onBack,
                    )
                }

                BattlePhase.CANCELLED -> {
                    BattleStatusCardView(
                        title = AppStrings.get(R.string.str_battle_cancelled_title),
                        subtitle = AppStrings.get(R.string.str_battle_cancelled_desc),
                        isError = false,
                        onRetry = null,
                        onBack = onBack,
                    )
                }

                BattlePhase.ERROR -> {
                    BattleStatusCardView(
                        title = AppStrings.get(R.string.str_battle_error_title),
                        subtitle = state.errorMessage ?: AppStrings.get(R.string.str_server_returned_error),
                        isError = true,
                        onRetry = { client.connect() },
                        onBack = onBack,
                    )
                }
            }
        }
    }

}

@Composable
private fun BattleMatchmakingView(
    state: BattleRealtimeState,
    onCancel: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val statusTitle =
        when (state.phase) {
            BattlePhase.CONNECTING -> AppStrings.get(R.string.str_battle_connecting)
            BattlePhase.WAITING -> AppStrings.get(R.string.str_battle_searching)
            BattlePhase.LOADING -> AppStrings.get(R.string.str_battle_loading_arena)
            else -> AppStrings.get(R.string.str_battle_connecting)
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                ) {
                    Text(
                        text = state.mode.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                Box(
                    modifier =
                        Modifier
                            .size(72.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(cs.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppLoadingIndicator(Modifier.size(34.dp), color = cs.primary)
                }

                Text(
                    text = statusTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text =
                        if (state.enemy.name.isNotBlank()) {
                            "${state.me.name.ifBlank { "You" }}  vs  ${state.enemy.name}"
                        } else {
                            "Room #${state.roomId}"
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(4.dp))

                OutlinedButton(
                    onClick = hapticClick { onCancel() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_cancel_match),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleLiveArenaContent(
    state: BattleRealtimeState,
    onSummon: (String) -> Unit,
    onUseSkill: (BattleTrainerSkill) -> Unit,
    onSendEmoji: (Int) -> Unit,
    onExit: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Band 1: Top HUD (Mode, Countdown Timer, Ping, Surrender/Exit)
        BattleTopHudBand(
            mode = state.mode,
            timerSec = state.timerSec,
            pingMs = state.pingMs,
            onExit = onExit,
        )

        // Band 2: Enemy Info + 3 Enemy Pokemon Status Cards
        BattleEnemyBand(
            enemy = state.enemy,
            emojiIndex = state.enemyEmojiIndex,
        )

        var activeAttackId by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(state.attackSeq, state.attackingPokemonId) {
            val id = state.attackingPokemonId
            if (!id.isNullOrBlank()) {
                activeAttackId = id
                delay(450L)
                if (activeAttackId == id) activeAttackId = null
            } else {
                activeAttackId = null
            }
        }

        // Band 3: 10-Tile Horizontal Arena Track (weight 1f)
        BattleTenTileFieldBand(
            myPokemons = state.me.pokemons,
            enemyPokemons = state.enemy.pokemons,
            attackingPokemonId = activeAttackId,
            popup = state.lastPopup,
            activeSkillBanner = state.activeSkillBanner,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )

        // Band 4: Player CP Bar + 3 Interactive Summon Cards + Emoji & Trainer Skill Controls
        BattlePlayerBand(
            me = state.me,
            onSummon = onSummon,
            onUseSkill = onUseSkill,
            onSendEmoji = onSendEmoji,
        )
    }
}

@Composable
private fun BattleTopHudBand(
    mode: String,
    timerSec: Int,
    pingMs: Int?,
    onExit: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val mm = (timerSec.coerceAtLeast(0)) / 60
    val ss = (timerSec.coerceAtLeast(0)) % 60
    val timerText = "%02d:%02d".format(mm, ss)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                ) {
                    Text(
                        text = mode.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (pingMs != null) {
                    Text(
                        text = "$pingMs ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pingMs < 150) cs.primary else cs.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = cs.surfaceContainerHighest,
            ) {
                Text(
                    text = timerText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (timerSec <= 20) cs.error else cs.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                )
            }

            FilledTonalButton(
                onClick = hapticClick { onExit() },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.height(34.dp),
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_exit),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun BattleEnemyBand(
    enemy: RealtimePlayerState,
    emojiIndex: Int?,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    ShapedIconBadge(
                        icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                        style = BadgeStyle.Error,
                        size = 32.dp,
                        iconSize = 16.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = enemy.name.ifBlank { AppStrings.get(R.string.str_battle_opponent) },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (enemy.rank.isNotBlank()) {
                            Text(
                                text = enemy.rank,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (emojiIndex != null && emojiIndex in BATTLE_QUICK_EMOJIS.indices) {
                        Surface(
                            shape = CircleShape,
                            color = cs.tertiaryContainer,
                            contentColor = cs.onTertiaryContainer,
                        ) {
                            Text(
                                text = BATTLE_QUICK_EMOJIS[emojiIndex],
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = "SP ${enemy.cp}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.error,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val list = enemy.pokemons.take(3)
                list.forEach { pk ->
                    BattleMiniPokemonCard(
                        pokemon = pk,
                        accent = cs.error,
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat((3 - list.size).coerceAtLeast(0)) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainerHighest.copy(alpha = 0.45f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleMiniPokemonCard(
    pokemon: RealtimePokemonState,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val dim = if (pokemon.isLose) 0.42f else 1f
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (pokemon.isPlay && !pokemon.isLose) accent.copy(alpha = 0.14f) else cs.surfaceContainerHighest.copy(alpha = 0.55f),
        modifier = modifier.alpha(dim),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.surfaceContainerLow.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    ArenaSprite(
                        url = pokemon.spriteUrl,
                        contentDescription = pokemon.displayName,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = pokemon.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (pokemon.isLose) "KO" else "Lv.${pokemon.meta?.lv ?: 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pokemon.isLose) cs.error else cs.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { pokemon.hpFraction },
                color = accent,
                trackColor = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            )
            LinearProgressIndicator(
                progress = { pokemon.mpFraction },
                color = cs.tertiary,
                trackColor = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
            )
        }
    }
}

@Composable
private fun BattleTenTileFieldBand(
    myPokemons: List<RealtimePokemonState>,
    enemyPokemons: List<RealtimePokemonState>,
    attackingPokemonId: String?,
    popup: BattleCombatPopup?,
    activeSkillBanner: String?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val isDaytime =
        remember {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            hour in 6..17
        }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.surfaceContainer,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Layered Day / Night Pokemon Battleground Backdrop (mirrors ANIMEIN day/night arena stage)
            BattleArenaStageBackdrop(
                isDaytime = isDaytime,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                // Active trainer skill banner
                AnimatedVisibility(
                    visible = !activeSkillBanner.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Bolt.imageVector,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = activeSkillBanner.orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Floating combat damage / CRIT / GRAZE / MISS indicator
                if (popup != null) {
                    Surface(
                        shape = CircleShape,
                        color =
                            when {
                                popup.isCrit -> cs.error
                                popup.isMiss -> cs.surfaceContainerHighest
                                popup.isGraze -> cs.tertiaryContainer
                                else -> cs.primaryContainer
                            },
                        contentColor =
                            when {
                                popup.isCrit -> cs.onError
                                popup.isMiss -> cs.onSurfaceVariant
                                popup.isGraze -> cs.onTertiaryContainer
                                else -> cs.onPrimaryContainer
                            },
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Text(
                            text = popup.text,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                // 10-Tile Horizontal Battle Track (0..9) grounded on the arena lane
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    for (tile in 0 until 10) {
                        val myOnTile = myPokemons.filter { it.isPlay && !it.isLose && it.position == tile }
                        val enemyOnTile = enemyPokemons.filter { it.isPlay && !it.isLose && it.position == tile }
                        val myActive = myOnTile.firstOrNull()
                        val enemyActive = enemyOnTile.firstOrNull()

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Box(
                                modifier = Modifier.height(82.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                // Ground shadow when occupied
                                if (myActive != null || enemyActive != null) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(28.dp)
                                                .height(7.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.28f)),
                                    )
                                }

                                myActive?.let { pk ->
                                    val isAtk = pk.id == attackingPokemonId
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        LinearProgressIndicator(
                                            progress = { pk.hpFraction },
                                            color = Color(0xFF4ADE80),
                                            trackColor = Color.Black.copy(alpha = 0.45f),
                                            modifier = Modifier.width(28.dp).height(3.dp).clip(CircleShape),
                                        )
                                        ArenaSprite(
                                            url = if (isAtk) pk.attackSpriteUrl else pk.fieldSpriteUrl,
                                            contentDescription = pk.displayName,
                                            modifier =
                                                Modifier
                                                    .size(56.dp)
                                                    .graphicsLayer {
                                                        val s = if (isAtk) 1.15f else 1f
                                                        scaleX = s
                                                        scaleY = s
                                                    },
                                        )
                                    }
                                }

                                enemyActive?.let { pk ->
                                    val isAtk = pk.id == attackingPokemonId
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        LinearProgressIndicator(
                                            progress = { pk.hpFraction },
                                            color = Color(0xFFF87171),
                                            trackColor = Color.Black.copy(alpha = 0.45f),
                                            modifier = Modifier.width(28.dp).height(3.dp).clip(CircleShape),
                                        )
                                        ArenaSprite(
                                            url = if (isAtk) pk.attackSpriteUrl else pk.fieldSpriteUrl,
                                            contentDescription = pk.displayName,
                                            modifier =
                                                Modifier
                                                    .size(56.dp)
                                                    .graphicsLayer {
                                                        val s = if (isAtk) 1.15f else 1f
                                                        scaleX = -s
                                                        scaleY = s
                                                    },
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            when {
                                                myActive != null && enemyActive != null -> cs.tertiary
                                                myActive != null -> cs.primary
                                                enemyActive != null -> cs.error
                                                isDaytime -> Color.White.copy(alpha = if (tile % 2 == 0) 0.42f else 0.24f)
                                                else -> Color.White.copy(alpha = if (tile % 2 == 0) 0.24f else 0.12f)
                                            },
                                        ),
                            )

                            Text(
                                text = "${tile + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (myActive != null || enemyActive != null) FontWeight.Bold else FontWeight.Normal,
                                color = Color.White.copy(alpha = if (myActive != null || enemyActive != null) 0.95f else 0.72f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleArenaStageBackdrop(
    isDaytime: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.56f
        val laneTopY = h * 0.72f

        // 1. Sky gradient
        val skyColors =
            if (isDaytime) {
                listOf(Color(0xFF4CA8F5), Color(0xFF8CD0FF), Color(0xFFD6F2FF))
            } else {
                listOf(Color(0xFF0C152B), Color(0xFF192B52), Color(0xFF284274))
            }
        drawRect(
            brush = Brush.verticalGradient(colors = skyColors, startY = 0f, endY = horizonY),
            size = Size(w, horizonY + 8f),
        )

        // 2. Celestial & atmospheric accents (Sun + clouds for Day; Moon + stars for Night)
        if (isDaytime) {
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFFFF5B8).copy(alpha = 0.85f), Color.Transparent),
                        center = Offset(w * 0.82f, h * 0.18f),
                        radius = w * 0.16f,
                    ),
                radius = w * 0.16f,
                center = Offset(w * 0.82f, h * 0.18f),
            )
            drawCircle(
                color = Color(0xFFFFFBE0),
                radius = w * 0.042f,
                center = Offset(w * 0.82f, h * 0.18f),
            )
            // Soft stylized clouds
            val cloudColor = Color.White.copy(alpha = 0.62f)
            drawRoundRect(
                color = cloudColor,
                topLeft = Offset(w * 0.10f, h * 0.14f),
                size = Size(w * 0.22f, h * 0.075f),
                cornerRadius = CornerRadius(h * 0.04f, h * 0.04f),
            )
            drawRoundRect(
                color = cloudColor.copy(alpha = 0.48f),
                topLeft = Offset(w * 0.46f, h * 0.20f),
                size = Size(w * 0.18f, h * 0.06f),
                cornerRadius = CornerRadius(h * 0.03f, h * 0.03f),
            )
        } else {
            // Crescent moon glow
            val moonCenter = Offset(w * 0.82f, h * 0.19f)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFBFD9FF).copy(alpha = 0.45f), Color.Transparent),
                        center = moonCenter,
                        radius = w * 0.14f,
                    ),
                radius = w * 0.14f,
                center = moonCenter,
            )
            drawCircle(
                color = Color(0xFFE6F0FF),
                radius = w * 0.036f,
                center = moonCenter,
            )
            drawCircle(
                color = Color(0xFF152547),
                radius = w * 0.031f,
                center = Offset(moonCenter.x + w * 0.015f, moonCenter.y - h * 0.012f),
            )
            // Twinkling starfield
            val stars =
                listOf(
                    Triple(0.10f, 0.14f, 2.6f),
                    Triple(0.22f, 0.24f, 2.0f),
                    Triple(0.35f, 0.11f, 3.0f),
                    Triple(0.49f, 0.22f, 2.2f),
                    Triple(0.61f, 0.13f, 2.8f),
                    Triple(0.70f, 0.27f, 1.8f),
                    Triple(0.92f, 0.12f, 2.4f),
                    Triple(0.16f, 0.34f, 1.8f),
                )
            stars.forEach { (sx, sy, r) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.78f),
                    radius = r,
                    center = Offset(w * sx, h * sy),
                )
            }
        }

        // 3. Distant rolling hills (back layer)
        val backHillPath =
            Path().apply {
                moveTo(0f, horizonY)
                quadraticTo(w * 0.22f, horizonY - h * 0.18f, w * 0.48f, horizonY - h * 0.05f)
                quadraticTo(w * 0.76f, horizonY - h * 0.20f, w, horizonY - h * 0.04f)
                lineTo(w, horizonY + 12f)
                lineTo(0f, horizonY + 12f)
                close()
            }
        drawPath(
            path = backHillPath,
            color = if (isDaytime) Color(0xFF4AA868) else Color(0xFF1A344D),
        )

        // 4. Midground hills (front layer)
        val frontHillPath =
            Path().apply {
                moveTo(0f, horizonY + h * 0.02f)
                quadraticTo(w * 0.30f, horizonY - h * 0.09f, w * 0.62f, horizonY + h * 0.01f)
                quadraticTo(w * 0.85f, horizonY - h * 0.10f, w, horizonY + h * 0.02f)
                lineTo(w, laneTopY)
                lineTo(0f, laneTopY)
                close()
            }
        drawPath(
            path = frontHillPath,
            color = if (isDaytime) Color(0xFF3C9456) else Color(0xFF142A3D),
        )

        // 5. Lush grass meadow
        val grassColors =
            if (isDaytime) {
                listOf(Color(0xFF56BD63), Color(0xFF3B954B))
            } else {
                listOf(Color(0xFF1E4C46), Color(0xFF133333))
            }
        drawRect(
            brush = Brush.verticalGradient(colors = grassColors, startY = horizonY, endY = h),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )

        // 6. Grounded battle arena lane across the lower third
        val laneColors =
            if (isDaytime) {
                listOf(Color(0xFF70563F).copy(alpha = 0.88f), Color(0xFF4E3B2C).copy(alpha = 0.95f))
            } else {
                listOf(Color(0xFF1E2D3D).copy(alpha = 0.90f), Color(0xFF121C29).copy(alpha = 0.96f))
            }
        drawRect(
            brush = Brush.verticalGradient(colors = laneColors, startY = laneTopY, endY = h),
            topLeft = Offset(0f, laneTopY),
            size = Size(w, h - laneTopY),
        )

        // Subtle horizon highlight line on the arena lane edge
        drawRect(
            color = Color.White.copy(alpha = if (isDaytime) 0.18f else 0.10f),
            topLeft = Offset(0f, laneTopY),
            size = Size(w, 2.5f),
        )
    }
}

@Composable
private fun BattlePlayerBand(
    me: RealtimePlayerState,
    onSummon: (String) -> Unit,
    onUseSkill: (BattleTrainerSkill) -> Unit,
    onSendEmoji: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val skills =
        listOf(
            Triple(BattleTrainerSkill.HEAL_ALL, R.string.str_battle_skill_heal_desc, SolarIcons.LineDuotone.CheckCircle.imageVector),
            Triple(BattleTrainerSkill.RESET_ENEMY_MP, R.string.str_battle_skill_mana_desc, SolarIcons.LineDuotone.ForbiddenCircle.imageVector),
            Triple(BattleTrainerSkill.BOOST_ENEMY_GRAZE, R.string.str_battle_skill_instinct_desc, SolarIcons.LineDuotone.Star.imageVector),
            Triple(BattleTrainerSkill.BOOST_CRIT, R.string.str_battle_skill_weakpoint_desc, SolarIcons.LineDuotone.Bolt.imageVector),
        )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Player header + Trainer SP bar
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = me.name.ifBlank { AppStrings.get(R.string.str_battle_you) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "SP ${me.cp}/100",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary,
                    )
                }
                LinearProgressIndicator(
                    progress = { (me.cp / 100f).coerceIn(0f, 1f) },
                    color = cs.primary,
                    trackColor = cs.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                )
            }

            // Always-visible 4-column Trainer Skill bar (1-tap, arena stays 100% visible)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                skills.forEachIndexed { idx, (skill, _, icon) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainerHigh,
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .hapticClick { onUseSkill(skill) },
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ShapedIconBadge(
                                icon = icon,
                                style = if (idx % 2 == 0) BadgeStyle.Default else BadgeStyle.Tertiary,
                                size = 28.dp,
                                iconSize = 14.dp,
                            )
                            Text(
                                text = skill.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // 3 Interactive Summon Pokemon Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val list = me.pokemons.take(3)
                list.forEach { pk ->
                    val canSummon = !pk.isLose && !pk.isPlay
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color =
                            when {
                                pk.isLose -> cs.surfaceContainerHighest.copy(alpha = 0.4f)
                                pk.isPlay -> cs.primaryContainer
                                else -> cs.surfaceContainerHigh
                            },
                        modifier =
                            Modifier
                                .weight(1f)
                                .alpha(if (pk.isLose) 0.48f else 1f)
                                .clip(RoundedCornerShape(18.dp))
                                .then(
                                    if (canSummon) {
                                        Modifier.hapticClick { onSummon(pk.id) }
                                    } else {
                                        Modifier
                                    },
                                ),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (pk.isPlay) {
                                                cs.surfaceContainerLowest.copy(alpha = 0.55f)
                                            } else {
                                                cs.surfaceContainerLow.copy(alpha = 0.85f)
                                            },
                                        ),
                                contentAlignment = Alignment.Center,
                            ) {
                                ArenaSprite(
                                    url = pk.spriteUrl,
                                    contentDescription = pk.displayName,
                                    modifier = Modifier.size(40.dp),
                                )
                            }
                            Text(
                                text = pk.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (pk.isPlay) cs.onPrimaryContainer else cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            LinearProgressIndicator(
                                progress = { pk.hpFraction },
                                color = if (pk.hpFraction < 0.3f) cs.error else cs.primary,
                                trackColor = cs.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                            )
                            LinearProgressIndicator(
                                progress = { pk.mpFraction },
                                color = cs.tertiary,
                                trackColor = cs.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                            )
                            Text(
                                text =
                                    when {
                                        pk.isLose -> "KO"
                                        pk.isPlay -> AppStrings.get(R.string.str_battle_active_tag)
                                        else -> "READY !!"
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color =
                                    when {
                                        pk.isLose -> cs.error
                                        pk.isPlay -> cs.onPrimaryContainer
                                        else -> cs.primary
                                    },
                            )
                        }
                    }
                }
                repeat((3 - list.size).coerceAtLeast(0)) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(104.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(cs.surfaceContainerHighest.copy(alpha = 0.4f)),
                    )
                }
            }

            // Quick Emoji Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.SmileCircle.imageVector,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                BATTLE_QUICK_EMOJIS.forEachIndexed { idx, label ->
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .hapticClick { onSendEmoji(idx) },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleDoneView(
    state: BattleRealtimeState,
    onFinish: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val (headline, accent, badgeStyle) =
        when {
            state.isDraw -> Triple("D.R.A.W", cs.tertiary, BadgeStyle.Tertiary)
            state.isVictory -> Triple("W.I.N", cs.primary, BadgeStyle.Default)
            else -> Triple("L.O.S.E", cs.error, BadgeStyle.Error)
        }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                ShapedIconBadge(
                    icon = SolarIcons.LineDuotone.CupStar.imageVector,
                    style = badgeStyle,
                    size = 64.dp,
                    iconSize = 32.dp,
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent,
                )
                Text(
                    text = "${state.me.name.ifBlank { "You" }}  vs  ${state.enemy.name.ifBlank { "Opponent" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = hapticClick { onFinish() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_back_lobby),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleStatusCardView(
    title: String,
    subtitle: String,
    isError: Boolean,
    onRetry: (() -> Unit)?,
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShapedIconBadge(
                    icon =
                        if (isError) {
                            SolarIcons.LineDuotone.ForbiddenCircle.imageVector
                        } else {
                            SolarIcons.LineDuotone.Restart.imageVector
                        },
                    style = if (isError) BadgeStyle.Error else BadgeStyle.Default,
                    size = 56.dp,
                    iconSize = 26.dp,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (onRetry != null) {
                    Button(
                        onClick = hapticClick { onRetry() },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(
                            text = AppStrings.get(R.string.str_retry),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                OutlinedButton(
                    onClick = hapticClick { onBack() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        text = AppStrings.get(R.string.str_battle_back_lobby),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArenaSprite(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    if (url.isNullOrBlank()) {
        Box(modifier = modifier)
        return
    }
    val ctx = LocalPlatformContext.current
    val request = remember(url, ctx) { ImageRequest.Builder(ctx).data(url).build() }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}
