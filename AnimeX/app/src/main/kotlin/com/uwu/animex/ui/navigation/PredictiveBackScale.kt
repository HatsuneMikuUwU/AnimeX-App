package com.uwu.animex.ui.navigation

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val BackGestureEasing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

@Stable
class PredictiveBackScaleState {
    var lastExitEdge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)
    var wasGesturePop by mutableStateOf(false)

    val exitRight: Boolean
        get() = !wasGesturePop || lastExitEdge == BackEventCompat.EDGE_LEFT

    fun onGestureCommit(edge: Int) {
        lastExitEdge = edge
        wasGesturePop = true
    }

    fun resetAfterTransition() {
        wasGesturePop = false
        lastExitEdge = BackEventCompat.EDGE_LEFT
    }
}

@Composable
fun rememberPredictiveBackScaleState(): PredictiveBackScaleState = remember { PredictiveBackScaleState() }

@Composable
private fun PredictiveBackScaleContainer(
    state: PredictiveBackScaleState,
    enabled: Boolean,
    onPop: () -> Unit,
    content: @Composable () -> Unit,
) {
    val localProgress = remember { Animatable(0f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var touchY by remember { mutableFloatStateOf(-1f) }
    val scope = rememberCoroutineScope()

    PredictiveBackHandler(enabled = enabled) { backEvents ->
        var committed = false
        try {
            backEvents.collect { event ->
                swipeEdge = event.swipeEdge
                touchY = event.touchY
                localProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            committed = true
            state.onGestureCommit(swipeEdge)
            onPop()
        } catch (_: CancellationException) {
            if (!committed) {
                scope.launch {
                    localProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(stiffness = 1500f),
                    )
                }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = localProgress.value
                if (p > 0f) {
                    val eased = BackGestureEasing.transform(p.coerceIn(0f, 1f))
                    val pageScale = 1f - 0.15f * eased
                    val pivotX = if (swipeEdge == BackEventCompat.EDGE_LEFT) 0.8f else 0.2f
                    val pivotY =
                        if (touchY >= 0f && size.height > 0f) {
                            (touchY / size.height).coerceIn(0.1f, 0.9f)
                        } else {
                            0.5f
                        }
                    scaleX = pageScale
                    scaleY = pageScale
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                    shape = RoundedCornerShape((28f * eased).dp)
                    clip = true
                }
            },
    ) {
        content()
    }
}

fun NavGraphBuilder.scaleComposable(
    route: String,
    state: PredictiveBackScaleState,
    canPop: () -> Boolean,
    onPop: () -> Unit,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
    ) { entry ->
        PredictiveBackScaleContainer(
            state = state,
            enabled = canPop(),
            onPop = onPop,
        ) {
            content(entry)
        }
    }
}
