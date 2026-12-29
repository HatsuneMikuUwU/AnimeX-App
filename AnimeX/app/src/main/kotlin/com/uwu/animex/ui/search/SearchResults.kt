@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.api.TraceMoe
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.ExploreData
import com.uwu.animex.ui.background.SeasonalEvent
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.SectionHeader
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Calendar
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.SmileCircle
import io.github.wolfeleo2.solaricons.lineduotone.Tv
import io.github.wolfeleo2.solaricons.lineduotone.Widget4
import top.yukonga.miuix.kmp.squircle.squircleSurface

private const val PREVIEW_LIMIT = 3

@Composable
internal fun CategoryContent(
    data: ExploreData,
    listState: LazyListState,
    onFilter: (kind: String, id: String, title: String) -> Unit,
    onOpenCategory: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenYear: () -> Unit,
    onOpenType: () -> Unit,
    onOpenExploreChar: () -> Unit = {},
    onOpenCharTalk: (npcId: String, npcName: String, npcImage: String) -> Unit = { _, _, _ -> },
    greetingMessage: String? = null,
    seasonalEvent: SeasonalEvent? = null,
) {
    val types = data.typeOrDefault
    val genres = data.genre.take(PREVIEW_LIMIT)
    val studios = data.studio
    val years = data.year.take(PREVIEW_LIMIT)
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val characters = data.character.take(PREVIEW_LIMIT)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                top = 16.dp + LocalTopInset.current,
                bottom = fabClearance() + LocalBottomInset.current,
            ),
    ) {
        if (!greetingMessage.isNullOrEmpty()) {
            item(key = "explore-greeting", contentType = "greeting") {
                ExploreGreetingCard(
                    message = greetingMessage,
                    seasonalEvent = seasonalEvent,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                )
            }
        }
        if (genres.isNotEmpty()) {
            item {
                SectionHeader(
                    AppStrings.get(R.string.str_categories),
                    onMore = onOpenCategory,
                    topPadding = if (greetingMessage.isNullOrEmpty()) 4.dp else 18.dp,
                    icon = SolarIcons.LineDuotone.Widget4.imageVector,
                )
            }
            itemsIndexed(genres, key = {
                index,
                item,
                ->
                "genre-$index-${item.id ?: item.displayName}"
            }, contentType = {
                _,
                _,
                ->
                "genre"
            }) { index, item ->
                GenreCard(
                    item = item,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = if (index == genres.lastIndex) 0.dp else 8.dp,
                            ),
                ) {
                    val filterId = item.id?.takeIf { it.isNotBlank() } ?: item.displayName
                    onFilter("genre", filterId, item.displayName)
                }
            }
        }

        item {
            SectionHeader(
                AppStrings.get(R.string.str_studios),
                onMore = onOpenStudio,
                topPadding = if (genres.isEmpty() && greetingMessage.isNullOrEmpty()) 4.dp else 18.dp,
                icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
            )
            if (studios.isNotEmpty()) {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    studios.forEach { item ->
                        TypeCard(item.displayName) {
                            onFilter("studio", item.displayName, item.displayName)
                        }
                    }
                }
            } else {
                Text(
                    AppStrings.get(R.string.str_no_studios_found),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontSize = 13.sp,
                )
            }
        }

        if (years.isNotEmpty()) {
            item {
                SectionHeader(
                    AppStrings.get(R.string.str_years),
                    onMore = onOpenYear,
                    icon = SolarIcons.LineDuotone.Calendar.imageVector,
                )
            }
            itemsIndexed(years, key = {
                index,
                item,
                ->
                "year-$index-${item.displayName}"
            }, contentType = { _, _ -> "year" }) { index, item ->
                YearCard(
                    item = item,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = if (index == years.lastIndex) 0.dp else 8.dp),
                ) {
                    onFilter("year", item.displayName, item.displayName)
                }
            }
        }

        item {
            SectionHeader(
                AppStrings.get(R.string.str_types),
                onMore = onOpenType,
                icon = SolarIcons.LineDuotone.Tv.imageVector,
            )
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                types.forEach { item ->
                    val label = AppStrings.animeType(item.displayName)
                    TypeCard(label) {
                        onFilter("type", item.displayName, label)
                    }
                }
            }
        }

        if (animeinAccountEnabled) {
            item {
                SectionHeader(
                    AppStrings.get(R.string.str_characters),
                    onMore = onOpenExploreChar,
                    icon = SolarIcons.LineDuotone.SmileCircle.imageVector,
                )
            }
            if (characters.isNotEmpty()) {
                itemsIndexed(characters, key = {
                    idx,
                    item,
                    ->
                    "char-${item.id ?: idx}"
                }, contentType = { _, _ -> "character" }) { index, item ->
                    CharacterCard(
                        name = item.displayName,
                        imageUrl = item.imageUrl,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    bottom = if (index == characters.lastIndex) 0.dp else 8.dp,
                                ),
                    ) {
                        val npcId = item.id?.takeIf { it.isNotBlank() }
                        if (npcId != null) {
                            onOpenCharTalk(npcId, item.displayName, item.imageUrl.orEmpty())
                        } else {
                            onOpenExploreChar()
                        }
                    }
                }
            } else {
                item(key = "char-empty-entry") {
                    CharacterCard(
                        name = AppStrings.get(R.string.str_char_explore_title),
                        imageUrl = null,
                        subtitle = AppStrings.get(R.string.str_char_explore_subtitle),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        onClick = onOpenExploreChar,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ImageSearchResults(
    results: List<TraceMoe.Result>,
    resolvingTitle: String?,
    onPick: (TraceMoe.Result) -> Unit,
) {
    if (results.isEmpty()) return
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp + LocalTopInset.current,
                    bottom = fabClearance() + LocalBottomInset.current,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val top = results.first()
            item(key = "top") {
                TopResultCard(top, busy = resolvingTitle == top.displayTitle, enabled = resolvingTitle == null) {
                    onPick(top)
                }
            }
            itemsIndexed(
                results.drop(1),
                key = { i, it -> "$i-${it.anilist?.id}-${it.episode}-${it.displayTitle}" },
                contentType = { _, _ -> "trace-result" },
            ) { _, hit ->
                ResultRowCard(
                    hit,
                    busy = resolvingTitle == hit.displayTitle,
                    enabled = resolvingTitle == null,
                ) {
                    onPick(hit)
                }
            }
        }
    }
}

@Composable
private fun TopResultCard(
    hit: TraceMoe.Result,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .squircleSurface(color = MaterialTheme.colorScheme.primaryContainer, cornerRadius = 32.dp)
            .clickable(enabled = enabled, onClick = hapticClick(block = onClick), role = Role.Button)
            .padding(10.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .squircleSurface(color = MaterialTheme.colorScheme.surfaceContainer, cornerRadius = 22.dp),
        ) {
            AsyncImage(
                model = hit.image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularWavyProgressIndicator(
                    progress = { hit.similarityPercent / 100f },
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    AppStrings.get(R.string.fmt_similarity_percent, hit.similarityPercent),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    hit.displayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hit.episodeLabel.isNotBlank()) {
                    Text(
                        "Episode ${hit.episodeLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
            }
            if (busy) {
                LoadingIndicator(Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun ResultRowCard(
    hit: TraceMoe.Result,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .squircleSurface(color = MaterialTheme.colorScheme.surfaceContainer, cornerRadius = 28.dp)
            .clickable(enabled = enabled, onClick = hapticClick(block = onClick), role = Role.Button)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AsyncImage(
            model = hit.image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(64.dp)
                    .squircleSurface(color = MaterialTheme.colorScheme.surfaceContainerHighest, cornerRadius = 18.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                hit.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (hit.episodeLabel.isNotBlank()) {
                Text(
                    "Ep ${hit.episodeLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (busy) {
            LoadingIndicator(Modifier.size(22.dp))
        } else {
            Box(
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    "${hit.similarityPercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}
