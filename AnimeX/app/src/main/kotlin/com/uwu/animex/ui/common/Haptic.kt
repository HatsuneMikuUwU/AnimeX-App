package com.uwu.animex.ui.common

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import top.yukonga.miuix.kmp.basic.ScrollBarDefaults
import top.yukonga.miuix.kmp.basic.verticalScrollBar
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.utils.SinkFeedback
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
private fun rememberHapticPerformer(): (HapticFeedbackType) -> Unit {
    val haptic = LocalHapticFeedback.current
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val enabled = settings.hapticsEnabled
    return remember(haptic, enabled) {
        { type -> if (enabled) haptic.performHapticFeedback(type) }
    }
}

@Composable
fun hapticClick(
    type: HapticFeedbackType = HapticFeedbackType.ContextClick,
    block: () -> Unit,
): () -> Unit {
    val perform = rememberHapticPerformer()
    val latestBlock by rememberUpdatedState(block)
    return remember(type, perform) {
        {
            perform(type)
            latestBlock()
        }
    }
}

@Composable
fun rememberHapticAction(type: HapticFeedbackType = HapticFeedbackType.ContextClick): () -> Unit {
    val perform = rememberHapticPerformer()
    return remember(type, perform) { { perform(type) } }
}

@Composable
fun rememberStableHapticAction(type: HapticFeedbackType = HapticFeedbackType.ContextClick): () -> Unit {
    val action = rememberHapticAction(type)
    val latest by rememberUpdatedState(action)
    return remember { { latest() } }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.hapticClick(
    onLongClick: (() -> Unit)? = null,
    pressFeedback: Boolean = false,
    onClick: () -> Unit,
): Modifier =
    composed {
        val click = hapticClick(type = HapticFeedbackType.ContextClick, block = onClick)
        val perform = rememberHapticAction(HapticFeedbackType.LongPress)
        val latestLong by rememberUpdatedState(onLongClick)
        val interactionSource = remember { MutableInteractionSource() }
        val indication = if (pressFeedback) remember { SinkFeedback() } else LocalIndication.current
        combinedClickable(
            interactionSource = interactionSource,
            indication = indication,
            onLongClick =
                if (onLongClick != null) {
                    {
                        perform()
                        latestLong?.invoke()
                    }
                } else {
                    null
                },
            hapticFeedbackEnabled = false,
            onClick = click,
        )
    }

@Composable
fun Modifier.appScrollEndHaptic(
    type: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
): Modifier {
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    return if (settings.hapticsEnabled) scrollEndHaptic(type) else this
}

@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun Modifier.appVerticalScrollBar(
    state: ScrollableState,
    trackPadding: PaddingValues = PaddingValues(0.dp),
): Modifier =
    verticalScrollBar(
        state = state,
        trackPadding = trackPadding,
        colors = ScrollBarDefaults.scrollBarColors(thumbColor = MaterialTheme.colorScheme.onSurfaceVariant),
    )

fun toggleHaptic(checked: Boolean): HapticFeedbackType =
    if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn

@Composable
fun hapticToggle(
    checked: Boolean,
    block: () -> Unit,
): () -> Unit = hapticClick(type = toggleHaptic(checked), block = block)
