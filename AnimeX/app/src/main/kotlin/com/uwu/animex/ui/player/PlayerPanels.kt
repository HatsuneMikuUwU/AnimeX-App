@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.SkipStamp
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberStableHapticAction
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import top.yukonga.miuix.kmp.glass.glassPress
import kotlin.math.PI
import kotlin.math.sin

private val SLEEP_TIMER_MINUTES = listOf(15, 30, 45, 60, 90, 120)

internal val SLEEP_OPTIONS: List<String>
    get() = listOf(AppStrings.get(R.string.str_off)) +
        SLEEP_TIMER_MINUTES.map { AppStrings.get(R.string.fmt_minutes, it) } +
        AppStrings.get(R.string.str_after_this_episode)

private val SLEEP_OPTION_END_OF_EPISODE = SLEEP_TIMER_MINUTES.size + 1

private var lastTimedSleepOption = -1

internal const val SLEEP_TICK_MS = 10_000L

private const val MS_PER_MINUTE = 60_000L

private fun sleepRemainingMinutes(
    deadlineMs: Long,
    nowMs: Long,
): Long = ((deadlineMs - nowMs).coerceAtLeast(0L) + MS_PER_MINUTE - 1) / MS_PER_MINUTE

internal fun sleepButtonLabel(
    deadlineMs: Long,
    nowMs: Long,
    afterEpisode: Boolean,
): String =
    when {
        deadlineMs > 0L -> AppStrings.get(R.string.fmt_sleep_remaining, sleepRemainingMinutes(deadlineMs, nowMs))
        afterEpisode -> AppStrings.get(R.string.str_sleep_end_ep)
        else -> AppStrings.get(R.string.str_sleep_timer)
    }

internal fun sleepSelectedIndex(
    deadlineMs: Long,
    nowMs: Long,
    afterEpisode: Boolean,
): Int =
    when {
        afterEpisode -> SLEEP_OPTION_END_OF_EPISODE
        deadlineMs > 0L && lastTimedSleepOption in 1 until SLEEP_OPTION_END_OF_EPISODE -> lastTimedSleepOption
        deadlineMs > 0L -> {
            val remaining = sleepRemainingMinutes(deadlineMs, nowMs)
            val index = SLEEP_TIMER_MINUTES.indexOfFirst { it.toLong() == remaining }
            if (index >= 0) index + 1 else -1
        }
        else -> 0
    }

internal data class SleepSelection(
    val deadlineMs: Long,
    val afterEpisode: Boolean,
    val message: String,
)

internal fun sleepSelection(index: Int): SleepSelection =
    when (index) {
        0 -> SleepSelection(0L, false, AppStrings.get(R.string.str_sleep_timer_off))
        SLEEP_OPTION_END_OF_EPISODE -> SleepSelection(0L, true, AppStrings.get(R.string.str_stop_after_this_episode))
        else -> {
            val minutes = SLEEP_TIMER_MINUTES[index - 1]
            lastTimedSleepOption = index
            val deadline = SystemClock.elapsedRealtime() + minutes * MS_PER_MINUTE
            SleepSelection(deadline, false, AppStrings.get(R.string.fmt_stop_in_minutes, minutes))
        }
    }

internal fun speedChoices(): List<Float> =
    PlayerPrefs.speedPresets.value
        .mapNotNull { it.toFloatOrNull() }
        .sorted()
        .ifEmpty { listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f) }

@Composable
internal fun SpeedPanel(
    visible: Boolean,
    speed: Float,
    onDismiss: () -> Unit,
    onSelect: (Float) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        PlayerOptionPanel(
            title = AppStrings.get(R.string.str_speed),
            options = speedChoices().map(::speedLabel),
            selected = speedChoices().indexOf(speed),
            onDismiss = onDismiss,
        ) { index ->
            onSelect(speedChoices()[index])
        }
    }
}

@Composable
internal fun SleepTimerPanel(
    visible: Boolean,
    deadlineMs: Long,
    nowMs: Long,
    afterEpisode: Boolean,
    onDismiss: () -> Unit,
    onSelect: (deadlineMs: Long, afterEpisode: Boolean, message: String) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        PlayerOptionPanel(
            title = AppStrings.get(R.string.str_sleep_timer),
            options = SLEEP_OPTIONS,
            selected = sleepSelectedIndex(deadlineMs, nowMs, afterEpisode),
            onDismiss = onDismiss,
        ) { index ->
            val choice = sleepSelection(index)
            onSelect(choice.deadlineMs, choice.afterEpisode, choice.message)
        }
    }
}

@Composable
internal fun VideoEffectPanel(
    visible: Boolean,
    selected: VideoEffectPreset,
    onDismiss: () -> Unit,
    onSelect: (VideoEffectPreset) -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        val presets = VideoEffectPreset.entries
        PlayerOptionPanel(
            title = AppStrings.get(R.string.str_video_effects),
            options = presets.map { it.label },
            selected = presets.indexOf(selected).coerceAtLeast(0),
            onDismiss = onDismiss,
        ) { index ->
            onSelect(presets[index])
        }
    }
}

internal val PlayerGlassFill = Color(0x78000000)
internal val PlayerGlassPanelFill = Color(0xCC0A0A0D)
internal val PlayerGlassHudFill = Color(0xB8000000)
internal val PlayerGlassBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))

@Composable
internal fun overlayButtonColors() =
    IconButtonDefaults.filledIconButtonColors(
        containerColor = PlayerGlassFill,
        contentColor = Color.White,
        disabledContainerColor = PlayerGlassFill,
        disabledContentColor = Color.White.copy(alpha = 0.35f),
    )

@Composable
internal fun PillButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = hapticClick(block = onClick),
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f) else PlayerGlassFill,
        border = PlayerGlassBorder,
        interactionSource = interactionSource,
        modifier = Modifier.glassPress(interactionSource = interactionSource),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SeekBar(
    position: Long,
    buffered: Long,
    duration: Long,
    onScrub: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    edgeToEdge: Boolean = false,
    stamps: List<SkipStamp> = emptyList(),
    isPlaying: Boolean = true,
) {
    val played = MaterialTheme.colorScheme.primary
    val stampColor = Color(0xFFFFCA28)
    val scrubHaptic = rememberStableHapticAction(HapticFeedbackType.SegmentTick)
    var drag by remember { mutableStateOf<Float?>(null) }
    val total = duration.coerceAtLeast(1L)
    val frac = drag ?: (position.toFloat() / total).coerceIn(0f, 1f)
    val bufFrac = (buffered.toFloat() / total).coerceIn(0f, 1f)
    val waveActive = isPlaying && drag == null && duration > 0L
    val waveAmp by animateFloatAsState(
        targetValue = if (waveActive) 1f else 0f,
        animationSpec = spring(stiffness = 400f),
        label = "seek-wave-amp",
    )
    val dragProgress by animateFloatAsState(
        targetValue = if (drag != null) 1f else 0f,
        animationSpec = spring(stiffness = 500f),
        label = "seek-drag-progress",
    )
    val wavePhaseAnim = remember { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(waveActive) {
        if (!waveActive) return@LaunchedEffect
        val twoPi = (2.0 * PI).toFloat()
        while (true) {
            wavePhaseAnim.snapTo(0f)
            wavePhaseAnim.animateTo(twoPi, tween(1100, easing = LinearEasing))
        }
    }
    val wavePhase = wavePhaseAnim.value
    val wavePath = remember { Path() }
    Canvas(
        modifier
            .height(26.dp)
            .pointerInput(duration) {
                detectTapGestures { o ->
                    if (duration > 0) {
                        scrubHaptic()
                        onSeek(((o.x / size.width).coerceIn(0f, 1f) * duration).toLong())
                    }
                }
            }.pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { o ->
                        if (duration > 0) {
                            scrubHaptic()
                            val f = (o.x / size.width).coerceIn(0f, 1f)
                            drag = f
                            onScrub((f * duration).toLong())
                        }
                    },
                    onDragEnd = {
                        if (drag != null) scrubHaptic()
                        drag?.let { onSeek((it * duration).toLong()) }
                        drag = null
                        onScrub(null)
                    },
                    onDragCancel = {
                        drag = null
                        onScrub(null)
                    },
                    onHorizontalDrag = { change, _ ->
                        if (drag != null) {
                            change.consume()
                            val f = (change.position.x / size.width).coerceIn(0f, 1f)
                            drag = f
                            onScrub((f * duration).toLong())
                        }
                    },
                )
            },
    ) {
        val activeTrackH = (
            if (drag != null) {
                5.dp
            } else if (edgeToEdge) {
                3.dp
            } else {
                4.dp
            }
        ).toPx()
        val cy = if (edgeToEdge) size.height - 9.dp.toPx() else size.height / 2f
        val top = cy - activeTrackH / 2f
        val radius = CornerRadius(activeTrackH / 2f)
        val thumbW = ((if (edgeToEdge) 3.5f else 4f) - 1f * dragProgress).dp.toPx()
        val thumbH = ((if (edgeToEdge) 15f else 18f) + 4f * dragProgress).dp.toPx()
        val halfThumbW = thumbW / 2f
        val thumbX = (size.width * frac).coerceIn(halfThumbW, (size.width - halfThumbW).coerceAtLeast(halfThumbW))
        val trackGap = halfThumbW + 4.dp.toPx()
        val playedEnd = (thumbX - trackGap).coerceAtLeast(0f)
        val unplayedStart = (thumbX + trackGap).coerceAtMost(size.width)
        val unplayedW = (size.width - unplayedStart).coerceAtLeast(0f)
        if (unplayedW > 0f) {
            drawRoundRect(Color(0x40FFFFFF), Offset(unplayedStart, top), Size(unplayedW, activeTrackH), radius)
        }
        val bufEnd = size.width * bufFrac
        if (bufEnd > unplayedStart) {
            drawRoundRect(
                Color(0x73FFFFFF),
                Offset(unplayedStart, top),
                Size(bufEnd - unplayedStart, activeTrackH),
                radius,
            )
        }
        val isWavy = waveAmp > 0.01f && playedEnd > 4.dp.toPx()
        val wavelength = 24.dp.toPx()
        val maxAmp = (if (edgeToEdge) 2.2.dp else 2.8.dp).toPx() * waveAmp
        val step = 2.dp.toPx()
        val taper = 10.dp.toPx()

        fun drawWaveSegment(
            startX: Float,
            endX: Float,
            color: Color,
        ) {
            if (endX <= startX) return
            wavePath.reset()
            var x = startX
            var first = true
            while (x <= endX) {
                val endFade = ((playedEnd - x) / taper).coerceIn(0f, 1f)
                val y = cy + sin((x / wavelength) * (2.0 * PI) - wavePhase).toFloat() * maxAmp * endFade
                if (first) {
                    wavePath.moveTo(x, y)
                    first = false
                } else {
                    wavePath.lineTo(x, y)
                }
                if (x == endX) break
                x = (x + step).coerceAtMost(endX)
            }
            drawPath(
                path = wavePath,
                color = color,
                style = Stroke(width = activeTrackH, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        if (isWavy) {
            drawWaveSegment(0f, playedEnd, played)
        } else if (playedEnd > 0f) {
            drawRoundRect(played, Offset(0f, top), Size(playedEnd, activeTrackH), radius)
        }
        if (duration > 0) {
            val stampPaint = stampColor.copy(alpha = 0.9f)
            val minStampW = 3.dp.toPx()
            stamps.forEach { st ->
                val sx = (st.startMs.toFloat() / total).coerceIn(0f, 1f) * size.width
                val ex = (st.endMs.toFloat() / total).coerceIn(0f, 1f) * size.width
                if (ex > sx) {
                    val playedStampEnd = ex.coerceAtMost(playedEnd)
                    if (playedStampEnd > sx) {
                        if (isWavy) {
                            drawWaveSegment(sx, playedStampEnd, stampPaint)
                        } else {
                            drawRoundRect(
                                color = stampPaint,
                                topLeft = Offset(sx, top),
                                size = Size((playedStampEnd - sx).coerceAtLeast(minStampW), activeTrackH),
                                cornerRadius = radius,
                            )
                        }
                    }
                    val unplayedStampStart = sx.coerceAtLeast(unplayedStart)
                    if (ex > unplayedStampStart) {
                        drawRoundRect(
                            color = stampPaint,
                            topLeft = Offset(unplayedStampStart, top),
                            size = Size((ex - unplayedStampStart).coerceAtLeast(minStampW), activeTrackH),
                            cornerRadius = radius,
                        )
                    }
                }
            }
        }
        drawRoundRect(
            color = played,
            topLeft = Offset(thumbX - halfThumbW, cy - thumbH / 2f),
            size = Size(thumbW, thumbH),
            cornerRadius = CornerRadius(halfThumbW, halfThumbW),
        )
    }
}

@Composable
internal fun PlayerOptionPanel(
    title: String,
    options: List<String>,
    selected: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        Surface(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(340.dp)
                    .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
            color = PlayerGlassPanelFill,
        ) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayButton(onClick = onDismiss, size = 36.dp) {
                        Icon(
                            SolarIcons.LineDuotone.CloseCircle.imageVector,
                            contentDescription = AppStrings.get(R.string.str_close),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(options, key = {
                        i,
                        label,
                        ->
                        "$i-$label"
                    }, contentType = { _, _ -> "option" }) { i, label ->
                        val current = i == selected
                        val rowInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = hapticClick { onSelect(i) },
                            shape = RoundedCornerShape(14.dp),
                            color =
                                if (current) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    Color.White.copy(alpha = 0.06f)
                                },
                            interactionSource = rowInteraction,
                            modifier = Modifier.fillMaxWidth().glassPress(interactionSource = rowInteraction),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    label,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f),
                                )
                                if (current) {
                                    Icon(
                                        SolarIcons.LineDuotone.CheckCircle.imageVector,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
