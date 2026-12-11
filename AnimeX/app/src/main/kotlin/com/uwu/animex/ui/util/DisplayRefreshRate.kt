package com.uwu.animex.ui.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class DisplayModeInfo(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

object DisplayRefreshRate {
    fun supportedRates(context: Context): List<Int> {
        val display = resolveDisplay(context) ?: return emptyList()
        val active = display.mode
        val modes =
            display.supportedModes.map {
                DisplayModeInfo(
                    modeId = it.modeId,
                    width = it.physicalWidth,
                    height = it.physicalHeight,
                    refreshRate = it.refreshRate,
                )
            }
        return extractSupportedRates(modes, active.physicalWidth, active.physicalHeight)
    }

    fun apply(
        activity: Activity,
        targetHz: Int,
    ) {
        val window = activity.window ?: return
        val attrs = window.attributes
        val (desiredModeId, desiredRate) =
            if (targetHz <= 0) {
                0 to 0f
            } else {
                val display = resolveDisplay(activity)
                val active = display?.mode
                val modes =
                    display
                        ?.supportedModes
                        ?.map {
                            DisplayModeInfo(
                                modeId = it.modeId,
                                width = it.physicalWidth,
                                height = it.physicalHeight,
                                refreshRate = it.refreshRate,
                            )
                        }.orEmpty()
                val picked =
                    if (active != null) {
                        pickMode(modes, active.physicalWidth, active.physicalHeight, targetHz)
                    } else {
                        null
                    }
                if (picked != null) {
                    picked.modeId to picked.refreshRate
                } else {
                    0 to targetHz.toFloat()
                }
            }
        if (attrs.preferredDisplayModeId != desiredModeId || attrs.preferredRefreshRate != desiredRate) {
            attrs.preferredDisplayModeId = desiredModeId
            attrs.preferredRefreshRate = desiredRate
            window.attributes = attrs
        }
    }

    internal fun extractSupportedRates(
        modes: List<DisplayModeInfo>,
        activeWidth: Int,
        activeHeight: Int,
    ): List<Int> {
        if (modes.isEmpty()) return emptyList()
        val sameRes = modes.filter { it.width == activeWidth && it.height == activeHeight }.ifEmpty { modes }
        return sameRes
            .map { it.refreshRate.roundToInt() }
            .filter { it > 0 }
            .distinct()
            .sorted()
    }

    internal fun pickMode(
        modes: List<DisplayModeInfo>,
        activeWidth: Int,
        activeHeight: Int,
        targetHz: Int,
    ): DisplayModeInfo? {
        if (modes.isEmpty() || targetHz <= 0) return null
        val sameRes = modes.filter { it.width == activeWidth && it.height == activeHeight }.ifEmpty { modes }
        return sameRes.minByOrNull { abs(it.refreshRate - targetHz.toFloat()) }
    }

    private fun resolveDisplay(context: Context): Display? {
        val activity = context.findActivity()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity?.display?.let { return it }
        } else if (activity != null) {
            @Suppress("DEPRECATION")
            return activity.windowManager.defaultDisplay
        }
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        return dm?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    private tailrec fun Context.findActivity(): Activity? =
        when (this) {
            is Activity -> this
            is ContextWrapper -> baseContext.findActivity()
            else -> null
        }
}
