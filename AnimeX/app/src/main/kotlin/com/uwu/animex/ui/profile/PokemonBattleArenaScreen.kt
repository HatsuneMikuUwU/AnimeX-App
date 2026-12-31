@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.media.MediaPlayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.uwu.animex.ui.common.AppModalBottomSheet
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
import io.github.wolfeleo2.solaricons.lineduotone.VolumeCross
import io.github.wolfeleo2.solaricons.lineduotone.VolumeLoud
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val client = remember(roomId, mode) { BattleRealtimeClient(roomId = roomId, mode = mode) }
    val state by client.state.collectAsStateWithLifecycle()
    val isDaytime =
        remember {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            hour in 6..17
        }
    var isMuted by remember { mutableStateOf(false) }
    var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var currentAudioRes by remember { mutableStateOf<Int?>(null) }

    DisposableEffect(client) {
        client.connect()
        onDispose {
            client.disconnect()
        }
    }

    // Play looping Day/Night BGM during BATTLING, and one-shot Win/Lose/Draw jingle on DONE
    LaunchedEffect(state.phase, state.isDraw, state.isVictory, isDaytime) {
        val targetRes =
            when (state.phase) {
                BattlePhase.BATTLING -> if (isDaytime) R.raw.sd_battle_day else R.raw.sd_battle_night
                BattlePhase.DONE ->
                    when {
                        state.isDraw -> R.raw.sd_battle_draw
                        state.isVictory -> R.raw.sd_battle_win
                        else -> R.raw.sd_battle_lose
                    }
                else -> null
            }
        if (targetRes == currentAudioRes) return@LaunchedEffect
        runCatching {
            activePlayer?.stop()
            activePlayer?.release()
        }
        activePlayer = null
        currentAudioRes = targetRes
        if (targetRes != null) {
            val mp = runCatching { MediaPlayer.create(context, targetRes) }.getOrNull()
            if (mp != null) {
                mp.isLooping = state.phase == BattlePhase.BATTLING
                val vol = if (isMuted) 0f else 1f
                mp.setVolume(vol, vol)
                runCatching { mp.start() }
                activePlayer = mp
            }
        }
    }

    LaunchedEffect(isMuted, activePlayer) {
        val vol = if (isMuted) 0f else 1f
        runCatching { activePlayer?.setVolume(vol, vol) }
    }

    DisposableEffect(lifecycleOwner, activePlayer) {
        val observer =
            LifecycleEventObserver { _, event ->
                val mp = activePlayer ?: return@LifecycleEventObserver
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> runCatching { if (mp.isPlaying) mp.pause() }
                    Lifecycle.Event.ON_RESUME ->
                        if (state.phase == BattlePhase.BATTLING) {
                            runCatching { if (!mp.isPlaying) mp.start() }
                        }
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                activePlayer?.stop()
                activePlayer?.release()
            }
            activePlayer = null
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
                        isDaytime = isDaytime,
                        isMuted = isMuted,
                        onToggleMute = { isMuted = !isMuted },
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
    isDaytime: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onSummon: (String) -> Unit,
    onUseSkill: (BattleTrainerSkill) -> Unit,
    onSendEmoji: (Int) -> Unit,
    onExit: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme

    var activeAttackId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.attackSeq, state.attackingPokemonId) {
        val id = state.attackingPokemonId
        if (!id.isNullOrBlank()) {
            activeAttackId = id
            delay(650L)
            if (activeAttackId == id) activeAttackId = null
        } else {
            activeAttackId = null
        }
    }

    var visibleSkillBanner by remember { mutableStateOf<String?>(null) }
    var visibleSkillIsEnemy by remember { mutableStateOf(false) }
    LaunchedEffect(state.skillSeq, state.activeSkillBanner) {
        val banner = state.activeSkillBanner
        if (!banner.isNullOrBlank()) {
            visibleSkillBanner = banner
            visibleSkillIsEnemy = state.activeSkillIsEnemy
            delay(1600L)
            if (visibleSkillBanner == banner) visibleSkillBanner = null
        }
    }

    var showSkillSheet by remember { mutableStateOf(false) }

    val myActivePokemon =
        state.me.pokemons.firstOrNull { it.isPlay && !it.isLose }
            ?: state.me.pokemons.firstOrNull { !it.isLose }
    val enemyActivePokemon =
        state.enemy.pokemons.firstOrNull { it.isPlay && !it.isLose }
            ?: state.enemy.pokemons.firstOrNull { !it.isLose }
    val attackingPokemon =
        remember(activeAttackId, state.me.pokemons, state.enemy.pokemons) {
            if (activeAttackId.isNullOrBlank()) {
                null
            } else {
                state.me.pokemons.firstOrNull { it.id == activeAttackId }
                    ?: state.enemy.pokemons.firstOrNull { it.id == activeAttackId }
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Band 1: 3D Perspective Duel Stage (City Plaza + Back/Front Sprites + Timer + Skill/Attack Cut-in)
        BattleDuelStageBand(
            timerSec = state.timerSec,
            isDaytime = isDaytime,
            myActive = myActivePokemon,
            enemyActive = enemyActivePokemon,
            attackingPokemon = attackingPokemon,
            skillBanner = visibleSkillBanner,
            skillIsEnemy = visibleSkillIsEnemy,
            onExit = onExit,
            modifier = Modifier.fillMaxWidth().height(206.dp),
        )

        // Band 2: Enemy 3-Slot Roster (left) + Enemy Trainer Card (right)
        BattleEnemyRosterBand(
            enemy = state.enemy,
            emojiIndex = state.enemyEmojiIndex,
        )

        // Band 3: Top-Down 10-Tile Tactical Battle Court (weight 1f)
        BattleTopDownCourtBand(
            isDaytime = isDaytime,
            isMuted = isMuted,
            onToggleMute = onToggleMute,
            pingMs = state.pingMs,
            myPokemons = state.me.pokemons,
            enemyPokemons = state.enemy.pokemons,
            attackingPokemonId = activeAttackId,
            popup = state.lastPopup,
            onSendEmoji = onSendEmoji,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )

        // Band 4: Player Trainer Card (left, taps for Skill Sheet) + 3 Interactive Summon Cards (right)
        BattlePlayerRosterBand(
            me = state.me,
            myEmojiIndex = state.myEmojiIndex,
            onOpenSkills = { showSkillSheet = true },
            onSummon = onSummon,
        )
    }

    if (showSkillSheet) {
        BattleTrainerSkillSheet(
            cp = state.me.cp,
            onDismiss = { showSkillSheet = false },
            onSelectSkill = { skill ->
                showSkillSheet = false
                onUseSkill(skill)
            },
        )
    }
}

@Composable
private fun BattleDuelStageBand(
    timerSec: Int,
    isDaytime: Boolean,
    myActive: RealtimePokemonState?,
    enemyActive: RealtimePokemonState?,
    attackingPokemon: RealtimePokemonState?,
    skillBanner: String?,
    skillIsEnemy: Boolean,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.surfaceContainer,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BattleDuelStageBackdrop(
                isDaytime = isDaytime,
                modifier = Modifier.fillMaxSize(),
            )

            // Enemy active Pokemon (front sprite, mid-right on the plaza ring)
            enemyActive?.let { pk ->
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 50.dp, top = 16.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(52.dp)
                                .height(12.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.28f)),
                    )
                    ArenaSprite(
                        url = pk.frontSpriteUrl,
                        contentDescription = pk.displayName,
                        modifier = Modifier.size(74.dp),
                    )
                }
            }

            // Player active Pokemon (back sprite, foreground bottom-left)
            myActive?.let { pk ->
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 26.dp, bottom = 0.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .width(76.dp)
                                .height(14.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.25f)),
                    )
                    ArenaSprite(
                        url = pk.backSpriteUrl,
                        contentDescription = pk.displayName,
                        modifier = Modifier.size(112.dp),
                    )
                }
            }

            // Dramatic Attack Cut-in Overlay (battle_attack -> atkUrl)
            AnimatedVisibility(
                visible = attackingPokemon != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors =
                                        listOf(
                                            Color(0xFF1D4ED8).copy(alpha = 0.85f),
                                            Color(0xFF0EA5E9).copy(alpha = 0.72f),
                                            Color(0xFF1D4ED8).copy(alpha = 0.85f),
                                        ),
                                ),
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    attackingPokemon?.let { atk ->
                        ArenaSprite(
                            url = atk.attackSpriteUrl,
                            contentDescription = atk.displayName,
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                        )
                    }
                }
            }

            // Trainer Skill Activation Tint + Center Pill Banner
            AnimatedVisibility(
                visible = !skillBanner.isNullOrBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                if (skillIsEnemy) {
                                    Color(0xFFDC2626).copy(alpha = 0.42f)
                                } else {
                                    Color(0xFF2563EB).copy(alpha = 0.42f)
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF111827).copy(alpha = 0.88f),
                        contentColor = Color.White,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Bolt.imageVector,
                                contentDescription = null,
                                tint = if (skillIsEnemy) Color(0xFFFCA5A5) else Color(0xFF93C5FD),
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = skillBanner.orEmpty(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Top-left: BATTLE TIME counter pill
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF0F172A).copy(alpha = 0.62f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = "BATTLE TIME",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${timerSec.coerceAtLeast(0)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (timerSec <= 20) Color(0xFFFCA5A5) else Color.White,
                    )
                }
            }

            // Top-right: Exit battle pill
            Surface(
                shape = CircleShape,
                color = Color(0xFF0F172A).copy(alpha = 0.62f),
                contentColor = Color.White,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .hapticClick { onExit() },
            ) {
                Text(
                    text = AppStrings.get(R.string.str_battle_exit),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun BattleDuelStageBackdrop(
    isDaytime: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.44f

        // 1. Sky gradient
        val skyColors =
            if (isDaytime) {
                listOf(Color(0xFF7CC8FF), Color(0xFFCDEAFF))
            } else {
                listOf(Color(0xFF0F172A), Color(0xFF1E325C))
            }
        drawRect(
            brush = Brush.verticalGradient(skyColors, startY = 0f, endY = horizonY),
            size = Size(w, horizonY + 4f),
        )

        // 2. Stylized city skyline silhouettes on left & right (mirroring ANIMEIN plaza stage)
        val bldBack = if (isDaytime) Color(0xFF9FB4C7) else Color(0xFF1B2B44)
        val bldFront = if (isDaytime) Color(0xFFD5DADF) else Color(0xFF243652)
        val bldAccent = if (isDaytime) Color(0xFF8396A8) else Color(0xFF334A6E)

        // Left buildings
        drawRect(bldBack, Offset(0f, h * 0.14f), Size(w * 0.16f, horizonY - h * 0.14f))
        drawRect(bldFront, Offset(w * 0.12f, h * 0.08f), Size(w * 0.19f, horizonY - h * 0.08f))
        drawRect(bldAccent, Offset(w * 0.28f, h * 0.20f), Size(w * 0.10f, horizonY - h * 0.20f))

        // Right buildings
        drawRect(bldAccent, Offset(w * 0.62f, h * 0.18f), Size(w * 0.11f, horizonY - h * 0.18f))
        drawRect(bldFront, Offset(w * 0.70f, h * 0.07f), Size(w * 0.20f, horizonY - h * 0.07f))
        drawRect(bldBack, Offset(w * 0.86f, h * 0.15f), Size(w * 0.14f, horizonY - h * 0.15f))

        // Subtle window bands
        val winColor = if (isDaytime) Color(0xFF5D7690).copy(alpha = 0.45f) else Color(0xFFFDE68A).copy(alpha = 0.35f)
        for (row in 0..2) {
            val wy = h * (0.14f + row * 0.08f)
            drawRect(winColor, Offset(w * 0.145f, wy), Size(w * 0.13f, h * 0.032f))
            drawRect(winColor, Offset(w * 0.73f, wy), Size(w * 0.13f, h * 0.032f))
        }

        // 3. Perspective stone plaza floor
        val plazaColors =
            if (isDaytime) {
                listOf(Color(0xFFA7B3C2), Color(0xFF8C97A8), Color(0xFF7B8596))
            } else {
                listOf(Color(0xFF283548), Color(0xFF1F2A3A), Color(0xFF182230))
            }
        drawRect(
            brush = Brush.verticalGradient(plazaColors, startY = horizonY, endY = h),
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )

        // Side lush hedges flanking the plaza
        val bushColor = if (isDaytime) Color(0xFF479E5C) else Color(0xFF1C473C)
        val leftBush =
            Path().apply {
                moveTo(0f, horizonY + h * 0.02f)
                lineTo(w * 0.16f, horizonY + h * 0.02f)
                lineTo(0f, h * 0.82f)
                close()
            }
        val rightBush =
            Path().apply {
                moveTo(w, horizonY + h * 0.02f)
                lineTo(w * 0.84f, horizonY + h * 0.02f)
                lineTo(w, h * 0.82f)
                close()
            }
        drawPath(leftBush, bushColor)
        drawPath(rightBush, bushColor)

        // 4. Perspective battle court circle + stylized center emblem
        val ovalLeft = w * 0.10f
        val ovalTop = h * 0.50f
        val ovalW = w * 0.80f
        val ovalH = h * 0.56f
        val ringFill = if (isDaytime) Color(0xFF4B5568).copy(alpha = 0.78f) else Color(0xFF2B384E).copy(alpha = 0.85f)
        val ringAccent = Color(0xFFD98A54)

        drawOval(
            color = ringFill,
            topLeft = Offset(ovalLeft, ovalTop),
            size = Size(ovalW, ovalH),
        )
        drawOval(
            color = ringAccent.copy(alpha = 0.85f),
            topLeft = Offset(ovalLeft, ovalTop),
            size = Size(ovalW, ovalH),
            style = Stroke(width = 4.dp.toPx()),
        )
        // Stylized inner crest silhouette inside the ring
        val crest =
            Path().apply {
                moveTo(w * 0.34f, h * 0.98f)
                lineTo(w * 0.43f, h * 0.76f)
                lineTo(w * 0.49f, h * 0.62f)
                lineTo(w * 0.53f, h * 0.70f)
                lineTo(w * 0.58f, h * 0.65f)
                lineTo(w * 0.62f, h * 0.82f)
                lineTo(w * 0.67f, h * 0.98f)
                close()
            }
        drawPath(crest, color = ringAccent.copy(alpha = 0.75f), style = Stroke(width = 3.dp.toPx()))
    }
}

@Composable
private fun BattleEnemyRosterBand(
    enemy: RealtimePlayerState,
    emojiIndex: Int?,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: 3 Enemy Pokemon Slots
            Row(
                modifier = Modifier.weight(0.68f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val list = enemy.pokemons.take(3)
                for (slot in 0 until 3) {
                    val pk = list.getOrNull(slot)
                    BattleRosterSlotCard(
                        pokemon = pk,
                        hpColor = cs.error,
                        mpColor = cs.tertiary,
                        canSummon = false,
                        onClick = null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Right: Enemy Trainer Card
            val enemySkillReady = enemy.cp >= 100
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (enemySkillReady) cs.errorContainer else cs.surfaceContainerHigh,
                modifier = Modifier.weight(0.32f),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = enemy.name.ifBlank { AppStrings.get(R.string.str_battle_opponent) },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (enemySkillReady) cs.onErrorContainer else cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ShapedIconBadge(
                        icon = SolarIcons.LineDuotone.Gamepad.imageVector,
                        style = BadgeStyle.Error,
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                    if (emojiIndex != null && emojiIndex in BATTLE_QUICK_EMOJIS.indices) {
                        Surface(
                            shape = CircleShape,
                            color = cs.tertiaryContainer,
                            contentColor = cs.onTertiaryContainer,
                        ) {
                            Text(
                                text = BATTLE_QUICK_EMOJIS[emojiIndex],
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    } else {
                        Text(
                            text = if (enemySkillReady) "SKILL READY" else "SP ${enemy.cp}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (enemySkillReady) cs.error else cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleTopDownCourtBand(
    isDaytime: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    pingMs: Int?,
    myPokemons: List<RealtimePokemonState>,
    enemyPokemons: List<RealtimePokemonState>,
    attackingPokemonId: String?,
    popup: BattleCombatPopup?,
    onSendEmoji: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var showEmojiBar by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cs.surfaceContainer,
        modifier = modifier,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BattleTopDownCourtBackdrop(
                isDaytime = isDaytime,
                modifier = Modifier.fillMaxSize(),
            )

            // Top-right: Live Ping Pill
            Surface(
                shape = CircleShape,
                color = Color(0xFF0F172A).copy(alpha = 0.56f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            ) {
                Text(
                    text = if (pingMs != null) "$pingMs ms" else "-- ms",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color =
                        when {
                            pingMs == null -> Color.White.copy(alpha = 0.8f)
                            pingMs < 150 -> Color(0xFF86EFAC)
                            else -> Color(0xFFFCA5A5)
                        },
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }

            // Floating Combat Damage / CRIT / GRAZE / MISS indicator over the court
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
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                ) {
                    Text(
                        text = popup.text,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            // 10-Tile Horizontal Track (0..9) running straight across the center of the court
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (tile in 0 until 10) {
                    val myActive = myPokemons.firstOrNull { it.isPlay && !it.isLose && it.position == tile }
                    val enemyActive = enemyPokemons.firstOrNull { it.isPlay && !it.isLose && it.position == tile }

                    Box(
                        modifier = Modifier.weight(1f).height(64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (myActive != null || enemyActive != null) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 10.dp)
                                        .width(24.dp)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.28f)),
                            )
                        }
                        myActive?.let { pk ->
                            val isAtk = pk.id == attackingPokemonId
                            ArenaSprite(
                                url = pk.fieldSpriteUrl,
                                contentDescription = pk.displayName,
                                modifier =
                                    Modifier
                                        .size(44.dp)
                                        .graphicsLayer {
                                            val s = if (isAtk) 1.18f else 1f
                                            scaleX = s
                                            scaleY = s
                                        },
                            )
                        }
                        enemyActive?.let { pk ->
                            val isAtk = pk.id == attackingPokemonId
                            ArenaSprite(
                                url = pk.fieldSpriteUrl,
                                contentDescription = pk.displayName,
                                modifier =
                                    Modifier
                                        .size(44.dp)
                                        .graphicsLayer {
                                            val s = if (isAtk) 1.18f else 1f
                                            scaleX = -s
                                            scaleY = s
                                        },
                            )
                        }
                    }
                }
            }

            // Bottom-left: Mute/Unmute BGM button + Quick Emoji toggle
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isMuted) cs.surfaceContainerHighest else cs.tertiaryContainer,
                    contentColor = if (isMuted) cs.onSurfaceVariant else cs.onTertiaryContainer,
                    modifier =
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .hapticClick { onToggleMute() },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector =
                                if (isMuted) {
                                    SolarIcons.LineDuotone.VolumeCross.imageVector
                                } else {
                                    SolarIcons.LineDuotone.VolumeLoud.imageVector
                                },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                    modifier =
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .hapticClick { showEmojiBar = !showEmojiBar },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = SolarIcons.LineDuotone.SmileCircle.imageVector,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                AnimatedVisibility(visible = showEmojiBar, enter = fadeIn(), exit = fadeOut()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        BATTLE_QUICK_EMOJIS.forEachIndexed { idx, label ->
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0F172A).copy(alpha = 0.72f),
                                contentColor = Color.White,
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .hapticClick {
                                            onSendEmoji(idx)
                                            showEmojiBar = false
                                        },
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BattleTopDownCourtBackdrop(
    isDaytime: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val grassW = w * 0.055f

        // Stone court base
        val courtColor = if (isDaytime) Color(0xFF9EA0AC) else Color(0xFF253042)
        val grassColor = if (isDaytime) Color(0xFF4CA85D) else Color(0xFF1A453B)
        val lineColor = if (isDaytime) Color(0xFF535B6B) else Color(0xFF4B5E78)
        val ringFill = if (isDaytime) Color(0xFF565E72) else Color(0xFF2F3E56)
        val ringAccent = Color(0xFFD98A54)

        drawRect(courtColor, size = Size(w, h))

        // Left & right lush grass edges
        drawRect(grassColor, Offset(0f, 0f), Size(grassW, h))
        drawRect(grassColor, Offset(w - grassW, 0f), Size(grassW, h))

        // Court outer boundary
        val padX = grassW + w * 0.06f
        val padY = h * 0.10f
        val courtW = w - padX * 2f
        val courtH = h - padY * 2f
        val strokeW = 2.5.dp.toPx()

        drawRect(
            color = lineColor,
            topLeft = Offset(padX, padY),
            size = Size(courtW, courtH),
            style = Stroke(width = strokeW),
        )

        // Center vertical divider line
        drawLine(
            color = lineColor,
            start = Offset(w / 2f, padY),
            end = Offset(w / 2f, padY + courtH),
            strokeWidth = strokeW,
        )

        // Left & right spawn boxes
        val boxW = courtW * 0.14f
        val boxH = courtH * 0.44f
        val boxTop = (h - boxH) / 2f
        drawRect(
            color = lineColor,
            topLeft = Offset(padX, boxTop),
            size = Size(boxW, boxH),
            style = Stroke(width = strokeW),
        )
        drawRect(
            color = lineColor,
            topLeft = Offset(padX + courtW - boxW, boxTop),
            size = Size(boxW, boxH),
            style = Stroke(width = strokeW),
        )

        // Center battle circle + stylized emblem
        val centerR = minOf(courtW, courtH) * 0.34f
        val center = Offset(w / 2f, h / 2f)
        drawCircle(color = ringFill, radius = centerR, center = center)
        drawCircle(color = ringAccent, radius = centerR, center = center, style = Stroke(width = 3.dp.toPx()))

        val crest =
            Path().apply {
                moveTo(center.x - centerR * 0.38f, center.y + centerR * 0.56f)
                lineTo(center.x - centerR * 0.20f, center.y - centerR * 0.08f)
                lineTo(center.x - centerR * 0.02f, center.y - centerR * 0.54f)
                lineTo(center.x + centerR * 0.14f, center.y - centerR * 0.24f)
                lineTo(center.x + centerR * 0.28f, center.y - centerR * 0.42f)
                lineTo(center.x + centerR * 0.38f, center.y + centerR * 0.56f)
                close()
            }
        drawPath(crest, color = ringAccent.copy(alpha = 0.8f), style = Stroke(width = 2.5.dp.toPx()))
    }
}

@Composable
private fun BattlePlayerRosterBand(
    me: RealtimePlayerState,
    myEmojiIndex: Int?,
    onOpenSkills: () -> Unit,
    onSummon: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val skillReady = me.cp >= 100

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Player Trainer Card (tap to open 4-Skill Bottom Sheet)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (skillReady) cs.primaryContainer else cs.surfaceContainerHigh,
                modifier =
                    Modifier
                        .weight(0.32f)
                        .clip(RoundedCornerShape(18.dp))
                        .hapticClick { onOpenSkills() },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = me.name.ifBlank { AppStrings.get(R.string.str_battle_you) },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (skillReady) cs.onPrimaryContainer else cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ShapedIconBadge(
                        icon = SolarIcons.LineDuotone.Bolt.imageVector,
                        style = if (skillReady) BadgeStyle.Default else BadgeStyle.Tertiary,
                        size = 36.dp,
                        iconSize = 18.dp,
                    )
                    if (myEmojiIndex != null && myEmojiIndex in BATTLE_QUICK_EMOJIS.indices) {
                        Text(
                            text = BATTLE_QUICK_EMOJIS[myEmojiIndex],
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = cs.primary,
                        )
                    } else {
                        Text(
                            text = if (skillReady) "SKILL READY" else "SP ${me.cp}/100",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (skillReady) cs.primary else cs.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (me.cp / 100f).coerceIn(0f, 1f) },
                        color = cs.primary,
                        trackColor = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    )
                }
            }

            // Right: 3 Interactive Summon Pokemon Cards
            Row(
                modifier = Modifier.weight(0.68f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val list = me.pokemons.take(3)
                for (slot in 0 until 3) {
                    val pk = list.getOrNull(slot)
                    val canSummon = pk != null && !pk.isLose && !pk.isPlay
                    BattleRosterSlotCard(
                        pokemon = pk,
                        hpColor = cs.primary,
                        mpColor = cs.tertiary,
                        canSummon = canSummon,
                        onClick = if (canSummon && pk != null) ({ onSummon(pk.id) }) else null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleRosterSlotCard(
    pokemon: RealtimePokemonState?,
    hpColor: Color,
    mpColor: Color,
    canSummon: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color =
                when {
                    pokemon == null -> cs.surfaceContainerHighest.copy(alpha = 0.45f)
                    pokemon.isLose -> cs.surfaceContainerHighest.copy(alpha = 0.35f)
                    pokemon.isPlay -> hpColor.copy(alpha = 0.16f)
                    canSummon -> cs.primaryContainer.copy(alpha = 0.65f)
                    else -> cs.surfaceContainerHigh
                },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .alpha(if (pokemon?.isLose == true) 0.42f else 1f)
                    .clip(RoundedCornerShape(16.dp))
                    .then(if (onClick != null) Modifier.hapticClick { onClick() } else Modifier),
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (pokemon == null) {
                    Box(
                        modifier =
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(cs.onSurface.copy(alpha = 0.08f)),
                    )
                } else {
                    ArenaSprite(
                        url = pokemon.spriteUrl,
                        contentDescription = pokemon.displayName,
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                    )

                    if (canSummon) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0F172A).copy(alpha = 0.72f),
                            contentColor = Color.White,
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            Text(
                                text = "READY !!",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else if (pokemon.isLose) {
                        Surface(
                            shape = CircleShape,
                            color = cs.error.copy(alpha = 0.85f),
                            contentColor = cs.onError,
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            Text(
                                text = "KO",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(topStart = 8.dp),
                        color = cs.surfaceContainerLowest.copy(alpha = 0.86f),
                        modifier = Modifier.align(Alignment.BottomEnd),
                    ) {
                        Text(
                            text = "Lv.${pokemon.meta?.lv ?: 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }

        // HP bar
        LinearProgressIndicator(
            progress = { pokemon?.hpFraction ?: 0f },
            color = if ((pokemon?.hpFraction ?: 1f) < 0.3f) cs.error else hpColor,
            trackColor = cs.surfaceContainerHighest.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
        )
        // MP bar
        LinearProgressIndicator(
            progress = { pokemon?.mpFraction ?: 0f },
            color = mpColor,
            trackColor = cs.surfaceContainerHighest.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
        )
    }
}

@Composable
private fun BattleTrainerSkillSheet(
    cp: Int,
    onDismiss: () -> Unit,
    onSelectSkill: (BattleTrainerSkill) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val skills =
        listOf(
            Triple(BattleTrainerSkill.HEAL_ALL, R.string.str_battle_skill_heal_desc, SolarIcons.LineDuotone.CheckCircle.imageVector),
            Triple(BattleTrainerSkill.RESET_ENEMY_MP, R.string.str_battle_skill_mana_desc, SolarIcons.LineDuotone.ForbiddenCircle.imageVector),
            Triple(BattleTrainerSkill.BOOST_ENEMY_GRAZE, R.string.str_battle_skill_instinct_desc, SolarIcons.LineDuotone.Star.imageVector),
            Triple(BattleTrainerSkill.BOOST_CRIT, R.string.str_battle_skill_weakpoint_desc, SolarIcons.LineDuotone.Bolt.imageVector),
        )

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Skill Trainer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = if (cp >= 100) cs.primaryContainer else cs.surfaceContainerHigh,
                    contentColor = if (cp >= 100) cs.onPrimaryContainer else cs.onSurfaceVariant,
                ) {
                    Text(
                        text = if (cp >= 100) "SKILL READY" else "SP $cp/100",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                skills.forEachIndexed { idx, (skill, descRes, icon) ->
                    val shape =
                        when {
                            idx == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                            idx == skills.lastIndex -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                    Surface(
                        shape = shape,
                        color = cs.surfaceContainerHigh,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .hapticClick { onSelectSkill(skill) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ShapedIconBadge(
                                icon = icon,
                                style = if (idx % 2 == 0) BadgeStyle.Default else BadgeStyle.Tertiary,
                                size = 40.dp,
                                iconSize = 20.dp,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = skill.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                )
                                Text(
                                    text = AppStrings.get(descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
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
