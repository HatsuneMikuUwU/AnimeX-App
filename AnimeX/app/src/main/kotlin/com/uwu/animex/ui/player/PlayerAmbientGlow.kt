package com.uwu.animex.ui.player

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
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
import kotlin.math.min

private const val CAPTURE_WIDTH = 32
private const val CAPTURE_HEIGHT = 18
private const val BLUR_RADIUS = 5
private const val BLUR_PASSES = 3
private const val MIN_AVG_LUMA = 0.045f
private const val SATURATION_BOOST = 1.0f
private const val MAX_SATURATION = 1.0f
private const val CROSSFADE_MS = 500
private const val AMBIENT_GLOW_ALPHA = 89f / 255f
private const val STATUS_BLEED_ALPHA = 89f / 255f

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
        hsv[2] = hsv[2].coerceIn(0f, 1f)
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

@Composable
private fun DualBufferBlurredFrame(
    frame: AmbientGlowFrame?,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    var prevFrame by remember { mutableStateOf<AmbientGlowFrame?>(null) }
    var currFrame by remember { mutableStateOf<AmbientGlowFrame?>(null) }
    val blend = remember { Animatable(1f) }

    LaunchedEffect(frame?.id, reduceMotion) {
        if (frame == null) {
            prevFrame = currFrame
            currFrame = null
            if (reduceMotion) {
                blend.snapTo(1f)
            } else {
                blend.snapTo(0f)
                blend.animateTo(1f, tween(durationMillis = CROSSFADE_MS, easing = LinearEasing))
            }
            prevFrame = null
        } else if (frame.id != currFrame?.id) {
            prevFrame = currFrame
            currFrame = frame
            if (reduceMotion || prevFrame == null) {
                blend.snapTo(1f)
            } else {
                blend.snapTo(0f)
                blend.animateTo(1f, tween(durationMillis = CROSSFADE_MS, easing = LinearEasing))
            }
            prevFrame = null
        }
    }

    val p = blend.value
    Box(modifier) {
        val old = prevFrame
        val cur = currFrame
        // Exact LayerDrawable crossfade (Lagxl in apce.smali):
        // Keep old frame at full alpha=1f while cur fades 0f->1f on top so total opacity never dips to 0.75 at p=0.5.
        if (old != null && p < 0.999f) {
            Image(
                bitmap = old.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = if (cur != null) 1f else (1f - p)
                            scaleX = 1.28f
                            scaleY = -1.28f
                        },
            )
        }
        if (cur != null && p > 0.001f) {
            Image(
                bitmap = cur.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = p
                            scaleX = 1.28f
                            scaleY = -1.28f
                        },
            )
        }
    }
}

/**
 * YouTube-style Cinematic Ambient Glow below the portrait player, aligned with YouTube's
 * 2-layer CinematicImageView controller:
 * - Layer 1 (blurred video frame): 500ms dual-buffer crossfade (0x1f4 in YouTube asaj/apce), bottom-clipped 1:1 with scrollY
 *   (`clipRect(0, 0, width, max(0, height - scrollY))`, matching `sgz.smali` `setClipBounds`).
 * - Layer 2 (elliptical radial vignette scrim): translates upward 1:1 with `-scrollY`
 *   (matching `sgz.smali` `setTranslationY(-scrollY)` & `sfn.smali` elliptical radial scale).
 * - Fades container alpha smoothly when comments/description panels are open.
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
                    val scrollRemaining = if (size.height > 0f) (1f - (clampedScroll / size.height)).coerceIn(0f, 1f) else 1f
                    alpha = visibilityAlpha * scrollRemaining
                    compositingStrategy = CompositingStrategy.Offscreen
                },
    ) {
        // Layer 1: Blurred video frame clipped from the bottom 1:1 with scrollY
        DualBufferBlurredFrame(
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
        targetValue = if (frame != null) STATUS_BLEED_ALPHA * expandAlpha else 0f,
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
        DualBufferBlurredFrame(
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
