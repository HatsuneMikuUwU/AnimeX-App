@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.ExpressiveChip
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.coverOrPoster
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.formatReadableDate
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.releaseYearLabel
import com.uwu.animex.ui.common.resolvedPoster
import com.uwu.animex.ui.theme.topScrim
import top.yukonga.miuix.kmp.squircle.squircleSurface

@Composable
internal fun Header(
    id: String,
    m: Movie?,
    eps: List<Episode>,
    playTarget: Episode?,
    isResume: Boolean,
    isContinueNext: Boolean,
    resolving: Boolean,
    histIdx: String?,
    onPlay: (Episode) -> Unit,
    isWaiting: Boolean = false,
    onOpenPosters: () -> Unit = {},
    onOpenCovers: () -> Unit = {},
    cuplixEnabled: Boolean = true,
    onOpenMovieCuplix: () -> Unit = {},
    onOpenMovieContributors: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (m == null) return
    if (isLandscape()) {
        HeaderLandscape(
            m = m,
            eps = eps,
            playTarget = playTarget,
            isResume = isResume,
            isContinueNext = isContinueNext,
            resolving = resolving,
            histIdx = histIdx,
            onPlay = onPlay,
            isWaiting = isWaiting,
            onOpenPosters = onOpenPosters,
            onOpenCovers = onOpenCovers,
            cuplixEnabled = cuplixEnabled,
            onOpenMovieCuplix = onOpenMovieCuplix,
            onOpenMovieContributors = onOpenMovieContributors,
        )
        return
    }
    val artworkOverrides by ArtworkOverrides.overrides.collectAsState()
    val topInset = LocalTopInset.current
    val cs = MaterialTheme.colorScheme
    val coverHeight = 236.dp + topInset
    val posterOverlapTop = 148.dp + topInset

    Column(modifier) {
        Box(Modifier.fillMaxWidth()) {
            // Full-bleed edge-to-edge backdrop cover that melts seamlessly into solid or animated backgrounds
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(coverHeight)
                    .hapticClick(role = Role.Button, onClick = onOpenCovers)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush =
                                Brush.verticalGradient(
                                    0.0f to Color.Black,
                                    0.58f to Color.Black,
                                    0.86f to Color.Black.copy(alpha = 0.28f),
                                    1.0f to Color.Transparent,
                                ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                Poster(
                    url = m.coverOrPoster(artworkOverrides),
                    modifier = Modifier.fillMaxSize(),
                    radius = 0.dp,
                    keepPrevious = true,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(topInset + 56.dp)
                        .background(topScrim(Color.Black, maxAlpha = 0.34f)),
                )
            }

            // Overlapping editorial poster + expressive status/score eyebrow + display title
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = posterOverlapTop, bottom = 12.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    Modifier
                        .size(120.dp, 178.dp)
                        .border(3.dp, cs.surface, RoundedCornerShape(22.dp))
                        .padding(3.dp)
                        .hapticClick(role = Role.Button, onClick = onOpenPosters),
                ) {
                    Poster(
                        url = m.resolvedPoster(artworkOverrides),
                        modifier = Modifier.fillMaxSize(),
                        radius = 19.dp,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f).padding(bottom = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HeroEyebrowRow(m = m, isWaiting = isWaiting)
                    Text(
                        text = m.title.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall,
                        color = cs.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    HeaderMeta(m, eps)
                }
            }
        }

        val genres =
            m.genre
                .orEmpty()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        if (genres.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                items(genres, key = { it }, contentType = { "genre" }) { g ->
                    ExpressiveChip(
                        label = g,
                        onClick = {},
                        containerColor = cs.surfaceContainerHigh,
                        contentColor = cs.onSurface,
                        hapticEnabled = false,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = playTarget != null || resolving,
            enter = AppMotion.expandEnter(),
            exit = AppMotion.expandExit(),
        ) {
            ExpressivePlayButton(
                playTarget = playTarget,
                isResume = isResume,
                isContinueNext = isContinueNext,
                resolving = resolving,
                histIdx = histIdx,
                onPlay = onPlay,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }

        StatStrip(m, isWaiting, modifier = Modifier.padding(top = 2.dp))

        if (!m.synopsis.isNullOrBlank()) {
            ExpandableSynopsis(
                m.synopsis,
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            )
        }

        GalleryEntryRow(
            onOpenPosters = onOpenPosters,
            onOpenCovers = onOpenCovers,
        )
        CuplixEntryRow(
            cuplixEnabled = cuplixEnabled,
            onOpenCuplix = onOpenMovieCuplix,
            onOpenContributors = onOpenMovieContributors,
        )
        InfoSection(m)
    }
}

@Composable
private fun HeroEyebrowRow(
    m: Movie,
    isWaiting: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val statusText = m.status.cleanInfo()?.let { AppStrings.airingStatus(it.toTitleCase()) }
    val scoreText = m.score.cleanInfo()?.replace('.', ',')
    if (statusText == null && scoreText == null) return

    val finished = isAiredFinished(m.status)
    val statusContainer =
        when {
            isWaiting -> cs.tertiaryContainer
            finished -> cs.secondaryContainer
            else -> cs.primaryContainer
        }
    val statusContent =
        when {
            isWaiting -> cs.onTertiaryContainer
            finished -> cs.onSecondaryContainer
            else -> cs.onPrimaryContainer
        }

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (statusText != null) {
            Row(
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(statusContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusContent),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (scoreText != null) {
            Row(
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(cs.primaryContainer)
                        .padding(start = 7.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = scoreText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = cs.onPrimaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExpressivePlayButton(
    playTarget: Episode?,
    isResume: Boolean,
    isContinueNext: Boolean,
    resolving: Boolean,
    histIdx: String?,
    onPlay: (Episode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = hapticClick { playTarget?.let(onPlay) },
        shapes = ButtonDefaults.shapes(),
        enabled = playTarget != null && !resolving,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        modifier = modifier.heightIn(min = 60.dp),
    ) {
        if (resolving) {
            AppLoadingIndicator(
                Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text =
                    if (playTarget == null && histIdx != null) {
                        AppStrings.get(R.string.fmt_resume_episode, histIdx)
                    } else {
                        AppStrings.get(R.string.settings_loading_wait)
                    },
                style = MaterialTheme.typography.titleMedium,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text =
                    when {
                        isContinueNext && playTarget != null ->
                            AppStrings.get(R.string.fmt_continue_to_episode, playTarget.index.orEmpty())
                        isResume && playTarget != null ->
                            AppStrings.get(R.string.fmt_resume_episode, playTarget.index.orEmpty())
                        playTarget != null ->
                            AppStrings.get(R.string.fmt_play_episode, playTarget.index.orEmpty())
                        else -> AppStrings.get(R.string.str_no_episodes_yet)
                    },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun HeaderMeta(
    m: Movie,
    eps: List<Episode>,
    modifier: Modifier = Modifier,
) {
    val epCount = eps.mapNotNull { it.index?.toIntOrNull() }.maxOrNull() ?: eps.size
    val lines =
        listOfNotNull(
            (
                listOfNotNull(
                    m.type
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let(AppStrings::animeType),
                    releaseYearLabel(m),
                )
            ).joinToString(" • ")
                .takeIf { it.isNotEmpty() }
                ?.let { Icons.Outlined.Tv to it },
            epCount.takeIf { it > 0 }?.let { Icons.Outlined.Timer to AppStrings.get(R.string.fmt_episodes_count, it) },
        )
    if (lines.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { (icon, text) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal val InfoCardShape = RoundedCornerShape(26.dp)

internal fun String?.cleanInfo(): String? =
    this?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) && !it.equals("unknown", true) }

internal fun String.toTitleCase(): String =
    lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } }

internal data class StripItem(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val container: Color,
    val content: Color,
    val badgeShape: Shape,
    val colored: Boolean = true,
)

@Composable
internal fun StatStrip(
    m: Movie,
    isWaiting: Boolean,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val neutral = scheme.surfaceContainer
    val onNeutral = scheme.onSurface
    val hideStats = com.uwu.animex.ui.common.rememberHideStats()
    val ongoing = !isWaiting && !isAiredFinished(m.status)
    val scoreValue = m.score.cleanInfo()?.replace('.', ',')
    val hasScore = scoreValue != null

    val viewsContainer = if (hasScore) scheme.secondaryContainer else scheme.primaryContainer
    val viewsContent = if (hasScore) scheme.onSecondaryContainer else scheme.onPrimaryContainer
    val favContainer = if (hasScore) scheme.tertiaryContainer else scheme.secondaryContainer
    val favContent = if (hasScore) scheme.onTertiaryContainer else scheme.onSecondaryContainer
    val studioContainer = if (hasScore) neutral else scheme.tertiaryContainer
    val studioContent = if (hasScore) onNeutral else scheme.onTertiaryContainer

    val items =
        listOfNotNull(
            scoreValue?.let {
                StripItem(
                    label = AppStrings.get(R.string.str_score),
                    value = it,
                    icon = Icons.Rounded.Star,
                    container = scheme.primaryContainer,
                    content = scheme.onPrimaryContainer,
                    badgeShape = MaterialShapes.Cookie9Sided.toShape(),
                )
            },
            if (!hideStats && !isWaiting && m.views.orEmpty().isNotBlank()) {
                StripItem(
                    label = AppStrings.get(R.string.str_views),
                    value = fmtNum(m.views),
                    icon = Icons.Outlined.PlayCircleOutline,
                    container = viewsContainer,
                    content = viewsContent,
                    badgeShape = MaterialShapes.SoftBurst.toShape(),
                )
            } else {
                null
            },
            if (!hideStats && m.favorites.orEmpty().isNotBlank()) {
                StripItem(
                    label = AppStrings.get(R.string.str_favorites),
                    value = fmtNum(m.favorites),
                    icon = Icons.Outlined.FavoriteBorder,
                    container = favContainer,
                    content = favContent,
                    badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                )
            } else {
                null
            },
            m.duration.cleanInfo()?.let {
                StripItem(
                    label = AppStrings.get(R.string.str_duration),
                    value = AppStrings.animeDuration(it),
                    icon = Icons.Outlined.Timer,
                    container = neutral,
                    content = onNeutral,
                    badgeShape = MaterialShapes.Cookie6Sided.toShape(),
                    colored = false,
                )
            },
            m.season
                .cleanInfo()
                ?.let {
                    StripItem(
                        label = AppStrings.get(R.string.str_season),
                        value = AppStrings.animeSeason(it),
                        icon = Icons.Outlined.WbSunny,
                        container = neutral,
                        content = onNeutral,
                        badgeShape = MaterialShapes.Sunny.toShape(),
                        colored = false,
                    )
                },
            m.studio.cleanInfo()?.let {
                StripItem(
                    label = AppStrings.get(R.string.str_studios),
                    value = it,
                    icon = Icons.Outlined.Business,
                    container = studioContainer,
                    content = studioContent,
                    badgeShape = MaterialShapes.Flower.toShape(),
                    colored = !hasScore,
                )
            },
            listOfNotNull(
                m.day.cleanInfo()?.let(AppStrings::dayName),
                m.time.cleanInfo()?.let(AppStrings::scheduleTime),
            ).takeIf { ongoing && it.isNotEmpty() }
                ?.let {
                    StripItem(
                        label = AppStrings.get(R.string.nav_schedule),
                        value = it.joinToString(" • "),
                        icon = Icons.Outlined.Schedule,
                        container = neutral,
                        content = onNeutral,
                        badgeShape = MaterialShapes.Pentagon.toShape(),
                        colored = false,
                    )
                },
        )
    if (items.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = inset),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.label }, contentType = { "stat" }) { StripTile(it) }
    }
}

@Composable
internal fun StripTile(item: StripItem) {
    val cs = MaterialTheme.colorScheme
    val medallionBg = if (item.colored) item.content.copy(alpha = 0.14f) else cs.surfaceContainerHighest
    val medallionTint = if (item.colored) item.content else cs.primary

    Box(
        modifier = Modifier.squircleSurface(color = item.container, cornerRadius = 22.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(min = 112.dp, max = 260.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(30.dp)
                            .clip(item.badgeShape)
                            .background(medallionBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = medallionTint,
                    )
                }
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (item.colored) {
                            item.content.copy(alpha = 0.82f)
                        } else {
                            cs.onSurfaceVariant
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.value,
                color = item.content,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CardLabel(
    label: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    badgeShape: Shape = MaterialShapes.Cookie9Sided.toShape(),
    badgeContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContent: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Box(
                modifier =
                    Modifier
                        .size(30.dp)
                        .clip(badgeShape)
                        .background(badgeContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = badgeContent,
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun InfoTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier.squircleSurface(color = cs.surfaceContainer, cornerRadius = 26.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(
                label = label,
                icon = icon,
                badgeShape = MaterialShapes.Cookie6Sided.toShape(),
                badgeContainer = cs.secondaryContainer,
                badgeContent = cs.onSecondaryContainer,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
internal fun SynonymsTile(
    titles: List<String>,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier.squircleSurface(color = cs.surfaceContainer, cornerRadius = 26.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(
                label = AppStrings.get(R.string.str_alternative_titles),
                icon = Icons.Outlined.Translate,
                badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                badgeContainer = cs.tertiaryContainer,
                badgeContent = cs.onTertiaryContainer,
            )
            FlowRow(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                titles.forEach { t ->
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest,
                    ) {
                        Text(
                            text = t,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

internal const val SynopsisCollapsedLines = 4

@Composable
internal fun ExpandableSynopsis(
    text: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }
    Box(
        modifier =
            modifier
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
                .squircleSurface(color = cs.surfaceContainer, cornerRadius = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp)) {
            CardLabel(
                label = AppStrings.get(R.string.str_synopsis),
                icon = Icons.Outlined.Description,
                badgeShape = MaterialShapes.Cookie9Sided.toShape(),
                badgeContainer = cs.primaryContainer,
                badgeContent = cs.onPrimaryContainer,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                maxLines = if (expanded) Int.MAX_VALUE else SynopsisCollapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded && it.hasVisualOverflow) overflowing = true },
                modifier = Modifier.padding(top = 10.dp),
            )
            if (overflowing || expanded) {
                val rotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "synopsis-chevron",
                )
                FilledTonalButton(
                    onClick = hapticClick { expanded = !expanded },
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    modifier =
                        Modifier
                            .align(Alignment.End)
                            .padding(top = 12.dp)
                            .heightIn(min = 36.dp),
                ) {
                    Text(
                        text = if (expanded) AppStrings.get(R.string.str_close) else AppStrings.get(R.string.str_more),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Icon(
                        imageVector = Icons.Outlined.ExpandMore,
                        contentDescription =
                            if (expanded) {
                                AppStrings.get(R.string.str_close_synopsis)
                            } else {
                                AppStrings.get(R.string.str_read_more)
                            },
                        modifier = Modifier.padding(start = 4.dp).size(18.dp).rotate(rotation),
                    )
                }
            }
        }
    }
}

@Composable
internal fun InfoSection(
    m: Movie,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val aired = airedDates(m)
    val period =
        aired?.let {
            if (isAiredFinished(m.status)) {
                Triple(
                    AppStrings.get(R.string.str_airing_period),
                    "${it.first} – ${it.second}",
                    Icons.Outlined.CalendarMonth,
                )
            } else {
                Triple(AppStrings.get(R.string.str_airing_start), it.first, Icons.Outlined.CalendarMonth)
            }
        }
    val synonyms =
        m.synonyms
            .cleanInfo()
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.takeIf { it.isNotEmpty() }
    if (period == null && synonyms == null) return
    Column(
        modifier.fillMaxWidth().padding(horizontal = inset).padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        period?.let { (label, value, icon) -> InfoTile(label, value, Modifier.fillMaxWidth(), icon) }
        synonyms?.let { SynonymsTile(it, Modifier.fillMaxWidth()) }
    }
}

@Composable
internal fun GalleryEntryRow(
    onOpenPosters: () -> Unit,
    onOpenCovers: () -> Unit,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val cs = MaterialTheme.colorScheme
    val label = stringResource(R.string.gallery_section_label)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GalleryEntryCard(
            label = label,
            value = stringResource(R.string.gallery_poster_short),
            icon = Icons.Outlined.PhotoLibrary,
            badgeShape = MaterialShapes.Clover4Leaf.toShape(),
            badgeContainer = cs.primaryContainer,
            badgeContent = cs.onPrimaryContainer,
            onClick = onOpenPosters,
            modifier = Modifier.weight(1f),
        )
        GalleryEntryCard(
            label = label,
            value = stringResource(R.string.gallery_cover_short),
            icon = Icons.Outlined.Collections,
            badgeShape = MaterialShapes.Cookie6Sided.toShape(),
            badgeContainer = cs.secondaryContainer,
            badgeContent = cs.onSecondaryContainer,
            onClick = onOpenCovers,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun CuplixEntryRow(
    cuplixEnabled: Boolean,
    onOpenCuplix: () -> Unit,
    onOpenContributors: () -> Unit,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (cuplixEnabled) {
            GalleryEntryCard(
                label = stringResource(R.string.str_cuplix),
                value = stringResource(R.string.str_cuplix_anime_entry),
                icon = Icons.Outlined.Movie,
                badgeShape = MaterialShapes.SoftBurst.toShape(),
                badgeContainer = cs.tertiaryContainer,
                badgeContent = cs.onTertiaryContainer,
                onClick = onOpenCuplix,
                modifier = Modifier.weight(1f),
            )
        }
        GalleryEntryCard(
            label = stringResource(R.string.str_profile_contribs),
            value = stringResource(R.string.str_contributors_anime_entry),
            icon = Icons.Outlined.EmojiEvents,
            badgeShape = MaterialShapes.Cookie9Sided.toShape(),
            badgeContainer = cs.surfaceContainerHighest,
            badgeContent = cs.primary,
            onClick = onOpenContributors,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GalleryEntryCard(
    label: String,
    value: String,
    icon: ImageVector,
    badgeShape: Shape,
    badgeContainer: Color,
    badgeContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .hapticClick(role = Role.Button, onClick = onClick)
                .squircleSurface(color = cs.surfaceContainer, cornerRadius = 24.dp)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(38.dp)
                    .clip(badgeShape)
                    .background(badgeContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeContent,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun HeaderLandscape(
    m: Movie,
    eps: List<Episode>,
    playTarget: Episode?,
    isResume: Boolean,
    isContinueNext: Boolean,
    resolving: Boolean,
    histIdx: String?,
    onPlay: (Episode) -> Unit,
    isWaiting: Boolean,
    onOpenPosters: () -> Unit = {},
    onOpenCovers: () -> Unit = {},
    cuplixEnabled: Boolean = true,
    onOpenMovieCuplix: () -> Unit = {},
    onOpenMovieContributors: () -> Unit = {},
) {
    val artworkOverrides by ArtworkOverrides.overrides.collectAsState()
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(16.dp)) {
        Box(
            Modifier
                .width(176.dp)
                .aspectRatio(2f / 3f)
                .border(2.dp, cs.surfaceContainerHighest, RoundedCornerShape(22.dp))
                .padding(2.dp)
                .hapticClick(role = Role.Button, onClick = onOpenPosters),
        ) {
            Poster(
                url = m.resolvedPoster(artworkOverrides),
                modifier = Modifier.fillMaxSize(),
                radius = 20.dp,
            )
        }
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            HeroEyebrowRow(m = m, isWaiting = isWaiting)
            Text(
                text = m.title.orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
            HeaderMeta(m, eps, Modifier.padding(top = 8.dp))
            val genres =
                m.genre
                    .orEmpty()
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            if (genres.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(genres, key = { it }, contentType = { "genre" }) { g ->
                        ExpressiveChip(
                            label = g,
                            onClick = {},
                            containerColor = cs.surfaceContainerHigh,
                            contentColor = cs.onSurface,
                            hapticEnabled = false,
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = playTarget != null || resolving,
                enter = AppMotion.expandEnter(),
                exit = AppMotion.expandExit(),
            ) {
                ExpressivePlayButton(
                    playTarget = playTarget,
                    isResume = isResume,
                    isContinueNext = isContinueNext,
                    resolving = resolving,
                    histIdx = histIdx,
                    onPlay = onPlay,
                    modifier = Modifier.widthIn(min = 240.dp).padding(top = 14.dp),
                )
            }
            StatStrip(m, isWaiting, modifier = Modifier.padding(top = 14.dp), inset = 0.dp)
            if (!m.synopsis.isNullOrBlank()) {
                ExpandableSynopsis(
                    m.synopsis,
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            GalleryEntryRow(
                onOpenPosters = onOpenPosters,
                onOpenCovers = onOpenCovers,
                inset = 0.dp,
            )
            CuplixEntryRow(
                cuplixEnabled = cuplixEnabled,
                onOpenCuplix = onOpenMovieCuplix,
                onOpenContributors = onOpenMovieContributors,
                inset = 0.dp,
            )
            InfoSection(m, inset = 0.dp)
        }
    }
}

internal fun airedDates(m: Movie): Pair<String, String>? {
    val start = formatReadableDate(m.aired_start) ?: return null
    val finished = isAiredFinished(m.status)
    val end =
        if (finished) {
            formatReadableDate(m.aired_end) ?: "?"
        } else {
            "?"
        }
    return start to end
}

internal fun isAiredFinished(status: String?): Boolean {
    val s = status?.lowercase()?.trim().orEmpty()
    if (s.isEmpty()) return false
    return s.contains("complete") ||
        s.contains("finished") ||
        s.contains("selesai") ||
        s.contains("ended") ||
        s == "done"
}
