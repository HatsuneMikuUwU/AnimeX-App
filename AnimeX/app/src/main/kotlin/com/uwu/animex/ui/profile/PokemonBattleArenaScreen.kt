@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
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
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.media.MediaPlayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.BattleCombatPopup
import com.uwu.animex.data.user.BattlePhase
import com.uwu.animex.data.user.BattleRealtimeClient
import com.uwu.animex.data.user.BattleRealtimeState
import com.uwu.animex.data.user.BattleTrainerSkill
import com.uwu.animex.data.user.RealtimePlayerState
import com.uwu.animex.data.user.RealtimePokemonState
import com.uwu.animex.data.user.UserApiCore
import com.uwu.animex.data.user.UserSession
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
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.VolumeCross
import io.github.wolfeleo2.solaricons.lineduotone.VolumeLoud
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Exact ANIMEIN PlayerControler.EMOJI_RES index order: 0=crying, 1=angry, 2=happy, 3=cool
private val BATTLE_QUICK_EMOJIS =
    listOf(
        R.drawable.battle_emoji_crying,
        R.drawable.battle_emoji_angry,
        R.drawable.battle_emoji_happy,
        R.drawable.battle_emoji_cool,
    )

@Composable
fun PokemonBattleArenaScreen(
    roomId: String,
    mode: String,
    onBack: () -> Unit,
) {
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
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

    LaunchedEffect(client) {
        if (UserSession.needsTokenRefresh()) {
            val _ = runSuspendCatching { UserApiCore.refreshAccessToken() }
        }
        client.connect()
    }

    DisposableEffect(client) {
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
                        mode.equals("STREAM", ignoreCase = true) -> R.raw.sd_battle_win
                        state.isVictory -> R.raw.sd_battle_win
                        else -> R.raw.sd_battle_lose
                    }
                else -> null
            }
        if (targetRes == currentAudioRes) return@LaunchedEffect
        try {
            activePlayer?.stop()
            activePlayer?.release()
        } catch (_: Throwable) {
        }
        activePlayer = null
        currentAudioRes = targetRes
        if (targetRes != null) {
            val mp = runCatching { MediaPlayer.create(context, targetRes) }.getOrNull()
            if (mp != null) {
                mp.isLooping = state.phase == BattlePhase.BATTLING
                val vol = if (isMuted) 0f else 1f
                mp.setVolume(vol, vol)
                try {
                    mp.start()
                } catch (_: Throwable) {
                }
                activePlayer = mp
            }
        }
    }

    LaunchedEffect(isMuted, activePlayer) {
        val vol = if (isMuted) 0f else 1f
        try {
            activePlayer?.setVolume(vol, vol)
        } catch (_: Throwable) {
        }
    }

    DisposableEffect(lifecycleOwner, activePlayer) {
        val observer =
            LifecycleEventObserver { _, event ->
                val mp = activePlayer ?: return@LifecycleEventObserver
                when (event) {
                    Lifecycle.Event.ON_PAUSE ->
                        try {
                            if (mp.isPlaying) mp.pause()
                        } catch (_: Throwable) {
                        }
                    Lifecycle.Event.ON_RESUME ->
                        if (state.phase == BattlePhase.BATTLING) {
                            try {
                                if (!mp.isPlaying) mp.start()
                            } catch (_: Throwable) {
                            }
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
            try {
                activePlayer?.stop()
                activePlayer?.release()
            } catch (_: Throwable) {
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
                        isSpectator = mode.equals("STREAM", ignoreCase = true),
                        isDaytime = isDaytime,
                        isMuted = isMuted,
                        onToggleMute = { isMuted = !isMuted },
                        onSummon = { pkId -> client.summonPokemon(pkId) },
                        onUseSkill = { skill -> client.useSkill(skill) },
                        onSendEmoji = { idx -> client.sendEmoji(idx) },
                        onPopupFinished = { popupId -> client.dismissPopup(popupId) },
                        onExit = {
                            client.cancelMatch()
                            onBack()
                        },
                    )
                }

                BattlePhase.DONE -> {
                    BattleDoneView(
                        state = state,
                        mode = mode,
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
                        onRetry = {
                            scope.launch {
                                val _ = runSuspendCatching { UserApiCore.refreshAccessToken() }
                                client.connect()
                            }
                        },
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
                            "${state.me.name.ifBlank { AppStrings.get(R.string.str_battle_you) }}  vs  ${state.enemy.name}"
                        } else {
                            "Room #${state.roomId}"
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (state.phase == BattlePhase.LOADING) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = state.enemy.name.ifBlank { AppStrings.get(R.string.str_battle_opponent) },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.error,
                                )
                                Text(
                                    text = "${state.enemyLoadingProgress}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.error,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (state.enemyLoadingProgress / 100f).coerceIn(0f, 1f) },
                                color = cs.error,
                                trackColor = cs.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = state.me.name.ifBlank { AppStrings.get(R.string.str_battle_you) },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                )
                                Text(
                                    text = "${state.myLoadingProgress}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (state.myLoadingProgress / 100f).coerceIn(0f, 1f) },
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            )
                        }
                    }
                }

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
    isSpectator: Boolean,
    isDaytime: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onSummon: (String) -> Unit,
    onUseSkill: (BattleTrainerSkill) -> Unit,
    onSendEmoji: (Int) -> Unit,
    onPopupFinished: (Long) -> Unit,
    onExit: () -> Unit,
) {

    var activeAttackId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.attackSeq, state.attackingPokemonId) {
        val id = state.attackingPokemonId
        if (!id.isNullOrBlank()) {
            activeAttackId = id
            delay(1500L)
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

    var visibleMyEmoji by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.myEmojiSeq) {
        val idx = state.myEmojiIndex
        if (state.myEmojiSeq > 0L && idx != null) {
            visibleMyEmoji = idx
            delay(1800L)
            visibleMyEmoji = null
        }
    }

    var visibleEnemyEmoji by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.enemyEmojiSeq) {
        val idx = state.enemyEmojiIndex
        if (state.enemyEmojiSeq > 0L && idx != null) {
            visibleEnemyEmoji = idx
            delay(1800L)
            visibleEnemyEmoji = null
        }
    }

    var showSkillSheet by remember { mutableStateOf(false) }

    val myActivePokemon = state.me.pokemons.firstOrNull { it.isPlay && !it.isLose }
    val enemyActivePokemon = state.enemy.pokemons.firstOrNull { it.isPlay && !it.isLose }
    val activeHitIds =
        remember(state.combatPopups) {
            state.combatPopups
                .filter { !it.isMiss && !it.targetPokemonId.isNullOrBlank() }
                .flatMap { p ->
                    val raw = p.targetPokemonId.orEmpty().lowercase()
                    listOf(raw, raw.removePrefix("-"))
                }.toSet()
        }
    val attackingIsEnemy =
        remember(activeAttackId, state.enemy.pokemons) {
            !activeAttackId.isNullOrBlank() &&
                state.enemy.pokemons.any { matchesPokemonId(it.id, activeAttackId) }
        }
    val attackingPokemon =
        remember(activeAttackId, state.me.pokemons, state.enemy.pokemons) {
            if (activeAttackId.isNullOrBlank()) {
                null
            } else {
                state.me.pokemons.firstOrNull { matchesPokemonId(it.id, activeAttackId) }
                    ?: state.enemy.pokemons.firstOrNull { matchesPokemonId(it.id, activeAttackId) }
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
            activeHitIds = activeHitIds,
            attackingPokemon = attackingPokemon,
            attackingIsEnemy = attackingIsEnemy,
            skillBanner = visibleSkillBanner,
            skillIsEnemy = visibleSkillIsEnemy,
            onExit = onExit,
            modifier = Modifier.fillMaxWidth().height(196.dp),
        )

        // Band 2: Enemy 3-Slot Roster (left) + Enemy Trainer Card (right)
        BattleEnemyRosterBand(
            enemy = state.enemy,
            allSkillsUsed = state.allEnemySkillsUsed,
            emojiIndex = visibleEnemyEmoji,
        )

        // Band 3: Top-Down 10-Tile Tactical Battle Court (weight 1f)
        BattleTopDownCourtBand(
            isDaytime = isDaytime,
            isSpectator = isSpectator,
            isMuted = isMuted,
            onToggleMute = onToggleMute,
            pingMs = state.pingMs,
            myPokemons = state.me.pokemons,
            enemyPokemons = state.enemy.pokemons,
            attackingPokemonId = activeAttackId,
            popups = state.combatPopups,
            onPopupFinished = onPopupFinished,
            onSendEmoji = onSendEmoji,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        )

        // Band 4: Player Trainer Card (left, taps for Skill Sheet) + 3 Interactive Summon Cards (right)
        BattlePlayerRosterBand(
            me = state.me,
            allSkillsUsed = state.allMySkillsUsed,
            isSpectator = isSpectator,
            myEmojiIndex = visibleMyEmoji,
            onOpenSkills = { if (!isSpectator) showSkillSheet = true },
            onSummon = { pkId -> if (!isSpectator) onSummon(pkId) },
        )
    }

    if (showSkillSheet) {
        BattleTrainerSkillSheet(
            cp = state.me.cp,
            maxCp = state.me.maxCp,
            usedSkills = state.myUsedSkills,
            onDismiss = { showSkillSheet = false },
            onSelectSkill = { skill ->
                showSkillSheet = false
                onUseSkill(skill)
            },
        )
    }
}

private fun matchesPokemonId(
    a: String?,
    b: String?,
): Boolean {
    if (a.isNullOrBlank() || b.isNullOrBlank()) return false
    return a.equals(b, ignoreCase = true) ||
        a.removePrefix("-").equals(b.removePrefix("-"), ignoreCase = true)
}

@Composable
private fun BattleDuelStageBand(
    timerSec: Int,
    isDaytime: Boolean,
    myActive: RealtimePokemonState?,
    enemyActive: RealtimePokemonState?,
    activeHitIds: Set<String>,
    attackingPokemon: RealtimePokemonState?,
    attackingIsEnemy: Boolean,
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
                val isHit = pk.id.lowercase() in activeHitIds || pk.id.removePrefix("-").lowercase() in activeHitIds
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 50.dp, top = 16.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    ArenaSprite(
                        url = pk.frontSpriteUrl,
                        contentDescription = pk.displayName,
                        modifier =
                            Modifier
                                .size(74.dp)
                                .graphicsLayer {
                                    translationX = if (isHit) 6f else 0f
                                    alpha = if (isHit) 0.72f else 1f
                                },
                    )
                }
            }

            // Player active Pokemon (back sprite, foreground bottom-left)
            myActive?.let { pk ->
                val isHit = pk.id.lowercase() in activeHitIds || pk.id.removePrefix("-").lowercase() in activeHitIds
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 26.dp, bottom = 0.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    ArenaSprite(
                        url = pk.backSpriteUrl,
                        contentDescription = pk.displayName,
                        modifier =
                            Modifier
                                .size(112.dp)
                                .graphicsLayer {
                                    translationX = if (isHit) -6f else 0f
                                    alpha = if (isHit) 0.72f else 1f
                                },
                    )
                }
            }

            // Split Attack Cut-in Overlay (atkPk left blue / atkEPk right red)
            AnimatedVisibility(
                visible = attackingPokemon != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (attackingIsEnemy) {
                        Spacer(Modifier.weight(1f))
                    }
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors =
                                            if (attackingIsEnemy) {
                                                listOf(
                                                    Color(0xFFDC2626).copy(alpha = 0.88f),
                                                    Color(0xFF991B1B).copy(alpha = 0.82f),
                                                )
                                            } else {
                                                listOf(
                                                    Color(0xFF2563EB).copy(alpha = 0.88f),
                                                    Color(0xFF1D4ED8).copy(alpha = 0.82f),
                                                )
                                            },
                                    ),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        attackingPokemon?.let { atk ->
                            ArenaSprite(
                                url = atk.attackSpriteUrl,
                                contentDescription = atk.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(16.dp)),
                            )
                        }
                    }
                    if (!attackingIsEnemy) {
                        Spacer(Modifier.weight(1f))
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
    Image(
        painter =
            painterResource(
                id = if (isDaytime) R.drawable.battle_stage_day else R.drawable.battle_stage_night,
            ),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun BattleEnemyRosterBand(
    enemy: RealtimePlayerState,
    allSkillsUsed: Boolean,
    emojiIndex: Int?,
) {
    val cs = MaterialTheme.colorScheme
    val enemySkillReady = !allSkillsUsed && enemy.maxCp > 0 && enemy.cp >= enemy.maxCp
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        val cooldownSec =
                            if (pk != null && !pk.isPlay && !pk.isLose && pk.summonCp > enemy.cp) {
                                (pk.summonCp - enemy.cp) / 10f
                            } else {
                                0f
                            }
                        BattleRosterSlotCard(
                            pokemon = pk,
                            hpColor = cs.error,
                            mpColor = cs.tertiary,
                            canSummon = false,
                            summonCooldownSec = cooldownSec,
                            onClick = null,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Right: Enemy Trainer Card (flipped portrait facing left + name + SKILL READY/emoji)
                BattleTrainerPortraitCard(
                    name = enemy.name.ifBlank { AppStrings.get(R.string.str_battle_opponent) },
                    isPro = enemy.isPro,
                    rank = enemy.rank,
                    portraitRes = R.drawable.battle_trainer_female,
                    flipHorizontal = true,
                    skillReady = enemySkillReady,
                    emojiIndex = emojiIndex,
                    accentColor = cs.error,
                    onClick = null,
                    modifier = Modifier.weight(0.32f),
                )
            }

            // Full-width Enemy SP/Energy bar (pgEST)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { enemy.cpFraction },
                    color = if (enemySkillReady) cs.error else cs.tertiary,
                    trackColor = cs.surfaceContainerHighest.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape),
                )
                Text(
                    text =
                        when {
                            allSkillsUsed -> AppStrings.get(R.string.str_battle_skill_used)
                            enemySkillReady -> "SKILL READY"
                            else -> "SP ${enemy.cp}/${enemy.maxCp}"
                        },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (enemySkillReady) cs.error else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BattleTopDownCourtBand(
    isDaytime: Boolean,
    isSpectator: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    pingMs: Int?,
    myPokemons: List<RealtimePokemonState>,
    enemyPokemons: List<RealtimePokemonState>,
    attackingPokemonId: String?,
    popups: List<BattleCombatPopup>,
    onPopupFinished: (Long) -> Unit,
    onSendEmoji: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val activeHitIds =
        remember(popups) {
            popups
                .filter { !it.isMiss && !it.targetPokemonId.isNullOrBlank() }
                .flatMap { p ->
                    val raw = p.targetPokemonId.orEmpty().lowercase()
                    listOf(raw, raw.removePrefix("-"))
                }.toSet()
        }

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

            // Top-right: Live Signal Dot + Ping Pill
            val pingColor =
                when {
                    pingMs == null -> Color.White.copy(alpha = 0.75f)
                    pingMs < 150 -> Color(0xFF86EFAC)
                    else -> Color(0xFFFCA5A5)
                }
            Surface(
                shape = CircleShape,
                color = Color(0xFF0F172A).copy(alpha = 0.62f),
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(pingColor),
                    )
                    Text(
                        text = if (pingMs != null) "$pingMs ms" else "-- ms",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pingColor,
                    )
                }
            }

            // 10-Tile Horizontal Track (0..9) running straight across the center of the court
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (tile in 0 until 10) {
                    val myOnTile = myPokemons.filter { it.isPlay && !it.isLose && it.position == tile }
                    val enemyOnTile = enemyPokemons.filter { it.isPlay && !it.isLose && it.position == tile }

                    Box(
                        modifier = Modifier.weight(1f).height(86.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Mirrors MapControler.smali: player faces right (scaleX = -1), enemy faces left (scaleX = +1)
                        myOnTile.forEachIndexed { idx, pk ->
                            val isAtk = matchesPokemonId(pk.id, attackingPokemonId)
                            val isHit = pk.id.lowercase() in activeHitIds || pk.id.removePrefix("-").lowercase() in activeHitIds
                            val staggerX = (idx - (myOnTile.lastIndex / 2f)) * 7f
                            val staggerY = (idx - (myOnTile.lastIndex / 2f)) * -5f
                            ArenaSprite(
                                url = pk.fieldSpriteUrl,
                                contentDescription = pk.displayName,
                                modifier =
                                    Modifier
                                        .size(46.dp)
                                        .graphicsLayer {
                                            val scale = if (isAtk) 1.18f else 1f
                                            scaleX = -scale
                                            scaleY = scale
                                            translationX = staggerX + if (isHit) -5f else 0f
                                            translationY = staggerY
                                            alpha = if (isHit) 0.72f else 1f
                                        },
                            )
                        }
                        enemyOnTile.forEachIndexed { idx, pk ->
                            val isAtk = matchesPokemonId(pk.id, attackingPokemonId)
                            val isHit = pk.id.lowercase() in activeHitIds || pk.id.removePrefix("-").lowercase() in activeHitIds
                            val staggerX = (idx - (enemyOnTile.lastIndex / 2f)) * 7f
                            val staggerY = (idx - (enemyOnTile.lastIndex / 2f)) * -5f
                            ArenaSprite(
                                url = pk.fieldSpriteUrl,
                                contentDescription = pk.displayName,
                                modifier =
                                    Modifier
                                        .size(46.dp)
                                        .graphicsLayer {
                                            val scale = if (isAtk) 1.18f else 1f
                                            scaleX = scale
                                            scaleY = scale
                                            translationX = staggerX + if (isHit) 5f else 0f
                                            translationY = staggerY
                                            alpha = if (isHit) 0.72f else 1f
                                        },
                            )
                        }
                    }
                }
            }

            // Full-width floating combat overlay (mirrors ANIMEIN overlayLabels + MapControler.showDamageOverJitter)
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val trackStartPx = with(LocalDensity.current) { 12.dp.toPx() }
                val totalWidthPx = constraints.maxWidth.toFloat()
                val trackWidthPx = (totalWidthPx - trackStartPx * 2f).coerceAtLeast(1f)
                val centerY = constraints.maxHeight / 2

                popups.forEach { popup ->
                    key(popup.id) {
                        BattleFloatingHitLabel(
                            popup = popup,
                            trackStartPx = trackStartPx,
                            trackWidthPx = trackWidthPx,
                            totalWidthPx = totalWidthPx,
                            anchorY = centerY,
                            onFinished = { onPopupFinished(popup.id) },
                        )
                    }
                }
            }

            // Bottom-left: Mute/Unmute BGM button (btnSound)
            Surface(
                shape = CircleShape,
                color = if (isMuted) cs.surfaceContainerHighest else cs.tertiaryContainer,
                contentColor = if (isMuted) cs.onSurfaceVariant else cs.onTertiaryContainer,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .size(36.dp)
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

            // Bottom-right: Direct 4-Emoji Bar (contentEmoji)
            if (!isSpectator) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0F172A).copy(alpha = 0.62f),
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BATTLE_QUICK_EMOJIS.forEachIndexed { idx, resId ->
                        Box(
                            modifier =
                                Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .hapticClick { onSendEmoji(idx) },
                            contentAlignment = Alignment.Center,
                        ) {
                                Image(
                                    painter = painterResource(id = resId),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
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
private fun BattleFloatingHitLabel(
    popup: BattleCombatPopup,
    trackStartPx: Float,
    trackWidthPx: Float,
    totalWidthPx: Float,
    anchorY: Int,
    onFinished: () -> Unit,
) {
    val density = LocalDensity.current
    val progress = remember(popup.id) { Animatable(0f) }
    val scaleAnim = remember(popup.id) { Animatable(if (popup.isCrit) 0.78f else 0.92f) }

    val durationMs = if (popup.isMiss) 600 else 580
    val risePx =
        with(density) {
            when {
                popup.isCrit -> 30.dp.toPx()
                popup.isMiss -> 16.dp.toPx()
                else -> 22.dp.toPx()
            }
        }
    val baseOffsetYPx = with(density) { 26.dp.toPx() }
    val jitterPx = with(density) { popup.jitterDp.dp.toPx() }

    LaunchedEffect(popup.id) {
        launch {
            if (popup.isCrit) {
                scaleAnim.animateTo(1.22f, animationSpec = tween(120, easing = FastOutSlowInEasing))
                scaleAnim.animateTo(1.0f, animationSpec = tween(160))
            } else {
                scaleAnim.animateTo(1.0f, animationSpec = tween(100))
            }
        }
        progress.animateTo(1f, animationSpec = tween(durationMs, easing = FastOutSlowInEasing))
        onFinished()
    }

    val t = progress.value
    val alpha =
        when {
            t < 0.16f -> (t / 0.16f).coerceIn(0f, 1f)
            t > 0.72f -> ((1f - t) / 0.28f).coerceIn(0f, 1f)
            else -> 1f
        }

    var measuredWidthPx by remember(popup.id) { mutableStateOf(0) }
    val fallbackWidthPx = with(density) { 72.dp.toPx() }
    val labelWidthPx = if (measuredWidthPx > 0) measuredWidthPx.toFloat() else fallbackWidthPx
    val tileFraction = ((popup.tileIndex ?: 5).coerceIn(0, 9) + 0.5f) / 10f
    val rawCenterX = trackStartPx + tileFraction * trackWidthPx + jitterPx
    val clampedLeftPx =
        (rawCenterX - labelWidthPx / 2f)
            .coerceIn(8f, (totalWidthPx - labelWidthPx - 8f).coerceAtLeast(8f))
    val yPx = anchorY - baseOffsetYPx - (risePx * t)

    val textColor =
        when {
            popup.isCrit -> Color(0xFFFF4D4F)
            popup.isGraze -> Color(0xFFFACC15)
            popup.isMiss -> Color(0xFFE2E8F0)
            else -> Color.White
        }
    val textSize =
        when {
            popup.isCrit -> 18.sp
            popup.isGraze || popup.isMiss -> 14.sp
            else -> 16.sp
        }
    val tagLabel =
        when {
            popup.isCrit -> "CRIT"
            popup.isGraze -> "GRAZE"
            else -> null
        }

    Column(
        modifier =
            Modifier
                .wrapContentSize(unbounded = true)
                .onSizeChanged { measuredWidthPx = it.width }
                .offset { IntOffset(clampedLeftPx.roundToInt(), yPx.roundToInt()) }
                .graphicsLayer {
                    this.alpha = alpha
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (tagLabel != null) {
            Text(
                text = tagLabel,
                color = textColor,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        shadow =
                            Shadow(
                                color = Color(0xF0000000),
                                offset = Offset(0f, 1.5f),
                                blurRadius = 5f,
                            ),
                    ),
            )
        }
        Text(
            text = popup.text,
            color = textColor,
            fontSize = textSize,
            lineHeight = textSize,
            fontWeight = if (popup.isCrit) FontWeight.Black else FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            style =
                MaterialTheme.typography.labelLarge.copy(
                    shadow =
                        Shadow(
                            color = Color(0xF0000000),
                            offset = Offset(0f, 2f),
                            blurRadius = 6f,
                        ),
                ),
        )
    }
}

@Composable
private fun BattleTopDownCourtBackdrop(
    isDaytime: Boolean,
    modifier: Modifier = Modifier,
) {
    Image(
        painter =
            painterResource(
                id = if (isDaytime) R.drawable.battle_court_day else R.drawable.battle_court_night,
            ),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun BattlePlayerRosterBand(
    me: RealtimePlayerState,
    allSkillsUsed: Boolean,
    isSpectator: Boolean,
    myEmojiIndex: Int?,
    onOpenSkills: () -> Unit,
    onSummon: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val skillReady = !allSkillsUsed && me.maxCp > 0 && me.cp >= me.maxCp

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: Player Trainer Card (tap to open 4-Skill Bottom Sheet)
                BattleTrainerPortraitCard(
                    name = me.name.ifBlank { AppStrings.get(R.string.str_battle_you) },
                    isPro = me.isPro,
                    rank = me.rank,
                    portraitRes = R.drawable.battle_trainer_male,
                    flipHorizontal = false,
                    skillReady = skillReady,
                    emojiIndex = myEmojiIndex,
                    accentColor = cs.primary,
                    onClick = if (isSpectator) null else onOpenSkills,
                    modifier = Modifier.weight(0.32f),
                )

                // Right: 3 Interactive Summon Pokemon Cards
                Row(
                    modifier = Modifier.weight(0.68f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val list = me.pokemons.take(3)
                    for (slot in 0 until 3) {
                        val pk = list.getOrNull(slot)
                        val cooldownSec =
                            if (pk != null && !pk.isPlay && !pk.isLose && pk.summonCp > me.cp) {
                                (pk.summonCp - me.cp) / 10f
                            } else {
                                0f
                            }
                        val canSummon = !isSpectator && pk != null && !pk.isLose && !pk.isPlay && cooldownSec <= 0f
                        BattleRosterSlotCard(
                            pokemon = pk,
                            hpColor = cs.primary,
                            mpColor = cs.tertiary,
                            canSummon = canSummon,
                            summonCooldownSec = cooldownSec,
                            onClick = pk?.takeIf { canSummon }?.let { target -> { onSummon(target.id) } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Full-width Player SP/Energy bar (pgST)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { me.cpFraction },
                    color = if (skillReady) cs.primary else cs.secondary,
                    trackColor = cs.surfaceContainerHighest.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f).height(7.dp).clip(CircleShape),
                )
                Text(
                    text =
                        when {
                            allSkillsUsed -> AppStrings.get(R.string.str_battle_skill_used)
                            skillReady -> "SKILL READY"
                            else -> "SP ${me.cp}/${me.maxCp}"
                        },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (skillReady) cs.primary else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BattleTrainerPortraitCard(
    name: String,
    isPro: Boolean,
    rank: String,
    portraitRes: Int,
    flipHorizontal: Boolean,
    skillReady: Boolean,
    emojiIndex: Int?,
    accentColor: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (skillReady) accentColor.copy(alpha = 0.22f) else cs.surfaceContainerHigh,
        modifier =
            modifier
                .height(92.dp)
                .clip(RoundedCornerShape(16.dp))
                .then(if (onClick != null) Modifier.hapticClick { onClick() } else Modifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = portraitRes),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (flipHorizontal) scaleX = -1f
                        },
            )

            // Top name + PRO/Rank bar
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color(0xFF0F172A).copy(alpha = 0.74f))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (isPro) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = cs.tertiary,
                        contentColor = cs.onTertiary,
                    ) {
                        Text(
                            text = "PRO",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 3.dp),
                        )
                    }
                }
                val rankNum = rank.toIntOrNull()
                if (rankNum != null && rankNum in 1..10) {
                    Text(
                        text = "#$rankNum",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFDE047),
                        maxLines = 1,
                    )
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Active emoji sticker bubble
            if (emojiIndex != null && emojiIndex in BATTLE_QUICK_EMOJIS.indices) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0F172A).copy(alpha = 0.78f),
                    modifier = Modifier.align(Alignment.Center).size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = BATTLE_QUICK_EMOJIS[emojiIndex]),
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Bottom SKILL READY pill (or tap hint for player)
            if (skillReady) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(accentColor.copy(alpha = 0.90f))
                            .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "SKILL READY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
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
    summonCooldownSec: Float,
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
                    Image(
                        painter = painterResource(id = R.drawable.battle_pokeball_dark),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp).alpha(0.35f),
                    )
                } else {
                    ArenaSprite(
                        url = pokemon.spriteUrl,
                        contentDescription = pokemon.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (summonCooldownSec > 0f && !pokemon.isPlay && !pokemon.isLose) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0F172A).copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "%.1fs".format(summonCooldownSec),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                        }
                    } else if (canSummon) {
                        Surface(
                            shape = CircleShape,
                            color = cs.primary,
                            contentColor = cs.onPrimary,
                            modifier = Modifier.align(Alignment.Center),
                        ) {
                            Text(
                                text = "SUMMON",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 8.sp,
                                lineHeight = 9.sp,
                                letterSpacing = 0.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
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

                    if (pokemon.isPlay || pokemon.isLose) {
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
        }

        // HP bar (forced 0 on KO, mirroring PokemonControl.lose)
        val hpProgress = if (pokemon == null || pokemon.isLose) 0f else pokemon.hpFraction
        val mpProgress = if (pokemon == null || pokemon.isLose) 0f else pokemon.mpFraction
        LinearProgressIndicator(
            progress = { hpProgress },
            color = if (hpProgress < 0.3f) cs.error else hpColor,
            trackColor = cs.surfaceContainerHighest.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
        )
        // MP bar
        LinearProgressIndicator(
            progress = { mpProgress },
            color = mpColor,
            trackColor = cs.surfaceContainerHighest.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
        )
    }
}

@Composable
private fun BattleTrainerSkillSheet(
    cp: Int,
    maxCp: Int,
    usedSkills: Set<BattleTrainerSkill>,
    onDismiss: () -> Unit,
    onSelectSkill: (BattleTrainerSkill) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val spReady = maxCp > 0 && cp >= maxCp
    val allUsed = usedSkills.size >= BattleTrainerSkill.entries.size
    val canUseAnySkill = spReady && !allUsed
    val skills =
        listOf(
            Triple(BattleTrainerSkill.HEAL_ALL, R.string.str_battle_skill_heal_desc, SolarIcons.LineDuotone.CheckCircle.imageVector),
            Triple(BattleTrainerSkill.RESET_ENEMY_MP, R.string.str_battle_skill_mana_desc, SolarIcons.LineDuotone.ForbiddenCircle.imageVector),
            Triple(BattleTrainerSkill.BOOST_CRIT, R.string.str_battle_skill_instinct_desc, SolarIcons.LineDuotone.Star.imageVector),
            Triple(BattleTrainerSkill.BOOST_ENEMY_GRAZE, R.string.str_battle_skill_weakpoint_desc, SolarIcons.LineDuotone.Bolt.imageVector),
        )

    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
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
                    text = AppStrings.get(R.string.str_battle_skill_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                Surface(
                    shape = CircleShape,
                    color = if (canUseAnySkill) cs.primaryContainer else cs.surfaceContainerHigh,
                    contentColor = if (canUseAnySkill) cs.onPrimaryContainer else cs.onSurfaceVariant,
                ) {
                    Text(
                        text =
                            when {
                                allUsed -> AppStrings.get(R.string.str_battle_skill_used)
                                spReady -> "SKILL READY"
                                else -> "SP $cp/$maxCp"
                            },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                skills.forEachIndexed { idx, (skill, descRes, icon) ->
                    val isUsed = skill in usedSkills
                    val canUseThisSkill = spReady && !isUsed
                    val shape =
                        when {
                            idx == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                            idx == skills.lastIndex -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                    Surface(
                        shape = shape,
                        color = if (canUseThisSkill) cs.surfaceContainerHigh else cs.surfaceContainerHigh.copy(alpha = 0.5f),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .hapticClick(enabled = canUseThisSkill) { onSelectSkill(skill) },
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .alpha(if (canUseThisSkill) 1f else 0.42f)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                            if (isUsed) {
                                Surface(
                                    shape = CircleShape,
                                    color = cs.surfaceContainerHighest,
                                    contentColor = cs.onSurfaceVariant,
                                ) {
                                    Text(
                                        text = AppStrings.get(R.string.str_battle_skill_used),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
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
    mode: String,
    onFinish: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isSpectator = mode.equals("STREAM", ignoreCase = true)
    val winnerName =
        when {
            !state.winnerId.isNullOrBlank() && state.winnerId == state.me.userId -> state.me.name.ifBlank { "Player 1" }
            !state.winnerId.isNullOrBlank() && state.winnerId == state.enemy.userId -> state.enemy.name.ifBlank { "Player 2" }
            else -> ""
        }
    val (headline, accent, badgeStyle) =
        when {
            state.isDraw -> Triple("D.R.A.W", cs.tertiary, BadgeStyle.Tertiary)
            isSpectator ->
                Triple(
                    if (winnerName.isNotBlank()) "$winnerName WIN" else "MATCH ENDED",
                    cs.primary,
                    BadgeStyle.Default,
                )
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
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${state.me.name.ifBlank { if (isSpectator) "Player 1" else "You" }}  vs  ${state.enemy.name.ifBlank { if (isSpectator) "Player 2" else "Opponent" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                // Mirrors GameControler.smali EXP reward rules: RANK (10/5/0), TRAINING (10/5/1), STREAM (0)
                val expGain =
                    when {
                        mode.equals("STREAM", ignoreCase = true) -> 0
                        mode.equals("RANK", ignoreCase = true) ->
                            when {
                                state.isDraw -> 5
                                state.isVictory -> 10
                                else -> 0
                            }
                        mode.equals("TRAINING", ignoreCase = true) ->
                            when {
                                state.isDraw -> 5
                                state.isVictory -> 10
                                else -> 1
                            }
                        else -> if (state.isVictory) 10 else if (state.isDraw) 5 else 1
                    }
                if (state.me.pokemons.isNotEmpty() && !mode.equals("STREAM", ignoreCase = true)) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.me.pokemons.take(3).forEach { pk ->
                            val lv = pk.meta?.lv ?: 1
                            val exp = pk.meta?.exp ?: 0
                            val expMax = (pk.meta?.expMax ?: 100).coerceAtLeast(1)
                            val newExp = exp + expGain
                            val gainBadge =
                                when {
                                    newExp >= expMax && lv >= 20 -> "MAX LV"
                                    newExp >= expMax -> "LV UP"
                                    expGain > 0 -> "+$expGain EXP"
                                    else -> "+0 EXP"
                                }
                            val displayFrac =
                                when {
                                    newExp >= expMax && lv >= 20 -> 1f
                                    newExp >= expMax -> ((newExp - expMax).toFloat() / ((lv + 1) * 10).coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                                    else -> (newExp.toFloat() / expMax.toFloat()).coerceIn(0f, 1f)
                                }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${pk.displayName}  Lv.$lv",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = gainBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (newExp >= expMax) cs.tertiary else cs.primary,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { displayFrac },
                                    color = if (newExp >= expMax) cs.tertiary else cs.primary,
                                    trackColor = cs.surfaceContainerHighest,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                                )
                            }
                        }
                    }
                }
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
    contentScale: ContentScale = ContentScale.Fit,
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
        contentScale = contentScale,
        modifier = modifier,
    )
}
