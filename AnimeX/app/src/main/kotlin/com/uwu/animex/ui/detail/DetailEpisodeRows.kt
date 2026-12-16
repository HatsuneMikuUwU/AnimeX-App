@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.api.AniZipEpisode
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.Progress
import com.uwu.animex.data.model.Episode
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.SmallWavyProgress
import com.uwu.animex.ui.common.WavyLinearProgress
import com.uwu.animex.ui.common.EpisodeMetaChip
import com.uwu.animex.ui.common.hapticClick
import top.yukonga.miuix.kmp.squircle.squircleClip

@Composable
internal fun EpisodeRow(
    ep: Episode,
    fallbackImage: String?,
    download: Downloads.Item?,
    malWatched: Int?,
    modifier: Modifier = Modifier,
    meta: AniZipEpisode? = null,
    isFiller: Boolean = false,
    isRecap: Boolean = false,
    onDownload: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    current: Boolean = false,
    showProgress: Boolean = true,
    onClick: () -> Unit,
) {
    val watch by remember(ep.id) { Progress.watchFlow(ep.id) }
        .collectAsStateWithLifecycle(initialValue = Progress.watchOf(ep.id))
    val progress = Progress.fractionOf(watch)
    val doneInMal =
        malWatched != null &&
            (
                ep.index
                    ?.trim()
                    ?.toIntOrNull()
                    ?.let { it <= malWatched } ?: false
            )
    val done = Progress.isDoneWatch(watch) || doneInMal
    val originalTitle = meta?.title ?: ep.title
    val overview = meta?.overview?.trim()?.takeIf { it.isNotEmpty() }
    val canTranslate = overview != null || !meta?.title.isNullOrBlank()
    val epKey = ep.id ?: "${ep.index}-${ep.title}"

    var showTranslated by rememberSaveable(epKey) { mutableStateOf(false) }
    var translatedOverview by remember(overview) { mutableStateOf(overview?.let { Translator.cached(it) }) }
    var translatedTitle by remember(
        originalTitle,
    ) { mutableStateOf(originalTitle?.let { Translator.cached(it.trim()) }) }
    var translating by remember(overview, originalTitle) { mutableStateOf(false) }
    var translateFailed by remember(overview, originalTitle) { mutableStateOf(false) }

    LaunchedEffect(showTranslated, overview, originalTitle, canTranslate) {
        if (!showTranslated || !canTranslate) return@LaunchedEffect
        val needTitle = !originalTitle.isNullOrBlank() && translatedTitle == null
        val needOverview = overview != null && translatedOverview == null
        if (!needTitle && !needOverview) {
            return@LaunchedEffect
        }
        translating = true
        translateFailed = false

        val results =
            Translator.toIndonesian(
                listOfNotNull(
                    originalTitle?.takeIf { needTitle },
                    overview?.takeIf { needOverview },
                ),
            )
        var next = 0
        val trTitle = if (needTitle) results.getOrNull(next++) else translatedTitle
        val trOverview = if (needOverview) results.getOrNull(next) else translatedOverview
        if (trTitle != null) translatedTitle = trTitle
        if (trOverview != null) translatedOverview = trOverview
        val failed = if (overview != null) trOverview == null else trTitle == null
        if (failed) {
            translateFailed = true
            showTranslated = false
        }
        translating = false
    }

    val shownTitle = if (showTranslated) translatedTitle ?: originalTitle else originalTitle
    val title = if (shownTitle.isNullOrBlank()) "Episode ${ep.index.orEmpty()}" else "${ep.index.orEmpty()}. $shownTitle"
    val extraInfo =
        listOfNotNull(
            meta?.rating?.let { AppStrings.get(R.string.fmt_score, it.replace('.', ',')) },
            meta?.runtime?.let { "${it}m" },
            AniZip.formatDate(meta?.airDate),
        )
    Card(
        shape = RoundedCornerShape(22.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
            ),
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .hapticClick(onLongClick = onLongClick, onClick = onClick)
                .squircleClip(22.dp),
    ) {
        Column {
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(126.dp, 72.dp), Alignment.Center) {
                    Poster(
                        meta?.image ?: ep.image?.takeIf { it.isNotBlank() } ?: fallbackImage,
                        Modifier.matchParentSize(),
                        10.dp,
                        keepPrevious = true,
                    )
                    Box(
                        modifier =
                            Modifier
                                .size(38.dp)
                                .clip(if (done) MaterialShapes.Cookie9Sided.toShape() else CircleShape)
                                .background(
                                    if (done) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f)
                                    } else {
                                        Color(0x99000000)
                                    },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = AppStrings.get(R.string.str_already_watched),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        } else {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (showProgress && !done && progress > 0f) {
                        WavyLinearProgress(
                            progress = { progress },
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = Color(0x66FFFFFF),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).heightIn(min = 72.dp), verticalArrangement = Arrangement.Center) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val metaChips = extraInfo.ifEmpty { listOfNotNull(ep.key_time?.takeIf { it.isNotBlank() }) }
                    if (isFiller || isRecap || metaChips.isNotEmpty()) {
                        val chipContainer =
                            if (current) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                        val chipContent =
                            if (current) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            if (isFiller) {
                                EpisodeMetaChip(
                                    label = AppStrings.get(R.string.str_episode_filler),
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                    emphasized = true,
                                )
                            }
                            if (isRecap) {
                                EpisodeMetaChip(
                                    label = AppStrings.get(R.string.str_episode_recap),
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    emphasized = true,
                                )
                            }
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
                if (!canTranslate && onDownload != null) {
                    Box(Modifier.height(72.dp), contentAlignment = Alignment.Center) {
                        DownloadButton(download, onStart = onDownload)
                    }
                }
            }
            if (canTranslate) {
                OverviewWithTranslate(
                    text = overview?.let { if (showTranslated) translatedOverview ?: it else it },
                    showTranslated = showTranslated,
                    loading = translating,
                    failed = translateFailed,
                    onToggle = { showTranslated = !showTranslated },
                    trailing =
                        onDownload?.let { start ->
                            @Composable { DownloadButton(download, onStart = start) }
                        },
                )
            }
        }
    }
}


@Composable
internal fun DownloadButton(
    item: Downloads.Item?,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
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
                Icon(Icons.Outlined.Download, contentDescription = AppStrings.get(R.string.str_download))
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
                    Downloads.Status.PAUSED -> Icon(
                        Icons.Outlined.Pause,
                        contentDescription = AppStrings.get(R.string.str_paused),
                    )
                    Downloads.Status.COMPLETED ->
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = AppStrings.get(R.string.str_download_complete),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    Downloads.Status.FAILED ->
                        Icon(
                            Icons.Outlined.Error,
                            contentDescription = AppStrings.get(R.string.str_failed),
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
                        text = { Text(AppStrings.get(R.string.str_try_again_2)) },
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

@Composable
private fun OverviewWithTranslate(
    text: String?,
    showTranslated: Boolean,
    loading: Boolean,
    failed: Boolean,
    onToggle: () -> Unit,
    trailing: (@Composable () -> Unit)?,
) {
    if (!text.isNullOrBlank()) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp),
        )
    }
    Row(
        Modifier.fillMaxWidth().padding(end = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(
            onClick =
                hapticClick {
                    if (loading) return@hapticClick
                    onToggle()
                },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        ) {
            if (loading) {
                AppLoadingIndicator(Modifier.size(18.dp))
            } else {
                Icon(Icons.Outlined.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    loading -> AppStrings.get(R.string.str_translating)
                    failed -> AppStrings.get(R.string.str_failed_try_again)
                    showTranslated -> AppStrings.get(R.string.str_show_original_text)
                    else -> AppStrings.get(R.string.str_translate)
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
        trailing?.invoke()
    }
}
