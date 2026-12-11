package com.uwu.animex.ui.player

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.AutoFixNormal
import androidx.compose.material.icons.outlined.AutoFixOff
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BlurCircular
import androidx.compose.material.icons.outlined.BrightnessHigh
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Camera
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FilterBAndW
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.Looks
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TimerOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material.icons.outlined.WbSunny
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
                                imageVector = Icons.Outlined.Check,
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
        options = speeds.map { PlayerMenuOption(Icons.Outlined.Speed, speedLabel(it)) },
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
                        0 -> Icons.Outlined.TimerOff
                        SLEEP_OPTIONS.lastIndex -> Icons.Outlined.Bedtime
                        else -> Icons.Outlined.Timer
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
                    if (server.isDirect) Icons.Outlined.HighQuality else Icons.Outlined.Public,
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
        VideoEffectPreset.OFF -> Icons.Outlined.AutoFixOff
        VideoEffectPreset.ENHANCE_LOW -> Icons.Outlined.AutoFixNormal
        VideoEffectPreset.ENHANCE_MEDIUM -> Icons.Outlined.AutoFixHigh
        VideoEffectPreset.ENHANCE_HIGH -> Icons.Outlined.AutoAwesome
        VideoEffectPreset.VIVID_COLORS -> Icons.Outlined.Palette
        VideoEffectPreset.MORE_CONTRAST -> Icons.Outlined.Contrast
        VideoEffectPreset.SHARPEN -> Icons.Outlined.Tune
        VideoEffectPreset.BRIGHTEN_DARK_SCENES -> Icons.Outlined.BrightnessHigh
        VideoEffectPreset.WARM_COLORS -> Icons.Outlined.WbSunny
        VideoEffectPreset.COLOR_BLIND_DEUTERANOPIA -> Icons.Outlined.Visibility
        VideoEffectPreset.COLOR_BLIND_PROTANOPIA -> Icons.Outlined.RemoveRedEye
        VideoEffectPreset.COLOR_BLIND_TRITANOPIA -> Icons.Outlined.ColorLens
        VideoEffectPreset.BLACK_AND_WHITE -> Icons.Outlined.FilterBAndW
        VideoEffectPreset.ALIEN_COLORS -> Icons.Outlined.Science
        VideoEffectPreset.ASCII_ART -> Icons.Outlined.Terminal
        VideoEffectPreset.COMIC_BOOK -> Icons.AutoMirrored.Outlined.MenuBook
        VideoEffectPreset.CRT_TV -> Icons.Outlined.Tv
        VideoEffectPreset.FISHEYE -> Icons.Outlined.Camera
        VideoEffectPreset.INVERTED_COLORS -> Icons.Outlined.InvertColors
        VideoEffectPreset.KALEIDOSCOPE -> Icons.Outlined.FilterVintage
        VideoEffectPreset.MIRROR_IMAGE -> Icons.Outlined.Flip
        VideoEffectPreset.NEON_EDGES -> Icons.Outlined.FlashOn
        VideoEffectPreset.NIGHT_VISION -> Icons.Outlined.Nightlight
        VideoEffectPreset.OLD_FILM -> Icons.Outlined.MovieFilter
        VideoEffectPreset.PENCIL_SKETCH -> Icons.Outlined.Edit
        VideoEffectPreset.POP_ART -> Icons.Outlined.Brush
        VideoEffectPreset.PUZZLE -> Icons.Outlined.Extension
        VideoEffectPreset.RAINBOW -> Icons.Outlined.Looks
        VideoEffectPreset.RETRO_HANDHELD -> Icons.Outlined.SportsEsports
        VideoEffectPreset.RETRO_PC -> Icons.Outlined.Computer
        VideoEffectPreset.THERMAL_CAMERA -> Icons.Outlined.Thermostat
        VideoEffectPreset.TILT_SHIFT -> Icons.Outlined.BlurCircular
        VideoEffectPreset.TINY_PLANET -> Icons.Outlined.Public
        VideoEffectPreset.UNDERWATER -> Icons.Outlined.Water
        VideoEffectPreset.VHS_TAPE -> Icons.Outlined.Videocam
        VideoEffectPreset.VIDEO_WALL -> Icons.Outlined.GridView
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
