@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.nekopoi

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.nekopoi.NekopoiDownloadGroup
import com.uwu.animex.data.nekopoi.NekopoiSeriesEpisode
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.contentTopPadding
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.NekopoiPostViewModel
import com.uwu.animex.ui.viewmodel.NekopoiSeriesViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.Copy
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.InfoCircle
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import top.yukonga.miuix.kmp.squircle.squircleClip

@Composable
fun NekopoiPostScreen(
    postId: Int,
    initialTitle: String = "",
    initialImage: String = "",
    onBack: () -> Unit,
    onPlayStream: (url: String, title: String, mirrors: List<String>) -> Unit,
    onOpenSeries: (seriesId: Int, title: String, image: String) -> Unit,
    viewModel: NekopoiPostViewModel = viewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(postId) {
        viewModel.load(postId)
    }

    val title = ui.detail?.title?.takeIf { it.isNotBlank() } ?: initialTitle.ifBlank { stringResource(R.string.str_nekopoi) }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            when {
                ui.loading && ui.detail == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator(Modifier.size(44.dp))
                    }
                }
                ui.error != null && ui.detail == null -> {
                    ErrorState(
                        message = ui.error ?: stringResource(R.string.str_nekopoi_load_failed),
                        onRetry = { viewModel.load(postId, force = true) },
                    )
                }
                else -> {
                    val detail = ui.detail ?: return@BlurContentBox
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = contentTopPadding(),
                                bottom = 24.dp + LocalBottomInset.current,
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "header") {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .squircleClip(20.dp)
                                        .cardBackground()
                                        .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .width(104.dp)
                                            .aspectRatio(2f / 3f)
                                            .squircleClip(12.dp),
                                ) {
                                    Poster(
                                        detail.image ?: initialImage.ifBlank { null },
                                        Modifier.fillMaxSize(),
                                        radius = 12.dp,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = detail.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface,
                                    )
                                    detail.date?.takeIf { it.isNotBlank() }?.let { date ->
                                        Text(
                                            text = date,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.primary,
                                        )
                                    }
                                    if (detail.streams.isNotEmpty()) {
                                        Button(
                                            onClick =
                                                hapticClick {
                                                    onPlayStream(detail.streams.first(), detail.title, detail.streams)
                                                },
                                            shapes = ButtonDefaults.shapes(),
                                            modifier = Modifier.padding(top = 4.dp),
                                        ) {
                                            Icon(
                                                SolarIcons.LineDuotone.Play.imageVector,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.str_nekopoi_watch_now))
                                        }
                                    }
                                }
                            }
                        }

                        if (detail.streams.isNotEmpty()) {
                            item(key = "streams") {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .squircleClip(20.dp)
                                            .cardBackground()
                                            .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_nekopoi_stream_servers),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    detail.streamNote?.takeIf { it.isNotBlank() }?.let { note ->
                                        Text(
                                            text = note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        detail.streams.forEachIndexed { idx, link ->
                                            FilledTonalButton(
                                                onClick =
                                                    hapticClick {
                                                        onPlayStream(link, detail.title, detail.streams)
                                                    },
                                                shapes = ButtonDefaults.shapes(),
                                            ) {
                                                Icon(
                                                    SolarIcons.LineDuotone.Play.imageVector,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(stringResource(R.string.fmt_nekopoi_server, idx + 1))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        detail.content?.takeIf { it.isNotBlank() }?.let { synopsis ->
                            item(key = "synopsis") {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .squircleClip(20.dp)
                                            .cardBackground()
                                            .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_nekopoi_synopsis),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = synopsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        detail.note?.takeIf { it.isNotBlank() }?.let { note ->
                            item(key = "note") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .squircleClip(16.dp)
                                            .cardBackground()
                                            .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.InfoCircle.imageVector,
                                        contentDescription = null,
                                        tint = cs.primary,
                                    )
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        detail.series?.let { series ->
                            item(key = "parent-series") {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .hapticClick {
                                                onOpenSeries(series.id, series.title, series.image.orEmpty())
                                            }.squircleClip(20.dp)
                                            .cardBackground()
                                            .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .width(56.dp)
                                                .aspectRatio(2f / 3f)
                                                .squircleClip(10.dp),
                                    ) {
                                        Poster(series.image, Modifier.fillMaxSize(), radius = 10.dp)
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = stringResource(R.string.str_nekopoi_series_info),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.primary,
                                        )
                                        Text(
                                            text = series.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        series.genre?.takeIf { it.isNotBlank() }?.let { g ->
                                            Text(
                                                text = g,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Icon(
                                        SolarIcons.LineDuotone.AltArrowRight.imageVector,
                                        contentDescription = null,
                                        tint = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (detail.downloads.isNotEmpty()) {
                            item(key = "downloads-header") {
                                Text(
                                    text = stringResource(R.string.str_nekopoi_downloads),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            itemsIndexed(detail.downloads, key = { idx, g -> "dl-$idx-${g.type}" }) { _, group ->
                                DownloadGroupCard(group = group, context = context)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadGroupCard(
    group: NekopoiDownloadGroup,
    context: Context,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .squircleClip(20.dp)
                .cardBackground()
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                SolarIcons.LineDuotone.Download.imageVector,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = group.type,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        group.links.forEach { link ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = link.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick =
                        hapticClick {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText(link.name, link.link))
                            Toast.makeText(context, context.getString(R.string.str_nekopoi_link_copied), Toast.LENGTH_SHORT).show()
                        },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.Copy.imageVector,
                        contentDescription = stringResource(R.string.str_nekopoi_copy_link),
                        tint = cs.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick =
                        hapticClick {
                            val _ =
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.link)))
                                }
                        },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.SquareShareLine.imageVector,
                        contentDescription = stringResource(R.string.str_nekopoi_open_browser),
                        tint = cs.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun NekopoiSeriesScreen(
    seriesId: Int,
    initialTitle: String = "",
    initialImage: String = "",
    onBack: () -> Unit,
    onOpenPost: (postId: Int, title: String, image: String) -> Unit,
    onOpenGenre: (genreId: Int) -> Unit,
    viewModel: NekopoiSeriesViewModel = viewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(seriesId) {
        viewModel.load(seriesId)
    }

    val title = ui.detail?.title?.takeIf { it.isNotBlank() } ?: initialTitle.ifBlank { stringResource(R.string.str_nekopoi) }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            when {
                ui.loading && ui.detail == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator(Modifier.size(44.dp))
                    }
                }
                ui.error != null && ui.detail == null -> {
                    ErrorState(
                        message = ui.error ?: stringResource(R.string.str_nekopoi_load_failed),
                        onRetry = { viewModel.load(seriesId, force = true) },
                    )
                }
                else -> {
                    val detail = ui.detail ?: return@BlurContentBox
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = contentTopPadding(),
                                bottom = 24.dp + LocalBottomInset.current,
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "series-header") {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .squircleClip(20.dp)
                                        .cardBackground()
                                        .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .width(104.dp)
                                            .aspectRatio(2f / 3f)
                                            .squircleClip(12.dp),
                                ) {
                                    Poster(
                                        detail.image ?: initialImage.ifBlank { null },
                                        Modifier.fillMaxSize(),
                                        radius = 12.dp,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = detail.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.onSurface,
                                    )
                                    detail.meta?.aliases?.takeIf { it.isNotBlank() }?.let { alt ->
                                        Text(
                                            text = alt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val metaSummary =
                                        listOfNotNull(
                                            detail.meta?.score?.takeIf { it.isNotBlank() }?.let { "★ $it" },
                                            detail.meta?.status?.takeIf { it.isNotBlank() },
                                            detail.meta?.duration?.takeIf { it.isNotBlank() },
                                            detail.meta?.aired?.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                    if (metaSummary.isNotBlank()) {
                                        Text(
                                            text = metaSummary,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.primary,
                                        )
                                    }
                                    detail.meta?.producer?.takeIf { it.isNotBlank() }?.let { prod ->
                                        Text(
                                            text = prod,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        val genres = detail.meta?.genres.orEmpty()
                        if (genres.isNotEmpty()) {
                            item(key = "series-genres") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    genres.forEach { genre ->
                                        AssistChip(
                                            onClick =
                                                hapticClick {
                                                    if (genre.id > 0) onOpenGenre(genre.id)
                                                },
                                            label = { Text(genre.name) },
                                        )
                                    }
                                }
                            }
                        }

                        detail.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            item(key = "series-desc") {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .squircleClip(20.dp)
                                            .cardBackground()
                                            .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.str_nekopoi_synopsis),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (detail.episodes.isNotEmpty()) {
                            item(key = "episodes-header") {
                                Text(
                                    text = stringResource(R.string.fmt_nekopoi_episodes, detail.episodes.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            items(detail.episodes, key = { it.id }) { ep ->
                                SeriesEpisodeRow(
                                    episode = ep,
                                    fallbackImage = detail.image ?: initialImage.ifBlank { null },
                                    onClick = { onOpenPost(ep.id, ep.title, ep.image ?: detail.image.orEmpty()) },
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
private fun SeriesEpisodeRow(
    episode: NekopoiSeriesEpisode,
    fallbackImage: String?,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .hapticClick(onClick = onClick)
                .squircleClip(16.dp)
                .cardBackground()
                .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .width(84.dp)
                    .height(52.dp)
                    .squircleClip(10.dp),
        ) {
            Poster(episode.image ?: fallbackImage, Modifier.fillMaxSize(), radius = 10.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = episode.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            episode.date?.takeIf { it.isNotBlank() }?.let { date ->
                Text(
                    text = date,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        Icon(
            SolarIcons.LineDuotone.Play.imageVector,
            contentDescription = null,
            tint = cs.primary,
        )
    }
}
