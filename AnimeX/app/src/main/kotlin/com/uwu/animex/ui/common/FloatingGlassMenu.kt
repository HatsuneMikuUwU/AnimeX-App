package com.uwu.animex.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.squircle.squircleClip
import com.uwu.animex.ui.liquid.rememberGravityRotatedHighlightState

private val FloatingGlassMenuRadius = 23.dp

/**
 * MeowBox-style floating glass menu with a 23dp rounded surface, low-bouncy spring scale pop-in,
 * smooth dismiss animation, and window-aligned coordinates so LayerBackdrop blur/liquid glass
 * samples the exact content behind the menu on every screen.
 */
@Composable
fun FloatingGlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = LocalBlurBackdrop.current,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scaleAnim = remember { Animatable(0.35f) }
    val alphaAnim = remember { Animatable(0f) }
    var visibleInPopup by remember { mutableStateOf(expanded) }

    LaunchedEffect(expanded) {
        if (expanded) {
            visibleInPopup = true
            launch {
                alphaAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(180, easing = AppMotion.EaseOutQuint),
                )
            }
            scaleAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = 480f,
                ),
            )
        } else if (visibleInPopup) {
            launch {
                scaleAnim.animateTo(
                    targetValue = 0.82f,
                    animationSpec = tween(160, easing = AppMotion.EaseOutQuint),
                )
            }
            alphaAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(150, easing = AppMotion.EaseOutQuint),
            )
            scaleAnim.snapTo(0.35f)
            visibleInPopup = false
        }
    }

    if (!visibleInPopup) return

    val cs = MaterialTheme.colorScheme
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val isDark = cs.background.luminance() < 0.5f
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val density = LocalDensity.current
    val menuShape = remember { RoundedCornerShape(FloatingGlassMenuRadius) }
    val glassMenuShape = remember { GlassShape(FloatingGlassMenuRadius) }
    val marginPx = remember(density) { with(density) { 12.dp.roundToPx() } }
    val gapPx = remember(density) { with(density) { 6.dp.roundToPx() } }

    var anchorBounds by remember { mutableStateOf(IntRect.Zero) }
    var windowSize by remember { mutableStateOf(IntSize.Zero) }
    var menuSize by remember { mutableStateOf(IntSize.Zero) }

    val positionProvider =
        remember {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    anchorBounds.let { b ->
                        if (b != IntRect.Zero) {
                            // Store latest anchor and window bounds for exact window-space placement.
                            anchorBoundsState(b, windowSize)
                        }
                    }
                    return IntOffset.Zero
                }

                var anchorBoundsState: (IntRect, IntSize) -> Unit = { _, _ -> }
            }
        }
    positionProvider.anchorBoundsState = { b, ws ->
        if (anchorBounds != b) anchorBounds = b
        if (windowSize != ws) windowSize = ws
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties =
            PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                clippingEnabled = false,
            ),
    ) {
        val availW = windowSize.width
        val availH = windowSize.height
        val mw = menuSize.width
        val mh = menuSize.height

        val rawX =
            if (isLtr) {
                val endAligned = anchorBounds.right - mw
                if (endAligned >= marginPx) endAligned else anchorBounds.left
            } else {
                val startAligned = anchorBounds.left
                if (startAligned + mw <= availW - marginPx) startAligned else anchorBounds.right - mw
            }
        val menuX =
            if (availW > 0 && mw > 0) {
                rawX.coerceIn(marginPx, (availW - mw - marginPx).coerceAtLeast(marginPx))
            } else {
                anchorBounds.left
            }

        val belowY = anchorBounds.bottom + gapPx
        val aboveY = anchorBounds.top - mh - gapPx
        val showAbove = availH > 0 && mh > 0 && belowY + mh > availH - marginPx && aboveY >= marginPx
        val menuY =
            if (availH > 0 && mh > 0) {
                (if (showAbove) aboveY else belowY).coerceIn(marginPx, (availH - mh - marginPx).coerceAtLeast(marginPx))
            } else {
                belowY
            }

        val pivotX =
            if (mw > 0) {
                ((anchorBounds.center.x - menuX).toFloat() / mw).coerceIn(0.15f, 0.85f)
            } else if (isLtr) {
                1f
            } else {
                0f
            }
        val pivotY = if (showAbove) 1f else 0f

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(onDismissRequest) {
                        detectTapGestures { onDismissRequest() }
                    },
        ) {
            val scale = scaleAnim.value
            val alpha = if (mw > 0) alphaAnim.value else 0f
            val useMiuixGlassPanel = glassStyle == GlassStyle.Liquid && backdrop != null
            val tiltStroke =
                if (useMiuixGlassPanel) {
                    rememberGravityRotatedHighlightState(GlassEdgeStrokes.forTheme(isDark))
                } else {
                    null
                }
            val surfaceModifier =
                if (useMiuixGlassPanel) {
                    Modifier.glassPanel(
                        backdrop = backdrop,
                        shape = glassMenuShape,
                        style = GlassDefaults.style(isDark),
                        material = GlassMaterials.popupViewGlass(isDark),
                        stroke = { tiltStroke?.value },
                        shadow = GlassShadows.Regular,
                        shading = false,
                    )
                } else {
                    Modifier
                        .dropShadow(
                            shape = menuShape,
                            shadow = Shadow(
                                radius = 18.dp,
                                color = Color.Black,
                                alpha = if (isDark) 0.30f else 0.14f,
                            ),
                        ).barGlass(
                            style = glassStyle,
                            backdrop = backdrop,
                            shape = menuShape,
                            container = cs.surfaceContainerHigh,
                            strokeCornerRadius = FloatingGlassMenuRadius,
                        ).clip(menuShape)
                }
            Column(
                modifier = modifier
                    .offset { IntOffset(menuX, menuY) }
                    .onSizeChanged { menuSize = it }
                    .pointerInput(Unit) { detectTapGestures { } }
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(pivotX, pivotY)
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }.width(IntrinsicSize.Max)
                    .widthIn(min = 148.dp, max = 280.dp)
                    .then(surfaceModifier)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                content = content,
            )
        }
    }
}

@Composable
fun FloatingGlassMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val contentColor =
        when {
            !enabled -> cs.onSurface.copy(alpha = 0.38f)
            isDestructive -> cs.error
            else -> cs.onSurface
        }
    val iconColor =
        when {
            !enabled -> cs.onSurface.copy(alpha = 0.38f)
            isDestructive -> cs.error
            else -> cs.onSurfaceVariant
        }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .squircleClip(14.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides iconColor) {
                Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    leadingIcon()
                }
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)) {
                    text()
                }
            }
        }
        if (trailingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides iconColor) {
                Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    trailingIcon()
                }
            }
        }
    }
}

@Composable
fun FloatingGlassMenuDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
    )
}
