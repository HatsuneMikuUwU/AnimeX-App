package com.uwu.animex.ui.navigation

import android.os.Build
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.BackEventCompat
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import java.util.IdentityHashMap

internal val BackGestureEasing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
internal const val GESTURE_POP_KEEPALIVE_MS = 360

object PredictiveBackTracker {
    var inGesture by mutableStateOf(false)
        private set
    var committing by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var committedProgress by mutableFloatStateOf(0f)
        private set
    var commitAnimProgress by mutableFloatStateOf(0f)
        internal set
    var swipeEdge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)
        private set
    var touchY by mutableFloatStateOf(-1f)
        private set
    var lastExitEdge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)
        private set
    var wasGesturePop by mutableStateOf(false)
        private set
    var exitingEntryId by mutableStateOf<String?>(null)
        private set

    val exitRight: Boolean
        get() = !wasGesturePop || lastExitEdge == BackEventCompat.EDGE_LEFT

    fun markTopEntry(entryId: String?) {
        if (inGesture && exitingEntryId == null) {
            exitingEntryId = entryId
        }
    }

    fun onStarted(
        edge: Int,
        y: Float,
    ) {
        inGesture = true
        committing = false
        progress = 0f
        committedProgress = 0f
        commitAnimProgress = 0f
        swipeEdge = edge
        lastExitEdge = edge
        touchY = y
        wasGesturePop = true
        exitingEntryId = null
    }

    fun onProgressed(
        p: Float,
        edge: Int,
        y: Float,
    ) {
        inGesture = true
        progress = p.coerceIn(0f, 1f)
        swipeEdge = edge
        lastExitEdge = edge
        touchY = y
        wasGesturePop = true
    }

    fun onCommitted() {
        committedProgress = progress
        inGesture = false
        committing = true
        commitAnimProgress = 0f
        wasGesturePop = true
    }

    fun onCancelled() {
        inGesture = false
        committing = false
        progress = 0f
        committedProgress = 0f
        commitAnimProgress = 0f
        wasGesturePop = false
        exitingEntryId = null
        lastExitEdge = BackEventCompat.EDGE_LEFT
    }

    fun resetAfterTransition() {
        if (!inGesture && !committing) {
            wasGesturePop = false
            progress = 0f
            committedProgress = 0f
            commitAnimProgress = 0f
            exitingEntryId = null
            lastExitEdge = BackEventCompat.EDGE_LEFT
        }
    }

    fun onCommitFinished() {
        committing = false
        wasGesturePop = false
        progress = 0f
        committedProgress = 0f
        commitAnimProgress = 0f
        exitingEntryId = null
        lastExitEdge = BackEventCompat.EDGE_LEFT
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun wrap(delegate: OnBackInvokedDispatcher): OnBackInvokedDispatcher =
        object : OnBackInvokedDispatcher {
            private val wrapped = IdentityHashMap<OnBackInvokedCallback, OnBackInvokedCallback>()

            override fun registerOnBackInvokedCallback(
                priority: Int,
                callback: OnBackInvokedCallback,
            ) {
                val target: OnBackInvokedCallback =
                    if (callback is OnBackAnimationCallback) {
                        object : OnBackAnimationCallback {
                            override fun onBackStarted(backEvent: BackEvent) {
                                onStarted(backEvent.swipeEdge, backEvent.touchY)
                                callback.onBackStarted(backEvent)
                            }

                            override fun onBackProgressed(backEvent: BackEvent) {
                                onProgressed(backEvent.progress, backEvent.swipeEdge, backEvent.touchY)
                                callback.onBackProgressed(backEvent)
                            }

                            override fun onBackInvoked() {
                                onCommitted()
                                callback.onBackInvoked()
                            }

                            override fun onBackCancelled() {
                                onCancelled()
                                callback.onBackCancelled()
                            }
                        }
                    } else {
                        callback
                    }
                synchronized(wrapped) {
                    wrapped[callback] = target
                }
                delegate.registerOnBackInvokedCallback(priority, target)
            }

            override fun unregisterOnBackInvokedCallback(callback: OnBackInvokedCallback) {
                val target = synchronized(wrapped) { wrapped.remove(callback) } ?: callback
                delegate.unregisterOnBackInvokedCallback(target)
            }
        }
}

fun NavGraphBuilder.scaleComposable(
    route: String,
    currentEntryId: () -> String?,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        deepLinks = deepLinks,
    ) { entry ->
        val isTopInGesture = PredictiveBackTracker.inGesture && entry.id == currentEntryId()
        if (isTopInGesture) {
            PredictiveBackTracker.markTopEntry(entry.id)
        }
        val isExiting = PredictiveBackTracker.committing && entry.id == PredictiveBackTracker.exitingEntryId
        val isUnderlay = !isTopInGesture && !isExiting && (PredictiveBackTracker.inGesture || PredictiveBackTracker.committing)

        val commitAnim = remember { Animatable(0f) }
        LaunchedEffect(isExiting) {
            if (isExiting) {
                commitAnim.snapTo(0f)
                val durationMs =
                    ((1f - PredictiveBackTracker.committedProgress) * GESTURE_POP_KEEPALIVE_MS)
                        .toInt()
                        .coerceIn(90, 220)
                commitAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
                ) {
                    PredictiveBackTracker.commitAnimProgress = value
                }
                PredictiveBackTracker.onCommitFinished()
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isTopInGesture) {
                        val eased = BackGestureEasing.transform(PredictiveBackTracker.progress)
                        val pageScale = 1f - 0.15f * eased
                        val pivotX = if (PredictiveBackTracker.swipeEdge == BackEventCompat.EDGE_LEFT) 0.8f else 0.2f
                        val pivotY =
                            if (PredictiveBackTracker.touchY >= 0f && size.height > 0f) {
                                (PredictiveBackTracker.touchY / size.height).coerceIn(0.1f, 0.9f)
                            } else {
                                0.5f
                            }
                        scaleX = pageScale
                        scaleY = pageScale
                        transformOrigin = TransformOrigin(pivotX, pivotY)
                        translationX = 0f
                        shape = RoundedCornerShape((28f * eased).dp)
                        clip = true
                    } else if (isExiting) {
                        val releaseEased = BackGestureEasing.transform(PredictiveBackTracker.committedProgress)
                        val startScale = 1f - 0.15f * releaseEased
                        val post = commitAnim.value
                        val pageScale = startScale + (0.85f - startScale) * post
                        val exitRight = PredictiveBackTracker.exitRight
                        val pivotX = if (exitRight) 0.8f else 0.2f
                        val pivotY =
                            if (PredictiveBackTracker.touchY >= 0f && size.height > 0f) {
                                (PredictiveBackTracker.touchY / size.height).coerceIn(0.1f, 0.9f)
                            } else {
                                0.5f
                            }
                        val sign = if (exitRight) 1f else -1f
                        scaleX = pageScale
                        scaleY = pageScale
                        transformOrigin = TransformOrigin(pivotX, pivotY)
                        translationX = sign * post * size.width
                        shape = RoundedCornerShape((28f * (releaseEased + (1f - releaseEased) * post)).dp)
                        clip = true
                    }
                }.drawWithContent {
                    drawContent()
                    if (isUnderlay) {
                        val scrimFactor =
                            when {
                                PredictiveBackTracker.inGesture ->
                                    BackGestureEasing.transform(PredictiveBackTracker.progress)
                                PredictiveBackTracker.committing ->
                                    (1f - PredictiveBackTracker.commitAnimProgress).coerceIn(0f, 1f)
                                else -> 0f
                            }
                        if (scrimFactor > 0f) {
                            drawRect(Color.Black.copy(alpha = 0.25f * scrimFactor))
                        }
                    }
                },
        ) {
            content(entry)
        }
    }
}
