package com.uwu.animex.data.local

import android.content.Context
import com.uwu.animex.R
import com.uwu.animex.core.storage.PrefKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class PlayerButton(
    private val labelProvider: () -> String,
) {
    LOCK({ AppStrings.get(R.string.str_lock) }),
    EXTERNAL({ AppStrings.get(R.string.str_external) }),
    ROTATE({ AppStrings.get(R.string.str_play) }),
    RESIZE({ AppStrings.get(R.string.str_size) }),
    SPEED({ AppStrings.get(R.string.str_speed) }),
    SLEEP({ AppStrings.get(R.string.str_sleep_timer) }),
    VIDEO_EFFECT({ AppStrings.get(R.string.str_video_effects) }),
    QUALITY({ AppStrings.get(R.string.str_quality) }),
    EPISODES({ AppStrings.get(R.string.str_episode) }),

    ;

    val label: String
        get() = labelProvider()
}

enum class PlayerOrientation(
    private val labelProvider: () -> String,
    val activityInfo: Int,
) {
    Free({ AppStrings.get(R.string.str_auto) }, android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED),
    Portrait(
        { AppStrings.get(R.string.str_portrait) },
        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
    ),
    Landscape({
        AppStrings.get(R.string.str_landscape)
    }, android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE),
    ReversePortrait({
        AppStrings.get(R.string.str_reverse_portrait)
    }, android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT),
    ReverseLandscape({
        AppStrings.get(R.string.str_reverse_landscape)
    }, android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE),

    ;

    val label: String
        get() = labelProvider()
}

enum class PlaybackBufferSize(
    private val labelProvider: () -> String,
    val multiplier: Int,
) {
    DEFAULT({ AppStrings.get(R.string.str_buffer_default) }, 1),
    LOW({ AppStrings.get(R.string.str_buffer_low) }, 2),
    MEDIUM({ AppStrings.get(R.string.str_buffer_medium) }, 4),
    MAXIMUM({ AppStrings.get(R.string.str_buffer_maximum) }, 8),
    ;

    val label: String
        get() = labelProvider()

    fun scaleDurationMs(baseMs: Int): Int =
        if (this == DEFAULT) {
            baseMs
        } else {
            (baseMs.toLong() * multiplier).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }

    fun targetBufferBytes(): Int? =
        if (this == DEFAULT) {
            null
        } else {
            val scaled = 32L * 1024L * 1024L * multiplier
            scaled.coerceAtMost(MAX_BYTE_LIMIT.toLong()).toInt()
        }

    companion object {
        private const val MAX_BYTE_LIMIT = 128 * 1024 * 1024
    }
}

enum class AmbientGlowIntensity(
    private val labelProvider: () -> String,
    val alpha: Float,
) {
    SUBTLE({ AppStrings.get(R.string.str_ambient_glow_subtle) }, 0.28f),
    MEDIUM({ AppStrings.get(R.string.str_ambient_glow_medium) }, 0.44f),
    STRONG({ AppStrings.get(R.string.str_ambient_glow_strong) }, 0.62f),
    ;

    val label: String
        get() = labelProvider()
}

object PlayerPrefs {
    private val DEFAULT_SPEED_PRESETS =
        setOf("0.25", "0.5", "0.75", "1.0", "1.25", "1.5", "1.75", "2.0", "2.5", "3.0")

    @Volatile
    private var appContext: Context? = null

    var quality: Int = 0
        private set

    private val DEFAULT_HIDDEN_BUTTONS =
        setOf(
            PlayerButton.EXTERNAL,
            PlayerButton.ROTATE,
            PlayerButton.SLEEP,
            PlayerButton.VIDEO_EFFECT,
        )

    private val _hiddenButtons = MutableStateFlow<Set<PlayerButton>>(DEFAULT_HIDDEN_BUTTONS)
    val hiddenButtons: StateFlow<Set<PlayerButton>> = _hiddenButtons.asStateFlow()

    private val _gesturesEnabled = MutableStateFlow(true)
    val gesturesEnabled: StateFlow<Boolean> = _gesturesEnabled.asStateFlow()

    private val _progressPreference = MutableStateFlow(0.85f)
    val progressPreference: StateFlow<Float> = _progressPreference.asStateFlow()

    private val _switchOnFailure = MutableStateFlow(true)
    val switchOnFailure: StateFlow<Boolean> = _switchOnFailure.asStateFlow()

    private val _defaultOrientation = MutableStateFlow(PlayerOrientation.Free)
    val defaultOrientation: StateFlow<PlayerOrientation> = _defaultOrientation.asStateFlow()

    private val _showLoadingCircle = MutableStateFlow(true)
    val showLoadingCircle: StateFlow<Boolean> = _showLoadingCircle.asStateFlow()

    private val _rememberLevels = MutableStateFlow(false)
    val rememberLevels: StateFlow<Boolean> = _rememberLevels.asStateFlow()

    private val _brightnessValue = MutableStateFlow(-1f)
    val brightnessValue: StateFlow<Float> = _brightnessValue.asStateFlow()

    private val _volumeValue = MutableStateFlow(-1)
    val volumeValue: StateFlow<Int> = _volumeValue.asStateFlow()

    private val _enablePip = MutableStateFlow(true)
    val enablePip: StateFlow<Boolean> = _enablePip.asStateFlow()

    private val _autoplayEnabled = MutableStateFlow(true)
    val autoplayEnabled: StateFlow<Boolean> = _autoplayEnabled.asStateFlow()

    private val _controlsTimeoutMs = MutableStateFlow(4_000)
    val controlsTimeoutMs: StateFlow<Int> = _controlsTimeoutMs.asStateFlow()

    private val _displayVolPer = MutableStateFlow(true)
    val displayVolPer: StateFlow<Boolean> = _displayVolPer.asStateFlow()

    private val _invertDuration = MutableStateFlow(false)
    val invertDuration: StateFlow<Boolean> = _invertDuration.asStateFlow()

    private val _speedPresets = MutableStateFlow(DEFAULT_SPEED_PRESETS)
    val speedPresets: StateFlow<Set<String>> = _speedPresets.asStateFlow()

    private val _playerFullscreen = MutableStateFlow(true)
    val playerFullscreen: StateFlow<Boolean> = _playerFullscreen.asStateFlow()

    private val _reduceMotion = MutableStateFlow(false)
    val reduceMotion: StateFlow<Boolean> = _reduceMotion.asStateFlow()

    private val _alwaysUseExternal = MutableStateFlow(false)
    val alwaysUseExternal: StateFlow<Boolean> = _alwaysUseExternal.asStateFlow()

    private val _externalPackage = MutableStateFlow("")
    val externalPackage: StateFlow<String> = _externalPackage.asStateFlow()

    private val _swapVolumeBrightness = MutableStateFlow(false)
    val swapVolumeBrightness: StateFlow<Boolean> = _swapVolumeBrightness.asStateFlow()

    private val _swapIndicator = MutableStateFlow(false)
    val swapIndicator: StateFlow<Boolean> = _swapIndicator.asStateFlow()

    private val _audioFocus = MutableStateFlow(true)
    val audioFocus: StateFlow<Boolean> = _audioFocus.asStateFlow()

    private val _pauseOnNoisy = MutableStateFlow(true)
    val pauseOnNoisy: StateFlow<Boolean> = _pauseOnNoisy.asStateFlow()

    private val _volumeBoost = MutableStateFlow(false)
    val volumeBoost: StateFlow<Boolean> = _volumeBoost.asStateFlow()

    private val _backgroundPlay = MutableStateFlow(false)
    val backgroundPlay: StateFlow<Boolean> = _backgroundPlay.asStateFlow()

    private val _miniPlayerFloating = MutableStateFlow(true)
    val miniPlayerFloating: StateFlow<Boolean> = _miniPlayerFloating.asStateFlow()

    private val _miniPlayerFloatSnapRight = MutableStateFlow(true)
    val miniPlayerFloatSnapRight: StateFlow<Boolean> = _miniPlayerFloatSnapRight.asStateFlow()

    private val _miniPlayerFloatYFraction = MutableStateFlow(1f)
    val miniPlayerFloatYFraction: StateFlow<Float> = _miniPlayerFloatYFraction.asStateFlow()

    const val DEFAULT_SKIP_INTRO_MS = 85_000

    private val _skipIntroMs = MutableStateFlow(DEFAULT_SKIP_INTRO_MS)
    val skipIntroMs: StateFlow<Int> = _skipIntroMs.asStateFlow()

    private val _aniSkipEnabled = MutableStateFlow(true)
    val aniSkipEnabled: StateFlow<Boolean> = _aniSkipEnabled.asStateFlow()

    private val _autoSkipOp = MutableStateFlow(false)
    val autoSkipOp: StateFlow<Boolean> = _autoSkipOp.asStateFlow()

    private val _autoSkipEd = MutableStateFlow(false)
    val autoSkipEd: StateFlow<Boolean> = _autoSkipEd.asStateFlow()

    private val _autoSkipRecap = MutableStateFlow(false)
    val autoSkipRecap: StateFlow<Boolean> = _autoSkipRecap.asStateFlow()

    private val _skipFiller = MutableStateFlow(false)
    val skipFiller: StateFlow<Boolean> = _skipFiller.asStateFlow()

    private val _videoEffect = MutableStateFlow("")
    val videoEffect: StateFlow<String> = _videoEffect.asStateFlow()

    private val _playbackBufferSize = MutableStateFlow(PlaybackBufferSize.DEFAULT)
    val playbackBufferSize: StateFlow<PlaybackBufferSize> = _playbackBufferSize.asStateFlow()

    private val _themeAudioOnly = MutableStateFlow(false)
    val themeAudioOnly: StateFlow<Boolean> = _themeAudioOnly.asStateFlow()

    private val _ambientGlow = MutableStateFlow(true)
    val ambientGlow: StateFlow<Boolean> = _ambientGlow.asStateFlow()

    private val _ambientGlowIntensity = MutableStateFlow(AmbientGlowIntensity.MEDIUM)
    val ambientGlowIntensity: StateFlow<AmbientGlowIntensity> = _ambientGlowIntensity.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        val sp = app.getSharedPreferences(PrefKeys.Player.FILE, Context.MODE_PRIVATE)
        quality = sp.getInt(PrefKeys.Player.QUALITY, 0)
        _gesturesEnabled.value = sp.getBoolean(PrefKeys.Player.GESTURES, true)
        _hiddenButtons.value =
            if (sp.contains(PrefKeys.Player.HIDDEN_BUTTONS)) {
                sp
                    .getStringSet(PrefKeys.Player.HIDDEN_BUTTONS, emptySet())
                    .orEmpty()
                    .mapNotNull { name -> PlayerButton.entries.firstOrNull { it.name == name } }
                    .toSet()
            } else {
                DEFAULT_HIDDEN_BUTTONS
            }

        _progressPreference.value = sp.getFloat(PrefKeys.Player.PROGRESS_PREF, 0.85f)
        _switchOnFailure.value = sp.getBoolean(PrefKeys.Player.SWITCH_ON_FAILURE, true)
        val orientName = sp.getString(PrefKeys.Player.ORIENTATION, PlayerOrientation.Free.name)
        _defaultOrientation.value =
            PlayerOrientation.entries.firstOrNull { it.name == orientName }
                ?: PlayerOrientation.Free
        _showLoadingCircle.value = sp.getBoolean(PrefKeys.Player.SHOW_LOADING_CIRCLE, true)
        _rememberLevels.value =
            if (sp.contains(PrefKeys.Player.REMEMBER_LEVELS)) {
                sp.getBoolean(PrefKeys.Player.REMEMBER_LEVELS, false)
            } else {
                sp.getBoolean(PrefKeys.Player.LEGACY_REMEMBER_BRIGHTNESS, false) ||
                    sp.getBoolean(PrefKeys.Player.LEGACY_REMEMBER_VOLUME, false)
            }
        _brightnessValue.value = sp.getFloat(PrefKeys.Player.BRIGHTNESS_VALUE, -1f)
        _volumeValue.value = sp.getInt(PrefKeys.Player.VOLUME_VALUE, -1)
        _enablePip.value = sp.getBoolean(PrefKeys.Player.ENABLE_PIP, true)

        _autoplayEnabled.value = sp.getBoolean(PrefKeys.Player.AUTOPLAY, true)
        _controlsTimeoutMs.value = sp.getInt(PrefKeys.Player.CONTROLS_TIMEOUT, 4_000)
        _displayVolPer.value = sp.getBoolean(PrefKeys.Player.DISPLAY_VOL_PER, true)
        _invertDuration.value = sp.getBoolean(PrefKeys.Player.INVERT_DURATION, false)
        _speedPresets.value =
            sp.getStringSet(PrefKeys.Player.SPEED_PRESETS, DEFAULT_SPEED_PRESETS) ?: DEFAULT_SPEED_PRESETS
        _playerFullscreen.value = sp.getBoolean(PrefKeys.Player.PLAYER_FULLSCREEN, true)
        _reduceMotion.value = sp.getBoolean(PrefKeys.Player.REDUCE_MOTION, false)
        _alwaysUseExternal.value = sp.getBoolean(PrefKeys.Player.ALWAYS_EXTERNAL, false)
        _externalPackage.value = sp.getString(PrefKeys.Player.EXTERNAL_PACKAGE, "") ?: ""
        _swapVolumeBrightness.value = sp.getBoolean(PrefKeys.Player.SWAP_VOL_BRIGHTNESS, false)
        _swapIndicator.value = sp.getBoolean(PrefKeys.Player.SWAP_INDICATOR, false)
        _audioFocus.value = sp.getBoolean(PrefKeys.Player.AUDIO_FOCUS, true)
        _pauseOnNoisy.value = sp.getBoolean(PrefKeys.Player.PAUSE_ON_NOISY, true)
        _volumeBoost.value = sp.getBoolean(PrefKeys.Player.VOLUME_BOOST, false)
        _backgroundPlay.value = sp.getBoolean(PrefKeys.Player.BACKGROUND_PLAY, false)
        _miniPlayerFloating.value = sp.getBoolean(PrefKeys.Player.MINI_PLAYER_FLOATING, true)
        _miniPlayerFloatSnapRight.value = sp.getBoolean(PrefKeys.Player.MINI_PLAYER_FLOAT_SNAP_RIGHT, true)
        _miniPlayerFloatYFraction.value = sp.getFloat(PrefKeys.Player.MINI_PLAYER_FLOAT_Y_FRACTION, 1f).coerceIn(0f, 1f)
        _skipIntroMs.value = sp.getInt(PrefKeys.Player.SKIP_INTRO_MS, DEFAULT_SKIP_INTRO_MS).coerceIn(10_000, 300_000)
        _aniSkipEnabled.value = sp.getBoolean(PrefKeys.Player.ANISKIP_ENABLED, true)
        _autoSkipOp.value = sp.getBoolean(PrefKeys.Player.AUTO_SKIP_OP, false)
        _autoSkipEd.value = sp.getBoolean(PrefKeys.Player.AUTO_SKIP_ED, false)
        _autoSkipRecap.value = sp.getBoolean(PrefKeys.Player.AUTO_SKIP_RECAP, false)
        _skipFiller.value = sp.getBoolean(PrefKeys.Player.SKIP_FILLER, false)
        _videoEffect.value = sp.getString(PrefKeys.Player.VIDEO_EFFECT, "") ?: ""
        val bufName = sp.getString(PrefKeys.Player.PLAYBACK_BUFFER_SIZE, PlaybackBufferSize.DEFAULT.name)
        _playbackBufferSize.value =
            PlaybackBufferSize.entries.firstOrNull { it.name == bufName } ?: PlaybackBufferSize.DEFAULT
        _themeAudioOnly.value = sp.getBoolean(PrefKeys.Player.THEME_AUDIO_ONLY, false)
        _ambientGlow.value = sp.getBoolean(PrefKeys.Player.AMBIENT_GLOW, true)
        val glowName =
            sp.getString(PrefKeys.Player.AMBIENT_GLOW_INTENSITY, AmbientGlowIntensity.MEDIUM.name)
        _ambientGlowIntensity.value =
            AmbientGlowIntensity.entries.firstOrNull { it.name == glowName } ?: AmbientGlowIntensity.MEDIUM
    }

    private fun edit(block: android.content.SharedPreferences.Editor.() -> Unit) {
        appContext
            ?.getSharedPreferences(PrefKeys.Player.FILE, Context.MODE_PRIVATE)
            ?.edit()
            ?.apply(block)
            ?.apply()
    }

    fun setQuality(value: Int) {
        quality = value
        edit { putInt(PrefKeys.Player.QUALITY, value) }
    }

    fun setHiddenButtons(value: Set<PlayerButton>) {
        _hiddenButtons.value = value
        edit { putStringSet(PrefKeys.Player.HIDDEN_BUTTONS, value.map { it.name }.toSet()) }
    }

    fun setGesturesEnabled(value: Boolean) {
        _gesturesEnabled.value = value
        edit { putBoolean(PrefKeys.Player.GESTURES, value) }
    }

    fun setProgressPreference(value: Float) {
        _progressPreference.value = value
        edit { putFloat(PrefKeys.Player.PROGRESS_PREF, value) }
    }

    fun setSwitchOnFailure(value: Boolean) {
        _switchOnFailure.value = value
        edit { putBoolean(PrefKeys.Player.SWITCH_ON_FAILURE, value) }
    }

    fun setDefaultOrientation(value: PlayerOrientation) {
        _defaultOrientation.value = value
        edit { putString(PrefKeys.Player.ORIENTATION, value.name) }
    }

    fun setShowLoadingCircle(value: Boolean) {
        _showLoadingCircle.value = value
        edit { putBoolean(PrefKeys.Player.SHOW_LOADING_CIRCLE, value) }
    }

    fun setRememberLevels(value: Boolean) {
        _rememberLevels.value = value
        edit { putBoolean(PrefKeys.Player.REMEMBER_LEVELS, value) }
    }

    fun setBrightnessValue(value: Float) {
        _brightnessValue.value = value
        edit { putFloat(PrefKeys.Player.BRIGHTNESS_VALUE, value) }
    }

    fun setVolumeValue(value: Int) {
        _volumeValue.value = value
        edit { putInt(PrefKeys.Player.VOLUME_VALUE, value) }
    }

    fun setEnablePip(value: Boolean) {
        _enablePip.value = value
        edit { putBoolean(PrefKeys.Player.ENABLE_PIP, value) }
    }

    fun setAutoplayEnabled(value: Boolean) {
        _autoplayEnabled.value = value
        edit { putBoolean(PrefKeys.Player.AUTOPLAY, value) }
    }

    fun setControlsTimeoutMs(value: Int) {
        _controlsTimeoutMs.value = value
        edit { putInt(PrefKeys.Player.CONTROLS_TIMEOUT, value) }
    }

    fun setDisplayVolPer(value: Boolean) {
        _displayVolPer.value = value
        edit { putBoolean(PrefKeys.Player.DISPLAY_VOL_PER, value) }
    }

    fun setInvertDuration(value: Boolean) {
        _invertDuration.value = value
        edit { putBoolean(PrefKeys.Player.INVERT_DURATION, value) }
    }

    fun setSpeedPresets(value: Set<String>) {
        val valid = value.filter { (it.toFloatOrNull() ?: 0f) in 0.1f..5f }.toSet().ifEmpty { DEFAULT_SPEED_PRESETS }
        _speedPresets.value = valid
        edit { putStringSet(PrefKeys.Player.SPEED_PRESETS, valid) }
    }

    fun setPlayerFullscreen(value: Boolean) {
        _playerFullscreen.value = value
        edit { putBoolean(PrefKeys.Player.PLAYER_FULLSCREEN, value) }
    }

    fun setReduceMotion(value: Boolean) {
        _reduceMotion.value = value
        edit { putBoolean(PrefKeys.Player.REDUCE_MOTION, value) }
    }

    fun setAlwaysUseExternal(value: Boolean) {
        _alwaysUseExternal.value = value
        edit { putBoolean(PrefKeys.Player.ALWAYS_EXTERNAL, value) }
    }

    fun setExternalPackage(value: String) {
        _externalPackage.value = value
        edit { putString(PrefKeys.Player.EXTERNAL_PACKAGE, value) }
    }

    fun setSwapVolumeBrightness(value: Boolean) {
        _swapVolumeBrightness.value = value
        edit { putBoolean(PrefKeys.Player.SWAP_VOL_BRIGHTNESS, value) }
    }

    fun setSwapIndicator(value: Boolean) {
        _swapIndicator.value = value
        edit { putBoolean(PrefKeys.Player.SWAP_INDICATOR, value) }
    }

    fun setAudioFocus(value: Boolean) {
        _audioFocus.value = value
        edit { putBoolean(PrefKeys.Player.AUDIO_FOCUS, value) }
    }

    fun setPauseOnNoisy(value: Boolean) {
        _pauseOnNoisy.value = value
        edit { putBoolean(PrefKeys.Player.PAUSE_ON_NOISY, value) }
    }

    fun setVolumeBoost(value: Boolean) {
        _volumeBoost.value = value
        edit { putBoolean(PrefKeys.Player.VOLUME_BOOST, value) }
    }

    fun setBackgroundPlay(value: Boolean) {
        _backgroundPlay.value = value
        edit { putBoolean(PrefKeys.Player.BACKGROUND_PLAY, value) }
    }

    fun setMiniPlayerFloating(value: Boolean) {
        _miniPlayerFloating.value = value
        edit { putBoolean(PrefKeys.Player.MINI_PLAYER_FLOATING, value) }
    }

    fun setMiniPlayerFloatPosition(
        snapRight: Boolean,
        yFraction: Float,
    ) {
        val clampedY = yFraction.coerceIn(0f, 1f)
        _miniPlayerFloatSnapRight.value = snapRight
        _miniPlayerFloatYFraction.value = clampedY
        edit {
            putBoolean(PrefKeys.Player.MINI_PLAYER_FLOAT_SNAP_RIGHT, snapRight)
            putFloat(PrefKeys.Player.MINI_PLAYER_FLOAT_Y_FRACTION, clampedY)
        }
    }

    fun setSkipIntroMs(value: Int) {
        val v = value.coerceIn(10_000, 300_000)
        _skipIntroMs.value = v
        edit { putInt(PrefKeys.Player.SKIP_INTRO_MS, v) }
    }

    fun setAniSkipEnabled(value: Boolean) {
        _aniSkipEnabled.value = value
        edit { putBoolean(PrefKeys.Player.ANISKIP_ENABLED, value) }
    }

    fun setAutoSkipOp(value: Boolean) {
        _autoSkipOp.value = value
        edit { putBoolean(PrefKeys.Player.AUTO_SKIP_OP, value) }
    }

    fun setAutoSkipEd(value: Boolean) {
        _autoSkipEd.value = value
        edit { putBoolean(PrefKeys.Player.AUTO_SKIP_ED, value) }
    }

    fun setAutoSkipRecap(value: Boolean) {
        _autoSkipRecap.value = value
        edit { putBoolean(PrefKeys.Player.AUTO_SKIP_RECAP, value) }
    }

    fun setSkipFiller(value: Boolean) {
        _skipFiller.value = value
        edit { putBoolean(PrefKeys.Player.SKIP_FILLER, value) }
    }

    fun setVideoEffect(value: String) {
        _videoEffect.value = value
        edit { putString(PrefKeys.Player.VIDEO_EFFECT, value) }
    }

    fun setPlaybackBufferSize(value: PlaybackBufferSize) {
        _playbackBufferSize.value = value
        edit { putString(PrefKeys.Player.PLAYBACK_BUFFER_SIZE, value.name) }
    }

    fun setThemeAudioOnly(value: Boolean) {
        _themeAudioOnly.value = value
        edit { putBoolean(PrefKeys.Player.THEME_AUDIO_ONLY, value) }
    }

    fun setAmbientGlow(value: Boolean) {
        _ambientGlow.value = value
        edit { putBoolean(PrefKeys.Player.AMBIENT_GLOW, value) }
    }

    fun setAmbientGlowIntensity(value: AmbientGlowIntensity) {
        _ambientGlowIntensity.value = value
        edit { putString(PrefKeys.Player.AMBIENT_GLOW_INTENSITY, value.name) }
    }

    fun exportJson(): JSONObject =
        JSONObject()
            .put("quality", quality)
            .put("gesturesEnabled", _gesturesEnabled.value)
            .put("hiddenButtons", JSONArray(_hiddenButtons.value.map { it.name }))
            .put("speedPresets", JSONArray(_speedPresets.value.toList()))
            .put("progressPreference", _progressPreference.value.toDouble())
            .put("switchOnFailure", _switchOnFailure.value)
            .put("orientation", _defaultOrientation.value.name)
            .put("showLoadingCircle", _showLoadingCircle.value)
            .put("rememberLevels", _rememberLevels.value)
            .put("enablePip", _enablePip.value)
            .put("autoplay", _autoplayEnabled.value)
            .put("controlsTimeoutMs", _controlsTimeoutMs.value)
            .put("displayVolPer", _displayVolPer.value)
            .put("invertDuration", _invertDuration.value)
            .put("playerFullscreen", _playerFullscreen.value)
            .put("reduceMotion", _reduceMotion.value)
            .put("alwaysUseExternal", _alwaysUseExternal.value)
            .put("externalPackage", _externalPackage.value)
            .put("swapVolumeBrightness", _swapVolumeBrightness.value)
            .put("swapIndicator", _swapIndicator.value)
            .put("audioFocus", _audioFocus.value)
            .put("pauseOnNoisy", _pauseOnNoisy.value)
            .put("volumeBoost", _volumeBoost.value)
            .put("backgroundPlay", _backgroundPlay.value)
            .put("miniPlayerFloating", _miniPlayerFloating.value)
            .put("skipIntroMs", _skipIntroMs.value)
            .put("aniSkipEnabled", _aniSkipEnabled.value)
            .put("autoSkipOp", _autoSkipOp.value)
            .put("autoSkipEd", _autoSkipEd.value)
            .put("autoSkipRecap", _autoSkipRecap.value)
            .put("skipFiller", _skipFiller.value)
            .put("videoEffect", _videoEffect.value)
            .put("playbackBufferSize", _playbackBufferSize.value.name)
            .put("themeAudioOnly", _themeAudioOnly.value)
            .put("ambientGlow", _ambientGlow.value)
            .put("ambientGlowIntensity", _ambientGlowIntensity.value.name)

    fun restoreJson(o: JSONObject) {
        if (o.has("quality")) setQuality(o.optInt("quality", quality).coerceAtLeast(0))
        if (o.has("gesturesEnabled")) setGesturesEnabled(o.optBoolean("gesturesEnabled"))
        o.optJSONArray("hiddenButtons")?.let { arr ->
            val names = (0 until arr.length()).map { arr.optString(it) }.toSet()
            setHiddenButtons(PlayerButton.entries.filter { it.name in names }.toSet())
        }
        o.optJSONArray("speedPresets")?.let { arr ->
            val presets = (0 until arr.length()).map { arr.optString(it) }.toSet()
            if (presets.isNotEmpty()) setSpeedPresets(presets)
        }
        if (o.has("progressPreference")) {
            val v = o.optDouble("progressPreference", _progressPreference.value.toDouble()).toFloat()
            if (v in 0.7f..1f) setProgressPreference(v)
        }
        if (o.has("switchOnFailure")) setSwitchOnFailure(o.optBoolean("switchOnFailure"))
        PlayerOrientation.entries.firstOrNull { it.name == o.optString("orientation") }?.let(::setDefaultOrientation)
        if (o.has("showLoadingCircle")) setShowLoadingCircle(o.optBoolean("showLoadingCircle"))
        if (o.has("rememberLevels")) setRememberLevels(o.optBoolean("rememberLevels"))
        if (o.has("enablePip")) setEnablePip(o.optBoolean("enablePip"))
        if (o.has("autoplay")) setAutoplayEnabled(o.optBoolean("autoplay"))
        if (o.has("controlsTimeoutMs")) {
            setControlsTimeoutMs(o.optInt("controlsTimeoutMs", _controlsTimeoutMs.value).coerceIn(2_000, 10_000))
        }
        if (o.has("displayVolPer")) setDisplayVolPer(o.optBoolean("displayVolPer"))
        if (o.has("invertDuration")) setInvertDuration(o.optBoolean("invertDuration"))
        if (o.has("playerFullscreen")) setPlayerFullscreen(o.optBoolean("playerFullscreen"))
        if (o.has("reduceMotion")) setReduceMotion(o.optBoolean("reduceMotion"))
        if (o.has("alwaysUseExternal")) setAlwaysUseExternal(o.optBoolean("alwaysUseExternal"))
        if (o.has("externalPackage")) setExternalPackage(o.optString("externalPackage"))
        if (o.has("swapVolumeBrightness")) setSwapVolumeBrightness(o.optBoolean("swapVolumeBrightness"))
        if (o.has("swapIndicator")) setSwapIndicator(o.optBoolean("swapIndicator"))
        if (o.has("audioFocus")) setAudioFocus(o.optBoolean("audioFocus"))
        if (o.has("pauseOnNoisy")) setPauseOnNoisy(o.optBoolean("pauseOnNoisy"))
        if (o.has("volumeBoost")) setVolumeBoost(o.optBoolean("volumeBoost"))
        if (o.has("backgroundPlay")) setBackgroundPlay(o.optBoolean("backgroundPlay"))
        if (o.has("miniPlayerFloating")) setMiniPlayerFloating(o.optBoolean("miniPlayerFloating"))
        if (o.has("skipIntroMs")) setSkipIntroMs(o.optInt("skipIntroMs", _skipIntroMs.value))
        if (o.has("aniSkipEnabled")) setAniSkipEnabled(o.optBoolean("aniSkipEnabled"))
        if (o.has("autoSkipOp")) setAutoSkipOp(o.optBoolean("autoSkipOp"))
        if (o.has("autoSkipEd")) setAutoSkipEd(o.optBoolean("autoSkipEd"))
        if (o.has("autoSkipRecap")) setAutoSkipRecap(o.optBoolean("autoSkipRecap"))
        if (o.has("skipFiller")) setSkipFiller(o.optBoolean("skipFiller"))
        if (o.has("videoEffect")) setVideoEffect(o.optString("videoEffect"))
        PlaybackBufferSize.entries
            .firstOrNull {
                it.name == o.optString(
                    "playbackBufferSize",
                )
            }?.let(::setPlaybackBufferSize)
        if (o.has("themeAudioOnly")) setThemeAudioOnly(o.optBoolean("themeAudioOnly"))
        if (o.has("ambientGlow")) setAmbientGlow(o.optBoolean("ambientGlow"))
        AmbientGlowIntensity.entries
            .firstOrNull { it.name == o.optString("ambientGlowIntensity") }
            ?.let(::setAmbientGlowIntensity)
    }
}
