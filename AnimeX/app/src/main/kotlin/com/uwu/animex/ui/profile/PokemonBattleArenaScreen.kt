@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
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

        // Band 3: 10-Tile Horizontal Arena Track (weight 1f)
        BattleTenTileFieldBand(
            myPokemons = state.me.pokemons,
            enemyPokemons = state.enemy.pokemons,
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
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.3f)),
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
        border = BorderStroke(1.dp, cs.error.copy(alpha = 0.28f)),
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
        border = if (pokemon.isPlay && !pokemon.isLose) BorderStroke(1.dp, accent.copy(alpha = 0.6f)) else null,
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
                ArenaSprite(
                    url = pokemon.spriteUrl,
                    contentDescription = pokemon.displayName,
                    modifier = Modifier.size(26.dp),
                )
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
    popup: BattleCombatPopup?,
    activeSkillBanner: String?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val fieldGrad =
        Brush.verticalGradient(
            colors =
                listOf(
                    cs.surfaceContainerLow,
                    cs.primaryContainer.copy(alpha = 0.24f),
                    cs.surfaceContainer,
                ),
        )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
        modifier = modifier,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(fieldGrad)
                    .padding(12.dp),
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

            // 10-Tile Horizontal Track (0..9)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (tile in 0 until 10) {
                    val myOnTile = myPokemons.filter { it.isPlay && !it.isLose && it.position == tile }
                    val enemyOnTile = enemyPokemons.filter { it.isPlay && !it.isLose && it.position == tile }
                    val occupied = myOnTile.isNotEmpty() || enemyOnTile.isNotEmpty()

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Box(
                            modifier = Modifier.height(74.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            myOnTile.firstOrNull()?.let { pk ->
                                ArenaSprite(
                                    url = pk.fieldSpriteUrl,
                                    contentDescription = pk.displayName,
                                    modifier = Modifier.size(44.dp),
                                )
                            }
                            enemyOnTile.firstOrNull()?.let { pk ->
                                ArenaSprite(
                                    url = pk.fieldSpriteUrl,
                                    contentDescription = pk.displayName,
                                    modifier =
                                        Modifier
                                            .size(44.dp)
                                            .graphicsLayer { scaleX = -1f },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            myOnTile.isNotEmpty() -> cs.primary
                                            enemyOnTile.isNotEmpty() -> cs.error
                                            else -> cs.outlineVariant.copy(alpha = if (tile % 2 == 0) 0.45f else 0.25f)
                                        },
                                    )
                                    .border(
                                        width = if (occupied) 1.dp else 0.dp,
                                        color = if (occupied) cs.onSurface.copy(alpha = 0.25f) else Color.Transparent,
                                        shape = RoundedCornerShape(4.dp),
                                    ),
                        )
                        Text(
                            text = "${tile + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                }
            }
        }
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
    var skillsExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.32f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Player header + Trainer SP bar + Inline Skill toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

                if (skillsExpanded) {
                    FilledTonalButton(
                        onClick = hapticClick { skillsExpanded = false },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(
                            imageVector = SolarIcons.LineDuotone.Bolt.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get(R.string.str_battle_skill_btn),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Button(
                        onClick = hapticClick { skillsExpanded = true },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(
                            imageVector = SolarIcons.LineDuotone.Bolt.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = AppStrings.get(R.string.str_battle_skill_btn),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // Inline expandable Trainer Skill 2x2 bar (keeps 10-tile arena 100% visible)
            AnimatedVisibility(
                visible = skillsExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val skills =
                    listOf(
                        Triple(BattleTrainerSkill.HEAL_ALL, R.string.str_battle_skill_heal_desc, SolarIcons.LineDuotone.CheckCircle.imageVector),
                        Triple(BattleTrainerSkill.RESET_ENEMY_MP, R.string.str_battle_skill_mana_desc, SolarIcons.LineDuotone.ForbiddenCircle.imageVector),
                        Triple(BattleTrainerSkill.BOOST_ENEMY_GRAZE, R.string.str_battle_skill_instinct_desc, SolarIcons.LineDuotone.Star.imageVector),
                        Triple(BattleTrainerSkill.BOOST_CRIT, R.string.str_battle_skill_weakpoint_desc, SolarIcons.LineDuotone.Bolt.imageVector),
                    )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    skills.chunked(2).forEachIndexed { rowIdx, rowSkills ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowSkills.forEachIndexed { colIdx, (skill, descRes, icon) ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cs.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .hapticClick {
                                                onUseSkill(skill)
                                                skillsExpanded = false
                                            },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ShapedIconBadge(
                                            icon = icon,
                                            style = if ((rowIdx + colIdx) % 2 == 0) BadgeStyle.Default else BadgeStyle.Tertiary,
                                            size = 30.dp,
                                            iconSize = 15.dp,
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = skill.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = AppStrings.get(descRes),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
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
                        border =
                            if (canSummon) {
                                BorderStroke(1.dp, cs.primary.copy(alpha = 0.55f))
                            } else {
                                null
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
                            ArenaSprite(
                                url = pk.spriteUrl,
                                contentDescription = pk.displayName,
                                modifier = Modifier.size(40.dp),
                            )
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
                                .height(108.dp)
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
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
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
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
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
