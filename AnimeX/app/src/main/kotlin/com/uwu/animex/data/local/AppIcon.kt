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
    @param:AnyRes val launcherIconRes: Int,
) {
    DEFAULT(
        aliasName = "com.uwu.animex.MainActivity_Default",
        labelProvider = { AppStrings.get(R.string.str_default) },
        backgroundRes = R.mipmap.ic_launcher_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher,
    ),
    MIDNIGHT(
        aliasName = "com.uwu.animex.MainActivity_Midnight",
        labelProvider = { "Midnight" },
        backgroundRes = R.mipmap.ic_launcher_midnight_background,
        foregroundRes = R.mipmap.ic_launcher_midnight_foreground,
        launcherIconRes = R.mipmap.ic_launcher_midnight,
    ),
    SAKURA(
        aliasName = "com.uwu.animex.MainActivity_Sakura",
        labelProvider = { "Sakura" },
        backgroundRes = R.mipmap.ic_launcher_sakura_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sakura,
    ),
    MIKU(
        aliasName = "com.uwu.animex.MainActivity_Miku",
        labelProvider = { "Miku" },
        backgroundRes = R.mipmap.ic_launcher_miku_background,
        foregroundRes = R.mipmap.ic_launcher_miku_foreground,
        launcherIconRes = R.mipmap.ic_launcher_miku,
    ),
    CYBERPUNK(
        aliasName = "com.uwu.animex.MainActivity_Cyberpunk",
        labelProvider = { "Cyberpunk" },
        backgroundRes = R.mipmap.ic_launcher_cyberpunk_background,
        foregroundRes = R.mipmap.ic_launcher_cyberpunk_foreground,
        launcherIconRes = R.mipmap.ic_launcher_cyberpunk,
    ),
    SUNSET(
        aliasName = "com.uwu.animex.MainActivity_Sunset",
        labelProvider = { "Sunset" },
        backgroundRes = R.mipmap.ic_launcher_sunset_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sunset,
    ),
    CRIMSON(
        aliasName = "com.uwu.animex.MainActivity_Crimson",
        labelProvider = { "Crimson" },
        backgroundRes = R.mipmap.ic_launcher_crimson_background,
        foregroundRes = R.mipmap.ic_launcher_crimson_foreground,
        launcherIconRes = R.mipmap.ic_launcher_crimson,
    ),
    MINIMAL(
        aliasName = "com.uwu.animex.MainActivity_Minimal",
        labelProvider = { "Minimal" },
        backgroundRes = R.mipmap.ic_launcher_minimal_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_minimal,
    ),
    ;

    val label: String
        get() = labelProvider()

    fun componentName(context: Context): ComponentName = ComponentName(context.packageName, aliasName)
}

object AppIconManager {
    private val _selected = MutableStateFlow(AppIcon.DEFAULT)
    val selected: StateFlow<AppIcon> = _selected.asStateFlow()

    fun syncFromSystem(context: Context): AppIcon {
        val detected = getCurrentIcon(context)
        _selected.value = detected
        return detected
    }

    fun getCurrentIcon(context: Context): AppIcon {
        val pm = context.packageManager
        return AppIcon.entries.firstOrNull { icon ->
            pm.getComponentEnabledSetting(icon.componentName(context)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIcon.DEFAULT
    }

    fun setIcon(context: Context, icon: AppIcon) {
        val pm = context.packageManager
        // Disable all aliases first without killing, then enable the selected alias with flag 0
        // so the launcher immediately refreshes the icon (matches Morphe Manager).
        AppIcon.entries.forEach { otherIcon ->
            pm.setComponentEnabledSetting(
                otherIcon.componentName(context),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        pm.setComponentEnabledSetting(
            icon.componentName(context),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            0,
        )
        _selected.value = icon
    }
}
