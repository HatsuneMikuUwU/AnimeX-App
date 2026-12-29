@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.History
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.ShadowIcon
import com.uwu.animex.ui.common.SmallWavyProgress
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowUp
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.DangerCircle
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.Pause

@Composable
fun DownloadStatusButton(
    item: Downloads.Item?,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
    iconShadow: Boolean = false,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }

    @Composable
    fun StatusIcon(
        icon: ImageVector,
        description: String,
        tint: Color = LocalContentColor.current,
        iconSize: Dp = 24.dp,
    ) {
        if (iconShadow) {
            ShadowIcon(icon, description, size = iconSize + 2.dp, tint = tint)
        } else {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
        }
    }
    Box(modifier) {
        IconButton(
            onClick = hapticClick {
                if (item ==
                    null
                ) {
                    onStart()
                } else {
                    menu = true
                }
            },
            shapes = IconButtonDefaults.shapes(),
        ) {
            if (item == null) {
                StatusIcon(SolarIcons.LineDuotone.Download.imageVector, AppStrings.get(R.string.str_download))
            } else {
                when (item.status) {
                    Downloads.Status.QUEUED ->
                        AppLoadingIndicator(Modifier.size(24.dp))
                    Downloads.Status.DOWNLOADING ->
                        if (item.percent >= 0f) {
                            SmallWavyProgress(
                                progress = { (item.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            AppLoadingIndicator(Modifier.size(24.dp))
                        }
                    Downloads.Status.PAUSED -> StatusIcon(
                        SolarIcons.LineDuotone.Pause.imageVector,
                        AppStrings.get(R.string.str_paused),
                        iconSize = 20.dp,
                    )
                    Downloads.Status.COMPLETED ->
                        StatusIcon(
                            SolarIcons.LineDuotone.CheckCircle.imageVector,
                            AppStrings.get(R.string.str_download_complete),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    Downloads.Status.FAILED ->
                        StatusIcon(
                            SolarIcons.LineDuotone.DangerCircle.imageVector,
                            AppStrings.get(R.string.str_failed),
                            tint = MaterialTheme.colorScheme.error,
                        )
                }
            }
        }
        AppDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (item == null) return@AppDropdownMenu
            val id = item.id
            when (item.status) {
                Downloads.Status.QUEUED, Downloads.Status.DOWNLOADING -> {
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.action_pause)) },
                        onClick = hapticClick {
                            menu = false
                            Downloads.pause(ctx, id)
                        },
                    )
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.str_cancel)) },
                        isDestructive = true,
                        onClick = hapticClick {
                            menu = false
                            Downloads.remove(ctx, id)
                        },
                    )
                }
                Downloads.Status.PAUSED -> {
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.str_continue)) },
                        onClick = hapticClick {
                            menu = false
                            Downloads.resume(ctx, id)
                        },
                    )
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.action_delete)) },
                        isDestructive = true,
                        onClick = hapticClick {
                            menu = false
                            Downloads.remove(ctx, id)
                        },
                    )
                }
                Downloads.Status.FAILED -> {
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.str_try_again)) },
                        onClick = hapticClick {
                            menu = false
                            Downloads.retry(ctx, id)
                        },
                    )
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.action_delete)) },
                        isDestructive = true,
                        onClick = hapticClick {
                            menu = false
                            Downloads.remove(ctx, id)
                        },
                    )
                }
                Downloads.Status.COMPLETED ->
                    FloatingGlassMenuItem(
                        text = { Text(AppStrings.get(R.string.str_delete_downloaded_file)) },
                        isDestructive = true,
                        onClick = hapticClick {
                            menu = false
                            Downloads.remove(ctx, id)
                        },
                    )
            }
        }
    }
}

private data class DownloadGroup(
    val key: String,
    val items: List<Downloads.Item>,
)

private fun playClipFile(
    ctx: Context,
    d: Downloads.Item,
) {
    val uri = d.fileUri?.let(Uri::parse) ?: return
    val intent =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val _ = runCatching { ctx.startActivity(intent) }
}

private fun statusLine(
    ctx: Context,
    d: Downloads.Item,
): String {
    val size = Formatter.formatShortFileSize(ctx, d.bytes)
    val quality = d.meta.quality?.takeIf { it.isNotBlank() }
    val status =
        when (d.status) {
            Downloads.Status.QUEUED -> AppStrings.get(R.string.str_queued)
            Downloads.Status.DOWNLOADING ->
                if (d.percent >= 0f) "${d.percent.toInt()}% · $size" else size
            Downloads.Status.PAUSED -> AppStrings.get(R.string.fmt_paused, size)
            Downloads.Status.COMPLETED -> AppStrings.get(R.string.fmt_done_with_size, size)
            Downloads.Status.FAILED -> d.error?.let { AppStrings.get(R.string.fmt_failed, it) }
                ?: AppStrings.get(R.string.str_failed)
        }
    return listOfNotNull(quality, status).joinToString(" · ")
}

@Composable
fun DownloadsPage(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
) {
    val backdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()
    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.download_channel_name),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop) {
                DownloadsScreen(onOpen, onPlay, listState)
            }
            ScrollEdgeButtons(
                listState = listState,
                backdrop = backdrop,
                bottomPadding =
                    16.dp + LocalBottomInset.current,
            )
        }
    }
}

@Composable
fun DownloadsScreen(
    onOpen: (String) -> Unit,
    onPlay: (episodeId: String, title: String, movieId: String?, epIndex: String?) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val groups =
        remember(downloads) {
            downloads.values
                .groupBy { if (it.meta.isClip) it.id else it.meta.movieId ?: it.id }
                .map { (key, items) ->
                    DownloadGroup(key, items.sortedBy { it.meta.epIndex?.toFloatOrNull() ?: Float.MAX_VALUE })
                }.sortedWith(
                    compareBy<DownloadGroup> { g -> g.items.all { it.status == Downloads.Status.COMPLETED } }
                        .thenByDescending { g -> g.items.maxOf { it.startTimeMs } },
                )
        }
    if (groups.isEmpty()) {
        AnimatedEmptyState(
            icon = SolarIcons.LineDuotone.Download.imageVector,
            title = AppStrings.get(R.string.str_no_downloads_yet),
            message = AppStrings.get(R.string.str_download_episodes_from_the_detail_page),
        )
        return
    }
    val ctx = LocalContext.current
    val open: (Downloads.Item) -> Unit = { d ->
        if (d.meta.isClip) {
            if (d.status == Downloads.Status.COMPLETED) playClipFile(ctx, d) else d.meta.movieId?.let(onOpen)
        } else if (d.status == Downloads.Status.COMPLETED) {
            History.record(
                Movie(
                    id = d.meta.movieId,
                    title = d.meta.movieTitle,
                    image_poster = d.meta.image,
                    views = d.meta.views,
                    favorites = d.meta.favorites,
                ),
                d.meta.epIndex,
                d.id,
            )
            onPlay(
                d.id,
                "${d.meta.movieTitle.orEmpty()} - Ep ${d.meta.epIndex.orEmpty()}",
                d.meta.movieId,
                d.meta.epIndex,
            )
        } else {
            d.meta.movieId?.let(onOpen)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding =
            PaddingValues(
                top = 16.dp + LocalTopInset.current,
                bottom =
                    16.dp + LocalBottomInset.current,
            ),
    ) {
        items(groups, key = { it.key }, contentType = { "download-group" }) { g ->
            if (g.items.size == 1) {
                DownloadCard(g.items.first()) { open(g.items.first()) }
            } else {
                DownloadGroupCard(g, open)
            }
        }
    }
}

@Composable
private fun DownloadCard(
    d: Downloads.Item,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 8.dp)
                .hapticClick(onClick = onClick),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Poster(d.meta.image, Modifier.size(60.dp, 86.dp), 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    d.meta.movieTitle.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (d.meta.isClip) {
                        "Cuplix · ${d.meta.epIndex.orEmpty()}"
                    } else {
                        "Episode ${d.meta.epIndex.orEmpty()}"
                    },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    statusLine(ctx, d),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            DownloadStatusButton(d, onStart = {})
        }
    }
}

@Composable
private fun DownloadGroupCard(
    group: DownloadGroup,
    onItemClick: (Downloads.Item) -> Unit,
) {
    val ctx = LocalContext.current
    var expanded by rememberSaveable(group.key) { mutableStateOf(false) }
    val first = group.items.first()
    val done = group.items.count { it.status == Downloads.Status.COMPLETED }
    val active =
        group.items.count {
            it.status == Downloads.Status.QUEUED || it.status == Downloads.Status.DOWNLOADING
        }
    val total = Formatter.formatShortFileSize(ctx, group.items.sumOf { it.bytes })
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 8.dp)
                .hapticClick { expanded = !expanded },
    ) {
        Column {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Poster(first.meta.image, Modifier.size(60.dp, 86.dp), 12.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        first.meta.movieTitle.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        AppStrings.get(R.string.fmt_episodes_count, group.items.size),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        listOfNotNull(
                            AppStrings.get(R.string.fmt_done_count, done),
                            active.takeIf { it > 0 }?.let { AppStrings.get(R.string.fmt_running, it) },
                            total,
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Icon(
                    if (expanded) SolarIcons.LineDuotone.AltArrowUp.imageVector else SolarIcons.LineDuotone.AltArrowDown.imageVector,
                    contentDescription = if (expanded) {
                        AppStrings.get(
                            R.string.str_close_episode_list,
                        )
                    } else {
                        AppStrings.get(R.string.str_open_episode_list)
                    },
                    modifier = Modifier.padding(12.dp),
                )
            }
            AnimatedVisibility(expanded, enter = AppMotion.expandEnter(), exit = AppMotion.expandExit()) {
                Column(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                    group.items.forEach { d ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                ),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .hapticClick { onItemClick(d) },
                        ) {
                            Row(
                                Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Episode ${d.meta.epIndex.orEmpty()}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        statusLine(ctx, d),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                }
                                DownloadStatusButton(d, onStart = {})
                            }
                        }
                    }
                }
            }
        }
    }
}
