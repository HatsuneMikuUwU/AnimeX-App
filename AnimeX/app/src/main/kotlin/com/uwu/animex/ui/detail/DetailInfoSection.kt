@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import com.uwu.animex.ui.viewmodel.TrackerLink
import com.uwu.animex.ui.viewmodel.TrackerStaff
import com.uwu.animex.ui.viewmodel.TrackerTag
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.tracker.SyncSource
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import com.uwu.animex.ui.common.label
import kotlinx.coroutines.flow.map
import java.util.Locale

@Composable
internal fun InfoSection(
    m: Movie,
    scores: AnimeScoreInfo = AnimeScoreInfo(),
    syncSource: SyncSource = SyncSource.LOCAL,
    modifier: Modifier = Modifier,
    inset: Dp = 16.dp,
) {
    val showMal = syncSource == SyncSource.MAL || syncSource == SyncSource.LOCAL
    val showAni = syncSource == SyncSource.ANILIST || syncSource == SyncSource.LOCAL
    val trackerStats = buildTrackerStatEntries(scores, showMal = showMal, showAni = showAni)
    val trackerTitle =
        when (syncSource) {
            SyncSource.MAL -> "MyAnimeList"
            SyncSource.ANILIST -> "AniList"
            SyncSource.LOCAL -> "MAL & AniList"
        }
    val tags = if (showAni) scores.tags else emptyList()
    val staff = if (showAni) scores.staff else emptyList()
    val background = if (showMal) scores.malBackground?.takeIf { it.isNotBlank() } else null
    val links = buildTrackerLinks(scores, showMal = showMal, showAni = showAni)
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
    val hasAnyTracker =
        trackerStats.isNotEmpty() || tags.isNotEmpty() || staff.isNotEmpty() || background != null || links.isNotEmpty()
    if (!hasAnyTracker && period == null && synonyms == null) return
    var lastTrackerStats by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    if (trackerStats.isNotEmpty()) lastTrackerStats = trackerStats
    var lastTags by remember { mutableStateOf<List<TrackerTag>>(emptyList()) }
    if (tags.isNotEmpty()) lastTags = tags
    var lastStaff by remember { mutableStateOf<List<TrackerStaff>>(emptyList()) }
    if (staff.isNotEmpty()) lastStaff = staff
    var lastBackground by remember { mutableStateOf<String?>(null) }
    if (background != null) lastBackground = background
    var lastLinks by remember { mutableStateOf<List<TrackerLink>>(emptyList()) }
    if (links.isNotEmpty()) lastLinks = links
    val sectionEnter = fadeIn(tween(240)) + expandVertically(tween(280))
    val sectionExit = fadeOut(tween(180)) + shrinkVertically(tween(220))
    Column(
        modifier.fillMaxWidth().padding(horizontal = inset).padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(visible = trackerStats.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastTrackerStats.isNotEmpty()) {
                TrackerStatsCard(
                    title = trackerTitle,
                    entries = lastTrackerStats,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        AnimatedVisibility(visible = tags.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastTags.isNotEmpty()) {
                TrackerTagsCard(tags = lastTags, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(visible = staff.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastStaff.isNotEmpty()) {
                TrackerStaffCard(staff = lastStaff, modifier = Modifier.fillMaxWidth())
            }
        }
        AnimatedVisibility(visible = background != null, enter = sectionEnter, exit = sectionExit) {
            lastBackground?.let { bg ->
                TrackerBackgroundCard(text = bg, modifier = Modifier.fillMaxWidth())
            }
        }
        period?.let { (label, value, icon) -> InfoTile(label, value, Modifier.fillMaxWidth(), icon) }
        synonyms?.let { SynonymsTile(it, Modifier.fillMaxWidth()) }
        AnimatedVisibility(visible = links.isNotEmpty(), enter = sectionEnter, exit = sectionExit) {
            if (lastLinks.isNotEmpty()) {
                TrackerLinksCard(links = lastLinks, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StaggeredTwoColumnGrid(
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        val gapPx = spacing.roundToPx()
        val colWidth = ((constraints.maxWidth - gapPx).coerceAtLeast(0)) / 2
        val itemConstraints =
            constraints.copy(
                minWidth = colWidth,
                maxWidth = colWidth,
                minHeight = 0,
            )
        val placeables = measurables.map { it.measure(itemConstraints) }
        val colHeights = IntArray(2)
        val positions = ArrayList<Pair<Int, Int>>(placeables.size)
        for (p in placeables) {
            val col = if (colHeights[0] <= colHeights[1]) 0 else 1
            val x = col * (colWidth + gapPx)
            val y = colHeights[col]
            positions.add(x to y)
            colHeights[col] = y + p.height + gapPx
        }
        val totalHeight = (maxOf(colHeights[0], colHeights[1]) - gapPx).coerceAtLeast(0)
        layout(constraints.maxWidth, totalHeight) {
            placeables.forEachIndexed { index, p ->
                val (x, y) = positions[index]
                p.placeRelative(x, y)
            }
        }
    }
}

@Composable
private fun TrackerStatsCard(
    title: String,
    entries: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(title, Icons.Outlined.Leaderboard)
            StaggeredTwoColumnGrid(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                spacing = 8.dp,
            ) {
                entries.forEach { (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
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

@Composable
private fun TrackerTagsCard(
    tags: List<TrackerTag>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_tags), Icons.Outlined.Tag)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${tag.rank}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackerStaffCard(
    staff: List<TrackerStaff>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_main_staff), Icons.Outlined.Person)
            StaggeredTwoColumnGrid(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                spacing = 8.dp,
            ) {
                staff.forEach { member ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = member.role,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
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

@Composable
private fun TrackerBackgroundCard(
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
            CardLabel(AppStrings.get(R.string.str_background), Icons.Outlined.Info)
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
                                Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                    if (expanded) AppStrings.get(R.string.str_close) else AppStrings.get(R.string.str_more),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Icon(
                                    Icons.Outlined.ExpandMore,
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
private fun TrackerLinksCard(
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
            CardLabel(AppStrings.get(R.string.str_external_links), Icons.Outlined.Link)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                links.forEach { link ->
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
                                text = link.site,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                Icons.AutoMirrored.Outlined.OpenInNew,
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

private fun buildTrackerLinks(
    info: AnimeScoreInfo,
    showMal: Boolean,
    showAni: Boolean,
): List<TrackerLink> {
    val out = mutableListOf<TrackerLink>()
    if (showMal) {
        info.malId?.takeIf { it > 0 }?.let { id ->
            out.add(TrackerLink(site = "MyAnimeList", url = "https://myanimelist.net/anime/$id"))
        }
    }
    if (showAni) {
        info.aniListId?.takeIf { it > 0 }?.let { id ->
            out.add(TrackerLink(site = "AniList", url = "https://anilist.co/anime/$id"))
        }
        out.addAll(info.externalLinks)
    }
    return out.distinctBy { it.url.trimEnd('/').lowercase(Locale.US) }
}

@Composable
private fun buildTrackerStatEntries(
    info: AnimeScoreInfo,
    showMal: Boolean,
    showAni: Boolean,
): List<Pair<String, String>> {
    val both = showMal && showAni
    val malRank = if (showMal) info.malRank?.let { "#$it" } else null
    val aniRank = if (showAni) info.aniListRank?.let { "#$it" } else null
    val rankVal =
        when {
            both && malRank != null && aniRank != null -> "MAL $malRank · AL $aniRank"
            malRank != null -> malRank
            else -> aniRank
        }

    val malPop = if (showMal) info.malPopularity?.let { "#$it" } else null
    val aniPop = if (showAni) info.aniListPopularityRank?.let { "#$it" } else null
    val popVal =
        when {
            both && malPop != null && aniPop != null -> "MAL $malPop · AL $aniPop"
            malPop != null -> malPop
            else -> aniPop
        }

    val malMembers = if (showMal) info.malMembers?.let { fmtNum(it.toString()) } else null
    val aniMembers = if (showAni) info.aniListMembers?.let { fmtNum(it.toString()) } else null
    val membersVal =
        when {
            both && malMembers != null && aniMembers != null -> "MAL $malMembers · AL $aniMembers"
            malMembers != null -> malMembers
            else -> aniMembers
        }

    val scoredByVal =
        if (showMal) {
            info.malScoringUsers?.let {
                val formatted = fmtNum(it.toString())
                if (both) "MAL $formatted" else formatted
            }
        } else {
            null
        }

    val rawSource =
        (if (showMal) info.malSource else null)
            ?: (if (showAni) info.aniListSource else null)
    val sourceVal = rawSource?.let(::formatTrackerSource)
    val ratingVal = if (showMal) info.malRating?.let(::formatMalRating) else null

    return listOfNotNull(
        rankVal?.let { AppStrings.get(R.string.str_rank) to it },
        popVal?.let { AppStrings.get(R.string.str_popularity) to it },
        membersVal?.let { AppStrings.get(R.string.str_members) to it },
        scoredByVal?.let { AppStrings.get(R.string.str_scored_by) to it },
        sourceVal?.let { AppStrings.get(R.string.str_source_material) to it },
        ratingVal?.let { AppStrings.get(R.string.str_age_rating) to it },
    )
}

private fun formatTrackerSource(raw: String): String =
    when (raw.lowercase(Locale.US).trim()) {
        "manga" -> "Manga"
        "light_novel" -> "Light Novel"
        "web_novel" -> "Web Novel"
        "visual_novel" -> "Visual Novel"
        "novel" -> "Novel"
        "original" -> "Original"
        "video_game", "game" -> "Video Game"
        "4_koma_manga" -> "4-Koma Manga"
        "web_manga" -> "Web Manga"
        "digital_manga" -> "Digital Manga"
        "music" -> "Music"
        "card_game" -> "Card Game"
        "mixed_media", "multimedia_project" -> "Mixed Media"
        "picture_book" -> "Picture Book"
        "book" -> "Book"
        "comic" -> "Comic"
        "other" -> "Other"
        else -> raw.replace('_', ' ').toTitleCase()
    }

private fun formatMalRating(raw: String): String =
    when (raw.lowercase(Locale.US).trim()) {
        "g" -> "G (All Ages)"
        "pg" -> "PG (Children)"
        "pg_13" -> "PG-13"
        "r" -> "R - 17+"
        "r+" -> "R+ (Mild Nudity)"
        "rx" -> "Rx (Hentai)"
        else -> raw.uppercase(Locale.US)
    }

