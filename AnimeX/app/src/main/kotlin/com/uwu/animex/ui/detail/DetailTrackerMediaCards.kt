@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.uwu.animex.R
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.viewmodel.TrackerLink
import com.uwu.animex.ui.viewmodel.TrackerRecommendation
import com.uwu.animex.ui.viewmodel.TrackerRelation
import com.uwu.animex.ui.viewmodel.TrackerStaff
import com.uwu.animex.ui.viewmodel.TrackerStreamingEpisode
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.Link
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import io.github.wolfeleo2.solaricons.lineduotone.Structure
import io.github.wolfeleo2.solaricons.lineduotone.Translate
import io.github.wolfeleo2.solaricons.lineduotone.Tv
import io.github.wolfeleo2.solaricons.lineduotone.UserRounded

@Composable
internal fun TrackerStaffCard(
    staff: List<TrackerStaff>,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_main_staff), SolarIcons.LineDuotone.UserRounded.imageVector)
            StaggeredTwoColumnGrid(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                spacing = 8.dp,
            ) {
                staff.forEach { member ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!member.imageUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(ctx).data(member.imageUrl).build(),
                                    contentDescription = member.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(CircleShape),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.role,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier =
                                        Modifier.basicMarquee(
                                            iterations = Int.MAX_VALUE,
                                            repeatDelayMillis = 2_000,
                                            initialDelayMillis = 1_200,
                                        ),
                                )
                                Text(
                                    text = member.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackerRelationsCard(
    relations: List<TrackerRelation>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_relations), SolarIcons.LineDuotone.Structure.imageVector)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(relations, key = { "${it.id}_${it.relationType}" }) { item ->
                    val targetUrl = item.siteUrl ?: "https://anilist.co/anime/${item.id}"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(118.dp)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(targetUrl) }
                                },
                    ) {
                        Column {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                if (!item.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(item.coverUrl).build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                                ) {
                                    Text(
                                        text = formatRelationType(item.relationType),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta =
                                    listOfNotNull(
                                        item.format?.let(::formatMediaFormat),
                                        item.episodes?.let { "$it ep" },
                                    ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp),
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

@Composable
internal fun TrackerRecommendationsCard(
    recommendations: List<TrackerRecommendation>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_recommendations), SolarIcons.LineDuotone.Like.imageVector)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(recommendations, key = { it.id }) { item ->
                    val targetUrl = item.siteUrl ?: "https://anilist.co/anime/${item.id}"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(118.dp)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(targetUrl) }
                                },
                    ) {
                        Column {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(2f / 3f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                if (!item.coverUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(item.coverUrl).build(),
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                item.score?.let { sc ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                                    ) {
                                        Text(
                                            text = "$sc%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta =
                                    listOfNotNull(
                                        item.format?.let(::formatMediaFormat),
                                        if (item.rating > 0) "+${item.rating}" else null,
                                    ).joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 2.dp),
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

@Composable
internal fun TrackerStreamingEpisodesCard(
    episodes: List<TrackerStreamingEpisode>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val ctx = LocalPlatformContext.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Box(Modifier.padding(horizontal = 16.dp)) {
                CardLabel(AppStrings.get(R.string.str_official_streaming), SolarIcons.LineDuotone.Tv.imageVector)
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(episodes, key = { it.url }) { ep ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier
                                .width(180.dp)
                                .hapticClick(role = Role.Button) {
                                    val _ = runCatching { uriHandler.openUri(ep.url) }
                                },
                    ) {
                        Column {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                if (!ep.thumbnail.isNullOrBlank()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx).data(ep.thumbnail).build(),
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                ep.site?.let { site ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                                    ) {
                                        Text(
                                            text = site,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = ep.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackerBackgroundCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var showTranslated by rememberSaveable(text) { mutableStateOf(false) }
    var translated by remember(text) { mutableStateOf(Translator.cached(text)) }
    var translating by remember(text) { mutableStateOf(false) }
    var translateFailed by remember(text) { mutableStateOf(false) }

    LaunchedEffect(showTranslated, text) {
        if (!showTranslated || translated != null) return@LaunchedEffect
        translating = true
        translateFailed = false
        val result = Translator.toIndonesian(listOf(text)).firstOrNull()
        if (result != null) {
            translated = result
        } else {
            translateFailed = true
            showTranslated = false
        }
        translating = false
    }

    val shownText = if (showTranslated) translated ?: text else text
    var overflowing by remember(shownText) { mutableStateOf(false) }
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_background), SolarIcons.LineDuotone.InfoCircle.imageVector)
            Text(
                shownText,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                maxLines = if (expanded) Int.MAX_VALUE else SynopsisCollapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded && it.hasVisualOverflow) overflowing = true },
                modifier = Modifier.padding(top = 8.dp),
            )
            val showTranslateButton = expanded || !overflowing
            val showExpandButton = overflowing || expanded
            if (showTranslateButton || showExpandButton) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = if (showTranslateButton) 8.dp else 12.dp),
                    horizontalArrangement = if (showTranslateButton) Arrangement.SpaceBetween else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showTranslateButton) {
                        TextButton(
                            onClick =
                                hapticClick {
                                    if (translating) return@hapticClick
                                    if (translateFailed) {
                                        translateFailed = false
                                        showTranslated = true
                                    } else {
                                        showTranslated = !showTranslated
                                    }
                                },
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            if (translating) {
                                AppLoadingIndicator(Modifier.size(18.dp))
                            } else {
                                Icon(
                                    SolarIcons.LineDuotone.Translate.imageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                when {
                                    translating -> AppStrings.get(R.string.str_translating)
                                    translateFailed -> AppStrings.get(R.string.str_failed_try_again)
                                    showTranslated -> AppStrings.get(R.string.str_show_original_text)
                                    else -> AppStrings.get(R.string.str_translate)
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                    if (showExpandButton) {
                        val rotation by animateFloatAsState(
                            targetValue = if (expanded) 180f else 0f,
                            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                            label = "background-chevron",
                        )
                        Surface(
                            onClick = hapticClick { expanded = !expanded },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Row(
                                Modifier.padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (expanded) {
                                        AppStrings.get(
                                            R.string.str_close,
                                        )
                                    } else {
                                        AppStrings.get(R.string.str_more)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Icon(
                                    SolarIcons.LineDuotone.AltArrowDown.imageVector,
                                    contentDescription =
                                        if (expanded) {
                                            AppStrings.get(R.string.str_close_synopsis)
                                        } else {
                                            AppStrings.get(R.string.str_read_more)
                                        },
                                    modifier = Modifier.padding(start = 2.dp).size(18.dp).rotate(rotation),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackerLinksCard(
    links: List<TrackerLink>,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_external_links), SolarIcons.LineDuotone.Link.imageVector)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                links.forEach { link ->
                    val label =
                        if (!link.language.isNullOrBlank()) {
                            "${link.site} · ${link.language}"
                        } else {
                            link.site
                        }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier =
                            Modifier.hapticClick(role = Role.Button) {
                                val _ = runCatching { uriHandler.openUri(link.url) }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                SolarIcons.LineDuotone.SquareShareLine.imageVector,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
