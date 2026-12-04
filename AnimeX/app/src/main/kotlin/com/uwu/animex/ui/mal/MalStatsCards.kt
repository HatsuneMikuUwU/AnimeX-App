@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.mal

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.mal.MalStats
import com.uwu.animex.data.tracker.ListStats
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.profile.BarCard
import com.uwu.animex.ui.profile.DonutCard
import com.uwu.animex.ui.profile.HighlightTile
import com.uwu.animex.ui.profile.RankCard
import com.uwu.animex.ui.profile.StatMode
import com.uwu.animex.ui.profile.StatSlice
import com.uwu.animex.ui.profile.StatsPlaceholder
import com.uwu.animex.ui.profile.fmt
import com.uwu.animex.ui.profile.formatLabel
import com.uwu.animex.ui.profile.statusColors
import com.uwu.animex.ui.profile.toSlices
import java.util.Locale

@Composable
internal fun MalStatsSection(
    malStats: MalStats?,
    s: ListStats,
    libraryLoading: Boolean,
    libraryFailed: Boolean,
    onRetry: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MalHighlightGrid(malStats, s)
        DonutCard(stringResource(R.string.stats_status_distribution), stringResource(R.string.stats_total_anime), malStats.toStatusSlices())
        AnimatedContent(
            targetState = libraryLoading || libraryFailed,
            transitionSpec = { AppMotion.fadeThrough() },
            label = "mal-stats-library",
        ) { placeholder ->
            if (placeholder) {
                StatsPlaceholder(loading = libraryLoading, onRetry = onRetry, message = stringResource(R.string.stats_mal_failed))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BarCard(stringResource(R.string.stats_score), listOf(StatMode.TITLES, StatMode.TIME), s.scores, label = { it.key ?: "?" })
                    BarCard(stringResource(R.string.stats_episode_count), StatMode.entries, s.lengths, label = { it.key ?: "?" })
                    DonutCard(stringResource(R.string.stats_format_distribution), stringResource(R.string.stats_total_anime), s.formats.toSlices(::formatLabel, emptyMap()))
                    BarCard(stringResource(R.string.stats_release_year), StatMode.entries, s.releaseYears, label = { it.key ?: "?" })
                    BarCard(stringResource(R.string.stats_year_watched), StatMode.entries, s.startYears, label = { it.key ?: "?" })
                    RankCard(stringResource(R.string.stats_genres), s.genres)
                    RankCard(stringResource(R.string.stats_studios), s.studios)
                }
            }
        }
    }
}

@Composable
private fun MalHighlightGrid(
    malStats: MalStats?,
    s: ListStats,
) {
    val cs = MaterialTheme.colorScheme
    val big = 36.dp
    val small = 12.dp
    val topLeaning = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = big, bottomStart = small)
    val topMirrored = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = big)
    val midLeaning = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = big, bottomStart = small)
    val midMirrored = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = small, bottomStart = big)
    val botLeaning = RoundedCornerShape(topStart = small, topEnd = big, bottomEnd = small, bottomStart = big)
    val botMirrored = RoundedCornerShape(topStart = big, topEnd = small, bottomEnd = big, bottomStart = small)

    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.Star,
                fmt(malStats?.mean_score ?: s.meanScore),
                stringResource(R.string.stats_average_score),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                topLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.AutoMirrored.Outlined.List,
                (malStats?.num_items ?: s.count).toString(),
                stringResource(R.string.stats_total_anime),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                topMirrored,
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.PlayCircleOutline,
                (malStats?.num_episodes ?: s.episodes).toString(),
                stringResource(R.string.stats_episodes),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                midLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.Event,
                "%.2f".format(Locale.US, malStats?.num_days ?: s.minutes / 1440.0),
                stringResource(R.string.stats_days_watched),
                cs.primaryContainer,
                cs.onPrimaryContainer,
                midMirrored,
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.Schedule,
                "%.2f".format(Locale.US, s.plannedMinutes / 1440.0),
                stringResource(R.string.stats_days_planned),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                midLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.Info,
                fmt(s.standardDeviation),
                stringResource(R.string.stats_std_deviation),
                cs.tertiaryContainer,
                cs.onTertiaryContainer,
                midMirrored,
                Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightTile(
                Icons.Outlined.StarBorder,
                s.scores.sumOf { it.count }.toString(),
                "Anime dinilai",
                cs.primaryContainer,
                cs.onPrimaryContainer,
                botLeaning,
                Modifier.weight(1f),
            )
            HighlightTile(
                Icons.Outlined.Repeat,
                malStats?.num_times_rewatched?.toString() ?: "—",
                stringResource(R.string.stats_rewatched),
                cs.secondaryContainer,
                cs.onSecondaryContainer,
                botMirrored,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MalStats?.toStatusSlices(): List<StatSlice> {
    val colors = statusColors()
    return listOf(
        StatSlice("Lagi Nonton", this?.num_items_watching ?: 0, colors.getValue("CURRENT")),
        StatSlice("Selesai", this?.num_items_completed ?: 0, colors.getValue("COMPLETED")),
        StatSlice("Ditunda", this?.num_items_on_hold ?: 0, colors.getValue("PAUSED")),
        StatSlice("Dihentikan", this?.num_items_dropped ?: 0, colors.getValue("DROPPED")),
        StatSlice("Mau Ditonton", this?.num_items_plan_to_watch ?: 0, colors.getValue("PLANNING")),
    )
}
