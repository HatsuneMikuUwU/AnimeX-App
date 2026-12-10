package com.uwu.animex.ui.background

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Composable
fun AmbientGlowBackground(
    modifier: Modifier = Modifier,
    enableParallax: Boolean = true,
) {
    val cs = MaterialTheme.colorScheme
    val dark = isDarkTheme()
    val parallax = rememberParallaxState(enableParallax, LocalContext.current, sensitivity = 0.25f)

    Canvas(modifier.fillMaxSize()) {
        val tiltX = parallax.tiltX.value * size.width * 0.08f
        val tiltY = parallax.tiltY.value * size.height * 0.08f

        val primaryAlpha = if (dark) 0.36f else 0.22f
        val tertiaryAlpha = if (dark) 0.20f else 0.14f
        val surfaceTop = cs.surface.copy(alpha = 0.30f)

        // Base diagonal theme gradient matching AnymeX's lightweight ambient glow
        drawRect(
            brush =
                Brush.linearGradient(
                    colors = listOf(surfaceTop, cs.primary.copy(alpha = primaryAlpha)),
                    start = Offset(0f + tiltX, 0f + tiltY),
                    end = Offset(size.width + tiltX, size.height + tiltY),
                ),
        )

        // Soft upper-left primary glow bloom
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            cs.primary.copy(alpha = if (dark) 0.22f else 0.14f),
                            Color.Transparent,
                        ),
                    center = Offset(size.width * 0.18f + tiltX, size.height * 0.14f + tiltY),
                    radius = size.maxDimension * 0.65f,
                ),
        )

        // Subtle lower-right tertiary accent bloom
        drawRect(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            cs.tertiary.copy(alpha = tertiaryAlpha),
                            Color.Transparent,
                        ),
                    center = Offset(size.width * 0.85f - tiltX, size.height * 0.82f - tiltY),
                    radius = size.maxDimension * 0.58f,
                ),
        )
    }
}
