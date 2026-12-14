package com.uwu.animex.ui.tv

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private val HeartPalette =
    listOf(
        Color(0xFFFF4D6D),
        Color(0xFFFF758F),
        Color(0xFFFF5E7E),
        Color(0xFFFF8FA3),
        Color(0xFFFF3366),
        Color(0xFFFFB3C1),
    )

internal data class FloatingHeart(
    val bornNanos: Long,
    val durationNanos: Long,
    val startXFraction: Float,
    val swayAmplitudeDp: Float,
    val swayCycles: Float,
    val swayPhase: Float,
    val sizeDp: Float,
    val color: Color,
    val rotationDeg: Float,
)

class NobarReactionState {
    internal val hearts = ArrayList<FloatingHeart>(48)

    fun burst(count: Int) {
        val clamped = count.coerceIn(1, 16)
        val now = System.nanoTime()
        repeat(clamped) { index ->
            if (hearts.size >= 60) hearts.removeAt(0)
            val staggerNs = index * 70_000_000L
            hearts.add(
                FloatingHeart(
                    bornNanos = now + staggerNs,
                    durationNanos = (1_800_000_000L + Random.nextLong(900_000_000L)),
                    startXFraction = 0.78f + Random.nextFloat() * 0.16f,
                    swayAmplitudeDp = 12f + Random.nextFloat() * 18f,
                    swayCycles = 1.1f + Random.nextFloat() * 1.1f,
                    swayPhase = Random.nextFloat() * (2f * PI.toFloat()),
                    sizeDp = 18f + Random.nextFloat() * 12f,
                    color = HeartPalette[Random.nextInt(HeartPalette.size)],
                    rotationDeg = -14f + Random.nextFloat() * 28f,
                ),
            )
        }
    }
}

@Composable
fun rememberNobarReactionState(): NobarReactionState = remember { NobarReactionState() }

@Composable
fun NobarReactionOverlay(
    state: NobarReactionState,
    modifier: Modifier = Modifier,
) {
    var frameNanos by remember { mutableLongStateOf(0L) }
    val heartPath = remember { Path() }

    LaunchedEffect(state) {
        while (isActive) {
            withFrameNanos { now ->
                if (state.hearts.isNotEmpty()) {
                    val iter = state.hearts.iterator()
                    while (iter.hasNext()) {
                        val h = iter.next()
                        if (now - h.bornNanos >= h.durationNanos) iter.remove()
                    }
                    frameNanos = now
                }
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameNanos so Canvas redraws only when hearts are active
        val now = frameNanos
        if (now == 0L || state.hearts.isEmpty()) return@Canvas

        val w = size.width
        val h = size.height
        val densityPx = density

        for (i in 0 until state.hearts.size) {
            val item = state.hearts[i]
            val elapsed = now - item.bornNanos
            if (elapsed < 0L || elapsed >= item.durationNanos) continue

            val t = elapsed.toFloat() / item.durationNanos.toFloat()
            val alpha =
                when {
                    t < 0.12f -> t / 0.12f
                    t > 0.72f -> ((1f - t) / 0.28f).coerceIn(0f, 1f)
                    else -> 1f
                }
            val scale =
                when {
                    t < 0.16f -> 0.45f + (t / 0.16f) * 0.65f
                    t < 0.30f -> 1.1f - ((t - 0.16f) / 0.14f) * 0.1f
                    else -> 1f - (t - 0.30f) * 0.18f
                }

            val swayPx =
                sin(t * item.swayCycles * 2f * PI.toFloat() + item.swayPhase) *
                    item.swayAmplitudeDp * densityPx
            val x = (w * item.startXFraction + swayPx).coerceIn(16f * densityPx, w - 16f * densityPx)
            val y = h * (0.90f - t * 0.74f)
            val radius = item.sizeDp * densityPx * scale

            drawHeart(
                path = heartPath,
                cx = x,
                cy = y,
                size = radius,
                rotationDeg = item.rotationDeg * (1f - t * 0.4f),
                color = item.color.copy(alpha = alpha * 0.92f),
            )
        }
    }
}

private fun DrawScope.drawHeart(
    path: Path,
    cx: Float,
    cy: Float,
    size: Float,
    rotationDeg: Float,
    color: Color,
) {
    val half = size * 0.5f
    path.reset()
    path.moveTo(0f, half * 0.72f)
    path.cubicTo(
        -half * 1.05f,
        half * 0.10f,
        -half * 0.95f,
        -half * 0.78f,
        0f,
        -half * 0.28f,
    )
    path.cubicTo(
        half * 0.95f,
        -half * 0.78f,
        half * 1.05f,
        half * 0.10f,
        0f,
        half * 0.72f,
    )
    path.close()

    withTransform({
        translate(left = cx, top = cy)
        rotate(degrees = rotationDeg, pivot = androidx.compose.ui.geometry.Offset.Zero)
    }) {
        drawPath(path = path, color = color)
    }
}
