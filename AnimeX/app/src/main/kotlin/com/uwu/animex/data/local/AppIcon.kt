package com.uwu.animex.data.local

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.AnyRes
import com.uwu.animex.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppIcon(
    val aliasName: String,
    private val labelProvider: () -> String,
    @param:AnyRes val backgroundRes: Int,
    @param:AnyRes val foregroundRes: Int,
) {
    DEFAULT(
        aliasName = ".LauncherDefault",
        labelProvider = { AppStrings.get(R.string.str_default) },
        backgroundRes = R.mipmap.ic_launcher_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
    ),
    MIDNIGHT(
        aliasName = ".LauncherMidnight",
        labelProvider = { "Midnight" },
        backgroundRes = R.mipmap.ic_launcher_midnight_background,
        foregroundRes = R.mipmap.ic_launcher_midnight_foreground,
    ),
    SAKURA(
        aliasName = ".LauncherSakura",
        labelProvider = { "Sakura" },
        backgroundRes = R.mipmap.ic_launcher_sakura_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
    ),
    MIKU(
        aliasName = ".LauncherMiku",
        labelProvider = { "Miku" },
        backgroundRes = R.mipmap.ic_launcher_miku_background,
        foregroundRes = R.mipmap.ic_launcher_miku_foreground,
    ),
    CYBERPUNK(
        aliasName = ".LauncherCyberpunk",
        labelProvider = { "Cyberpunk" },
        backgroundRes = R.mipmap.ic_launcher_cyberpunk_background,
        foregroundRes = R.mipmap.ic_launcher_cyberpunk_foreground,
    ),
    SUNSET(
        aliasName = ".LauncherSunset",
        labelProvider = { "Sunset" },
        backgroundRes = R.mipmap.ic_launcher_sunset_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
    ),
    CRIMSON(
        aliasName = ".LauncherCrimson",
        labelProvider = { "Crimson" },
        backgroundRes = R.mipmap.ic_launcher_crimson_background,
        foregroundRes = R.mipmap.ic_launcher_crimson_foreground,
    ),
    MONOCHROME(
        aliasName = ".LauncherMonochrome",
        labelProvider = { "Monochrome" },
        backgroundRes = R.mipmap.ic_launcher_monochrome_background,
        foregroundRes = R.mipmap.ic_launcher_monochrome_foreground,
    ),
    ;

    val label: String
        get() = labelProvider()
}

object AppIconManager {
    private val _selected = MutableStateFlow(AppIcon.DEFAULT)
    val selected: StateFlow<AppIcon> = _selected.asStateFlow()

    fun syncFromSystem(context: Context): AppIcon {
        val detected = detectActiveIcon(context)
        _selected.value = detected
        return detected
    }

    fun apply(context: Context, target: AppIcon): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        if (detectActiveIcon(context) == target) {
            _selected.value = target
            return false
        }
        // Enable the target alias first so there is never a moment with zero launcher entries.
        pm.setComponentEnabledSetting(
            ComponentName(pkg, pkg + target.aliasName),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (icon in AppIcon.entries) {
            if (icon == target) continue
            pm.setComponentEnabledSetting(
                ComponentName(pkg, pkg + icon.aliasName),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        _selected.value = target
        return true
    }

    private fun detectActiveIcon(context: Context): AppIcon {
        val pm = context.packageManager
        val pkg = context.packageName
        for (icon in AppIcon.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, pkg + icon.aliasName))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return icon
            }
        }
        return AppIcon.DEFAULT
    }
}
