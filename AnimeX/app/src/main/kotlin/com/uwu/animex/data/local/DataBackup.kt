package com.uwu.animex.data.local

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.uwu.animex.R
import com.uwu.animex.core.notification.NotificationPrefs
import com.uwu.animex.data.local.db.AnimeDatabase
import com.uwu.animex.data.local.db.BookmarkEntity
import com.uwu.animex.data.local.db.EpisodeAlertEntity
import com.uwu.animex.data.local.db.HistoryEntity
import com.uwu.animex.data.local.db.ProgressEntity
import com.uwu.animex.data.local.db.SearchHistoryEntity
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.data.tracker.SyncSourcePref
import com.uwu.animex.ui.background.BackgroundType
import com.uwu.animex.ui.background.RandomInterval
import com.uwu.animex.ui.theme.coerceToColorAnimMs
import com.uwu.animex.ui.theme.coerceToFontScale
import com.uwu.animex.ui.theme.coerceToHomeCardScale
import com.uwu.animex.ui.theme.coerceToUiScale
import com.uwu.animex.ui.util.RefreshRateType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DataBackup {
    private const val APP = "AnimeX"
    private const val FORMAT = 1

    data class Summary(
        val bookmarks: Int,
        val history: Int,
        val progress: Int,
        val searches: Int,
        val alerts: Int,
        val restoredLanguage: AppLanguage? = null,
    ) {
        val total get() = bookmarks + history + progress + searches + alerts
    }

    class InvalidBackupException(
        message: String,
    ) : Exception(message)

    fun suggestedFileName(): String =
        "AnimeX-backup-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"

    suspend fun export(
        context: Context,
        uri: Uri,
    ): Summary =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val dao = AnimeDatabase.get(app).animeDao()

            val bookmarks = dao.getAllBookmarks()
            val history = dao.getAllHistory()
            val progress = dao.getAllProgress()
            val searches = dao.getAllSearchHistory()
            val alerts = dao.getEpisodeAlerts()
            val a = Appearance.settings.value
            val n = NotificationPrefs.state.value

            val root =
                JSONObject()
                    .put("app", APP)
                    .put("format", FORMAT)
                    .put("createdAt", System.currentTimeMillis())
                    .put("language", AppLanguagePrefs.language.value.name)
                    .put(
                        "appearance",
                        JSONObject()
                            .put("mode", a.mode.name)
                            .put("dynamicColor", a.dynamicColor)
                            .put("accent", a.accent.name)
                            .put("amoled", a.amoled)
                            .put("blur", a.blur)
                            .put("barEffect", a.barEffect.name)
                            .put("navigationBarStyle", a.navigationBarStyle.name)
                            .put("progressiveBlur", a.progressiveBlur)
                            .put("progressiveBlurRadius", a.progressiveBlurRadius)
                            .put("paletteStyle", a.paletteStyle.name)
                            .put("colorSpec", a.colorSpec.name)
                            .put("contrast", a.contrast.toDouble())
                            .put("customSeed", a.customSeed)
                            .put("cmfTertiarySeed", a.cmfTertiarySeed)
                            .put(
                                "roleOverrides",
                                JSONObject()
                                    .put("primary", a.roleOverrides.primary)
                                    .put("secondary", a.roleOverrides.secondary)
                                    .put("tertiary", a.roleOverrides.tertiary)
                                    .put("neutral", a.roleOverrides.neutral)
                                    .put("neutralVariant", a.roleOverrides.neutralVariant)
                                    .put("error", a.roleOverrides.error),
                            ).put("animateColorChange", a.animateColorChange)
                            .put("colorAnimationMs", a.colorAnimationMs)
                            .put("uiScale", a.uiScale.toDouble())
                            .put("fontScale", a.fontScale.toDouble())
                            .put("autoScaleUi", a.autoScaleUi)
                            .put("homeCardScale", a.homeCardScale.toDouble())
                            .put("compactNumbers", a.compactNumbers)
                            .put("hideStats", a.hideStats)
                            .put("hapticsEnabled", a.hapticsEnabled)
                            .put("refreshRateHz", a.refreshRateHz)
                            .put("refreshRateType", a.refreshRateType.name)
                            .put("backgroundType", a.backgroundType.name)
                            .put("backgroundParallax", a.backgroundParallax)
                            .put("randomInterval", a.randomInterval.name)
                            .put("seasonalThemes", a.seasonalThemes)
                            .put("predictiveBackAnimation", a.predictiveBackAnimation.value)
                            .put("predictiveBackExitDirection", a.predictiveBackExitDirection.value)
                            .put(
                                "appFontFamily",
                                if (a.appFontFamily == AppFontFamily.CUSTOM) {
                                    AppFontFamily.GOOGLE_SANS_FLEX.name
                                } else {
                                    a.appFontFamily.name
                                },
                            ),
                    ).put("player", PlayerPrefs.exportJson())
                    .put("homeSections", HomeSectionPrefs.exportJson())
                    .put(
                        "notifications",
                        JSONObject()
                            .put("enabled", n.enabled)
                            .put("episodes", n.episodes)
                            .put("appUpdates", n.appUpdates)
                            .put("prereleases", n.prereleases)
                            .put("discussions", n.discussions),
                    ).put(
                        "animeinAccount",
                        JSONObject()
                            .put("enabled", AnimeinAccountPrefs.enabled.value),
                    ).put(
                        "cuplix",
                        JSONObject()
                            .put("enabled", CuplixPrefs.enabled.value)
                            .put("muted", CuplixPrefs.muted.value),
                    ).put(
                        "nekopoi",
                        JSONObject()
                            .put("enabled", NekopoiPrefs.enabled.value),
                    ).put(
                        "sync",
                        JSONObject()
                            .put("source", SyncSourcePref.source.value.name)
                            .put("mirror", SyncSourcePref.mirror.value),
                    ).put("bookmarks", JSONArray(bookmarks.map { it.toJson() }))
                    .put("history", JSONArray(history.map { it.toJson() }))
                    .put("progress", JSONArray(progress.map { it.toJson() }))
                    .put("searchHistory", JSONArray(searches.map { it.toJson() }))
                    .put("episodeAlerts", JSONArray(alerts.map { it.toJson() }))

            val out =
                app.contentResolver.openOutputStream(uri, "wt")
                    ?: throw java.io.IOException(AppStrings.get(R.string.str_failed_to_open_destination_file))
            out.use { it.write(root.toString().toByteArray(Charsets.UTF_8)) }

            Summary(bookmarks.size, history.size, progress.size, searches.size, alerts.size)
        }

    suspend fun restore(
        context: Context,
        uri: Uri,
    ): Summary =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val text =
                app.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                    ?: throw java.io.IOException(AppStrings.get(R.string.str_failed_to_open_backup_file))

            val root =
                try {
                    JSONObject(text)
                } catch (_: Exception) {
                    throw InvalidBackupException(AppStrings.get(R.string.str_file_is_not_a_valid_animex))
                }
            if (root.optString("app") != APP) {
                throw InvalidBackupException(AppStrings.get(R.string.str_file_is_not_a_valid_animex))
            }
            if (root.optInt("format", 0) > FORMAT) {
                throw InvalidBackupException(
                    AppStrings.get(R.string.str_this_backup_was_created_by_a),
                )
            }

            val bookmarks = root.objects("bookmarks").mapNotNull { it.toBookmark() }
            val history = root.objects("history").mapNotNull { it.toHistory() }
            val progress = root.objects("progress").mapNotNull { it.toProgress() }
            val searches = root.objects("searchHistory").mapNotNull { it.toSearch() }
            val alerts = root.objects("episodeAlerts").mapNotNull { it.toAlert() }
            val appearanceObj = root.optJSONObject("appearance")
            val appearance = appearanceObj?.toAppearance()
            val player = root.optJSONObject("player")
            val homeSections = root.optJSONObject("homeSections")
            val notifications = root.optJSONObject("notifications")
            val animeinAccount = root.optJSONObject("animeinAccount") ?: root.optJSONObject("community")
            val cuplix = root.optJSONObject("cuplix")
            val nekopoi = root.optJSONObject("nekopoi")
            val sync = root.optJSONObject("sync")

            val database = AnimeDatabase.get(app)
            val dao = database.animeDao()
            database.withTransaction {
                dao.upsertBookmarks(bookmarks)
                dao.upsertHistoryAll(history)
                dao.upsertProgressAll(progress)
                dao.upsertSearches(searches)
                dao.upsertEpisodeAlerts(alerts)
                dao.trimHistory()
                dao.trimProgress()
                dao.trimSearch()
            }
            if (appearance != null) {
                Appearance.restore(appearance)
                if (appearanceObj.has("uiScale")) Appearance.setUiScale(appearance.uiScale)
                if (appearanceObj.has("fontScale")) Appearance.setFontScale(appearance.fontScale)
                if (appearanceObj.has("autoScaleUi")) Appearance.setAutoScaleUi(appearance.autoScaleUi)
            }
            if (player != null) PlayerPrefs.restoreJson(player)
            if (homeSections != null) HomeSectionPrefs.restoreJson(homeSections)
            if (notifications != null) {
                NotificationPrefs.update {
                    copy(
                        enabled = notifications.optBoolean("enabled", enabled),
                        episodes = notifications.optBoolean("episodes", episodes),
                        appUpdates = notifications.optBoolean("appUpdates", appUpdates),
                        prereleases = notifications.optBoolean("prereleases", prereleases),
                        discussions = notifications.optBoolean("discussions", discussions),
                    )
                }
            }
            if (animeinAccount != null && animeinAccount.has("enabled")) {
                AnimeinAccountPrefs.setEnabled(animeinAccount.optBoolean("enabled"))
            }
            if (cuplix != null) {
                if (cuplix.has("enabled")) CuplixPrefs.setEnabled(cuplix.optBoolean("enabled"))
                if (cuplix.has("muted")) CuplixPrefs.setMuted(cuplix.optBoolean("muted"))
            }
            if (nekopoi != null && nekopoi.has("enabled")) {
                NekopoiPrefs.setEnabled(nekopoi.optBoolean("enabled"))
            }
            if (sync != null) {
                runCatching { SyncSource.valueOf(sync.optString("source")) }.getOrNull()?.let(SyncSourcePref::set)
                if (sync.has("mirror")) SyncSourcePref.setMirror(sync.optBoolean("mirror"))
            }
            val restoredLang = root.str("language")?.takeIf { it.isNotBlank() }?.let(AppLanguage::fromName)

            Summary(bookmarks.size, history.size, progress.size, searches.size, alerts.size, restoredLang)
        }

    private fun JSONObject.str(key: String): String? = if (isNull(key)) null else optString(key).takeIf { has(key) }

    private fun JSONObject.objects(key: String): List<JSONObject> {
        val arr = optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    private fun BookmarkEntity.toJson() =
        JSONObject()
            .put("movieId", movieId)
            .put("title", title)
            .put("imagePoster", imagePoster)
            .put("imageCover", imageCover)
            .put("type", type)
            .put("year", year)
            .put("genre", genre)
            .put("studio", studio)
            .put("status", status)
            .put("updatedAt", updatedAt)

    private fun JSONObject.toBookmark(): BookmarkEntity? {
        val id = str("movieId") ?: return null

        val status = str("status")?.takeIf { it.isNotBlank() } ?: return null
        return BookmarkEntity(
            movieId = id,
            title = str("title"),
            imagePoster = str("imagePoster"),
            imageCover = str("imageCover"),
            type = str("type"),
            year = str("year"),
            genre = str("genre"),
            studio = str("studio"),
            status = status,
            updatedAt = optLong("updatedAt", System.currentTimeMillis()),
        )
    }

    private fun HistoryEntity.toJson() =
        JSONObject()
            .put("movieId", movieId)
            .put("title", title)
            .put("imagePoster", imagePoster)
            .put("imageCover", imageCover)
            .put("type", type)
            .put("year", year)
            .put("status", status)
            .put("genre", genre)
            .put("studio", studio)
            .put("views", views)
            .put("favorites", favorites)
            .put("airedStart", airedStart)
            .put("airedEnd", airedEnd)
            .put("day", day)
            .put("time", time)
            .put("episodeIndex", episodeIndex)
            .put("episodeId", episodeId)
            .put("watchedAt", watchedAt)

    private fun JSONObject.toHistory(): HistoryEntity? {
        val id = str("movieId") ?: return null
        return HistoryEntity(
            movieId = id,
            title = str("title"),
            imagePoster = str("imagePoster"),
            imageCover = str("imageCover"),
            type = str("type"),
            year = str("year"),
            status = str("status"),
            genre = str("genre"),
            studio = str("studio"),
            views = str("views"),
            favorites = str("favorites"),
            airedStart = str("airedStart"),
            airedEnd = str("airedEnd"),
            day = str("day"),
            time = str("time"),
            episodeIndex = str("episodeIndex"),
            episodeId = str("episodeId"),
            watchedAt = optLong("watchedAt", System.currentTimeMillis()),
        )
    }

    private fun ProgressEntity.toJson() =
        JSONObject()
            .put("episodeId", episodeId)
            .put("positionMs", positionMs)
            .put("durationMs", durationMs)
            .put("updatedAt", updatedAt)

    private fun JSONObject.toProgress(): ProgressEntity? {
        val id = str("episodeId") ?: return null
        return ProgressEntity(
            episodeId = id,
            positionMs = optLong("positionMs", 0L),
            durationMs = optLong("durationMs", 0L),
            updatedAt = optLong("updatedAt", System.currentTimeMillis()),
        )
    }

    private fun SearchHistoryEntity.toJson() =
        JSONObject()
            .put("query", query)
            .put("searchedAt", searchedAt)

    private fun JSONObject.toSearch(): SearchHistoryEntity? {
        val q = str("query")?.takeIf { it.isNotBlank() } ?: return null
        return SearchHistoryEntity(query = q, searchedAt = optLong("searchedAt", System.currentTimeMillis()))
    }

    private fun EpisodeAlertEntity.toJson() =
        JSONObject()
            .put("movieId", movieId)
            .put("title", title)
            .put("imagePoster", imagePoster)
            .put("lastEpisode", lastEpisode)
            .put("createdAt", createdAt)

    private fun JSONObject.toAlert(): EpisodeAlertEntity? {
        val id = str("movieId") ?: return null
        return EpisodeAlertEntity(
            movieId = id,
            title = str("title"),
            imagePoster = str("imagePoster"),
            lastEpisode = optInt("lastEpisode", 0),
            createdAt = optLong("createdAt", System.currentTimeMillis()),
        )
    }

    private fun JSONObject.toAppearance(): AppearanceSettings {
        val d = AppearanceSettings()
        return AppearanceSettings(
            mode = runCatching { ThemeMode.valueOf(optString("mode")) }.getOrDefault(d.mode),
            dynamicColor = optBoolean("dynamicColor", d.dynamicColor),
            accent = runCatching { AccentPalette.valueOf(optString("accent")) }.getOrDefault(d.accent),
            amoled = optBoolean("amoled", d.amoled),
            blur = optBoolean("blur", d.blur),
            barEffect = runCatching { BarEffect.valueOf(optString("barEffect")) }.getOrDefault(d.barEffect),
            navigationBarStyle =
                runCatching { NavigationBarStyle.valueOf(optString("navigationBarStyle")) }
                    .getOrDefault(d.navigationBarStyle),
            progressiveBlur = optBoolean("progressiveBlur", d.progressiveBlur),
            progressiveBlurRadius =
                optInt("progressiveBlurRadius", d.progressiveBlurRadius)
                    .coerceIn(PROGRESSIVE_BLUR_RADIUS_MIN, PROGRESSIVE_BLUR_RADIUS_MAX),
            paletteStyle = runCatching { PaletteStyle.valueOf(optString("paletteStyle")) }.getOrDefault(d.paletteStyle),
            colorSpec = runCatching { ColorSpec.valueOf(optString("colorSpec")) }.getOrDefault(d.colorSpec),
            contrast = optDouble("contrast", d.contrast.toDouble()).toFloat().coerceToContrast(),
            customSeed = optInt("customSeed", d.customSeed),
            cmfTertiarySeed = optInt("cmfTertiarySeed", d.cmfTertiarySeed),
            roleOverrides =
                optJSONObject("roleOverrides")?.let {
                    RoleOverrides(
                        primary = it.optInt("primary", 0),
                        secondary = it.optInt("secondary", 0),
                        tertiary = it.optInt("tertiary", 0),
                        neutral = it.optInt("neutral", 0),
                        neutralVariant = it.optInt("neutralVariant", 0),
                        error = it.optInt("error", 0),
                    )
                } ?: d.roleOverrides,
            animateColorChange = optBoolean("animateColorChange", d.animateColorChange),
            colorAnimationMs = optInt("colorAnimationMs", d.colorAnimationMs).coerceToColorAnimMs(),
            uiScale = optDouble("uiScale", d.uiScale.toDouble()).toFloat().coerceToUiScale(),
            fontScale = optDouble("fontScale", d.fontScale.toDouble()).toFloat().coerceToFontScale(),
            autoScaleUi = optBoolean("autoScaleUi", d.autoScaleUi),
            homeCardScale = optDouble("homeCardScale", d.homeCardScale.toDouble()).toFloat().coerceToHomeCardScale(),
            compactNumbers = optBoolean("compactNumbers", d.compactNumbers),
            hideStats = optBoolean("hideStats", d.hideStats),
            hapticsEnabled = optBoolean("hapticsEnabled", d.hapticsEnabled),
            refreshRateHz = optInt("refreshRateHz", d.refreshRateHz).coerceAtLeast(0),
            refreshRateType =
                runCatching { RefreshRateType.valueOf(optString("refreshRateType")) }.getOrDefault(d.refreshRateType),
            backgroundType =
                runCatching { BackgroundType.valueOf(optString("backgroundType")) }.getOrDefault(d.backgroundType),
            backgroundParallax = optBoolean("backgroundParallax", d.backgroundParallax),
            randomInterval =
                runCatching { RandomInterval.valueOf(optString("randomInterval")) }.getOrDefault(d.randomInterval),
            seasonalThemes = optBoolean("seasonalThemes", d.seasonalThemes),
            predictiveBackAnimation =
                PredictiveBackAnimation.fromValueOrDefault(
                    optString("predictiveBackAnimation", d.predictiveBackAnimation.value),
                ),
            predictiveBackExitDirection =
                PredictiveBackExitDirection.fromValueOrDefault(
                    optString("predictiveBackExitDirection", d.predictiveBackExitDirection.value),
                ),
            appFontFamily =
                runCatching { AppFontFamily.valueOf(optString("appFontFamily")) }
                    .getOrDefault(d.appFontFamily),
        )
    }
}
