package com.uwu.animex.ui.player

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.PlayerPrefs
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

private const val CAPTURE_WIDTH = 32
private const val CAPTURE_HEIGHT = 18
private const val PIXEL_COUNT = CAPTURE_WIDTH * CAPTURE_HEIGHT
private const val BLUR_RADIUS = 5
private const val BLUR_PASSES = 3
private const val MIN_AVG_LUMA = 0.045f
private const val SMOOTH_TAU_SEC = 1.15f
private const val FRAME_STEP_NS = 33_000_000L
private const val AMBIENT_GLOW_ALPHA = 89f / 255f

@Immutable
internal class AmbientGlowFrame(
    val id: Long,
    val pixels: IntArray,
)

internal fun captureAmbientGlowFrame(
    textureView: TextureView,
    frameId: Long,
): AmbientGlowFrame? {
    if (!textureView.isAvailable || textureView.width <= 0 || textureView.height <= 0) return null
    val raw = runCatching { textureView.getBitmap(CAPTURE_WIDTH, CAPTURE_HEIGHT) }.getOrNull() ?: return null
    return try {
        val pixels = IntArray(PIXEL_COUNT)
        raw.getPixels(pixels, 0, CAPTURE_WIDTH, 0, 0, CAPTURE_WIDTH, CAPTURE_HEIGHT)

        if (!hasVisibleLuminance(pixels)) return null

        val scratch = IntArray(PIXEL_COUNT)
        repeat(BLUR_PASSES) {
            boxBlurHorizontal(pixels, scratch, CAPTURE_WIDTH, CAPTURE_HEIGHT, BLUR_RADIUS)
            boxBlurVertical(scratch, pixels, CAPTURE_WIDTH, CAPTURE_HEIGHT, BLUR_RADIUS)
        }

        AmbientGlowFrame(id = frameId, pixels = pixels)
    } finally {
        raw.recycle()
    }
}

private fun hasVisibleLuminance(pixels: IntArray): Boolean {
    var lumaSum = 0f
    for (px in pixels) {
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        lumaSum += (0.299f * r + 0.587f * g + 0.114f * b) / 255f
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

private fun buildImageBitmap(
    rBuf: FloatArray,
    gBuf: FloatArray,
    bBuf: FloatArray,
    outPixels: IntArray,
): ImageBitmap {
    for (i in 0 until PIXEL_COUNT) {
        val r = rBuf[i].toInt().coerceIn(0, 255)
        val g = gBuf[i].toInt().coerceIn(0, 255)
        val b = bBuf[i].toInt().coerceIn(0, 255)
        outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
    val bmp = Bitmap.createBitmap(CAPTURE_WIDTH, CAPTURE_HEIGHT, Bitmap.Config.ARGB_8888)
    bmp.setPixels(outPixels, 0, CAPTURE_WIDTH, 0, 0, CAPTURE_WIDTH, CAPTURE_HEIGHT)
    return bmp.asImageBitmap()
}

/**
 * Continuous exponential pixel smoother over the 32x18 blurred frame.
 * Never snaps or jumps when new 500ms samples arrive mid-transition (e.g. abrupt green -> red cuts),
 * gliding smoothly over ~2-3s from the exact current displayed colors to the new target colors
 * and idling at 0% CPU once converged.
 */
@Composable
private fun SmoothBlurredGlowFrame(
    frame: AmbientGlowFrame?,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val curR = remember { FloatArray(PIXEL_COUNT) }
    val curG = remember { FloatArray(PIXEL_COUNT) }
    val curB = remember { FloatArray(PIXEL_COUNT) }
    val outPixels = remember { IntArray(PIXEL_COUNT) }
    var initialized by remember { mutableStateOf(false) }
    var displayBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(frame?.id, reduceMotion) {
        val target = frame?.pixels
        if (target == null) {
            initialized = false
            return@LaunchedEffect
        }
        if (!initialized || reduceMotion) {
            for (i in 0 until PIXEL_COUNT) {
                val px = target[i]
                curR[i] = ((px shr 16) and 0xFF).toFloat()
                curG[i] = ((px shr 8) and 0xFF).toFloat()
                curB[i] = (px and 0xFF).toFloat()
            }
            initialized = true
            displayBitmap = buildImageBitmap(curR, curG, curB, outPixels)
            return@LaunchedEffect
        }

        var lastNanos = 0L
        while (true) {
            val nowNanos = withFrameNanos { it }
            if (lastNanos == 0L) {
                lastNanos = nowNanos
                continue
            }
            val elapsedNs = nowNanos - lastNanos
            if (elapsedNs < FRAME_STEP_NS) continue
            lastNanos = nowNanos

            val dtSec = (elapsedNs / 1_000_000_000f).coerceIn(0.016f, 0.12f)
            val step = 1f - exp(-dtSec / SMOOTH_TAU_SEC)
            var maxDiff = 0f

            for (i in 0 until PIXEL_COUNT) {
                val px = target[i]
                val tr = ((px shr 16) and 0xFF).toFloat()
                val tg = ((px shr 8) and 0xFF).toFloat()
                val tb = (px and 0xFF).toFloat()

                val dr = tr - curR[i]
                val dg = tg - curG[i]
                val db = tb - curB[i]

                curR[i] += dr * step
                curG[i] += dg * step
                curB[i] += db * step

                val diff = maxOf(abs(dr), maxOf(abs(dg), abs(db)))
                if (diff > maxDiff) maxDiff = diff
            }

            displayBitmap = buildImageBitmap(curR, curG, curB, outPixels)
            if (maxDiff < 0.8f) break
        }
    }

    val bmp = displayBitmap ?: return
    Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.28f
                    scaleY = -1.28f
                },
    )
}

/**
 * YouTube-style Cinematic Ambient Glow below the portrait player, aligned with YouTube's
 * 2-layer CinematicImageView controller:
 * - Layer 1 (blurred video frame): continuous liquid color smoothing (~2-3s settle, zero jump),
 *   bottom-clipped 1:1 with scrollY (`clipRect(0, 0, width, max(0, height - scrollY))`).
 * - Layer 2 (elliptical radial vignette scrim): translates upward 1:1 with `-scrollY`.
 * - Height scales proportionally to the 16:9 video bounds (`aspectRatio(16f / 9f)`).
 */
@Composable
internal fun PlayerAmbientGlowOverlay(
    frame: AmbientGlowFrame?,
    scrollOffsetPx: Float = 0f,
    visible: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    val bg = MaterialTheme.colorScheme.background
    val visibilityAlpha by animateFloatAsState(
        targetValue = if (visible && frame != null) AMBIENT_GLOW_ALPHA else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "ambientGlowVisibility",
    )

    if (visibilityAlpha <= 0.004f && frame == null) return

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .graphicsLayer {
                    val clampedScroll = scrollOffsetPx.coerceIn(0f, size.height)
                    val scrollRemaining = if (size.height >
                        0f
                    ) {
                        (1f - (clampedScroll / size.height)).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    alpha = visibilityAlpha * scrollRemaining
                    compositingStrategy = CompositingStrategy.Offscreen
                },
    ) {
        // Layer 1: Blurred video frame clipped from the bottom 1:1 with scrollY
        SmoothBlurredGlowFrame(
            frame = frame,
            reduceMotion = reduceMotion,
            modifier =
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val clipBottom = (size.height - scrollOffsetPx.coerceAtLeast(0f)).coerceAtLeast(0f)
                        if (clipBottom > 0.5f) {
                            clipRect(left = 0f, top = 0f, right = size.width, bottom = clipBottom) {
                                this@drawWithContent.drawContent()
                            }
                        }
                        // Elliptical radial alpha mask (CinematicImageView / sfn.smali)
                        val radius = maxOf(size.width * 0.92f, size.height * 1.04f)
                        val centerY = -size.height * 0.08f - scrollOffsetPx.coerceAtLeast(0f) * 0.65f
                        drawRect(
                            brush =
                                Brush.radialGradient(
                                    colorStops =
                                        arrayOf(
                                            0.00f to Color.White,
                                            0.34f to Color.White.copy(alpha = 0.80f),
                                            0.66f to Color.White.copy(alpha = 0.28f),
                                            1.00f to Color.Transparent,
                                        ),
                                    center = Offset(size.width * 0.5f, centerY),
                                    radius = radius,
                                ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
        )

        // Layer 2: Background dissolve scrim translating 1:1 upward with -scrollY (sgz.smali)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val clampedScroll = scrollOffsetPx.coerceIn(0f, size.height)
                    translationY = -clampedScroll
                }.background(
                    Brush.verticalGradient(
                        colorStops =
                            arrayOf(
                                0.00f to bg.copy(alpha = 0.04f),
                                0.42f to bg.copy(alpha = 0.26f),
                                0.78f to bg.copy(alpha = 0.76f),
                                1.00f to bg,
                            ),
                    ),
                ),
        )
    }
}

/**
 * YouTube-style Ambient Glow bleed above the portrait video behind the top status bar.
 */
@Composable
internal fun PlayerAmbientStatusBarBleed(
    frame: AmbientGlowFrame?,
    expandFrac: Float,
    modifier: Modifier = Modifier,
) {
    val reduceMotion by PlayerPrefs.reduceMotion.collectAsStateWithLifecycle()
    val expandAlpha = ((expandFrac - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val animatedAlpha by animateFloatAsState(
        targetValue = if (frame != null) AMBIENT_GLOW_ALPHA * expandAlpha else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420, easing = FastOutSlowInEasing),
        label = "ambientStatusBleedAlpha",
    )

    if (animatedAlpha <= 0.004f && frame == null) return

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = animatedAlpha
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0.00f to Color.White.copy(alpha = 0.45f),
                                        0.55f to Color.White.copy(alpha = 0.85f),
                                        1.00f to Color.White,
                                    ),
                            ),
                        blendMode = BlendMode.DstIn,
                    )
                },
    ) {
        SmoothBlurredGlowFrame(
            frame = frame,
            reduceMotion = reduceMotion,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent),
                    ),
                ),
        )
    }
}
