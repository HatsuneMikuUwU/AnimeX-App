package com.uwu.animex.ui.navigation

import android.os.Build
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.activity.BackEventCompat
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import java.util.IdentityHashMap

internal val BackGestureEasing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

object PredictiveBackTracker {
    var inGesture by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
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
        progress = 0f
        swipeEdge = edge
        lastExitEdge = edge
        touchY = y
        wasGesturePop = true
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
        inGesture = false
        progress = 1f
        wasGesturePop = true
    }

    fun onCancelled() {
        inGesture = false
        progress = 0f
        wasGesturePop = false
        exitingEntryId = null
        lastExitEdge = BackEventCompat.EDGE_LEFT
    }

    fun resetAfterTransition() {
        if (!inGesture) {
            wasGesturePop = false
            progress = 0f
            exitingEntryId = null
            lastExitEdge = BackEventCompat.EDGE_LEFT
        }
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
        val isExiting = PredictiveBackTracker.wasGesturePop && entry.id == PredictiveBackTracker.exitingEntryId
        if (isTopInGesture) {
            PredictiveBackTracker.markTopEntry(entry.id)
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p =
                        when {
                            isTopInGesture -> PredictiveBackTracker.progress
                            isExiting -> 1f
                            else -> 0f
                        }
                    if (p > 0f) {
                        val eased = BackGestureEasing.transform(p.coerceIn(0f, 1f))
                        shape = RoundedCornerShape((28f * eased).dp)
                        clip = true
                    }
                },
        ) {
            content(entry)
        }
    }
}
