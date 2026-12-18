@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZipInfo
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverride
import com.uwu.animex.data.local.History
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.user.AnimeinHistoryItem
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.EpisodeMetaChip
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.resolvedPoster
import top.yukonga.miuix.kmp.squircle.squircleClip

@Composable
internal fun AnimeinMovieListSection(
    items: List<Movie>,
    artworkOverrides: Map<String, ArtworkOverride>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    loadingMore: Boolean,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptyDescription: String,
    errorMessage: String,
    onRetry: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = Triple(items.isEmpty(), loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-movie-list",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> {
                AnimeinMovieListPlaceholder()
            }
            empty && err != null -> {
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = errorMessage,
                    detail = err,
                )
            }
            empty -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        emptyIcon,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        emptyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        emptyDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items.forEachIndexed { index, movie ->
                        val metaChips =
                            listOfNotNull(
                                movie.type
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                    ?.let(AppStrings::animeType),
                                movie.status
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                    ?.let(AppStrings::airingStatus),
                                movie.year
                                    ?.trim()
                                    ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" },
                            )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .hapticClick {
                                    movie.id?.takeIf { it.isNotBlank() }?.let(onOpenDetail)
                                }.clip(groupedItemShape(index, items.size))
                                .cardBackground()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Poster(
                                movie.resolvedPoster(artworkOverrides),
                                Modifier.size(48.dp, 68.dp),
                                12.dp,
                                keepPrevious = true,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    movie.title.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (metaChips.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(top = 2.dp),
                                    ) {
                                        metaChips.forEach { info ->
                                            EpisodeMetaChip(
                                                label = info,
                                                containerColor = cs.surfaceContainerHighest,
                                                contentColor = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (loadingMore) {
                        repeat(2) { i ->
                            AnimeinMoviePlaceholderRow(index = i, count = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AnimeinHistoryListSection(
    items: List<AnimeinHistoryItem>,
    movies: List<Movie>,
    aniZipMap: Map<String, AniZipInfo>,
    artworkOverrides: Map<String, ArtworkOverride>,
    loading: Boolean,
    loaded: Boolean,
    error: String?,
    removingIds: Set<String>,
    onRetry: () -> Unit,
    onOpenMovie: (String) -> Unit,
    onOpenItem: (AnimeinHistoryItem) -> Unit,
    onRemoveItem: (AnimeinHistoryItem) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isEmpty = items.isEmpty() && movies.isEmpty()
    val latestEpisodeByMovie =
        remember(items) {
            buildMap<String, String> {
                items.forEach { ep ->
                    val mid = ep.id_movie?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                    val idx = ep.index?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
                    putIfAbsent(mid, idx)
                }
            }
        }
    AnimatedContent(
        targetState = Triple(isEmpty, loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-history-list",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> {
                AnimeinHistoryListPlaceholder()
            }
            empty && err != null -> {
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = AppStrings.get(R.string.str_failed_to_load_animein_history),
                    detail = err,
                )
            }
            empty -> {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.History,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_animein_history),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_animein_history_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (items.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = items,
                                key = { it.id_history ?: "${it.id_movie}-${it.id}-${it.key_time_stream}" },
                            ) { item ->
                                val hid = item.id_history.orEmpty()
                                val epNum = item.index?.trim()?.toIntOrNull()
                                val aniZipEp =
                                    if (epNum != null) {
                                        item.id_movie
                                            ?.let { aniZipMap[it] }
                                            ?.episodes
                                            ?.get(epNum)
                                    } else {
                                        null
                                    }
                                val overrideArt = item.id_movie?.let { artworkOverrides[it] }
                                val thumbUrl =
                                    aniZipEp?.image?.takeIf { it.isNotBlank() }
                                        ?: item.image?.takeIf { it.isNotBlank() }
                                        ?: overrideArt?.cover?.takeIf { it.isNotBlank() }
                                        ?: overrideArt?.poster?.takeIf { it.isNotBlank() }
                                val epIdx = item.index?.trim()?.takeIf { it.isNotBlank() }
                                val removing = hid in removingIds
                                Row(
                                    modifier =
                                        Modifier
                                            .width(220.dp)
                                            .hapticClick(enabled = !removing) { onOpenItem(item) }
                                            .squircleClip(16.dp)
                                            .cardBackground()
                                            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(Modifier.size(72.dp, 48.dp)) {
                                        Poster(
                                            url = thumbUrl,
                                            modifier = Modifier.size(72.dp, 48.dp),
                                            radius = 10.dp,
                                            keepPrevious = true,
                                        )
                                        if (epIdx != null) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(3.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color.Black.copy(alpha = 0.72f))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                            ) {
                                                Text(
                                                    text = "Ep $epIdx",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = item.movie?.takeIf { it.isNotBlank() } ?: item.title.orEmpty(),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub =
                                            item.key_time_stream?.takeIf { it.isNotBlank() }
                                                ?: epIdx?.let { "Episode $it" }
                                                ?: ""
                                        if (sub.isNotBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (hid.isNotBlank()) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        enabled = !removing,
                                                        onClick = hapticClick { onRemoveItem(item) },
                                                    ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Outlined.Close,
                                                contentDescription = AppStrings.get(R.string.str_remove_from_history),
                                                modifier = Modifier.size(16.dp),
                                                tint = cs.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (movies.isNotEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            movies.forEachIndexed { index, movie ->
                                val mid = movie.id?.takeIf { it.isNotBlank() }
                                val epIdx =
                                    movie.episode_index?.trim()?.takeIf { it.isNotEmpty() }
                                        ?: mid?.let { latestEpisodeByMovie[it] }
                                val metaChips =
                                    listOfNotNull(
                                        movie.type
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                            ?.let(AppStrings::animeType),
                                        movie.status
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" }
                                            ?.let(AppStrings::airingStatus),
                                        movie.year
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" },
                                        movie.views
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) && it != "-" },
                                    )
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .hapticClick(enabled = mid != null) { mid?.let(onOpenMovie) }
                                        .clip(groupedItemShape(index, movies.size))
                                        .cardBackground()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Poster(
                                        movie.resolvedPoster(artworkOverrides),
                                        Modifier.size(48.dp, 68.dp),
                                        12.dp,
                                        keepPrevious = true,
                                    )
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            movie.title.orEmpty(),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (epIdx != null || metaChips.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(top = 2.dp),
                                            ) {
                                                if (epIdx != null) {
                                                    EpisodeMetaChip(
                                                        label = "Episode $epIdx",
                                                        containerColor = cs.primaryContainer,
                                                        contentColor = cs.onPrimaryContainer,
                                                    )
                                                }
                                                metaChips.forEach { info ->
                                                    EpisodeMetaChip(
                                                        label = info,
                                                        containerColor = cs.surfaceContainerHighest,
                                                        contentColor = cs.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimeinMovieListPlaceholder(count: Int = 6) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(count) { index ->
            AnimeinMoviePlaceholderRow(index = index, count = count)
        }
    }
}

@Composable
private fun AnimeinMoviePlaceholderRow(
    index: Int,
    count: Int,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(groupedItemShape(index, count))
            .cardBackground()
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(48.dp, 68.dp).clip(RoundedCornerShape(12.dp)).defaultPlaceholder())
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Placeholder title",
                Modifier.fillMaxWidth(0.72f).defaultPlaceholder(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(46.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                Box(Modifier.size(58.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                Box(Modifier.size(38.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
            }
        }
    }
}

@Composable
private fun AnimeinHistoryListPlaceholder(count: Int = 6) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(count) { index ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(groupedItemShape(index, count))
                    .cardBackground()
                    .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(92.dp, 56.dp).clip(RoundedCornerShape(12.dp)).defaultPlaceholder())
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Placeholder anime",
                        Modifier.fillMaxWidth(0.76f).defaultPlaceholder(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                    Text(
                        "Ep 1 • Placeholder episode",
                        Modifier.fillMaxWidth(0.56f).defaultPlaceholder(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                        Box(Modifier.size(44.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                        Box(Modifier.size(64.dp, 18.dp).clip(RoundedCornerShape(8.dp)).defaultPlaceholder())
                    }
                }
                Box(Modifier.size(24.dp).clip(RoundedCornerShape(12.dp)).defaultPlaceholder())
            }
        }
    }
}

@Composable
internal fun AnimeinMyCuplixSection(
    items: List<Cuplix>,
    loading: Boolean,
    loaded: Boolean,
    loadingMore: Boolean,
    error: String?,
    deletingIds: Set<String>,
    onRetry: () -> Unit,
    onPlay: (Cuplix) -> Unit,
    onDelete: (Cuplix) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = Triple(items.isEmpty(), loading || (!loaded && error == null), error),
        transitionSpec = { AppMotion.fadeThrough() },
        label = "animein-my-cuplix-list",
    ) { (empty, isLoading, err) ->
        when {
            empty && isLoading -> AnimeinHistoryListPlaceholder()
            empty && err != null ->
                StatsPlaceholder(
                    loading = false,
                    onRetry = onRetry,
                    message = AppStrings.get(R.string.str_failed_to_load_cuplix),
                    detail = err,
                )
            empty ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Outlined.Movie,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = cs.onSurfaceVariant,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_my_cuplix),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        AppStrings.get(R.string.str_no_my_cuplix_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            else ->
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items.forEachIndexed { index, clip ->
                        val cid = clip.id.orEmpty()
                        val deleting = cid in deletingIds
                        val shape = groupedItemShape(index, items.size)
                        val thumb = clip.url_thumbnail?.takeIf { it.isNotBlank() } ?: clip.poster
                        val sub =
                            listOfNotNull(
                                clip.anime?.takeIf { it.isNotBlank() },
                                clip.episode?.takeIf { it.isNotBlank() }?.let { "Ep $it" },
                            ).joinToString(" • ")
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .hapticClick(enabled = !deleting) { onPlay(clip) }
                                .clip(shape)
                                .cardBackground()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Poster(
                                url = thumb,
                                modifier = Modifier.width(64.dp).aspectRatio(0.75f),
                                radius = 10.dp,
                                keepPrevious = true,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = clip.caption?.takeIf { it.isNotBlank() } ?: clip.anime.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                clip.count_likes?.takeIf { it.isNotBlank() }?.let { likes ->
                                    Text(
                                        text = "♥ $likes",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.primary,
                                    )
                                }
                            }
                            if (cid.isNotBlank()) {
                                IconButton(
                                    enabled = !deleting,
                                    onClick = hapticClick { onDelete(clip) },
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = AppStrings.get(R.string.action_delete),
                                        tint = cs.error,
                                    )
                                }
                            }
                        }
                    }
                    if (loadingMore) {
                        AnimeinHistoryListPlaceholder()
                    }
                }
        }
    }
}
