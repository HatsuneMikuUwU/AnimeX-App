@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.anilist

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.tracker.ListStats
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.profile.BarCard
import com.uwu.animex.ui.profile.DonutCard
import com.uwu.animex.ui.profile.TrackerHighlightGrid
import com.uwu.animex.ui.profile.RankCard
import com.uwu.animex.ui.profile.StatMode
import com.uwu.animex.ui.profile.StatsPlaceholder
import com.uwu.animex.ui.profile.fmt
import com.uwu.animex.ui.profile.formatLabel
import com.uwu.animex.ui.profile.statusColors
import com.uwu.animex.ui.profile.toSlices
import java.util.Locale

@Composable
internal fun AniListStatsSection(
    stats: ListStats?,
    loading: Boolean,
    onRetry: () -> Unit,
) {
    AnimatedContent(
        targetState = stats,
        contentKey = { it != null },
        transitionSpec = { AppMotion.fadeThrough() },
        label = "ani-stats",
    ) { s ->
        if (s == null) {
            StatsPlaceholder(loading, onRetry, message = AppStrings.get(R.string.str_failed_to_load_anilist_stats))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AniHighlightGrid(s)
                DonutCard(
                    AppStrings.get(R.string.str_status_distribution),
                    AppStrings.get(R.string.str_total_anime),
                    s.statuses.toSlices(::statusLabel, statusColors()),
                )
                BarCard(AppStrings.get(R.string.str_score), listOf(StatMode.TITLES, StatMode.TIME), s.scores, label = {
                    it.key
                        ?: "?"
                })
                BarCard(
                    AppStrings.get(R.string.str_episode_count),
                    StatMode.entries,
                    s.lengths,
                    label = { it.key ?: "?" },
                )
                DonutCard(
                    AppStrings.get(R.string.str_format_distribution),
                    AppStrings.get(R.string.str_total_anime),
                    s.formats.toSlices(::formatLabel, emptyMap()),
                )
                DonutCard(
                    AppStrings.get(R.string.str_country_of_origin),
                    AppStrings.get(R.string.str_total_anime),
                    s.countries.toSlices(::countryLabel, emptyMap()),
                )
                BarCard(AppStrings.get(R.string.str_release_year), StatMode.entries, s.releaseYears, label = {
                    it.key
                        ?: "?"
                })
                BarCard(
                    AppStrings.get(R.string.str_watch_year),
                    StatMode.entries,
                    s.startYears,
                    label = { it.key ?: "?" },
                )
                RankCard("Genre", s.genres)
                RankCard("Tag", s.tags)
                RankCard(AppStrings.get(R.string.str_studios), s.studios)
                RankCard(AppStrings.get(R.string.str_staff), s.staff)
                RankCard(AppStrings.get(R.string.str_voice_actors), s.voiceActors)
            }
        }
    }
}

@Composable
private fun AniHighlightGrid(s: ListStats) {
    TrackerHighlightGrid(
        meanScore = fmt(s.meanScore),
        totalAnime = s.count.toString(),
        episodes = s.episodes.toString(),
        daysWatched = "%.2f".format(Locale.US, s.minutes / 1440.0),
        daysPlanned = "%.2f".format(Locale.US, s.plannedMinutes / 1440.0),
        standardDeviation = fmt(s.standardDeviation),
        ratedAnime = s.scores.sumOf { it.count }.toString(),
        rewatches = s.totalRewatches?.toString() ?: "0",
    )
}

private fun statusLabel(key: String?) =
    when (key) {
        "CURRENT" -> AppStrings.get(R.string.str_watching)
        "COMPLETED" -> AppStrings.get(R.string.str_completed)
        "PAUSED" -> AppStrings.get(R.string.str_on_hold)
        "DROPPED" -> AppStrings.get(R.string.str_dropped)
        "PLANNING" -> AppStrings.get(R.string.episode_channel_plan_to_watch_name)
        "REPEATING" -> AppStrings.get(R.string.str_rewatching)
        else -> key ?: "?"
    }

private fun countryLabel(key: String?) =
    when (key) {
        "JP" -> AppStrings.get(R.string.str_country_japan)
        "CN" -> AppStrings.get(R.string.str_country_china)
        "KR" -> AppStrings.get(R.string.str_country_south_korea)
        "TW" -> AppStrings.get(R.string.str_country_taiwan)
        else -> key ?: "?"
    }
