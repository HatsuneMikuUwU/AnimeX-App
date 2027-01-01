package com.uwu.animex.ui.player

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.TextureView
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.AmbientGlowIntensity
import com.uwu.animex.data.local.PlayerPrefs
import kotlin.math.min

private const val CAPTURE_WIDTH = 48
private const val CAPTURE_HEIGHT = 27
private const val BLUR_RADIUS = 4
private const val BLUR_PASSES = 2
private const val MIN_AVG_LUMA = 0.05f
private const val SATURATION_BOOST = 1.28f
private const val MAX_SATURATION = 0.94f
private const val CROSSFADE_MS = 1_100

@Immutable
internal data class AmbientGlowFrame(
    val id: Long,
    val bitmap: ImageBitmap,
)

internal fun captureAmbientGlowFrame(
    textureView: TextureView,
    frameId: Long,
): AmbientGlowFrame? {
    if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) return null
    val raw = runCatching { textureView.getBitmap(CAPTURE_WIDTH, CAPTURE_HEIGHT) }.getOrNull() ?: return null
    return try {
        val pixels = IntArray(CAPTURE_WIDTH * CAPTURE_HEIGHT)
        raw.getPixels(pixels, 0, CAPTURE_WIDTH, 0, 0, CAPTURE_WIDTH, CAPTURE_HEIGHT)

        if (!enhanceAndCheckVisible(pixels)) return null

        val scratch = IntArray(pixels.size)
        repeat(BLUR_PASSES) {
            boxBlurHorizontal(pixels, scratch, CAPTURE_WIDTH, CAPTURE_HEIGHT, BLUR_RADIUS)
            boxBlurVertical(scratch, pixels, CAPTURE_WIDTH, CAPTURE_HEIGHT, BLUR_RADIUS)
        }

        val out = Bitmap.createBitmap(CAPTURE_WIDTH, CAPTURE_HEIGHT, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, CAPTURE_WIDTH, 0, 0, CAPTURE_WIDTH, CAPTURE_HEIGHT)
        AmbientGlowFrame(id = frameId, bitmap = out.asImageBitmap())
    } finally {
        raw.recycle()
    }
}

private fun enhanceAndCheckVisible(pixels: IntArray): Boolean {
    var lumaSum = 0f
    val hsv = FloatArray(3)
    for (i in pixels.indices) {
        val px = pixels[i]
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        AndroidColor.RGBToHSV(r, g, b, hsv)
        lumaSum += hsv[2]
        hsv[1] = (hsv[1] * SATURATION_BOOST).coerceIn(0f, MAX_SATURATION)
        hsv[2] = (hsv[2] * 1.06f).coerceIn(0f, 0.96f)
        pixels[i] = AndroidColor.HSVToColor(hsv)
    }
    return (lumaSum / pixels.size) >= MIN_AVG_LUMA
}

private fun boxBlurHorizontal(
    src: IntArray,
    dst: IntArray,
    w: Int,
    h: Int,
    radius: Int,
) {
    val span = radius * 2 + 1
    for (y in 0 until h) {
        val row = y * w
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (dx in -radius..radius) {
            val px = src[row + dx.coerceIn(0, w - 1)]
            rSum += (px shr 16) and 0xFF
            gSum += (px shr 8) and 0xFF
            bSum += px and 0xFF
        }
        for (x in 0 until w) {
            dst[row + x] = (0xFF shl 24) or ((rSum / span) shl 16) or ((gSum / span) shl 8) or (bSum / span)
            val oldPx = src[row + (x - radius).coerceIn(0, w - 1)]
            val newPx = src[row + min(x + radius + 1, w - 1)]
            rSum += ((newPx shr 16) and 0xFF) - ((oldPx shr 16) and 0xFF)
            gSum += ((newPx shr 8) and 0xFF) - ((oldPx shr 8) and 0xFF)
            bSum += (newPx and 0xFF) - (oldPx and 0xFF)
        }
    }
}

private fun boxBlurVertical(
    src: IntArray,
    dst: IntArray,
    w: Int,
    h: Int,
    radius: Int,
) {
    val span = radius * 2 + 1
    for (x in 0 until w) {
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (dy in -radius..radius) {
            val px = src[dy.coerceIn(0, h - 1) * w + x]
            rSum += (px shr 16) and 0xFF
            gSum += (px shr 8) and 0xFF
            bSum += px and 0xFF
        }
        for (y in 0 until h) {
            dst[y * w + x] = (0xFF shl 24) or ((rSum / span) shl 16) or ((gSum / span) shl 8) or (bSum / span)
            val oldPx = src[(y - radius).coerceIn(0, h - 1) * w + x]
            val newPx = src[min(y + radius + 1, h - 1) * w + x]
            rSum += ((newPx shr 16) and 0xFF) - ((oldPx shr 16) and 0xFF)
            gSum += ((newPx shr 8) and 0xFF) - ((oldPx shr 8) and 0xFF)
            bSum += (newPx and 0xFF) - (oldPx and 0xFF)
        }
    }
}

/**
 * YouTube-style Cinematic Ambient Glow that bleeds the blurred live video frame
 * seamlessly below the portrait player into PlayerWatchPage.
 */
@Composable
internal fun PlayerAmbientGlowOverlay(
    frame: AmbientGlowFrame?,
    intensity: AmbientGlowIntensity,
    modifier: Modifier = Modifier,
    glowHeight: Dp = 260.dp,
) {
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    val bg = MaterialTheme.colorScheme.background
    val targetAlpha = if (frame != null) intensity.alpha else 0f
    val glowAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "ambientGlowAlpha",
    )

    if (glowAlpha <= 0.005f && frame == null) return

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(glowHeight)
                .graphicsLayer {
                    alpha = glowAlpha
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    // Smooth YouTube-style vertical & side vignette dissolve into background
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0.00f to Color.White,
                                        0.28f to Color.White.copy(alpha = 0.72f),
                                        0.62f to Color.White.copy(alpha = 0.24f),
                                        1.00f to Color.Transparent,
                                    ),
                            ),
                        blendMode = BlendMode.DstIn,
                    )
                },
    ) {
        Crossfade(
            targetState = frame,
            animationSpec = tween(durationMillis = if (reduceMotion) 0 else CROSSFADE_MS, easing = FastOutSlowInEasing),
            label = "ambientGlowFrameCrossfade",
        ) { current ->
            if (current != null) {
                Image(
                    bitmap = current.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // Mirror vertically so the bottom edge of the video aligns seamlessly at y = 0
                                scaleY = -1.25f
                                scaleX = 1.25f
                            },
                )
            }
        }
        // Subtle readability scrim matching the active surface theme
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops =
                            arrayOf(
                                0.0f to Color.Transparent,
                                0.75f to bg.copy(alpha = 0.45f),
                                1.0f to bg,
                            ),
                    ),
                ),
        )
    }
}

/**
 * Subtle top status-bar bleed mirroring the top edge of the blurred video frame (YouTube style).
 */
@Composable
internal fun PlayerAmbientStatusBarBleed(
    frame: AmbientGlowFrame?,
    intensity: AmbientGlowIntensity,
    expandFrac: Float,
    modifier: Modifier = Modifier,
) {
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    val targetAlpha = if (frame != null) (intensity.alpha * 0.75f * expandFrac).coerceIn(0f, 0.55f) else 0f
    val glowAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 500, easing = FastOutSlowInEasing),
        label = "ambientStatusAlpha",
    )

    Box(modifier.background(Color.Black.copy(alpha = expandFrac))) {
        if (glowAlpha > 0.005f) {
            Crossfade(
                targetState = frame,
                animationSpec =
                    tween(
                        durationMillis = if (reduceMotion) 0 else CROSSFADE_MS,
                        easing = FastOutSlowInEasing,
                    ),
                label = "ambientStatusCrossfade",
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = glowAlpha },
            ) { current ->
                if (current != null) {
                    Image(
                        bitmap = current.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.25f
                                    scaleY = -1.25f
                                },
                    )
                }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.55f),
                            1.0f to Color.Transparent,
                        ),
                    ),
            )
        }
    }
}
