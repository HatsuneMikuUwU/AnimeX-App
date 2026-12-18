package com.uwu.animex.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.BarEffect
import com.uwu.animex.ui.liquid.liquidGlass
import com.uwu.animex.ui.navigation.LocalPageActive
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

@Composable
fun rememberBlurBackdrop(
    enabled: Boolean = true,
    background: Color = MaterialTheme.colorScheme.background,
    onDrawUnderlay: (DrawScope.() -> Unit)? = null,
): LayerBackdrop? {
    val blurSetting by Appearance.settings.collectAsStateWithLifecycle()
    val pageActive = LocalPageActive.current
    if (!enabled || !pageActive || !blurSetting.blur || !isRuntimeShaderSupported()) {
        return null
    }
    return rememberLayerBackdrop(
        backgroundColor = background,
        onDrawUnderlay = onDrawUnderlay,
    )
}

@Composable
fun Modifier.blurEffect(
    backdrop: LayerBackdrop?,
    enabled: Boolean = true,
    blurRadius: Float = 25f,
    shape: Shape = RectangleShape,
    blendColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    blendAlpha: Float = 0.8f,
): Modifier {
    if (!enabled || backdrop == null) return this
    val blend = blendColor.copy(alpha = blendAlpha)
    val blendEntries = remember(blend) { listOf(BlendColorEntry(color = blend)) }
    val colors = BlurDefaults.blurColors(blendColors = blendEntries)
    return this.then(
        Modifier.textureBlur(
            backdrop = backdrop,
            shape = shape,
            blurRadius = blurRadius,
            colors = colors,
        ),
    )
}

enum class GlassStyle { Flat, Blur, Liquid }

@Composable
fun resolveGlassStyle(
    backdrop: LayerBackdrop?,
    effect: BarEffect,
): GlassStyle =
    when {
        backdrop == null -> GlassStyle.Flat
        effect == BarEffect.LIQUID_GLASS && isRuntimeShaderSupported() -> GlassStyle.Liquid
        else -> GlassStyle.Blur
    }

@Composable
fun Modifier.barGlass(
    style: GlassStyle,
    backdrop: LayerBackdrop?,
    shape: Shape,
    container: Color,
    drawFlatBackground: Boolean = true,
    strokeCornerRadius: Dp = Dp.Infinity,
): Modifier =
    when (style) {
        GlassStyle.Liquid -> if (backdrop != null) liquidGlass(backdrop, shape, container, strokeCornerRadius) else this
        GlassStyle.Blur -> blurEffect(
            backdrop,
            shape = shape,
            blendColor = container,
        ).glassStroke(cornerRadius = strokeCornerRadius)
        GlassStyle.Flat -> (
            if (drawFlatBackground) {
                background(
                    container,
                    shape,
                )
            } else {
                this
            }
        ).glassStroke(cornerRadius = strokeCornerRadius)
    }

@Composable
fun isProgressiveBlurActive(backdrop: LayerBackdrop?): Boolean {
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    return backdrop != null &&
        settings.blur &&
        settings.progressiveBlur &&
        settings.progressiveBlurRadius > 0 &&
        isRuntimeShaderSupported()
}

@Composable
fun Modifier.progressiveBlurEffect(
    backdrop: LayerBackdrop?,
    gradient: ProgressiveBlur,
    enabled: Boolean = true,
    blurRadiusDp: Float? = null,
): Modifier {
    val settings by Appearance.settings.collectAsStateWithLifecycle()
    val radius = blurRadiusDp ?: settings.progressiveBlurRadius.toFloat()
    if (
        !enabled ||
        !settings.blur ||
        !settings.progressiveBlur ||
        backdrop == null ||
        radius <= 0f ||
        !isRuntimeShaderSupported()
    ) {
        return this
    }
    return this.then(
        Modifier.progressiveTextureBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            blurRadius = radius,
            gradient = gradient,
        ),
    )
}
