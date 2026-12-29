package com.uwu.animex.data.local

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.AnyRes
import androidx.annotation.StringRes
import com.uwu.animex.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class IconBackground(
    private val labelProvider: () -> String,
    @param:AnyRes val backgroundRes: Int,
) {
    DEFAULT({ AppStrings.get(R.string.str_default) }, R.mipmap.ic_launcher_background),
    MIDNIGHT({ "Midnight" }, R.mipmap.ic_launcher_midnight_background),
    SAKURA({ "Sakura" }, R.mipmap.ic_launcher_sakura_background),
    MIKU({ "Miku" }, R.mipmap.ic_launcher_miku_background),
    CYBERPUNK({ "Cyberpunk" }, R.mipmap.ic_launcher_cyberpunk_background),
    SUNSET({ "Sunset" }, R.mipmap.ic_launcher_sunset_background),
    CRIMSON({ "Crimson" }, R.mipmap.ic_launcher_crimson_background),
    MINIMAL({ "Minimal" }, R.mipmap.ic_launcher_minimal_background),
    ;

    val label: String
        get() = labelProvider()
}

enum class IconMark(
    @param:StringRes val labelRes: Int,
) {
    ACCENT(R.string.str_icon_mark_accent),
    LIGHT(R.string.str_icon_mark_light),
    DARK(R.string.str_icon_mark_dark),
    ;

    val label: String
        get() = AppStrings.get(labelRes)
}

enum class AppIcon(
    val background: IconBackground,
    val mark: IconMark,
    val aliasName: String,
    @param:AnyRes val backgroundRes: Int,
    @param:AnyRes val foregroundRes: Int,
    @param:AnyRes val launcherIconRes: Int,
    val isPrimaryVariant: Boolean = false,
) {
    DEFAULT(
        background = IconBackground.DEFAULT,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Default",
        backgroundRes = R.mipmap.ic_launcher_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher,
        isPrimaryVariant = true,
    ),
    DEFAULT_ACCENT(
        background = IconBackground.DEFAULT,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Default_Accent",
        backgroundRes = R.mipmap.ic_launcher_background,
        foregroundRes = R.mipmap.ic_launcher_default_accent_foreground,
        launcherIconRes = R.mipmap.ic_launcher_default_accent,
    ),
    DEFAULT_DARK(
        background = IconBackground.DEFAULT,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Default_Dark",
        backgroundRes = R.mipmap.ic_launcher_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_default_dark,
    ),
    MIDNIGHT(
        background = IconBackground.MIDNIGHT,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Midnight",
        backgroundRes = R.mipmap.ic_launcher_midnight_background,
        foregroundRes = R.mipmap.ic_launcher_midnight_foreground,
        launcherIconRes = R.mipmap.ic_launcher_midnight,
        isPrimaryVariant = true,
    ),
    MIDNIGHT_WHITE(
        background = IconBackground.MIDNIGHT,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Midnight_White",
        backgroundRes = R.mipmap.ic_launcher_midnight_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_midnight_white,
    ),
    MIDNIGHT_DARK(
        background = IconBackground.MIDNIGHT,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Midnight_Dark",
        backgroundRes = R.mipmap.ic_launcher_midnight_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_midnight_dark,
    ),
    SAKURA(
        background = IconBackground.SAKURA,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Sakura",
        backgroundRes = R.mipmap.ic_launcher_sakura_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sakura,
        isPrimaryVariant = true,
    ),
    SAKURA_ACCENT(
        background = IconBackground.SAKURA,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Sakura_Accent",
        backgroundRes = R.mipmap.ic_launcher_sakura_background,
        foregroundRes = R.mipmap.ic_launcher_sakura_accent_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sakura_accent,
    ),
    SAKURA_DARK(
        background = IconBackground.SAKURA,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Sakura_Dark",
        backgroundRes = R.mipmap.ic_launcher_sakura_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sakura_dark,
    ),
    MIKU(
        background = IconBackground.MIKU,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Miku",
        backgroundRes = R.mipmap.ic_launcher_miku_background,
        foregroundRes = R.mipmap.ic_launcher_miku_foreground,
        launcherIconRes = R.mipmap.ic_launcher_miku,
        isPrimaryVariant = true,
    ),
    MIKU_WHITE(
        background = IconBackground.MIKU,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Miku_White",
        backgroundRes = R.mipmap.ic_launcher_miku_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_miku_white,
    ),
    MIKU_DARK(
        background = IconBackground.MIKU,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Miku_Dark",
        backgroundRes = R.mipmap.ic_launcher_miku_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_miku_dark,
    ),
    CYBERPUNK(
        background = IconBackground.CYBERPUNK,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Cyberpunk",
        backgroundRes = R.mipmap.ic_launcher_cyberpunk_background,
        foregroundRes = R.mipmap.ic_launcher_cyberpunk_foreground,
        launcherIconRes = R.mipmap.ic_launcher_cyberpunk,
        isPrimaryVariant = true,
    ),
    CYBERPUNK_WHITE(
        background = IconBackground.CYBERPUNK,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Cyberpunk_White",
        backgroundRes = R.mipmap.ic_launcher_cyberpunk_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_cyberpunk_white,
    ),
    CYBERPUNK_DARK(
        background = IconBackground.CYBERPUNK,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Cyberpunk_Dark",
        backgroundRes = R.mipmap.ic_launcher_cyberpunk_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_cyberpunk_dark,
    ),
    SUNSET(
        background = IconBackground.SUNSET,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Sunset",
        backgroundRes = R.mipmap.ic_launcher_sunset_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sunset,
        isPrimaryVariant = true,
    ),
    SUNSET_ACCENT(
        background = IconBackground.SUNSET,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Sunset_Accent",
        backgroundRes = R.mipmap.ic_launcher_sunset_background,
        foregroundRes = R.mipmap.ic_launcher_sunset_accent_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sunset_accent,
    ),
    SUNSET_DARK(
        background = IconBackground.SUNSET,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Sunset_Dark",
        backgroundRes = R.mipmap.ic_launcher_sunset_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_sunset_dark,
    ),
    CRIMSON(
        background = IconBackground.CRIMSON,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Crimson",
        backgroundRes = R.mipmap.ic_launcher_crimson_background,
        foregroundRes = R.mipmap.ic_launcher_crimson_foreground,
        launcherIconRes = R.mipmap.ic_launcher_crimson,
        isPrimaryVariant = true,
    ),
    CRIMSON_WHITE(
        background = IconBackground.CRIMSON,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Crimson_White",
        backgroundRes = R.mipmap.ic_launcher_crimson_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_crimson_white,
    ),
    CRIMSON_DARK(
        background = IconBackground.CRIMSON,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Crimson_Dark",
        backgroundRes = R.mipmap.ic_launcher_crimson_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_crimson_dark,
    ),
    MINIMAL(
        background = IconBackground.MINIMAL,
        mark = IconMark.DARK,
        aliasName = "com.uwu.animex.MainActivity_Minimal",
        backgroundRes = R.mipmap.ic_launcher_minimal_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_foreground,
        launcherIconRes = R.mipmap.ic_launcher_minimal,
        isPrimaryVariant = true,
    ),
    MINIMAL_ACCENT(
        background = IconBackground.MINIMAL,
        mark = IconMark.ACCENT,
        aliasName = "com.uwu.animex.MainActivity_Minimal_Accent",
        backgroundRes = R.mipmap.ic_launcher_minimal_background,
        foregroundRes = R.mipmap.ic_launcher_minimal_accent_foreground,
        launcherIconRes = R.mipmap.ic_launcher_minimal_accent,
    ),
    MINIMAL_WHITE(
        background = IconBackground.MINIMAL,
        mark = IconMark.LIGHT,
        aliasName = "com.uwu.animex.MainActivity_Minimal_White",
        backgroundRes = R.mipmap.ic_launcher_minimal_background,
        foregroundRes = R.mipmap.ic_launcher_foreground,
        launcherIconRes = R.mipmap.ic_launcher_minimal_white,
    ),
    ;

    val label: String
        get() = if (isPrimaryVariant) background.label else "${background.label} · ${mark.label}"

    fun componentName(context: Context): ComponentName = ComponentName(context.packageName, aliasName)

    companion object {
        fun forBackground(bg: IconBackground): List<AppIcon> =
            entries
                .filter { it.background == bg }
                .sortedBy { it.mark.ordinal }

        fun resolve(
            bg: IconBackground,
            preferredMark: IconMark,
        ): AppIcon =
            entries.firstOrNull { it.background == bg && it.mark == preferredMark }
                ?: entries.firstOrNull { it.background == bg && it.isPrimaryVariant }
                ?: DEFAULT
    }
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

    fun setIcon(
        context: Context,
        icon: AppIcon,
    ) {
        val pm = context.packageManager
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
