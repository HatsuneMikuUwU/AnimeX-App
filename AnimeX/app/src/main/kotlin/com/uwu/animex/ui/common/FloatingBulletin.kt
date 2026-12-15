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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import kotlin.math.abs
import androidx.compose.ui.graphics.luminance
import com.uwu.animex.ui.liquid.rememberGravityRotatedHighlightState
import com.uwu.animex.ui.theme.GlassStyle
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape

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
    val cs = MaterialTheme.colorScheme
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val isDark = cs.background.luminance() < 0.5f
    val bulletinShape = remember { RoundedCornerShape(26.dp) }
    val glassBulletinShape = remember { GlassShape(26.dp) }

    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        val enterAnim = remember(data) { Animatable(0f) }
        val swipeOffsetX = remember(data) { Animatable(0f) }
        val dismissThresholdPx = remember(density) { with(density) { 96.dp.toPx() } }

        LaunchedEffect(data) {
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
        val dragAlpha = (1f - abs(swipeOffsetX.value) / (dismissThresholdPx * 2f)).coerceIn(0f, 1f)

        Row(
            modifier =
                Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .widthIn(max = 420.dp)
                    .graphicsLayer {
                        val scale = 0.88f + 0.12f * progress
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - progress) * with(density) { 20.dp.toPx() }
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
                                data.dismiss()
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
                        if (glassStyle == GlassStyle.Liquid && backdrop != null) {
                            val tiltStroke = rememberGravityRotatedHighlightState(GlassEdgeStrokes.forTheme(isDark))
                            Modifier.glassPanel(
                                backdrop = backdrop,
                                shape = glassBulletinShape,
                                style = GlassDefaults.style(isDark),
                                material = GlassMaterials.puredThinGlass(isDark),
                                stroke = { tiltStroke.value },
                                shadow = GlassShadows.Regular,
                                shading = false,
                            )
                        } else {
                            Modifier
                                .barGlass(
                                    style = glassStyle,
                                    backdrop = backdrop,
                                    shape = bulletinShape,
                                    container = cs.surfaceContainerHigh,
                                    strokeCornerRadius = 26.dp,
                                ).clip(bulletinShape)
                        },
                    )
                    .padding(
                        start = 12.dp,
                        end = if (data.visuals.actionLabel != null) 8.dp else 16.dp,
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
                        .background(cs.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = cs.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            data.visuals.actionLabel?.let { actionLabel ->
                Box(
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .background(cs.primary.copy(alpha = 0.16f))
                            .clickable(role = Role.Button, onClick = hapticClick { data.performAction() })
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
