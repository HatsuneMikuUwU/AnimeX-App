package com.uwu.animex.ui.navigation.predictiveback

import com.uwu.animex.data.local.PredictiveBackAnimation
import com.uwu.animex.data.local.PredictiveBackExitDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.NavTransitions

internal fun appNavTransition(
    animation: PredictiveBackAnimation,
    exitDirection: PredictiveBackExitDirection,
): NavTransition =
    when (animation) {
        PredictiveBackAnimation.None -> NoPredictiveBackTransition
        PredictiveBackAnimation.MIUIX -> NavTransitions.MiuixDefault
        PredictiveBackAnimation.AOSP -> AospNavTransition
        PredictiveBackAnimation.Scale -> scaleNavTransition(exitDirection)
        PredictiveBackAnimation.Classic -> ClassicNavTransition
    }
