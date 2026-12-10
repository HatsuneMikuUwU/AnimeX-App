package com.uwu.animex.ui.background

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings

enum class BackgroundType(
    private val labelProvider: () -> String,
    private val descriptionProvider: () -> String,
) {
    NONE({ AppStrings.get(R.string.str_off) }, { AppStrings.get(R.string.str_plain_background_without_animation) }),
    AMBIENT_GLOW(
        { AppStrings.get(R.string.str_bg_ambient_glow) },
        { AppStrings.get(R.string.str_bg_ambient_glow_desc) },
    ),
    CUSTOM_BLUR(
        { AppStrings.get(R.string.str_bg_custom_blur) },
        { AppStrings.get(R.string.str_bg_custom_blur_desc) },
    ),
    CIRCLES({ AppStrings.get(R.string.str_circles) }, { AppStrings.get(R.string.str_soft_circles_floating_gently) }),
    RINGS(
        { AppStrings.get(R.string.str_ripples) },
        { AppStrings.get(R.string.str_concentric_rings_rippling_like_water) },
    ),
    MESH({ "Mesh" }, { AppStrings.get(R.string.str_waving_3d_low_poly_mesh) }),
    SPACE({ AppStrings.get(R.string.str_space) }, { AppStrings.get(R.string.str_stars_flying_toward_you) }),
    SHAPES({ AppStrings.get(R.string.str_3d_shapes) }, { AppStrings.get(R.string.str_floating_rotating_3d_shapes) }),
    SNOW({ AppStrings.get(R.string.str_snow) }, { AppStrings.get(R.string.str_snowflakes_drifting_in_the_wind) }),
    GRID({ "Grid" }, { AppStrings.get(R.string.str_dots_breathing_in_a_wave) }),
    PARTICLES({
        AppStrings.get(R.string.str_bg_particles)
    }, { AppStrings.get(R.string.str_drifting_dots_connected_by_lines) }),
    LAVA({ "Lava" }, { AppStrings.get(R.string.str_lava_blobs_rising_falling_and_merging) }),
    HALLOWEEN({ "Halloween" }, { AppStrings.get(R.string.str_flying_bats_and_glowing_pumpkins_under) }),
    FIREWORKS({
        AppStrings.get(R.string.str_bg_fireworks)
    }, { AppStrings.get(R.string.str_rockets_launching_and_bursting_into_colorful) }),
    RANDOM({
        AppStrings.get(R.string.str_random)
    }, { AppStrings.get(R.string.str_background_changes_automatically_on_schedule) }),
    ;

    val label: String
        get() = labelProvider()

    val description: String
        get() = descriptionProvider()

    companion object {
        val SEASONAL: Set<BackgroundType> = setOf(HALLOWEEN, FIREWORKS)

        val RANDOMIZABLE: List<BackgroundType> =
            entries.filter { it != NONE && it != RANDOM && it != CUSTOM_BLUR && it !in SEASONAL }
    }
}

val LocalAnimatedBackgroundActive = staticCompositionLocalOf { false }

@Composable
fun screenContainerColor(): Color =
    if (LocalAnimatedBackgroundActive.current) Color.Transparent else MaterialTheme.colorScheme.background

@Composable
fun AnimatedBackground(
    type: BackgroundType,
    modifier: Modifier = Modifier,
    enableParallax: Boolean = true,
) {
    if (type == BackgroundType.NONE) return

    Box(modifier.fillMaxSize().clipToBounds()) {
        when (type) {
            BackgroundType.AMBIENT_GLOW -> AmbientGlowBackground(enableParallax = enableParallax)
            BackgroundType.CUSTOM_BLUR -> CustomBlurBackground(enableParallax = enableParallax)
            BackgroundType.CIRCLES -> CirclesBackground(enableParallax = enableParallax)
            BackgroundType.RINGS -> RingsBackground(enableParallax = enableParallax)
            BackgroundType.PARTICLES -> ParticlesBackground(enableParallax = enableParallax)
            BackgroundType.MESH -> MeshBackground(enableParallax = enableParallax)
            BackgroundType.SPACE -> SpaceBackground(enableParallax = enableParallax)
            BackgroundType.SHAPES -> ShapesBackground(enableParallax = enableParallax)
            BackgroundType.SNOW -> SnowBackground(enableParallax = enableParallax)
            BackgroundType.GRID -> GridBackground(enableParallax = enableParallax)
            BackgroundType.LAVA -> LavaBackground(enableParallax = enableParallax)
            BackgroundType.HALLOWEEN -> HalloweenBackground(enableParallax = enableParallax)
            BackgroundType.FIREWORKS -> FireworksBackground(enableParallax = enableParallax)
            BackgroundType.NONE, BackgroundType.RANDOM -> Unit
        }
    }
}

@Composable
internal fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f
