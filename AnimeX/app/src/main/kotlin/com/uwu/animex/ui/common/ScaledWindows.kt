package com.uwu.animex.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.theme.UiScaled
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

val LocalSheetBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalSheetBaseColorScheme = staticCompositionLocalOf<ColorScheme?> { null }
val LocalSheetHeaderPadding = staticCompositionLocalOf { PaddingValues(0.dp) }

@Composable
internal fun rememberAppGlassMaterial(
    cs: ColorScheme,
    isDark: Boolean,
): GlassMaterial =
    remember(cs.background, isDark) {
        GlassMaterial(
            blurRadius = 36.dp,
            first =
                GlassColorLayer(
                    color = cs.background.copy(alpha = if (isDark) 0.50f else 0.46f),
                    mode = GlassColorBlendMode.SrcOver,
                ),
        )
    }

internal fun appGlassEdgeStroke(isDark: Boolean): EdgeStroke =
    GlassEdgeStrokes.forTheme(
        isDark = isDark,
        light = GlassEdgeStrokes.BigLight,
        dark = GlassEdgeStrokes.BigDark,
    )

@Composable
internal fun rememberAppGlassColorScheme(
    cs: ColorScheme,
    glassActive: Boolean,
    isDark: Boolean,
): ColorScheme =
    remember(cs, glassActive, isDark) {
        if (!glassActive) {
            cs
        } else if (isDark) {
            fun liftCard(
                c: Color,
                frac: Float,
                alpha: Float,
            ) = lerp(c, cs.onSurface, frac).copy(alpha = alpha)

            cs.copy(
                surfaceContainerLowest = liftCard(cs.surfaceContainerLowest, 0.16f, 0.48f),
                surfaceContainerLow = liftCard(cs.surfaceContainerLow, 0.18f, 0.50f),
                surfaceContainer = liftCard(cs.surfaceContainer, 0.20f, 0.52f),
                surfaceContainerHigh = liftCard(cs.surfaceContainerHigh, 0.24f, 0.58f),
                surfaceContainerHighest = liftCard(cs.surfaceContainerHighest, 0.28f, 0.62f),
                surfaceVariant = liftCard(cs.surfaceVariant, 0.20f, 0.52f),
                primaryContainer = liftCard(cs.primaryContainer, 0.14f, 0.68f),
                secondaryContainer = liftCard(cs.secondaryContainer, 0.16f, 0.68f),
                tertiaryContainer = liftCard(cs.tertiaryContainer, 0.14f, 0.68f),
                errorContainer = liftCard(cs.errorContainer, 0.12f, 0.68f),
            )
        } else {
            val cardAlpha = 0.54f
            val highAlpha = 0.64f
            val buttonAlpha = 0.68f
            cs.copy(
                surfaceContainerLowest = cs.surfaceContainerLowest.copy(alpha = cardAlpha),
                surfaceContainerLow = cs.surfaceContainerLow.copy(alpha = cardAlpha),
                surfaceContainer = cs.surfaceContainer.copy(alpha = cardAlpha),
                surfaceContainerHigh = cs.surfaceContainerHigh.copy(alpha = highAlpha),
                surfaceContainerHighest = cs.surfaceContainerHighest.copy(alpha = highAlpha),
                surfaceVariant = cs.surfaceVariant.copy(alpha = cardAlpha),
                primaryContainer = cs.primaryContainer.copy(alpha = buttonAlpha),
                secondaryContainer = cs.secondaryContainer.copy(alpha = buttonAlpha),
                tertiaryContainer = cs.tertiaryContainer.copy(alpha = buttonAlpha),
                errorContainer = cs.errorContainer.copy(alpha = buttonAlpha),
            )
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    showCloseButton: Boolean = true,
    onConfirm: (() -> Unit)? = null,
    confirmEnabled: Boolean = true,
    startAction: (@Composable () -> Unit)? = null,
    endAction: (@Composable () -> Unit)? = null,
    progressiveBlur: Boolean = true,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    content: @Composable ColumnScope.() -> Unit,
) {
    val _ = sheetState
    val backdrop = LocalSheetBackdrop.current
    val cs = LocalSheetBaseColorScheme.current ?: MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val glassActive = backdrop != null && isRuntimeShaderSupported()
    val material = rememberAppGlassMaterial(cs, isDark)
    val stroke = appGlassEdgeStroke(isDark)
    val sheetColorScheme = rememberAppGlassColorScheme(cs, glassActive, isDark)
    var visible by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    val latestOnConfirm by rememberUpdatedState(onConfirm)
    val latestConfirmEnabled by rememberUpdatedState(confirmEnabled)
    LaunchedEffect(Unit) { visible = true }

    var bodyCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val sheetSceneBackdrop =
        if (glassActive && backdrop != null) {
            rememberLayerBackdrop(
                onDrawUnderlay = {
                    val coords = bodyCoordinates?.takeIf { it.isAttached }
                    with(backdrop) {
                        drawBackdrop(this@rememberLayerBackdrop, coords)
                    }
                    drawRect(cs.background.copy(alpha = if (isDark) 0.50f else 0.46f))
                },
            )
        } else {
            null
        }

    val resolvedStartAction: (@Composable () -> Unit)? =
        startAction
            ?: if (showCloseButton) {
                {
                    FloatingGlassButton(
                        contentDescription = AppStrings.get(R.string.action_cancel),
                        onClick = hapticClick { visible = false },
                        backdrop = sheetSceneBackdrop,
                        size = 44.dp,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            tint = cs.onSurface,
                        )
                    }
                }
            } else {
                null
            }

    val resolvedEndAction: (@Composable () -> Unit)? =
        endAction
            ?: if (onConfirm != null) {
                {
                    FloatingGlassButton(
                        contentDescription = AppStrings.get(R.string.str_save),
                        onClick =
                            hapticClick {
                                if (latestConfirmEnabled) latestOnConfirm?.invoke()
                            },
                        backdrop = sheetSceneBackdrop,
                        size = 44.dp,
                        modifier = Modifier.alpha(if (confirmEnabled) 1f else 0.38f),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = null,
                            tint = cs.onSurface,
                        )
                    }
                }
            } else {
                null
            }

    val hasHeader = title != null || resolvedStartAction != null || resolvedEndAction != null

    GlassBottomSheet(
        onDismissRequest = { visible = false },
        show = visible,
        backdrop = backdrop,
        modifier = modifier,
        progressiveBlur = false,
        insideMargin = DpSize(0.dp, 0.dp),
        dragHandleColor = cs.onSurfaceVariant.copy(alpha = 0.35f),
        material = material,
        stroke = stroke,
        containerColor = cs.background,
        onDismissFinished = { latestOnDismiss() },
    ) { _ ->
        val hostDensity = LocalDensity.current
        val defaultHeaderPx = with(hostDensity) { 64.dp.roundToPx() }
        var headerHeightPx by remember { mutableIntStateOf(if (hasHeader) defaultHeaderPx else 0) }
        var scrollOffsetPx by remember { mutableFloatStateOf(0f) }
        val scrollTracker =
            remember {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (consumed.y != 0f) {
                            scrollOffsetPx = (scrollOffsetPx - consumed.y).coerceAtLeast(0f)
                        }
                        return Offset.Zero
                    }
                }
            }
        val isContentScrolled = scrollOffsetPx > 1f
        val bandAlpha by animateFloatAsState(
            targetValue = if (isContentScrolled) 1f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "sheetHeaderBandAlpha",
        )
        val bandActive = bandAlpha > 0.005f
        val useProgressiveBlur = progressiveBlur && isProgressiveBlurActive(sheetSceneBackdrop)
        val blurScrimBrush =
            remember(cs.background) {
                Brush.verticalGradient(
                    0f to cs.background.copy(alpha = 0.45f),
                    0.45f to cs.background.copy(alpha = 0.28f),
                    0.8f to cs.background.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                )
            }
        val fallbackScrimBrush =
            remember(cs.background) {
                Brush.verticalGradient(
                    0f to cs.background,
                    0.58f to cs.background,
                    0.78f to cs.background.copy(alpha = 0.85f),
                    1f to Color.Transparent,
                )
            }

        MaterialTheme(colorScheme = sheetColorScheme) {
            CompositionLocalProvider(
                LocalSheetBaseColorScheme provides cs,
                LocalContentColor provides cs.onSurface,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .nestedScroll(scrollTracker),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (sheetSceneBackdrop != null) {
                                    Modifier
                                        .onGloballyPositioned { bodyCoordinates = it }
                                        .layerBackdrop(sheetSceneBackdrop)
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        val scope = this
                        UiScaled {
                            val scaledDensity = LocalDensity.current
                            val scaledHeaderPadding =
                                remember(headerHeightPx, hasHeader, scaledDensity.density) {
                                    if (!hasHeader || headerHeightPx <= 0) {
                                        PaddingValues(0.dp)
                                    } else {
                                        PaddingValues(top = with(scaledDensity) { headerHeightPx.toDp() })
                                    }
                                }
                            CompositionLocalProvider(
                                LocalSheetHeaderPadding provides scaledHeaderPadding,
                            ) {
                                scope.content()
                            }
                        }
                    }

                    if (hasHeader) {
                        val bandHeight = with(hostDensity) { headerHeightPx.toDp() } + 20.dp
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .height(bandHeight)
                                .graphicsLayer { alpha = bandAlpha }
                                .then(
                                    if (useProgressiveBlur) {
                                        Modifier
                                            .progressiveBlurEffect(
                                                backdrop = sheetSceneBackdrop,
                                                gradient = ProgressiveBlur.Top,
                                                enabled = bandActive,
                                            )
                                            .drawBehind {
                                                if (bandActive) drawRect(brush = blurScrimBrush)
                                            }
                                    } else {
                                        Modifier.drawBehind {
                                            if (bandActive) drawRect(brush = fallbackScrimBrush)
                                        }
                                    },
                                ),
                        )

                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .onSizeChanged { headerHeightPx = it.height }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            if (resolvedStartAction != null) {
                                Box(Modifier.align(Alignment.CenterStart)) {
                                    resolvedStartAction()
                                }
                            }
                            if (title != null) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier
                                            .align(Alignment.Center)
                                            .padding(horizontal = 56.dp),
                                )
                            }
                            if (resolvedEndAction != null) {
                                Box(Modifier.align(Alignment.CenterEnd)) {
                                    resolvedEndAction()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    FloatingGlassMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        val scope = this
        UiScaled { scope.content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    shape: Shape,
    content: @Composable ColumnScope.() -> Unit,
) {
    val _ = shape
    val _ = modifier
    val backdrop = LocalSheetBackdrop.current
    val cs = LocalSheetBaseColorScheme.current ?: MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val glassActive = backdrop != null && isRuntimeShaderSupported()
    val material = rememberAppGlassMaterial(cs, isDark)
    val stroke = appGlassEdgeStroke(isDark)
    val dialogColorScheme = rememberAppGlassColorScheme(cs, glassActive, isDark)
    val pickerColorScheme =
        remember(dialogColorScheme, glassActive) {
            if (glassActive) {
                dialogColorScheme.copy(surfaceContainerHigh = Color.Transparent)
            } else {
                dialogColorScheme
            }
        }
    var visible by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    LaunchedEffect(Unit) { visible = true }

    GlassDialog(
        onDismissRequest = { visible = false },
        show = visible,
        backdrop = backdrop,
        modifier = Modifier.widthIn(max = 560.dp),
        largeScreen = true,
        cornerRadius = 28.dp,
        outsideMargin = DpSize(24.dp, 24.dp),
        insideMargin = DpSize(0.dp, 12.dp),
        material = material,
        stroke = stroke,
        containerColor = cs.background,
        onDismissFinished = { latestOnDismiss() },
    ) {
        MaterialTheme(colorScheme = dialogColorScheme) {
            CompositionLocalProvider(
                LocalSheetBaseColorScheme provides cs,
                LocalContentColor provides cs.onSurface,
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        UiScaled {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val currentDensity = LocalDensity.current
                                val minPickerWidth = 360.dp
                                val fitDensity =
                                    if (maxWidth > 0.dp && maxWidth < minPickerWidth) {
                                        val scale = maxWidth / minPickerWidth
                                        Density(
                                            density = currentDensity.density * scale,
                                            fontScale = currentDensity.fontScale,
                                        )
                                    } else {
                                        currentDensity
                                    }
                                CompositionLocalProvider(LocalDensity provides fitDensity) {
                                    MaterialTheme(colorScheme = pickerColorScheme) {
                                        Column(Modifier.fillMaxWidth()) {
                                            content()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissButton != null) {
                            UiScaled { dismissButton() }
                        }
                        UiScaled { confirmButton() }
                    }
                }
            }
        }
    }
}

internal fun scaledSlot(slot: @Composable () -> Unit): @Composable () -> Unit = { UiScaled { slot() } }
