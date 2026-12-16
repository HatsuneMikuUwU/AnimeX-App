@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.EpisodeMetaChip
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import com.uwu.animex.ui.common.coverOrPoster
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.rememberStatusLongClick

@Composable
internal fun SeasonListTab(
    seasons: List<Movie>,
    currentId: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    onOpen: (String) -> Unit,
) {
    if (seasons.isEmpty()) {
        AnimatedEmptyState(
            icon = Icons.Outlined.Layers,
            title = AppStrings.get(R.string.str_no_other_seasons),
            modifier = modifier,
        )
        return
    }
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding =
            androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp + LocalTopInset.current,
                bottom = fabClearance() + LocalBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            seasons,
            key = { it.id ?: it.season ?: it.title.orEmpty() },
            contentType = { "season" },
        ) { m ->
            SeasonCard(
                movie = m,
                isCurrent = m.id != null && m.id == currentId,
                modifier = Modifier,
                onClick = {
                    val target = m.id ?: return@SeasonCard
                    if (target != currentId) onOpen(target)
                },
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun SeasonCard(
    movie: Movie,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val cover = movie.coverOrPoster()
    val hideStats = com.uwu.animex.ui.common
        .rememberHideStats()
    val statusLongClick = rememberStatusLongClick(movie)
    val seasonLabel =
        movie.season?.takeIf { it.isNotBlank() }?.let(AppStrings::animeSeason)
            ?: movie.type?.takeIf { it.isNotBlank() }?.let(AppStrings::animeType)
    val titleText = movie.title?.takeIf { it.isNotBlank() } ?: seasonLabel ?: "—"
    val scoreLabel = movie.score?.takeIf { it.isNotBlank() }?.let { "★ ${it.replace('.', ',')}" }
    val metaChips =
        listOfNotNull(
            movie.type
                ?.takeIf { it.isNotBlank() }
                ?.let(AppStrings::animeType)
                ?.takeIf { it != seasonLabel },
            movie.status?.takeIf { it.isNotBlank() }?.let(AppStrings::airingStatus),
            movie.episode_index?.takeIf { it.isNotBlank() }?.let { "Ep $it" },
            movie.year?.takeIf { it.isNotBlank() },
            movie.views?.takeIf { it.isNotBlank() && !hideStats }?.let {
                AppStrings.get(R.string.fmt_views, fmtNum(it))
            },
            movie.favorites?.takeIf { it.isNotBlank() && !hideStats }?.let {
                AppStrings.get(R.string.fmt_favorites, fmtNum(it))
            },
        )
    val chipContainer = if (isCurrent) cs.onPrimaryContainer.copy(alpha = 0.12f) else cs.surfaceContainerHighest
    val chipContent = if (isCurrent) cs.onPrimaryContainer else cs.onSurfaceVariant

    Column(
        modifier
            .fillMaxWidth()
            .hapticClick(
                onLongClick = statusLongClick,
                onClick = onClick,
            ).squircleSurface(
                color = if (isCurrent) cs.primaryContainer else cs.surfaceContainer,
                cornerRadius = 20.dp,
            )
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .squircleSurface(color = cs.surfaceContainerHigh, cornerRadius = 14.dp),
        ) {
            Poster(cover, Modifier.fillMaxSize(), radius = 14.dp, keepPrevious = true)
            if (seasonLabel != null) {
                Text(
                    text = seasonLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSecondaryContainer,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .squircleSurface(color = cs.secondaryContainer.copy(alpha = 0.94f), cornerRadius = 10.dp)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
            if (isCurrent) {
                Text(
                    text = AppStrings.get(R.string.str_currently_open),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .squircleSurface(color = cs.primary, cornerRadius = 10.dp)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
            if (scoreLabel != null) {
                Text(
                    text = scoreLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .squircleSurface(color = Color(0xB8000000), cornerRadius = 10.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier
                    .size(42.dp, 58.dp)
                    .squircleSurface(color = cs.surfaceContainerHigh, cornerRadius = 10.dp),
            ) {
                Poster(
                    movie.image_poster ?: movie.image_cover,
                    Modifier.fillMaxSize(),
                    radius = 10.dp,
                    keepPrevious = true,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 20.sp),
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrent) cs.onPrimaryContainer else cs.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (metaChips.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        metaChips.forEach { info ->
                            EpisodeMetaChip(
                                label = info,
                                containerColor = chipContainer,
                                contentColor = chipContent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrailerRow(
    trailers: List<com.uwu.animex.data.model.Trailer>,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!loading && trailers.isEmpty()) return
    val ctx = LocalContext.current

    val cardWidth = if (trailers.size > 1) 0.85f else 1f

    val landscape = isLandscape()
    val landscapeWidth = 360.dp
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(top = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = !loading,
    ) {
        if (loading) {
            item {
                Box(
                    (if (landscape) Modifier.width(landscapeWidth) else Modifier.fillParentMaxWidth())
                        .aspectRatio(1.7f)
                        .clip(InfoCardShape)
                        .defaultPlaceholder(),
                )
            }
        } else {
            items(
                trailers,
                key = { it.id ?: it.url_youtube ?: it.title.orEmpty() },
                contentType = { "trailer" },
            ) { t ->
                TrailerCard(
                    trailer = t,
                    modifier =
                        if (landscape) {
                            Modifier.width(landscapeWidth)
                        } else {
                            Modifier.fillParentMaxWidth(cardWidth)
                        },
                    onClick = {
                        val url = t.youtubeUrl ?: return@TrailerCard
                        val _ = runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun EpisodesNotAiredTab(modifier: Modifier = Modifier) {
    AnimatedEmptyState(
        icon = Icons.Outlined.Schedule,
        title = AppStrings.get(R.string.str_not_yet_aired),
        message = AppStrings.get(R.string.str_episodes_will_appear_here_once_this),
        modifier = modifier,
    )
}

@Composable
internal fun TrailerCard(
    trailer: com.uwu.animex.data.model.Trailer,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val thumb =
        trailer.image?.takeIf { it.isNotBlank() }
            ?: trailer.youtubeUrl?.let { extractYoutubeThumb(it) }
    val cs = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .hapticClick(role = Role.Button, onClick = onClick)
            .squircleSurface(color = cs.surfaceContainer, cornerRadius = 26.dp)
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .squircleClip(18.dp),
        ) {
            Poster(thumb, Modifier.fillMaxSize(), radius = 18.dp)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                        ),
                    ),
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(cs.primaryContainer.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = AppStrings.get(R.string.str_play_trailer),
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = trailer.title?.takeIf { it.isNotBlank() } ?: "Trailer",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            )
        }
    }
}

internal fun extractYoutubeThumb(url: String): String? {
    val id =
        Regex("""(?:v=|/embed/|/shorts/|youtu\.be/)([A-Za-z0-9_-]{6,})""")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)
            ?: url.trim().takeIf { it.matches(Regex("""[A-Za-z0-9_-]{6,}""")) }
            ?: return null
    return "https://img.youtube.com/vi/$id/hqdefault.jpg"
}
