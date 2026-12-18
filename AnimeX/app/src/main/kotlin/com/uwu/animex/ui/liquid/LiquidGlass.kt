package com.uwu.animex.ui.liquid

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.ui.theme.glassStroke
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BackdropEffectScope
import top.yukonga.miuix.kmp.blur.BackdropPipeline
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurColors
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.blendColors
import top.yukonga.miuix.kmp.blur.blur
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.material.EdgeLightSource
import top.yukonga.miuix.kmp.material.EdgePeak
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.sensor.rememberDeviceTilt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal val IosIndicatorSpecular: EdgeStroke =
    EdgeStroke(
        width = 1.dp,
        bevel = 2.0.dp,
        color = Color.White.copy(alpha = 0.12f),
        primary =
            EdgeLightSource(
                x = 0.5f,
                y = -0.3f,
                z = -0.05f,
                color = Color.White,
                intensity = 1f,
            ),
        secondary =
            EdgeLightSource(
                x = 0.5f,
                y = 0.8f,
                z = -0.5f,
                color = Color.White,
                intensity = 0.4f,
            ),
        peak = EdgePeak.Dual,
    )

private const val LIGHT_REF_X = 0.5f

private const val LIGHT_REF_Y = 0.7f

private const val GRAVITY_DIR_THRESHOLD_SQ = 0.01f

@Composable
internal fun rememberGravityRotatedHighlightState(
    base: EdgeStroke,
    extraDegrees: Float = 0f,
    enabled: Boolean = true,
): State<EdgeStroke> {
    if (!enabled) {
        return remember(base) { mutableStateOf(base) }
    }
    val tiltState = rememberDeviceTilt()
    return remember(tiltState, base, extraDegrees) {
        val rad = extraDegrees * PI / 180.0
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        derivedStateOf {
            val tilt = tiltState.value
            val gx = tilt.gravityX
            val gy = tilt.gravityY
            val gMagSq = gx * gx + gy * gy
            val (lx0, ly0) =
                if (gMagSq > GRAVITY_DIR_THRESHOLD_SQ) {
                    val invMag = 1f / sqrt(gMagSq)
                    (gx * invMag) to (gy * invMag)
                } else {
                    0f to -1f
                }
            val rotatedPrimary =
                base.primary.copy(
                    x = LIGHT_REF_X + (c * lx0 - s * ly0),
                    y = LIGHT_REF_Y + (s * lx0 + c * ly0),
                )
            base.copy(primary = rotatedPrimary)
        }
    }
}

private data class LiquidGlassPipeline(
    override val shape: Shape,
    val blurRadius: Dp,
    val refractionHeight: Dp,
    val refractionAmount: Dp,
    val tintColors: BlurColors,
) : BackdropPipeline {
    override val requiresOffscreenCompositing: Boolean
        get() = false

    override fun configureEffects(scope: BackdropEffectScope) {
        with(scope) {
            vibrancy()
            val blurPx = blurRadius.toPx()
            blur(blurPx, blurPx)
            lens(
                refractionHeight = refractionHeight.toPx(),
                refractionAmount = refractionAmount.toPx(),
            )
            blendColors(tintColors)
        }
    }
}

@Composable
fun Modifier.liquidGlass(
    backdrop: Backdrop,
    shape: Shape,
    containerColor: Color,
    strokeCornerRadius: Dp = Dp.Infinity,
    drawShadow: Boolean = true,
): Modifier {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val tint = remember(containerColor) { containerColor.copy(alpha = 0.4f) }
    val blendEntries = remember(tint) { listOf(BlendColorEntry(color = tint)) }
    val tintColors = BlurDefaults.blurColors(blendColors = blendEntries)
    val pipeline =
        remember(shape, tintColors) {
            LiquidGlassPipeline(
                shape = shape,
                blurRadius = 4.dp,
                refractionHeight = 20.dp,
                refractionAmount = 20.dp,
                tintColors = tintColors,
            )
        }
    val shadow =
        remember(isDark) {
            Shadow(
                radius = 10.dp,
                color = Color.Black,
                alpha = if (isDark) 0.2f else 0.1f,
            )
        }
    return this
        .then(if (drawShadow) Modifier.dropShadow(shape = shape, shadow = shadow) else Modifier)
        .drawBackdrop(
            backdrop = backdrop,
            pipeline = pipeline,
        ).glassStroke(cornerRadius = strokeCornerRadius)
}
