package com.uwu.animex.ui.navigation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.nav.transition.navDirectionalTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

private const val COMMIT_MS = 350
private val Decelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val Gesture: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

private val popTransition: NavTransition =
    navGraphicsTransition(
        opaqueDepth = 1f,
        motion =
            NavMotion(
                commit = NavSettleSpec.Tween(durationMillis = COMMIT_MS, easing = Decelerate),
                cancel = NavSettleSpec.Spring(stiffness = 700f),
                programmatic = NavSettleSpec.Tween(durationMillis = 300, easing = Decelerate),
            ),
        scrim = { scope ->
            val settle = scope.settle
            when {
                settle?.phase == NavSettlePhase.Commit ->
                    (1f - settle.elapsedMillis / COMMIT_MS).coerceIn(0f, 1f)
                scope.gesture != null -> 1f
                else -> scope.relativeDepth.coerceIn(0f, 1f)
            }
        },
    ) { scope ->
        val depth = scope.relativeDepth
        val gesture = scope.gesture
        val width = scope.layoutSize.width.toFloat()
        val height = scope.layoutSize.height.toFloat()
        val committing = scope.settle?.phase == NavSettlePhase.Commit
        if (depth <= 0f) {
            // The page being closed: 0 at rest, 1 once it is gone.
            val gone = (-depth).coerceIn(0f, 1f)
            if (gesture == null) {
                // Back button or toolbar arrow.
                scaleX = 1f - 0.15f * gone
                scaleY = scaleX
                translationX = width * gone
            } else {
                val fromLeft = gesture.swipeEdge == NavSwipeEdge.Left
                val side = if (fromLeft) 1f else -1f
                val held = if (committing) gesture.progress.coerceIn(0f, 0.99f) else gone
                val leave = if (committing) ((gone - held) / (1f - held)).coerceIn(0f, 1f) else 0f
                val eased = Gesture.transform(held)
                val pivotY = if (height > 0f) (gesture.touchY / height).coerceIn(0.1f, 0.9f) else 0.5f
                scaleX = 1f - 0.15f * (eased + (1f - eased) * leave)
                scaleY = scaleX
                transformOrigin = TransformOrigin(if (fromLeft) 0.8f else 0.2f, pivotY)
                translationX = side * 96.dp.toPx() * leave
                alpha = 1f - (leave / 0.6f).coerceIn(0f, 1f)
            }
        } else {
            // The page underneath: depth goes from 1 to 0 as it is revealed.
            val covered = depth.coerceIn(0f, 1f)
            if (gesture == null) {
                translationX = -width / 4f * covered
            } else {
                scaleX = 1f - 0.05f * covered
                scaleY = scaleX
            }
        }
    }

internal val AppNavTransition: NavTransition =
    navDirectionalTransition(
        push = NavTransitions.MiuixDefault,
        pop = popTransition,
        predictivePop = popTransition,
    )

private val detailExpansion: NavTransition =
    NavTransitions.expansion(cornerRadius = 20.dp)

internal val DetailNavTransition: NavTransition =
    navDirectionalTransition(
        push = detailExpansion,
        pop = detailExpansion,
        predictivePop = popTransition,
    )
