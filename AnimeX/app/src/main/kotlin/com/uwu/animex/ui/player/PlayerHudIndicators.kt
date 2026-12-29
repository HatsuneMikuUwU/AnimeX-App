package com.uwu.animex.ui.player

import android.media.AudioManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.SkipStamp
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Dislike
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.Rewind10SecondsBack
import io.github.wolfeleo2.solaricons.lineduotone.Rewind10SecondsForward
import io.github.wolfeleo2.solaricons.lineduotone.RewindForward
import io.github.wolfeleo2.solaricons.lineduotone.Sun
import io.github.wolfeleo2.solaricons.lineduotone.VolumeLoud
import top.yukonga.miuix.kmp.glass.glassPress
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.PlayerHudIndicators(
    compact: Boolean,
    locked: Boolean,
    lockIconVisible: Boolean,
    controlsShown: Boolean,
    activeStamp: SkipStamp?,
    shouldAutoSkipActive: Boolean,
    votedStamps: Map<String, Boolean>,
    skipBottomPad: Dp,
    onVoteStamp: ((SkipStamp, Boolean) -> Unit)?,
    onVoteStampLocally: (String, Boolean) -> Unit,
    onSkipStamp: (SkipStamp) -> Unit,
    onDismissStamp: (SkipStamp) -> Unit,
    seekAcc: Int,
    swipeSeek: Long?,
    pos: Long,
    side: Int,
    swapVolBright: Boolean,
    swapIndicator: Boolean,
    brightness: Float,
    volume: Float,
    boostFailed: Boolean,
    audio: AudioManager,
    holding: Boolean,
    topHint: String?,
    onUnlock: () -> Unit,
) {
    if (activeStamp != null && !locked && !shouldAutoSkipActive) {
        AniSkipPill(
            stamp = activeStamp,
            compact = compact,
            skipBottomPad = skipBottomPad,
            stampVote = activeStamp.skipId?.let { votedStamps[it] },
            onVoteStamp = onVoteStamp,
            onVoteStampLocally = onVoteStampLocally,
            onSkip = { onSkipStamp(activeStamp) },
            onDismiss = { onDismissStamp(activeStamp) },
        )
    }

    if (seekAcc != 0) {
        SeekAccumulationIndicator(
            seekAcc = seekAcc,
            compact = compact,
        )
    }

    swipeSeek?.let { target ->
        SwipeSeekIndicator(
            target = target,
            currentPos = pos,
            compact = compact,
        )
    }

    if (side != 0) {
        SideLevelIndicator(
            side = side,
            compact = compact,
            swapVolBright = swapVolBright,
            swapIndicator = swapIndicator,
            brightness = brightness,
            volume = volume,
            boostFailed = boostFailed,
            audio = audio,
        )
    }

    if (topHint != null) {
        TopHintPill(
            text = topHint,
            holding = holding,
            controlsShown = controlsShown,
            compact = compact,
        )
    }

    AnimatedVisibility(
        visible = locked && lockIconVisible && !compact,
        modifier = Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(12.dp),
    ) {
        Box(
            modifier = Modifier.height(40.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            PlayerClock()
        }
    }

    AnimatedVisibility(
        visible = locked && lockIconVisible,
        modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp),
    ) {
        OverlayButton(onUnlock) {
            Icon(SolarIcons.LineDuotone.Lock.imageVector, contentDescription = null, tint = Color.White)
        }
    }
}

@Composable
private fun BoxScope.AniSkipPill(
    stamp: SkipStamp,
    compact: Boolean,
    skipBottomPad: Dp,
    stampVote: Boolean?,
    onVoteStamp: ((SkipStamp, Boolean) -> Unit)?,
    onVoteStampLocally: (String, Boolean) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val skipId = stamp.skipId
    Row(
        Modifier
            .align(Alignment.BottomEnd)
            .then(if (compact) Modifier else Modifier.safeDrawingPadding())
            .padding(end = 16.dp, bottom = skipBottomPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (skipId != null && onVoteStamp != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = PlayerGlassHudFill,
                border = PlayerGlassBorder,
            ) {
                Row(
                    Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        SolarIcons.LineDuotone.Like.imageVector,
                        contentDescription = null,
                        tint = if (stampVote == true) MaterialTheme.colorScheme.primary else Color.White,
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .clickable(
                                    onClick = hapticClick {
                                        if (stampVote != true) {
                                            onVoteStampLocally(skipId, true)
                                            onVoteStamp(stamp, true)
                                        }
                                    },
                                ).padding(6.dp)
                                .size(16.dp),
                    )
                    Icon(
                        SolarIcons.LineDuotone.Dislike.imageVector,
                        contentDescription = null,
                        tint = if (stampVote == false) MaterialTheme.colorScheme.error else Color.White,
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .clickable(
                                    onClick = hapticClick {
                                        if (stampVote != false) {
                                            onVoteStampLocally(skipId, false)
                                            onVoteStamp(stamp, false)
                                            onDismiss()
                                        }
                                    },
                                ).padding(6.dp)
                                .size(16.dp),
                    )
                }
            }
        }
        val skipInteraction = remember { MutableInteractionSource() }
        Surface(
            onClick = hapticClick { onSkip() },
            shape = RoundedCornerShape(50),
            color = PlayerGlassHudFill,
            border = PlayerGlassBorder,
            interactionSource = skipInteraction,
            modifier = Modifier.glassPress(interactionSource = skipInteraction),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    SolarIcons.LineDuotone.RewindForward.imageVector,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stamp.type.label, color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun BoxScope.SeekAccumulationIndicator(
    seekAcc: Int,
    compact: Boolean,
) {
    val forward = seekAcc > 0
    Surface(
        modifier =
            Modifier
                .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = if (compact) 36.dp else 56.dp),
        shape = CircleShape,
        color = PlayerGlassFill,
        border = PlayerGlassBorder,
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                if (forward) SolarIcons.LineDuotone.Rewind10SecondsForward.imageVector else SolarIcons.LineDuotone.Rewind10SecondsBack.imageVector,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (compact) 28.dp else 32.dp),
            )
            Text(
                AppStrings.get(R.string.fmt_sec, abs(seekAcc)),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun BoxScope.SwipeSeekIndicator(
    target: Long,
    currentPos: Long,
    compact: Boolean,
) {
    val delta = (target - currentPos) / 1000
    Surface(
        modifier = Modifier.align(Alignment.Center),
        shape = RoundedCornerShape(16.dp),
        color = PlayerGlassHudFill,
        border = PlayerGlassBorder,
    ) {
        Text(
            text =
                formatTime(target) + "  (" + (if (delta >= 0) "+" else "") + delta +
                    AppStrings.get(R.string.str_sec_paren_suffix),
            color = Color.White,
            style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun BoxScope.SideLevelIndicator(
    side: Int,
    compact: Boolean,
    swapVolBright: Boolean,
    swapIndicator: Boolean,
    brightness: Float,
    volume: Float,
    boostFailed: Boolean,
    audio: AudioManager,
) {
    val controllingBrightness = if (swapVolBright) side == 2 else side == 1
    val level = if (controllingBrightness) brightness else volume
    val shownSide = if (swapIndicator) 3 - side else side
    Surface(
        modifier =
            Modifier
                .align(if (shownSide == 1) Alignment.CenterStart else Alignment.CenterEnd)
                .safeDrawingPadding()
                .padding(horizontal = 32.dp),
        shape = RoundedCornerShape(20.dp),
        color = PlayerGlassHudFill,
        border = PlayerGlassBorder,
    ) {
        Column(
            Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                if (controllingBrightness) {
                    SolarIcons.LineDuotone.Sun.imageVector
                } else {
                    SolarIcons.LineDuotone.VolumeLoud.imageVector
                },
                contentDescription = null,
                tint = Color.White,
            )
            Box(
                Modifier
                    .width(6.dp)
                    .height(if (compact) 70.dp else 140.dp)
                    .clip(CircleShape)
                    .background(Color(0x40FFFFFF)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(Modifier.fillMaxHeight(level.coerceAtMost(1f)).width(6.dp).background(Color.White))
                if (!controllingBrightness && level > 1f) {
                    Box(
                        Modifier
                            .fillMaxHeight((level - 1f).coerceIn(0f, 1f))
                            .width(6.dp)
                            .background(if (boostFailed) Color(0xFFE53935) else Color(0xFFFF9800)),
                    )
                }
            }
            Text(
                when {
                    PlayerPrefs.displayVolPer.value || (!controllingBrightness && level > 1f) ->
                        "${(level * 100).roundToInt()}%"
                    controllingBrightness -> "${(level * 255).roundToInt()}"
                    else -> "${(
                        level * (
                            runCatching {
                                audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            }.getOrDefault(15)
                        )
                    ).roundToInt()}"
                },
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun BoxScope.TopHintPill(
    text: String,
    holding: Boolean,
    controlsShown: Boolean,
    compact: Boolean,
) {
    val hintTopPad =
        if (controlsShown) {
            if (compact) 54.dp else 64.dp
        } else {
            if (compact) 10.dp else 16.dp
        }
    Surface(
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .then(if (compact) Modifier else Modifier.safeDrawingPadding())
                .padding(top = hintTopPad),
        shape = RoundedCornerShape(24.dp),
        color = PlayerGlassHudFill,
        border = PlayerGlassBorder,
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (holding) {
                Icon(
                    SolarIcons.LineDuotone.RewindForward.imageVector,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
    }
}
