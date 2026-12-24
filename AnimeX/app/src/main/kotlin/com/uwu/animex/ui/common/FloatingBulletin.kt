package com.uwu.animex.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.resolveGlassStyle
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.InfoCircle
import kotlin.math.abs
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop

/**
 * Reusable floating glass pill bulletin with spring pop-in, horizontal swipe-to-dismiss,
 * optional action pill, and AnimeX's barGlass blur / liquid glass surface.
 */
@Composable
fun FloatingBulletinPill(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = SolarIcons.BoldDuotone.InfoCircle.imageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    backdrop: LayerBackdrop? = null,
    animKey: Any = message,
    fromTop: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val bulletinShape = remember { RoundedCornerShape(26.dp) }

    val enterAnim = remember(animKey) { Animatable(0f) }
    val swipeOffsetX = remember(animKey) { Animatable(0f) }
    val swipeOffsetY = remember(animKey) { Animatable(0f) }
    val dismissThresholdPx = remember(density) { with(density) { 96.dp.toPx() } }
    val verticalThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }

    LaunchedEffect(animKey) {
        enterAnim.animateTo(
            targetValue = 1f,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = 460f,
                ),
        )
    }

    val progress = enterAnim.value
    val dragAlphaX = (1f - abs(swipeOffsetX.value) / (dismissThresholdPx * 2f)).coerceIn(0f, 1f)
    val dragAlphaY =
        if (fromTop && swipeOffsetY.value < 0f) {
            (1f - abs(swipeOffsetY.value) / (verticalThresholdPx * 2f)).coerceIn(0f, 1f)
        } else {
            1f
        }
    val dragAlpha = minOf(dragAlphaX, dragAlphaY)

    Row(
        modifier =
            modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 420.dp)
                .graphicsLayer {
                    val scale = 0.88f + 0.12f * progress
                    scaleX = scale
                    scaleY = scale
                    translationY =
                        (1f - progress) * with(density) { (if (fromTop) -20.dp else 20.dp).toPx() } + swipeOffsetY.value
                    translationX = swipeOffsetX.value
                    alpha = progress.coerceIn(0f, 1f) * dragAlpha
                }.draggable(
                    orientation = Orientation.Horizontal,
                    state =
                        rememberDraggableState { delta ->
                            scope.launch { swipeOffsetX.snapTo(swipeOffsetX.value + delta) }
                        },
                    onDragStopped = { velocity ->
                        if (abs(swipeOffsetX.value) > dismissThresholdPx || abs(velocity) > 900f) {
                            onDismiss()
                        } else {
                            scope.launch {
                                swipeOffsetX.animateTo(
                                    0f,
                                    spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium),
                                )
                            }
                        }
                    },
                ).then(
                    if (fromTop) {
                        Modifier.draggable(
                            orientation = Orientation.Vertical,
                            state =
                                rememberDraggableState { delta ->
                                    scope.launch {
                                        swipeOffsetY.snapTo((swipeOffsetY.value + delta).coerceAtMost(0f))
                                    }
                                },
                            onDragStopped = { velocity ->
                                if (swipeOffsetY.value < -verticalThresholdPx || velocity < -900f) {
                                    onDismiss()
                                } else {
                                    scope.launch {
                                        swipeOffsetY.animateTo(
                                            0f,
                                            spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium),
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        Modifier
                    },
                ).barGlass(
                    style = glassStyle,
                    backdrop = backdrop,
                    shape = bulletinShape,
                    container = cs.surfaceContainerHigh,
                    strokeCornerRadius = 26.dp,
                ).clip(bulletinShape)
                .padding(
                    start = 12.dp,
                    end = if (actionLabel != null) 8.dp else 16.dp,
                    top = 10.dp,
                    bottom = 10.dp,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = cs.onSurface,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (actionLabel != null && onAction != null) {
            Box(
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                        .clickable(role = Role.Button, onClick = hapticClick(block = onAction))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                )
            }
        }
    }
}

/**
 * Floating glass pill bulletin replacement for Material 3 SnackbarHost.
 * Supports spring pop-in, horizontal swipe-to-dismiss, optional action pill, and AnimeX's
 * barGlass blur / liquid glass surface.
 */
@Composable
fun FloatingBulletinHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        FloatingBulletinPill(
            message = data.visuals.message,
            onDismiss = { data.dismiss() },
            actionLabel = data.visuals.actionLabel,
            onAction = { data.performAction() },
            backdrop = backdrop,
            animKey = data,
        )
    }
}
