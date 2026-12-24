@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.Buildings
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.DocumentText
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.GalleryWide
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Star
import io.github.wolfeleo2.solaricons.lineduotone.Stopwatch
import io.github.wolfeleo2.solaricons.lineduotone.Sun2
import io.github.wolfeleo2.solaricons.lineduotone.Translate
import java.util.Locale
import top.yukonga.miuix.kmp.squircle.squircleSurface

internal val InfoCardShape = RoundedCornerShape(24.dp)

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
    val colored: Boolean = true,
)

@Composable
internal fun StatStrip(
    m: Movie,
    isWaiting: Boolean,
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val neutral = scheme.surfaceContainer
    val onNeutral = scheme.onSurface
    val hideStats = com.uwu.animex.ui.common
        .rememberHideStats()
    val ongoing = !isWaiting && !isAiredFinished(m.status)
    val showMalScore = syncSource == SyncSource.MAL
    val showAniScore = syncSource == SyncSource.ANILIST
    val scorePalette =
        listOf(
            scheme.primaryContainer to scheme.onPrimaryContainer,
            scheme.secondaryContainer to scheme.onSecondaryContainer,
            scheme.tertiaryContainer to scheme.onTertiaryContainer,
        )
    val malScoreTile =
        if (showMalScore) {
            scores.malScore?.takeIf { it > 0.0 }?.let { score ->
                StripItem(
                    label = AppStrings.get(R.string.str_score),
                    value = String.format(Locale.US, "%.2f", score),
                    icon = SolarIcons.LineDuotone.Star.imageVector,
                    container = scheme.primaryContainer,
                    content = scheme.onPrimaryContainer,
                )
            }
        } else {
            null
        }
    val aniScoreTile =
        if (showAniScore) {
            scores.aniListScore?.takeIf { it > 0 }?.let { score ->
                StripItem(
                    label = AppStrings.get(R.string.str_score),
                    value = "$score%",
                    icon = SolarIcons.LineDuotone.Star.imageVector,
                    container = scheme.primaryContainer,
                    content = scheme.onPrimaryContainer,
                )
            }
        } else {
            null
        }
    val scoreCount = (if (malScoreTile != null) 1 else 0) + (if (aniScoreTile != null) 1 else 0)
    val localScore =
        if (syncSource == SyncSource.LOCAL) {
            m.score.cleanInfo()?.takeIf { raw ->
                val parsed = raw.replace(',', '.').toDoubleOrNull()
                parsed == null || parsed > 0.0
            }
        } else {
            null
        }
    val baseItems =
        listOfNotNull(
            localScore?.let { score ->
                StripItem(
                    label = AppStrings.get(R.string.str_score),
                    value = score,
                    icon = SolarIcons.LineDuotone.Star.imageVector,
                    container = scheme.primaryContainer,
                    content = scheme.onPrimaryContainer,
                )
            },
            if (!hideStats && !isWaiting && m.views.orEmpty().isNotBlank()) {
                StripItem(
                    AppStrings.get(R.string.str_views),
                    fmtNum(m.views),
                    SolarIcons.LineDuotone.PlayCircle.imageVector,
                    scheme.primaryContainer,
                    scheme.onPrimaryContainer,
                )
            } else {
                null
            },
            m.duration.cleanInfo()?.let {
                StripItem(
                    AppStrings.get(R.string.str_duration),
                    AppStrings.animeDuration(it),
                    SolarIcons.LineDuotone.Stopwatch.imageVector,
                    neutral,
                    onNeutral,
                    colored = false,
                )
            },
            if (!hideStats && m.favorites.orEmpty().isNotBlank()) {
                StripItem(
                    AppStrings.get(R.string.str_favorites),
                    fmtNum(m.favorites),
                    SolarIcons.LineDuotone.Heart.imageVector,
                    scheme.secondaryContainer,
                    scheme.onSecondaryContainer,
                )
            } else {
                null
            },
            m.season
                .cleanInfo()
                ?.let {
                    StripItem(
                        AppStrings.get(R.string.str_season),
                        AppStrings.animeSeason(it),
                        SolarIcons.LineDuotone.Sun2.imageVector,
                        neutral,
                        onNeutral,
                        colored = false,
                    )
                },
            m.studio.cleanInfo()?.let {
                StripItem(
                    AppStrings.get(R.string.str_studios),
                    it,
                    SolarIcons.LineDuotone.Buildings.imageVector,
                    scheme.tertiaryContainer,
                    scheme.onTertiaryContainer,
                )
            },
            listOfNotNull(
                m.day.cleanInfo()?.let(AppStrings::dayName),
                m.time.cleanInfo()?.let(AppStrings::scheduleTime),
            ).takeIf { ongoing && it.isNotEmpty() }
                ?.let {
                    StripItem(
                        AppStrings.get(R.string.nav_schedule),
                        it.joinToString(" • "),
                        SolarIcons.LineDuotone.ClockCircle.imageVector,
                        neutral,
                        onNeutral,
                        colored = false,
                    )
                },
        )
    if (scoreCount == 0 && baseItems.isEmpty()) return
    val styledBaseItems =
        baseItems.mapIndexed { index, item ->
            val colors = scorePalette.getOrNull(scoreCount + index)
            if (colors != null) {
                item.copy(container = colors.first, content = colors.second, colored = true)
            } else {
                item.copy(container = neutral, content = onNeutral, colored = false)
            }
        }
    var lastMalTile by remember { mutableStateOf<StripItem?>(null) }
    if (malScoreTile != null) lastMalTile = malScoreTile
    var lastAniTile by remember { mutableStateOf<StripItem?>(null) }
    if (aniScoreTile != null) lastAniTile = aniScoreTile
    val scoreEnter = fadeIn(tween(240)) + expandHorizontally(tween(280), expandFrom = Alignment.Start)
    val scoreExit = fadeOut(tween(180)) + shrinkHorizontally(tween(220), shrinkTowards = Alignment.Start)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = malScoreTile != null,
            enter = scoreEnter,
            exit = scoreExit,
        ) {
            lastMalTile?.let { tile ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StripTile(tile)
                    if (aniScoreTile != null || styledBaseItems.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = aniScoreTile != null,
            enter = scoreEnter,
            exit = scoreExit,
        ) {
            lastAniTile?.let { tile ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StripTile(tile)
                    if (styledBaseItems.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                    }
                }
            }
        }
        styledBaseItems.forEachIndexed { index, item ->
            key(item.label) {
                StripTile(item)
            }
            if (index < styledBaseItems.lastIndex) {
                Spacer(Modifier.width(8.dp))
            }
        }
    }
}

@Composable
internal fun StripTile(item: StripItem) {
    val colorSpec = tween<Color>(durationMillis = 260)
    val containerColor by animateColorAsState(
        targetValue = item.container,
        animationSpec = colorSpec,
        label = "stripTileContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = item.content,
        animationSpec = colorSpec,
        label = "stripTileContent",
    )
    val iconTint by animateColorAsState(
        targetValue = if (item.colored) item.content else MaterialTheme.colorScheme.primary,
        animationSpec = colorSpec,
        label = "stripTileIcon",
    )
    val labelColor by animateColorAsState(
        targetValue =
            if (item.colored) {
                item.content.copy(alpha = 0.8f)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        animationSpec = colorSpec,
        label = "stripTileLabel",
    )
    Box(
        modifier = Modifier.squircleSurface(color = containerColor, cornerRadius = 20.dp),
    ) {
        Column(Modifier.widthIn(max = 320.dp).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = iconTint,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    item.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = labelColor,
                )
            }
            Text(
                item.value,
                color = contentColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun CardLabel(
    label: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(label, icon)
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
internal fun SynonymsTile(
    titles: List<String>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_alternative_titles), SolarIcons.LineDuotone.Translate.imageVector)
            FlowRow(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                titles.forEach { t ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Text(
                            t,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

internal const val SynopsisCollapsedLines = 5

@Composable
internal fun ExpandableSynopsis(
    text: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_synopsis), SolarIcons.LineDuotone.DocumentText.imageVector)
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
                maxLines = if (expanded) Int.MAX_VALUE else SynopsisCollapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded && it.hasVisualOverflow) overflowing = true },
                modifier = Modifier.padding(top = 8.dp),
            )
            if (overflowing || expanded) {
                val rotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "synopsis-chevron",
                )
                Surface(
                    onClick = hapticClick { expanded = !expanded },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.align(Alignment.End).padding(top = 12.dp),
                ) {
                    Row(
                        Modifier.padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (expanded) AppStrings.get(R.string.str_close) else AppStrings.get(R.string.str_more),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Icon(
                            SolarIcons.LineDuotone.AltArrowDown.imageVector,
                            contentDescription = if (expanded) {
                                AppStrings.get(
                                    R.string.str_close_synopsis,
                                )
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

@Composable
internal fun GalleryEntryRow(
    onOpenPosters: () -> Unit,
    onOpenCovers: () -> Unit,
    modifier: Modifier = Modifier,
    inset: androidx.compose.ui.unit.Dp = 16.dp,
) {
    val label = stringResource(R.string.gallery_section_label)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GalleryEntryCard(
            label = label,
            value = stringResource(R.string.gallery_poster_short),
            icon = SolarIcons.LineDuotone.GalleryWide.imageVector,
            onClick = onOpenPosters,
            modifier = Modifier.weight(1f),
        )
        GalleryEntryCard(
            label = label,
            value = stringResource(R.string.gallery_cover_short),
            icon = SolarIcons.LineDuotone.Gallery.imageVector,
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
    inset: androidx.compose.ui.unit.Dp = 16.dp,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = inset)
                .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (cuplixEnabled) {
            GalleryEntryCard(
                label = stringResource(R.string.str_cuplix),
                value = stringResource(R.string.str_cuplix_anime_entry),
                icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                onClick = onOpenCuplix,
                modifier = Modifier.weight(1f),
            )
        }
        GalleryEntryCard(
            label = stringResource(R.string.str_profile_contribs),
            value = stringResource(R.string.str_contributors_anime_entry),
            icon = SolarIcons.LineDuotone.CupStar.imageVector,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.hapticClick(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(label, icon)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = SolarIcons.LineDuotone.AltArrowRight.imageVector,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
