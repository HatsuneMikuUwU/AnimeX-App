package com.uwu.animex.ui.common

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import com.uwu.animex.ui.theme.resolveGlassStyle
import com.uwu.animex.ui.theme.topScrim
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.glass.glassPress

private val BarHeight = 56.dp

private val BarHorizontalPadding = 16.dp

private val BarTopPadding = 8.dp

private val FadeExtra = 16.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun stableStatusBarTopPadding(): Dp {
    val density = LocalDensity.current
    val view = LocalView.current
    val composePx = WindowInsets.statusBarsIgnoringVisibility.getTop(density)
    val resolvedPx =
        if (composePx > 0) {
            composePx
        } else {
            val rootPx =
                ViewCompat
                    .getRootWindowInsets(view)
                    ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())
                    ?.top ?: 0
            if (rootPx > 0) {
                rootPx
            } else {
                val res = view.resources
                val id = res.getIdentifier("status_bar_height", "dimen", "android")
                if (id > 0) res.getDimensionPixelSize(id) else 0
            }
        }
    var lastStablePx by remember { mutableIntStateOf(resolvedPx) }
    if (resolvedPx > 0 && resolvedPx != lastStablePx) {
        lastStablePx = resolvedPx
    }
    return with(density) { (if (resolvedPx > 0) resolvedPx else lastStablePx).toDp() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun stableNavBarBottomPadding(): Dp {
    val density = LocalDensity.current
    val view = LocalView.current
    val composePx = WindowInsets.navigationBarsIgnoringVisibility.getBottom(density)
    val resolvedPx =
        if (composePx > 0) {
            composePx
        } else {
            ViewCompat
                .getRootWindowInsets(view)
                ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
                ?.bottom ?: 0
        }
    var lastStablePx by remember { mutableIntStateOf(resolvedPx) }
    if (resolvedPx > 0 && resolvedPx != lastStablePx) {
        lastStablePx = resolvedPx
    }
    return with(density) { (if (resolvedPx > 0) resolvedPx else lastStablePx).toDp() }
}

@Composable
fun floatingTopBarSpace(): Dp = stableStatusBarTopPadding() + BarTopPadding + BarHeight

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingTopBar(
    backdrop: LayerBackdrop?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    trailingDescription: String = "",
    trailingTint: Color = Color.Unspecified,
    trailingEnabled: Boolean = true,
    onTrailingClick: () -> Unit = {},
    trailingButton: (@Composable () -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val brush = remember(cs.background) { topScrim(cs.background) }
    val container = cs.surfaceContainer
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)

    val statusBarTop = stableStatusBarTopPadding()
    val useProgressiveBlur = isProgressiveBlurActive(backdrop)
    Box(
        modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .then(
                    if (useProgressiveBlur) {
                        Modifier.progressiveBlurEffect(backdrop, ProgressiveBlur.Top)
                    } else {
                        Modifier.drawBehind {
                            drawRect(brush, size = Size(size.width, size.height + FadeExtra.toPx()))
                        }
                    },
                ),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = statusBarTop + BarTopPadding)
                .padding(horizontal = BarHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingGlassButton(
                contentDescription = AppStrings.get(R.string.str_back),
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = BarHeight,
            ) {
                Icon(SolarIcons.LineDuotone.ArrowLeft.imageVector, contentDescription = null, tint = cs.onSurface)
            }
            if (title != null) {
                Row(
                    Modifier
                        .weight(1f)
                        .height(BarHeight)
                        .barGlass(glassStyle, backdrop, CircleShape, container)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                        CompositionLocalProvider(LocalContentColor provides cs.onSurface) {
                            ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
                        }
                    }
                }
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (trailingIcon != null) {
                FloatingGlassButton(
                    contentDescription = trailingDescription,
                    onClick = hapticClick(block = onTrailingClick),
                    backdrop = backdrop,
                    size = BarHeight,
                    enabled = trailingEnabled,
                ) {
                    Icon(
                        trailingIcon,
                        contentDescription = null,
                        tint = if (trailingTint.isSpecified) trailingTint else cs.onSurface,
                    )
                }
            }
            if (trailingButton != null) {
                CompositionLocalProvider(
                    LocalContentColor provides cs.onSurface,
                    LocalBlurBackdrop provides backdrop,
                ) { trailingButton() }
            }
            if (actions != null) {
                Row(
                    Modifier
                        .height(BarHeight)
                        .animateContentSize(
                            animationSpec = tween(
                                durationMillis = AppMotion.AOIGRAM_TOOLBAR_MS,
                                easing = AppMotion.EaseOutQuint,
                            ),
                        ).barGlass(glassStyle, backdrop, CircleShape, container)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides cs.onSurface,
                        LocalBlurBackdrop provides backdrop,
                    ) { actions() }
                }
            }
        }
    }
}

@Composable
fun DetailActionButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .glassPress(interactionSource = interactionSource, enabled = enabled)
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
