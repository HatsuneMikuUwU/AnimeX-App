@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)

package com.uwu.animex.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.R
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.EpisodeMetaChip
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.SmallWavyProgress
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.icon
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.BellRing
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.DangerCircle
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import io.github.wolfeleo2.solaricons.lineduotone.HighQuality
import io.github.wolfeleo2.solaricons.lineduotone.MenuDots
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Repeat
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.SortFromTopToBottom

private fun Modifier.fadingRightEdge(edgeWidth: Dp = 32.dp): Modifier =
    this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val edgePx = edgeWidth.toPx().coerceAtMost(size.width)
            if (edgePx > 0f && size.width > 0f) {
                drawRect(
                    brush =
                        Brush.horizontalGradient(
                            colorStops =
                                arrayOf(
                                    0f to Color.Black,
                                    ((size.width - edgePx) / size.width).coerceIn(0f, 1f) to Color.Black,
                                    1f to Color.Transparent,
                                ),
                        ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

@Composable
internal fun YouTubeWatchHeader(
    title: String,
    viewsText: String?,
    dateText: String?,
    ratingText: String?,
    runtimeText: String?,
    isFiller: Boolean,
    isRecap: Boolean,
    hashtags: List<String>,
    onClick: () -> Unit,
    animeName: String? = null,
) {
    val cs = MaterialTheme.colorScheme
    val moreLabel =
        remember {
            AppStrings.get(R.string.str_ellipsis_more).removePrefix("...").trim()
        }
    val metaLine =
        remember(animeName, title, viewsText, ratingText, runtimeText, dateText, hashtags, cs.onSurface, cs.onSurfaceVariant) {
            buildAnnotatedString {
                val showAnimeName = !animeName.isNullOrBlank() && !animeName.equals(title, ignoreCase = true)
                if (showAnimeName) {
                    withStyle(SpanStyle(color = cs.onSurface.copy(alpha = 0.9f), fontWeight = FontWeight.Medium)) {
                        append(animeName)
                    }
                }
                val stats = listOfNotNull(viewsText, ratingText, runtimeText, dateText)
                if (stats.isNotEmpty()) {
                    if (length > 0) append("  ")
                    withStyle(SpanStyle(color = cs.onSurfaceVariant)) {
                        append(stats.joinToString("  "))
                    }
                }
                if (hashtags.isNotEmpty()) {
                    if (length > 0) append("  ")
                    withStyle(SpanStyle(color = cs.onSurfaceVariant)) {
                        append(hashtags.joinToString(" ") { "#${it.replace(" ", "")}" })
                    }
                }
            }
        }

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = hapticClick(block = onClick))
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth().fadingRightEdge(36.dp),
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.weight(1f).fadingRightEdge(28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isFiller) {
                    EpisodeMetaChip(
                        label = AppStrings.get(R.string.str_episode_filler),
                        containerColor = cs.tertiaryContainer,
                        contentColor = cs.onTertiaryContainer,
                        emphasized = true,
                    )
                }
                if (isRecap) {
                    EpisodeMetaChip(
                        label = AppStrings.get(R.string.str_episode_recap),
                        containerColor = cs.secondaryContainer,
                        contentColor = cs.onSecondaryContainer,
                        emphasized = true,
                    )
                }
                if (metaLine.isNotEmpty()) {
                    Text(
                        metaLine,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
            Text(
                moreLabel,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun YouTubeCompactActionBar(
    poster: String?,
    alertActive: Boolean,
    alertEnabled: Boolean,
    onToggleAlert: () -> Unit,
    onOpenAnime: (() -> Unit)?,
    status: WatchStatus?,
    rewatching: Boolean,
    statusEnabled: Boolean,
    onStatusClick: () -> Unit,
    onShare: () -> Unit,
    currentDownload: Downloads.Item?,
    onStartDownload: () -> Unit,
    chips: List<WatchChip>,
    onReportEpisode: (() -> Unit)? = null,
    onCreateCuplix: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    var dlMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    val statusActive = rewatching || status != null
    val qualityChip = chips.firstOrNull { it.icon == SolarIcons.LineDuotone.HighQuality.imageVector } ?: chips.firstOrNull()
    val overflowChips = if (qualityChip != null) chips.filterNot { it === qualityChip } else chips
    val dlHighlighted = currentDownload?.status == Downloads.Status.COMPLETED
    val dlSubLabel =
        when (currentDownload?.status) {
            Downloads.Status.DOWNLOADING ->
                if (currentDownload.percent >= 0f) "${currentDownload.percent.toInt()}%" else null
            Downloads.Status.PAUSED -> AppStrings.get(R.string.str_paused)
            else -> null
        }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHigh)
                    .then(
                        if (onOpenAnime != null) {
                            Modifier.clickable(onClick = hapticClick(block = onOpenAnime))
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Poster(poster, Modifier.fillMaxSize(), radius = 0.dp)
            }

            if (alertEnabled) {
                Row(
                    Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (alertActive) cs.onSurface.copy(alpha = 0.12f) else cs.onSurface)
                        .clickable(onClick = hapticClick(block = onToggleAlert))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (alertActive) {
                        Icon(
                            SolarIcons.LineDuotone.BellRing.imageVector,
                            contentDescription = AppStrings.get(R.string.str_turn_off_notifications),
                            tint = cs.onSurface,
                            modifier = Modifier.size(19.dp),
                        )
                        Icon(
                            SolarIcons.LineDuotone.CheckCircle.imageVector,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Text(
                            AppStrings.get(R.string.str_subscribe),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = cs.surface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (qualityChip != null) {
                Box {
                    CompactIconAction(
                        icon = qualityChip.icon,
                        contentDescription = qualityChip.label,
                        tint = if (qualityChip.highlighted) cs.primary else cs.onSurface,
                        onClick = qualityChip.onClick,
                    )
                    qualityChip.menu?.invoke()
                }
            }

            Box {
                Column(
                    Modifier
                        .widthIn(min = 40.dp)
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            onClick =
                                hapticClick {
                                    if (currentDownload == null) onStartDownload() else dlMenu = true
                                },
                        ).padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    when (currentDownload?.status) {
                        null ->
                            Icon(
                                SolarIcons.LineDuotone.Download.imageVector,
                                contentDescription = AppStrings.get(R.string.str_download),
                                tint = cs.onSurface,
                                modifier = Modifier.size(21.dp),
                            )
                        Downloads.Status.QUEUED -> AppLoadingIndicator(Modifier.size(19.dp))
                        Downloads.Status.DOWNLOADING ->
                            if (currentDownload.percent >= 0f) {
                                SmallWavyProgress(
                                    progress = { (currentDownload.percent / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                AppLoadingIndicator(Modifier.size(18.dp))
                            }
                        Downloads.Status.PAUSED ->
                            Icon(
                                SolarIcons.LineDuotone.Pause.imageVector,
                                contentDescription = AppStrings.get(R.string.str_paused),
                                tint = cs.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        Downloads.Status.COMPLETED ->
                            Icon(
                                SolarIcons.LineDuotone.CheckCircle.imageVector,
                                contentDescription = AppStrings.get(R.string.str_saved),
                                tint = cs.primary,
                                modifier = Modifier.size(21.dp),
                            )
                        Downloads.Status.FAILED ->
                            Icon(
                                SolarIcons.LineDuotone.DangerCircle.imageVector,
                                contentDescription = AppStrings.get(R.string.str_download_failed),
                                tint = cs.error,
                                modifier = Modifier.size(21.dp),
                            )
                    }
                    if (dlSubLabel != null) {
                        Text(
                            dlSubLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
                            color = if (dlHighlighted) cs.primary else cs.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                AppDropdownMenu(expanded = dlMenu, onDismissRequest = { dlMenu = false }) {
                    val item = currentDownload ?: return@AppDropdownMenu
                    val id = item.id
                    when (item.status) {
                        Downloads.Status.QUEUED, Downloads.Status.DOWNLOADING -> {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.action_pause)) },
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.pause(ctx, id)
                                    },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_cancel)) },
                                isDestructive = true,
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.remove(ctx, id)
                                    },
                            )
                        }
                        Downloads.Status.PAUSED -> {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_resume)) },
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.resume(ctx, id)
                                    },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.action_delete)) },
                                isDestructive = true,
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.remove(ctx, id)
                                    },
                            )
                        }
                        Downloads.Status.FAILED -> {
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_try_again)) },
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.retry(ctx, id)
                                    },
                            )
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.action_delete)) },
                                isDestructive = true,
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.remove(ctx, id)
                                    },
                            )
                        }
                        Downloads.Status.COMPLETED ->
                            FloatingGlassMenuItem(
                                text = { Text(AppStrings.get(R.string.str_delete_download)) },
                                isDestructive = true,
                                onClick =
                                    hapticClick {
                                        dlMenu = false
                                        Downloads.remove(ctx, id)
                                    },
                            )
                    }
                }
            }

            CompactIconAction(
                icon = SolarIcons.LineDuotone.Share.imageVector,
                contentDescription = AppStrings.get(R.string.str_share),
                tint = cs.onSurface,
                onClick = onShare,
            )

            Box {
                CompactIconAction(
                    icon = SolarIcons.LineDuotone.MenuDots.imageVector,
                    contentDescription = AppStrings.get(R.string.str_more),
                    tint = cs.onSurface,
                    onClick = { moreMenu = true },
                )
                AppDropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                    FloatingGlassMenuItem(
                        text = {
                            Text(
                                if (rewatching) {
                                    AppStrings.get(R.string.str_rewatching)
                                } else {
                                    status?.label ?: AppStrings.get(R.string.str_set_status)
                                },
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (rewatching) {
                                    SolarIcons.LineDuotone.Repeat.imageVector
                                } else {
                                    status?.icon ?: SolarIcons.LineDuotone.Bookmark.imageVector
                                },
                                contentDescription = null,
                                tint = if (statusActive) cs.primary else cs.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        enabled = statusEnabled,
                        onClick =
                            hapticClick {
                                moreMenu = false
                                onStatusClick()
                            },
                    )
                    if (onCreateCuplix != null) {
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.str_cuplix_create)) },
                            leadingIcon = {
                                Icon(
                                    SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick =
                                hapticClick {
                                    moreMenu = false
                                    onCreateCuplix()
                                },
                        )
                    }
                    if (onReportEpisode != null) {
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.str_report_episode)) },
                            leadingIcon = {
                                Icon(
                                    SolarIcons.LineDuotone.Flag.imageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick =
                                hapticClick {
                                    moreMenu = false
                                    onReportEpisode()
                                },
                        )
                    }
                    overflowChips.forEach { chip ->
                        FloatingGlassMenuItem(
                            text = { Text(chip.label) },
                            leadingIcon = {
                                Icon(
                                    chip.icon,
                                    contentDescription = null,
                                    tint = if (chip.highlighted) cs.primary else cs.onSurface,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick =
                                hapticClick {
                                    moreMenu = false
                                    chip.onClick()
                                },
                        )
                    }
                }
                overflowChips.forEach { chip ->
                    chip.menu?.invoke()
                }
            }
        }
    }
}

@Composable
private fun CompactIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .then(
                if (enabled) {
                    Modifier.clickable(onClick = hapticClick(block = onClick))
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = if (enabled) 1f else 0.38f),
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
internal fun YouTubeFilterChipsRow(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    Row(
        modifier.horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val isSelected = index == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) cs.primary else cs.surfaceContainer,
                label = "ytFilterBg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) cs.onPrimary else cs.onSurface,
                label = "ytFilterFg",
            )
            Box(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = hapticClick { onSelect(index) },
                    ).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun WatchSortButton(
    newestFirst: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val flip by animateFloatAsState(
        targetValue = if (newestFirst) 1f else -1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "sortFlip",
    )
    val container by animateColorAsState(
        targetValue = if (newestFirst) cs.surfaceContainer else cs.secondaryContainer,
        animationSpec = motion.fastEffectsSpec(),
        label = "sortContainer",
    )
    Row(
        modifier =
            Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(container)
                .clickable(onClick = hapticClick(block = onClick))
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            SolarIcons.LineDuotone.SortFromTopToBottom.imageVector,
            contentDescription = if (newestFirst) {
                AppStrings.get(
                    R.string.str_sort_newest_first,
                )
            } else {
                AppStrings.get(R.string.str_sort_oldest_first)
            },
            tint = if (newestFirst) cs.onSurface else cs.onSecondaryContainer,
            modifier = Modifier.size(18.dp).graphicsLayer { scaleY = flip },
        )
        Text(
            if (newestFirst) AppStrings.get(R.string.str_latest) else AppStrings.get(R.string.str_oldest),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = if (newestFirst) cs.onSurface else cs.onSecondaryContainer,
        )
    }
}
