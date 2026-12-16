package com.uwu.animex.ui.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Window
import com.uwu.animex.R
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.AppStrings
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.roundToInt

enum class RefreshRateType(
    private val labelRes: Int,
) {
    ALWAYS(R.string.str_refresh_rate_type_always),
    PORTRAIT(R.string.str_refresh_rate_type_portrait),
    FULLSCREEN(R.string.str_refresh_rate_type_fullscreen),
    PORTRAIT_FULLSCREEN(R.string.str_refresh_rate_type_portrait_fullscreen),
    ;

    val label: String
        get() = AppStrings.get(labelRes)
}

internal data class DisplayModeInfo(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRate: Float,
)

object DisplayRefreshRate {
    private val trackedWindows = mutableListOf<WeakReference<Window>>()
    private var isPlaybackPortrait = false
    private var isPlaybackFullscreen = false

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
        type: RefreshRateType = Appearance.settings.value.refreshRateType,
    ) {
        val window = activity.window ?: return
        trackWindow(window)
        applyToWindow(activity, window, targetHz, type)
    }

    fun setVideoPlayerIsActive(
        portrait: Boolean,
        fullscreen: Boolean,
        targetHz: Int = Appearance.settings.value.refreshRateHz,
        type: RefreshRateType = Appearance.settings.value.refreshRateType,
    ) {
        isPlaybackPortrait = portrait
        isPlaybackFullscreen = fullscreen

        val iterator = trackedWindows.iterator()
        while (iterator.hasNext()) {
            val window = iterator.next().get()
            if (window == null) {
                iterator.remove()
            } else {
                applyToWindow(window.context, window, targetHz, type)
            }
        }
    }

    private fun trackWindow(window: Window) {
        var alreadyTracked = false
        val iterator = trackedWindows.iterator()
        while (iterator.hasNext()) {
            val tracked = iterator.next().get()
            if (tracked == null) {
                iterator.remove()
            } else if (tracked == window) {
                alreadyTracked = true
            }
        }
        if (!alreadyTracked) {
            trackedWindows.add(WeakReference(window))
        }
    }

    private fun applyToWindow(
        context: Context,
        window: Window,
        targetHz: Int,
        type: RefreshRateType,
    ) {
        val attrs = window.attributes
        val shouldOverride = targetHz > 0 && shouldOverrideRefreshRate(type, isPlaybackPortrait, isPlaybackFullscreen)
        val (desiredModeId, desiredRate) =
            if (!shouldOverride) {
                0 to 0f
            } else {
                val display = resolveDisplay(context)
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
                if (picked != null && picked.modeId > 0) {
                    picked.modeId to picked.refreshRate.coerceAtLeast(0f)
                } else {
                    0 to 0f
                }
            }
        val currentPreferredRate =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) attrs.preferredRefreshRate else 0f
        if (attrs.preferredDisplayModeId != desiredModeId || currentPreferredRate != desiredRate) {
            attrs.preferredDisplayModeId = desiredModeId
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                attrs.preferredRefreshRate = desiredRate
            }
            window.attributes = attrs
        }
    }

    internal fun shouldOverrideRefreshRate(
        type: RefreshRateType,
        portrait: Boolean,
        fullscreen: Boolean,
    ): Boolean =
        when (type) {
            RefreshRateType.ALWAYS -> true
            RefreshRateType.PORTRAIT -> portrait
            RefreshRateType.FULLSCREEN -> fullscreen
            RefreshRateType.PORTRAIT_FULLSCREEN -> portrait || fullscreen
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
        return sameRes
            .filter { it.refreshRate.roundToInt() <= targetHz }
            .maxByOrNull { it.refreshRate }
            ?: sameRes.minByOrNull { abs(it.refreshRate - targetHz.toFloat()) }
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
