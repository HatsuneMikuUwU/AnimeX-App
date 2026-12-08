package com.uwu.animex.ui.player

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TimerOff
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
