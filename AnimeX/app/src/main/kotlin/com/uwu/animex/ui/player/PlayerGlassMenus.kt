package com.uwu.animex.ui.player

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.data.model.Server
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AlarmTurnOff
import io.github.wolfeleo2.solaricons.lineduotone.Bolt
import io.github.wolfeleo2.solaricons.lineduotone.BookBookmark
import io.github.wolfeleo2.solaricons.lineduotone.Camera
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardOpenPlay
import io.github.wolfeleo2.solaricons.lineduotone.Contrast
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Flask
import io.github.wolfeleo2.solaricons.lineduotone.FlipHorizontal
import io.github.wolfeleo2.solaricons.lineduotone.Gamepad
import io.github.wolfeleo2.solaricons.lineduotone.Grid2x2
import io.github.wolfeleo2.solaricons.lineduotone.HeadphonesRound
import io.github.wolfeleo2.solaricons.lineduotone.HighQuality
import io.github.wolfeleo2.solaricons.lineduotone.MagicWand
import io.github.wolfeleo2.solaricons.lineduotone.MagicWand3
import io.github.wolfeleo2.solaricons.lineduotone.Monitor
import io.github.wolfeleo2.solaricons.lineduotone.MoonSleep
import io.github.wolfeleo2.solaricons.lineduotone.MoonStars
import io.github.wolfeleo2.solaricons.lineduotone.Opacity
import io.github.wolfeleo2.solaricons.lineduotone.PaintBrush
import io.github.wolfeleo2.solaricons.lineduotone.Palette
import io.github.wolfeleo2.solaricons.lineduotone.Palette2
import io.github.wolfeleo2.solaricons.lineduotone.PenNewSquare
import io.github.wolfeleo2.solaricons.lineduotone.Programming
import io.github.wolfeleo2.solaricons.lineduotone.Puzzle
import io.github.wolfeleo2.solaricons.lineduotone.RadialBlur
import io.github.wolfeleo2.solaricons.lineduotone.Shadow
import io.github.wolfeleo2.solaricons.lineduotone.SlashCircle
import io.github.wolfeleo2.solaricons.lineduotone.SpecialEffects
import io.github.wolfeleo2.solaricons.lineduotone.SpeedometerMiddle
import io.github.wolfeleo2.solaricons.lineduotone.StarRainbow
import io.github.wolfeleo2.solaricons.lineduotone.Stars
import io.github.wolfeleo2.solaricons.lineduotone.Stopwatch
import io.github.wolfeleo2.solaricons.lineduotone.Sun2
import io.github.wolfeleo2.solaricons.lineduotone.Thermometer
import io.github.wolfeleo2.solaricons.lineduotone.Tuning2
import io.github.wolfeleo2.solaricons.lineduotone.Tv
import io.github.wolfeleo2.solaricons.lineduotone.Videocamera
import io.github.wolfeleo2.solaricons.lineduotone.Waterdrop

internal data class PlayerMenuOption(
    val icon: ImageVector,
    val label: String,
)

@Composable
internal fun PlayerOptionGlassMenu(
    expanded: Boolean,
    options: List<PlayerMenuOption>,
    selected: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AppDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.heightIn(max = 360.dp),
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = index == selected
            FloatingGlassMenuItem(
                text = {
                    Text(
                        text = option.label,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) cs.primary else cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = option.icon,
                        contentDescription = null,
                        tint = if (isSelected) cs.primary else cs.onSurfaceVariant,
                    )
                },
                trailingIcon =
                    if (isSelected) {
                        {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                contentDescription = null,
                                tint = cs.primary,
                            )
                        }
                    } else {
                        null
                    },
                onClick = hapticClick { onSelect(index) },
            )
        }
    }
}

@Composable
internal fun SpeedGlassMenu(
    expanded: Boolean,
    speed: Float,
    onDismiss: () -> Unit,
    onSelect: (Float) -> Unit,
) {
    val speeds = speedChoices()
    PlayerOptionGlassMenu(
        expanded = expanded,
        options = speeds.map { PlayerMenuOption(SolarIcons.LineDuotone.SpeedometerMiddle.imageVector, speedLabel(it)) },
        selected = speeds.indexOf(speed),
        onDismiss = onDismiss,
    ) { index -> onSelect(speeds[index]) }
}

@Composable
internal fun SleepTimerGlassMenu(
    expanded: Boolean,
    deadlineMs: Long,
    nowMs: Long,
    afterEpisode: Boolean,
    onDismiss: () -> Unit,
    onSelect: (SleepSelection) -> Unit,
) {
    PlayerOptionGlassMenu(
        expanded = expanded,
        options =
            SLEEP_OPTIONS.mapIndexed { index, label ->
                val icon =
                    when (index) {
                        0 -> SolarIcons.LineDuotone.AlarmTurnOff.imageVector
                        SLEEP_OPTIONS.lastIndex -> SolarIcons.LineDuotone.MoonSleep.imageVector
                        else -> SolarIcons.LineDuotone.Stopwatch.imageVector
                    }
                PlayerMenuOption(icon, label)
            },
        selected = sleepSelectedIndex(deadlineMs, nowMs, afterEpisode),
        onDismiss = onDismiss,
    ) { index -> onSelect(sleepSelection(index)) }
}

@Composable
internal fun QualityGlassMenu(
    expanded: Boolean,
    servers: List<Server>,
    selected: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    PlayerOptionGlassMenu(
        expanded = expanded,
        options =
            servers.map { server ->
                PlayerMenuOption(
                    when {
                        server.id == "animethemes-audio" -> SolarIcons.LineDuotone.HeadphonesRound.imageVector
                        server.isDirect -> SolarIcons.LineDuotone.HighQuality.imageVector
                        else -> SolarIcons.LineDuotone.Earth.imageVector
                    },
                    server.label(),
                )
            },
        selected = selected,
        onDismiss = onDismiss,
        onSelect = onSelect,
    )
}

internal fun VideoEffectPreset.icon(): ImageVector =
    when (this) {
        VideoEffectPreset.OFF -> SolarIcons.LineDuotone.SlashCircle.imageVector
        VideoEffectPreset.ENHANCE_LOW -> SolarIcons.LineDuotone.MagicWand.imageVector
        VideoEffectPreset.ENHANCE_MEDIUM -> SolarIcons.LineDuotone.MagicWand3.imageVector
        VideoEffectPreset.ENHANCE_HIGH -> SolarIcons.LineDuotone.Stars.imageVector
        VideoEffectPreset.VIVID_COLORS -> SolarIcons.LineDuotone.Palette2.imageVector
        VideoEffectPreset.MORE_CONTRAST -> SolarIcons.LineDuotone.Contrast.imageVector
        VideoEffectPreset.SHARPEN -> SolarIcons.LineDuotone.Tuning2.imageVector
        VideoEffectPreset.BRIGHTEN_DARK_SCENES -> SolarIcons.LineDuotone.Sun2.imageVector
        VideoEffectPreset.WARM_COLORS -> SolarIcons.LineDuotone.Sun2.imageVector
        VideoEffectPreset.COLOR_BLIND_DEUTERANOPIA -> SolarIcons.LineDuotone.Eye.imageVector
        VideoEffectPreset.COLOR_BLIND_PROTANOPIA -> SolarIcons.LineDuotone.Eye.imageVector
        VideoEffectPreset.COLOR_BLIND_TRITANOPIA -> SolarIcons.LineDuotone.Palette.imageVector
        VideoEffectPreset.BLACK_AND_WHITE -> SolarIcons.LineDuotone.Shadow.imageVector
        VideoEffectPreset.ALIEN_COLORS -> SolarIcons.LineDuotone.Flask.imageVector
        VideoEffectPreset.ASCII_ART -> SolarIcons.LineDuotone.Programming.imageVector
        VideoEffectPreset.COMIC_BOOK -> SolarIcons.LineDuotone.BookBookmark.imageVector
        VideoEffectPreset.CRT_TV -> SolarIcons.LineDuotone.Tv.imageVector
        VideoEffectPreset.FISHEYE -> SolarIcons.LineDuotone.Camera.imageVector
        VideoEffectPreset.INVERTED_COLORS -> SolarIcons.LineDuotone.Opacity.imageVector
        VideoEffectPreset.KALEIDOSCOPE -> SolarIcons.LineDuotone.SpecialEffects.imageVector
        VideoEffectPreset.MIRROR_IMAGE -> SolarIcons.LineDuotone.FlipHorizontal.imageVector
        VideoEffectPreset.NEON_EDGES -> SolarIcons.LineDuotone.Bolt.imageVector
        VideoEffectPreset.NIGHT_VISION -> SolarIcons.LineDuotone.MoonStars.imageVector
        VideoEffectPreset.OLD_FILM -> SolarIcons.LineDuotone.ClapperboardOpenPlay.imageVector
        VideoEffectPreset.PENCIL_SKETCH -> SolarIcons.LineDuotone.PenNewSquare.imageVector
        VideoEffectPreset.POP_ART -> SolarIcons.LineDuotone.PaintBrush.imageVector
        VideoEffectPreset.PUZZLE -> SolarIcons.LineDuotone.Puzzle.imageVector
        VideoEffectPreset.RAINBOW -> SolarIcons.LineDuotone.StarRainbow.imageVector
        VideoEffectPreset.RETRO_HANDHELD -> SolarIcons.LineDuotone.Gamepad.imageVector
        VideoEffectPreset.RETRO_PC -> SolarIcons.LineDuotone.Monitor.imageVector
        VideoEffectPreset.THERMAL_CAMERA -> SolarIcons.LineDuotone.Thermometer.imageVector
        VideoEffectPreset.TILT_SHIFT -> SolarIcons.LineDuotone.RadialBlur.imageVector
        VideoEffectPreset.TINY_PLANET -> SolarIcons.LineDuotone.Earth.imageVector
        VideoEffectPreset.UNDERWATER -> SolarIcons.LineDuotone.Waterdrop.imageVector
        VideoEffectPreset.VHS_TAPE -> SolarIcons.LineDuotone.Videocamera.imageVector
        VideoEffectPreset.VIDEO_WALL -> SolarIcons.LineDuotone.Grid2x2.imageVector
    }

@Composable
internal fun VideoEffectGlassMenu(
    expanded: Boolean,
    selected: VideoEffectPreset,
    onDismiss: () -> Unit,
    onSelect: (VideoEffectPreset) -> Unit,
) {
    val presets = VideoEffectPreset.entries
    PlayerOptionGlassMenu(
        expanded = expanded,
        options = presets.map { PlayerMenuOption(it.icon(), it.label) },
        selected = presets.indexOf(selected).coerceAtLeast(0),
        onDismiss = onDismiss,
    ) { index -> onSelect(presets[index]) }
}
