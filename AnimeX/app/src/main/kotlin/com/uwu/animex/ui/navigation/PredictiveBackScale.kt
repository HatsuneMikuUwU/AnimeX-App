package com.uwu.animex.ui.navigation

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

private const val BACK_DURATION_MS = 450
private val BackGestureEasing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
private val ReleaseEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Background painted by every page, so a page never shows the one underneath through itself. */
val LocalPageBackground = staticCompositionLocalOf<@Composable () -> Unit> { {} }

/**
 * The back gesture itself is handled by NavHost, which composes the previous page and seeks the
 * transition with the finger. This only remembers which pages take part, so they can be decorated.
 */
@Stable
class PredictiveBackScaleState {
    /** Id of the entry on top of the back stack. It changes once the gesture is committed. */
    var topEntryId by mutableStateOf<String?>(null)

    internal var exitingId: String? = null
    internal var enteringId: String? = null
    internal var swipeEdge: Int = BackEventCompat.EDGE_LEFT

    fun onPredictivePop(fromId: String, toId: String, edge: Int) {
        exitingId = fromId
        enteringId = toId
        swipeEdge = edge
    }

    fun clear() {
        exitingId = null
        enteringId = null
    }

    fun predictiveEnter(): EnterTransition = EnterTransition.None

    // Almost invisible fade: it only keeps the leaving page alive for the whole gesture.
    fun predictiveExit(): ExitTransition =
        fadeOut(tween(BACK_DURATION_MS, easing = LinearEasing), targetAlpha = 0.99f)
}

@Composable
fun rememberPredictiveBackScaleState(): PredictiveBackScaleState = remember { PredictiveBackScaleState() }

private class ReleasePoint {
    var progress = 0f
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedContentScope.BackPreviewPage(
    entryId: String,
    state: PredictiveBackScaleState,
    content: @Composable () -> Unit,
) {
    // Both values are seeked by NavHost, so they follow the finger.
    val exit by transition.animateFloat(
        transitionSpec = { tween(BACK_DURATION_MS, easing = LinearEasing) },
        label = "back-exit",
    ) { if (it == EnterExitState.PostExit) 1f else 0f }
    val cover by transition.animateFloat(
        transitionSpec = { tween(BACK_DURATION_MS, easing = LinearEasing) },
        label = "back-cover",
    ) { if (it == EnterExitState.PreEnter) 1f else 0f }
    val release = remember { ReleasePoint() }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = exit
                if (p <= 0f || state.exitingId != entryId) {
                    release.progress = 0f
                    return@graphicsLayer
                }
                val committed = state.topEntryId != entryId
                if (!committed) release.progress = p
                val fromLeft = state.swipeEdge != BackEventCompat.EDGE_RIGHT
                // 0 while the finger is down, then 0..1 as the page leaves after release.
                val leave =
                    if (committed) {
                        ((p - release.progress) / (1f - release.progress).coerceAtLeast(0.01f))
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                val eased = BackGestureEasing.transform(release.progress.coerceIn(0f, 1f))
                val out = ReleaseEasing.transform(leave)
                val side = if (fromLeft) 1f else -1f
                // Material style: shrink towards 90%, drift away from the swiped edge,
                // then keep moving while fading out after release.
                scaleX = 1f - 0.1f * eased - 0.05f * out
                scaleY = scaleX
                transformOrigin = TransformOrigin.Center
                val margin = (size.width * 0.05f - 8.dp.toPx()).coerceAtLeast(0f)
                translationX = side * (margin * eased + 96.dp.toPx() * out)
                alpha = 1f - (leave / 0.6f).coerceIn(0f, 1f)
                shape = RoundedCornerShape((32f * eased).dp)
                clip = true
            }
            .graphicsLayer {
                // The page underneath grows into place as the top one leaves.
                if (cover > 0f && state.enteringId == entryId) {
                    scaleX = 1f - 0.05f * cover
                    scaleY = scaleX
                    shape = RoundedCornerShape((32f * cover).dp)
                    clip = true
                }
            }
            .drawWithContent {
                drawContent()
                if (cover > 0f && state.enteringId == entryId) {
                    drawRect(Color.Black, alpha = 0.32f * cover)
                }
            }
            .background(MaterialTheme.colorScheme.background),
    ) {
        LocalPageBackground.current()
        content()
    }
}

fun NavGraphBuilder.scaleComposable(
    route: String,
    state: PredictiveBackScaleState,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
    ) { entry ->
        val scope = this
        BackPreviewPage(entry.id, state) {
            scope.content(entry)
        }
    }
}
