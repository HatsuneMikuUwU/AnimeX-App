@file:OptIn(ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Reviews
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.api.TenraiCatalogBridge
import com.uwu.animex.data.api.TenraiExternalLink
import com.uwu.animex.data.api.TenraiNews
import com.uwu.animex.data.api.TenraiRelationGroup
import com.uwu.animex.data.api.TenraiReview
import com.uwu.animex.data.api.TenraiStatistics
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.viewmodel.TenraiDetailUi
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun TenraiInfoSections(
    detail: TenraiDetailUi,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val full = detail.full
    val stats = detail.statistics
    val hasAny =
        (stats?.hasData == true) ||
            (full?.openings?.isNotEmpty() == true) ||
            (full?.endings?.isNotEmpty() == true) ||
            detail.reviews.isNotEmpty() ||
            detail.news.isNotEmpty() ||
            detail.pictures.isNotEmpty() ||
            (full?.external?.isNotEmpty() == true)

    if (!hasAny) return

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (stats != null && stats.hasData) {
            TenraiStatisticsCard(stats)
        }

        if (full != null && (full.openings.isNotEmpty() || full.endings.isNotEmpty())) {
            TenraiThemesCard(
                openings = full.openings,
                endings = full.endings,
                snackbar = snackbar,
            )
        }

        if (detail.reviews.isNotEmpty()) {
            TenraiReviewsCard(reviews = detail.reviews)
        }

        if (detail.news.isNotEmpty()) {
            TenraiNewsCard(news = detail.news)
        }

        if (detail.pictures.isNotEmpty()) {
            TenraiGalleryCard(pictures = detail.pictures)
        }

        if (full != null && full.external.isNotEmpty()) {
            TenraiExternalLinksCard(links = full.external)
        }
    }
}

@Composable
private fun TenraiSectionCard(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cs.surfaceContainer)
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                )
            }
            trailing?.invoke()
        }
        content()
    }
}

@Composable
private fun TenraiStatisticsCard(stats: TenraiStatistics) {
    val cs = MaterialTheme.colorScheme
    var showStatus by rememberSaveable { mutableStateOf(false) }

    TenraiSectionCard(
        icon = Icons.Outlined.BarChart,
        title = stringResource(R.string.str_tenrai_statistics),
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = !showStatus,
                    onClick = { showStatus = false },
                    label = { Text(stringResource(R.string.str_tenrai_score_dist), style = MaterialTheme.typography.labelSmall) },
                )
                FilterChip(
                    selected = showStatus,
                    onClick = { showStatus = true },
                    label = { Text(stringResource(R.string.str_tenrai_status_dist), style = MaterialTheme.typography.labelSmall) },
                )
            }
        },
    ) {
        if (!showStatus && stats.scores.isNotEmpty()) {
            val maxPct = stats.scores.maxOfOrNull { it.percentage }?.coerceAtLeast(1.0) ?: 100.0
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                stats.scores.take(6).forEach { bucket ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = bucket.score.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(20.dp),
                        )
                        LinearProgressIndicator(
                            progress = { (bucket.percentage / maxPct).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)),
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f%%", bucket.percentage),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.width(42.dp),
                        )
                    }
                }
            }
        } else {
            val items =
                listOf(
                    "Completed" to stats.completed,
                    "Watching" to stats.watching,
                    "Plan to Watch" to stats.planToWatch,
                    "On-Hold" to stats.onHold,
                    "Dropped" to stats.dropped,
                )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items.forEach { (label, value) ->
                    Column(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(cs.surfaceContainerHighest)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text(
                            fmtNum(value.toString()),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TenraiThemesCard(
    openings: List<String>,
    endings: List<String>,
    snackbar: SnackbarHostState,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.str_tenrai_copied)
    val opLabel = stringResource(R.string.str_tenrai_opening)
    val edLabel = stringResource(R.string.str_tenrai_ending)

    fun copyTrack(text: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("theme", text))
        snackbar.show(scope, copiedMsg)
    }

    fun searchYouTube(text: String) {
        val q = Uri.encode(text)
        val _ = runCatching { uriHandler.openUri("https://www.youtube.com/results?search_query=$q") }
    }

    TenraiSectionCard(
        icon = Icons.Outlined.MusicNote,
        title = stringResource(R.string.str_tenrai_themes),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            openings.take(6).forEach { track ->
                ThemeTrackRow(badge = opLabel, track = track, onCopy = { copyTrack(track) }, onSearch = { searchYouTube(track) })
            }
            endings.take(6).forEach { track ->
                ThemeTrackRow(badge = edLabel, track = track, onCopy = { copyTrack(track) }, onSearch = { searchYouTube(track) })
            }
        }
    }
}

@Composable
private fun ThemeTrackRow(
    badge: String,
    track: String,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(cs.surfaceContainerHighest)
                .clickable(onClick = onCopy)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = badge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = cs.onPrimaryContainer,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primaryContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Text(
            text = track,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = cs.onSurfaceVariant)
        }
        IconButton(onClick = onSearch, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp), tint = cs.primary)
        }
    }
}

@Composable
private fun TenraiReviewsCard(reviews: List<TenraiReview>) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var hideSpoilers by rememberSaveable { mutableStateOf(true) }
    var sentimentFilter by rememberSaveable { mutableStateOf("all") }
    val translatedMap = remember { mutableStateMapOf<Int, String>() }
    val showTranslatedMap = remember { mutableStateMapOf<Int, Boolean>() }

    val filtered =
        remember(reviews, hideSpoilers, sentimentFilter) {
            reviews
                .filter { r ->
                    if (hideSpoilers && r.isSpoiler) return@filter false
                    when (sentimentFilter) {
                        "recommended" -> r.tags.any { it.equals("Recommended", ignoreCase = true) }
                        "mixed" -> r.tags.any { it.contains("Mixed", ignoreCase = true) }
                        "not_rec" -> r.tags.any { it.contains("Not Recommended", ignoreCase = true) }
                        else -> true
                    }
                }.take(5)
        }

    TenraiSectionCard(
        icon = Icons.Outlined.Reviews,
        title = stringResource(R.string.str_tenrai_reviews),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.str_tenrai_hide_spoilers),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
            Switch(checked = hideSpoilers, onCheckedChange = { hideSpoilers = it })
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val chips =
                listOf(
                    "all" to stringResource(R.string.str_tenrai_all),
                    "recommended" to stringResource(R.string.str_tenrai_recommended),
                    "mixed" to stringResource(R.string.str_tenrai_mixed),
                    "not_rec" to stringResource(R.string.str_tenrai_not_recommended),
                )
            chips.forEach { (key, label) ->
                FilterChip(
                    selected = sentimentFilter == key,
                    onClick = { sentimentFilter = key },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.str_tenrai_no_reviews),
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { rev ->
                    val isTranslated = showTranslatedMap[rev.malId] == true
                    val bodyText =
                        if (isTranslated) {
                            translatedMap[rev.malId] ?: rev.review
                        } else {
                            rev.review
                        }
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainerHighest)
                                .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rev.username,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            rev.score?.let { sc ->
                                Text(
                                    text = "★ $sc/10",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary,
                                )
                            }
                        }
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = listOfNotNull(rev.date, rev.tags.firstOrNull()).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                            Row(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(cs.primaryContainer.copy(alpha = 0.6f))
                                        .clickable {
                                            if (isTranslated) {
                                                showTranslatedMap[rev.malId] = false
                                            } else {
                                                val cached = translatedMap[rev.malId] ?: Translator.cached(rev.review.take(600))
                                                if (cached != null) {
                                                    translatedMap[rev.malId] = cached
                                                    showTranslatedMap[rev.malId] = true
                                                } else {
                                                    scope.launch {
                                                        val res = Translator.toIndonesian(rev.review.take(600))
                                                        if (!res.isNullOrBlank()) {
                                                            translatedMap[rev.malId] = res
                                                            showTranslatedMap[rev.malId] = true
                                                        }
                                                    }
                                                }
                                            }
                                        }.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(13.dp), tint = cs.onPrimaryContainer)
                                Text(
                                    text =
                                        if (isTranslated) {
                                            stringResource(R.string.str_tenrai_show_original)
                                        } else {
                                            stringResource(R.string.str_tenrai_translate)
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onPrimaryContainer,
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
private fun TenraiNewsCard(news: List<TenraiNews>) {
    val cs = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    TenraiSectionCard(
        icon = Icons.Outlined.Newspaper,
        title = stringResource(R.string.str_tenrai_news),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            news.take(4).forEach { item ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.surfaceContainerHighest)
                            .clickable { val _ = runCatching { uriHandler.openUri(item.url) } }
                            .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOfNotNull(item.date, item.author).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun TenraiGalleryCard(pictures: List<String>) {
    val uriHandler = LocalUriHandler.current

    TenraiSectionCard(
        icon = Icons.Outlined.PhotoLibrary,
        title = stringResource(R.string.str_tenrai_gallery),
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            items(pictures.take(10), key = { it }) { url ->
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .width(104.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { val _ = runCatching { uriHandler.openUri(url) } },
                )
            }
        }
    }
}

@Composable
private fun TenraiExternalLinksCard(links: List<TenraiExternalLink>) {
    val cs = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    TenraiSectionCard(
        icon = Icons.Outlined.Language,
        title = stringResource(R.string.str_tenrai_external_links),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            links.take(10).forEach { link ->
                Row(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(cs.surfaceContainerHighest)
                            .clickable { val _ = runCatching { uriHandler.openUri(link.url) } }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(link.name, style = MaterialTheme.typography.labelMedium, color = cs.onSurface)
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp), tint = cs.primary)
                }
            }
        }
    }
}

@Composable
internal fun TenraiRelationsSection(
    relations: List<TenraiRelationGroup>,
    snackbar: SnackbarHostState,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val animeGroups =
        remember(relations) {
            relations.mapNotNull { g ->
                val animeEntries = g.entries.filter { it.type.equals("anime", ignoreCase = true) }
                if (animeEntries.isEmpty()) null else g.copy(entries = animeEntries)
            }
        }
    if (animeGroups.isEmpty()) return

    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.str_tenrai_relations),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
        )
        animeGroups.forEach { group ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = group.relation,
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                group.entries.forEach { entry ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceContainer)
                                .clickable {
                                    scope.launch {
                                        val found = TenraiCatalogBridge.resolveByTitles(listOf(entry.name))
                                        val targetId = found?.id?.takeIf { it.isNotBlank() }
                                        if (targetId != null) {
                                            onOpen(targetId)
                                        } else {
                                            snackbar.show(scope, AppStrings.get(R.string.str_tenrai_not_in_catalog))
                                        }
                                    }
                                }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp), tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
