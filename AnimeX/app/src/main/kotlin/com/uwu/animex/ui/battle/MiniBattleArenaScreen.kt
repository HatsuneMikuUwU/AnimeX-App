@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.battle

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.battle.BattleAssetPokemon
import com.uwu.animex.data.battle.BattleDamageEvent
import com.uwu.animex.data.battle.BattleMode
import com.uwu.animex.data.battle.BattlePokemonTick
import com.uwu.animex.data.battle.BattleResult
import com.uwu.animex.data.battle.BattleSkill
import com.uwu.animex.data.battle.MiniBattleApi
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.MiniBattleArenaUiState
import com.uwu.animex.ui.viewmodel.MiniBattleArenaViewModel
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.squircle.squircleClip

private val BATTLE_EMOJIS = listOf("🔥", "⚡", "😎", "😱", "💪", "😂")

@Composable
fun MiniBattleArenaScreen(
    roomId: String,
    modeWire: String,
    onExit: () -> Unit,
) {
    val mode = remember(modeWire) { BattleMode.fromWire(modeWire) }
    val vm: MiniBattleArenaViewModel =
        viewModel(
            key = "mini-battle-arena:$roomId",
            factory = MiniBattleArenaViewModel.factory(roomId = roomId, mode = mode),
        )
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val backdrop = rememberBlurBackdrop()
    var confirmExit by remember { mutableStateOf(false) }
    var showSkillInfo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.toasts.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.disconnect() }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0E1324),
                            Color(0xFF18223D),
                            Color(0xFF0F172A),
                        ),
                    ),
                ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            ArenaTopHud(
                ui = ui,
                backdrop = backdrop,
                onRequestExit = {
                    if (ui.result != null) {
                        onExit()
                    } else {
                        confirmExit = true
                    }
                },
            )

            ArenaStage(
                ui = ui,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
            )

            if (ui.mode == BattleMode.STREAM) {
                SpectatorFooter()
            } else {
                ArenaCommandDeck(
                    ui = ui,
                    onSummon = vm::summon,
                    onSkill = vm::useSkill,
                    onEmoji = vm::sendEmoji,
                    onOpenSkillInfo = { showSkillInfo = true },
                )
            }
        }

        AnimatedVisibility(
            visible = ui.loadingPhase && ui.result == null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ContainedLoadingIndicator()
                    Text(
                        text = stringResource(R.string.str_battle_syncing),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${ui.myLoadProgress}% • ${ui.enemyLoadProgress}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }

        ui.result?.let { result ->
            BattleResultOverlay(result = result, onExit = onExit)
        }
    }

    if (showSkillInfo) {
        SkillInfoDialog(onDismiss = { showSkillInfo = false })
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.str_battle_leave_title)) },
            text = { Text(stringResource(R.string.str_battle_leave_desc)) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmExit = false
                        vm.disconnect()
                        onExit()
                    },
                ) {
                    Text(stringResource(R.string.str_battle_leave_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) {
                    Text(stringResource(R.string.str_cancel))
                }
            },
        )
    }
}

@Composable
private fun ArenaTopHud(
    ui: MiniBattleArenaUiState,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onRequestExit: () -> Unit,
) {
    val myName = ui.myPlayer?.name?.ifBlank { null } ?: ui.roomInfo.userName.ifBlank { "You" }
    val enemyName = ui.enemyPlayer?.name?.ifBlank { null } ?: ui.roomInfo.enemyName.ifBlank { "Opponent" }
    val myMp = ui.myTick?.mp ?: 0
    val myMaxMp = ui.myTick?.maxMp ?: 100
    val enemyMp = ui.enemyTick?.mp ?: 0
    val enemyMaxMp = ui.enemyTick?.maxMp ?: 100

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FloatingGlassButton(
                contentDescription = null,
                onClick = onRequestExit,
                backdrop = backdrop,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.14f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${ui.timer}s",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    if (ui.pingMs > 0) {
                        Text(
                            text = "${ui.pingMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF86EFAC),
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White.copy(alpha = 0.12f),
            ) {
                Text(
                    text = ui.mode.wireValue,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlayerHudCard(
                name = myName,
                mp = myMp,
                maxMp = myMaxMp,
                accent = Color(0xFF38BDF8),
                modifier = Modifier.weight(1f),
            )
            PlayerHudCard(
                name = enemyName,
                mp = enemyMp,
                maxMp = enemyMaxMp,
                accent = Color(0xFFF87171),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PlayerHudCard(
    name: String,
    mp: Int,
    maxMp: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .squircleClip(14.dp)
                .background(Color.White.copy(alpha = 0.1f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "MP $mp/$maxMp",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
        LinearProgressIndicator(
            progress = { (mp.toFloat() / maxMp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
            color = accent,
            trackColor = Color.White.copy(alpha = 0.15f),
            modifier = Modifier.fillMaxWidth().height(5.dp).squircleClip(3.dp),
        )
    }
}

@Composable
private fun ArenaStage(
    ui: MiniBattleArenaUiState,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .squircleClip(24.dp)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                .padding(14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Enemy field units
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ui.enemyPokemons.forEach { pk ->
                    val tick = ui.tickForPokemon(pk.id, enemy = true)
                    FieldUnitView(
                        pokemon = pk,
                        tick = tick,
                        attacking = ui.attackingPokemonId == pk.id,
                        damages = ui.damageEvents.filter { it.pokemonId == pk.id },
                        isEnemy = true,
                    )
                }
            }

            // Center event banners (skill / emoji)
            Box(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                val skillEv = ui.activeSkillEvent
                val emojiEv = ui.activeEmojiEvent
                when {
                    skillEv != null -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF6366F1).copy(alpha = 0.85f),
                        ) {
                            Text(
                                text = skillLabel(skillEv.skill),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }

                    emojiEv != null -> {
                        val symbol = BATTLE_EMOJIS.getOrElse(emojiEv.emojiIndex) { "🔥" }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = symbol,
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // My field units
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ui.myPokemons.forEach { pk ->
                    val tick = ui.tickForPokemon(pk.id, enemy = false)
                    FieldUnitView(
                        pokemon = pk,
                        tick = tick,
                        attacking = ui.attackingPokemonId == pk.id,
                        damages = ui.damageEvents.filter { it.pokemonId == pk.id },
                        isEnemy = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldUnitView(
    pokemon: BattleAssetPokemon,
    tick: BattlePokemonTick?,
    attacking: Boolean,
    damages: List<BattleDamageEvent>,
    isEnemy: Boolean,
) {
    val active = tick?.isPlay == true
    val fainted = tick?.isLose == true
    val hp = tick?.hp ?: 0
    val maxHp = tick?.maxHp ?: 1
    val hpColor = if (isEnemy) Color(0xFFF87171) else Color(0xFF4ADE80)
    val gifFallback = MiniBattleApi.pokemonGifUrl(pokemon.no)
    val sprite =
        when {
            attacking && pokemon.atkUrl.isNotBlank() -> pokemon.atkUrl
            isEnemy -> pokemon.fntUrl.ifBlank { gifFallback.ifBlank { pokemon.avaUrl } }
            else -> pokemon.bckUrl.ifBlank { pokemon.fntUrl.ifBlank { gifFallback.ifBlank { pokemon.avaUrl } } }
        }

    Column(
        modifier =
            Modifier
                .width(96.dp)
                .alpha(
                    when {
                        fainted -> 0.3f
                        active -> 1f
                        else -> 0.55f
                    },
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            AsyncImage(
                model = sprite,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(if (attacking) 80.dp else 72.dp),
            )
            damages.lastOrNull()?.let { dmg ->
                val text =
                    when {
                        dmg.isMiss -> "MISS"
                        dmg.isCrit -> "CRIT -${dmg.damage}"
                        dmg.isGraze -> "GRAZE -${dmg.damage}"
                        else -> "-${dmg.damage}"
                    }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (dmg.isCrit) Color(0xFFF59E0B) else Color(0xFFEF4444),
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Text(
            text = pokemon.name,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LinearProgressIndicator(
            progress = { (hp.toFloat() / maxHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f) },
            color = hpColor,
            trackColor = Color.White.copy(alpha = 0.16f),
            modifier = Modifier.fillMaxWidth().height(5.dp).squircleClip(3.dp),
        )
    }
}

@Composable
private fun SpectatorFooter() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(18.dp)
                .background(Color.White.copy(alpha = 0.1f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .padding(vertical = 12.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.str_battle_spectator_mode),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF7DD3FC),
        )
    }
}

@Composable
private fun SkillInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.str_battle_skill_info_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BattleSkill.entries.forEach { sk ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = skillLabel(sk),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = skillDesc(sk),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.str_battle_confirm))
            }
        },
    )
}

@Composable
private fun ArenaCommandDeck(
    ui: MiniBattleArenaUiState,
    onSummon: (String) -> Unit,
    onSkill: (BattleSkill) -> Unit,
    onEmoji: (Int) -> Unit,
    onOpenSkillInfo: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(22.dp)
                .background(Color.White.copy(alpha = 0.1f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(22.dp))
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Summon cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ui.myPokemons.forEach { pk ->
                val tick = ui.tickForPokemon(pk.id, enemy = false)
                val canSummon = tick != null && !tick.isPlay && !tick.isLose
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .squircleClip(16.dp)
                            .background(
                                if (canSummon) {
                                    Color(0xFF38BDF8).copy(alpha = 0.22f)
                                } else {
                                    Color.White.copy(alpha = 0.08f)
                                },
                            ).hapticClick(enabled = canSummon) { onSummon(pk.id) }
                            .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    AsyncImage(
                        model = MiniBattleApi.pokemonGifUrl(pk.no).ifBlank { pk.avaUrl },
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = pk.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            when {
                                tick?.isLose == true -> "KO"
                                tick?.isPlay == true -> "ACTIVE"
                                else -> "SUMMON"
                            },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (canSummon) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.6f),
                    )
                }
            }
        }

        // Skills row + info button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkillChip(BattleSkill.WEAK_POINT, Icons.Outlined.Bolt, Modifier.weight(1f), onSkill)
            SkillChip(BattleSkill.INSTINCT, Icons.Outlined.Shield, Modifier.weight(1f), onSkill)
            SkillChip(BattleSkill.FULL_RESTORE, Icons.Outlined.Favorite, Modifier.weight(1f), onSkill)
            SkillChip(BattleSkill.MANA_BREAK, Icons.Outlined.FlashOff, Modifier.weight(1f), onSkill)
            Box(
                modifier =
                    Modifier
                        .size(34.dp)
                        .squircleClip(12.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                        .hapticClick(onClick = onOpenSkillInfo),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Info,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // Quick emojis
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BATTLE_EMOJIS.forEachIndexed { idx, emoji ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.1f),
                    modifier = Modifier.hapticClick { onEmoji(idx) },
                ) {
                    Text(
                        text = emoji,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SkillChip(
    skill: BattleSkill,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onUse: (BattleSkill) -> Unit,
) {
    Column(
        modifier =
            modifier
                .squircleClip(12.dp)
                .background(Color.White.copy(alpha = 0.12f))
                .hapticClick { onUse(skill) }
                .padding(vertical = 7.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(16.dp))
        Text(
            text = skillLabel(skill),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BattleResultOverlay(
    result: BattleResult,
    onExit: () -> Unit,
) {
    val titleRes =
        when (result) {
            BattleResult.WIN -> R.string.str_battle_result_win
            BattleResult.LOSE -> R.string.str_battle_result_lose
            BattleResult.DRAW -> R.string.str_battle_result_draw
        }
    val accent =
        when (result) {
            BattleResult.WIN -> Color(0xFF4ADE80)
            BattleResult.LOSE -> Color(0xFFF87171)
            BattleResult.DRAW -> Color(0xFFFACC15)
        }
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .padding(horizontal = 32.dp)
                    .squircleClip(24.dp)
                    .background(Color(0xFF1E293B))
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
            )
            Button(
                onClick = onExit,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(stringResource(R.string.str_battle_back_to_lobby))
            }
        }
    }
}

@Composable
private fun skillDesc(skill: BattleSkill): String =
    when (skill) {
        BattleSkill.WEAK_POINT -> stringResource(R.string.str_battle_skill_weak_point_desc)
        BattleSkill.INSTINCT -> stringResource(R.string.str_battle_skill_instinct_desc)
        BattleSkill.FULL_RESTORE -> stringResource(R.string.str_battle_skill_full_restore_desc)
        BattleSkill.MANA_BREAK -> stringResource(R.string.str_battle_skill_mana_break_desc)
    }

@Composable
private fun skillLabel(skill: BattleSkill): String =
    when (skill) {
        BattleSkill.WEAK_POINT -> stringResource(R.string.str_battle_skill_weak_point)
        BattleSkill.INSTINCT -> stringResource(R.string.str_battle_skill_instinct)
        BattleSkill.FULL_RESTORE -> stringResource(R.string.str_battle_skill_full_restore)
        BattleSkill.MANA_BREAK -> stringResource(R.string.str_battle_skill_mana_break)
    }
