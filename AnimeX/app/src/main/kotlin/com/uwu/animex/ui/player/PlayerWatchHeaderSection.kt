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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import io.github.wolfeleo2.solaricons.lineduotone.Bell
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.DangerCircle
import io.github.wolfeleo2.solaricons.lineduotone.Download
import io.github.wolfeleo2.solaricons.lineduotone.Flag
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Repeat
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.SkipNext
import io.github.wolfeleo2.solaricons.lineduotone.SkipPrevious
import io.github.wolfeleo2.solaricons.lineduotone.SortFromTopToBottom
import io.github.wolfeleo2.solaricons.boldduotone.Bell as BellBold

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
) {
    val cs = MaterialTheme.colorScheme
    val metaChips = listOfNotNull(ratingText, runtimeText, dateText, viewsText)
    val footerLine =
        remember(hashtags, cs.primary, cs.onSurface) {
            buildAnnotatedString {
                if (hashtags.isNotEmpty()) {
                    withStyle(SpanStyle(color = cs.primary, fontWeight = FontWeight.Medium)) {
                        append(hashtags.joinToString(" ") { "#${it.replace(" ", "")}" })
                    }
                    append("  ")
                }
                withStyle(SpanStyle(color = cs.onSurface, fontWeight = FontWeight.SemiBold)) {
                    append(AppStrings.get(R.string.str_ellipsis_more))
                }
            }
        }

    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = hapticClick(block = onClick))
            .padding(horizontal = 14.dp)
            .padding(top = 12.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
            fontWeight = FontWeight.Bold,
            color = cs.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (isFiller || isRecap || metaChips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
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
                metaChips.forEach { info ->
                    EpisodeMetaChip(
                        label = info,
                        containerColor = cs.surfaceContainerHighest,
                        contentColor = cs.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            footerLine,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun YouTubeChannelBar(
    poster: String?,
    animeTitle: String,
    subtitle: String,
    alertActive: Boolean,
    alertEnabled: Boolean,
    onToggleAlert: () -> Unit,
    onOpenAnime: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .then(
                    if (onOpenAnime != null) {
                        Modifier.clickable(onClick = hapticClick(block = onOpenAnime))
                    } else {
                        Modifier
                    },
                ).padding(vertical = 2.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainerHigh),
            ) {
                Poster(poster, Modifier.fillMaxSize(), radius = 0.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    animeTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        if (alertEnabled) {
            Row(
                Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(if (alertActive) cs.primaryContainer else cs.surfaceContainer)
                    .clickable(onClick = hapticClick(block = onToggleAlert))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    if (alertActive) SolarIcons.BoldDuotone.BellBold.imageVector else SolarIcons.LineDuotone.Bell.imageVector,
                    contentDescription = if (alertActive) {
                        AppStrings.get(
                            R.string.str_turn_off_notifications,
                        )
                    } else {
                        AppStrings.get(R.string.str_enable_notifications)
                    },
                    tint = if (alertActive) cs.onPrimaryContainer else cs.onSurface,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    if (alertActive) {
                        AppStrings.get(
                            R.string.str_unsubscribe,
                        )
                    } else {
                        AppStrings.get(R.string.str_subscribe)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (alertActive) cs.onPrimaryContainer else cs.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun YouTubeActionPillsRow(
    onPrev: (() -> Unit)?,
    onNext: (() -> Unit)?,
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
    val scroll = rememberScrollState()
    var dlMenu by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onPrev != null || onNext != null) {
            Row(
                Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(cs.surfaceContainer),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .fillMaxHeight()
                        .then(
                            if (onPrev !=
                                null
                            ) {
                                Modifier.clickable(onClick = hapticClick(block = onPrev))
                            } else {
                                Modifier
                            },
                        ).padding(start = 12.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        SolarIcons.LineDuotone.SkipPrevious.imageVector,
                        contentDescription = null,
                        tint = cs.onSurface.copy(alpha = if (onPrev != null) 1f else 0.38f),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        AppStrings.get(R.string.str_prev_short),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurface.copy(alpha = if (onPrev != null) 1f else 0.38f),
                    )
                }
                Box(
                    Modifier
                        .width(1.dp)
                        .height(18.dp)
                        .background(cs.outlineVariant),
                )
                Row(
                    Modifier
                        .fillMaxHeight()
                        .then(
                            if (onNext !=
                                null
                            ) {
                                Modifier.clickable(onClick = hapticClick(block = onNext))
                            } else {
                                Modifier
                            },
                        ).padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        AppStrings.get(R.string.str_continue),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurface.copy(alpha = if (onNext != null) 1f else 0.38f),
                    )
                    Icon(
                        SolarIcons.LineDuotone.SkipNext.imageVector,
                        contentDescription = AppStrings.get(R.string.str_next_episode),
                        tint = cs.onSurface.copy(alpha = if (onNext != null) 1f else 0.38f),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }

        Row(
            Modifier
                .height(36.dp)
                .clip(CircleShape)
                .background(cs.surfaceContainer.copy(alpha = if (statusEnabled) 1f else 0.5f))
                .then(
                    if (statusEnabled) {
                        Modifier.clickable(onClick = hapticClick(block = onStatusClick))
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                if (rewatching) {
                    SolarIcons.LineDuotone.Repeat.imageVector
                } else {
                    status?.icon
                        ?: SolarIcons.LineDuotone.Bookmark.imageVector
                },
                contentDescription = null,
                tint = cs.onSurface,
                modifier = Modifier.size(18.dp),
            )
            Text(
                if (rewatching) {
                    AppStrings.get(R.string.str_rewatching)
                } else {
                    status?.label
                        ?: AppStrings.get(R.string.str_set_status)
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = cs.onSurface,
                maxLines = 1,
            )
        }

        YouTubePillActionChip(
            icon = SolarIcons.LineDuotone.Share.imageVector,
            label = AppStrings.get(R.string.str_share),
            onClick = onShare,
        )

        Box {
            val dlLabel =
                when (currentDownload?.status) {
                    null -> AppStrings.get(R.string.str_download)
                    Downloads.Status.QUEUED -> AppStrings.get(R.string.str_queuing)
                    Downloads.Status.DOWNLOADING ->
                        if (currentDownload.percent >= 0f) {
                            "${currentDownload.percent.toInt()}%"
                        } else {
                            AppStrings.get(R.string.str_downloading)
                        }
                    Downloads.Status.PAUSED -> AppStrings.get(R.string.str_paused)
                    Downloads.Status.COMPLETED -> AppStrings.get(R.string.str_saved)
                    Downloads.Status.FAILED -> AppStrings.get(R.string.str_download_failed)
                }
            val dlHighlighted = currentDownload?.status == Downloads.Status.COMPLETED
            Row(
                Modifier
                    .height(36.dp)
                    .clip(CircleShape)
                    .background(if (dlHighlighted) cs.secondaryContainer else cs.surfaceContainer)
                    .clickable(
                        onClick = hapticClick {
                            if (currentDownload == null) onStartDownload() else dlMenu = true
                        },
                    ).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (currentDownload?.status) {
                    null -> Icon(
                        SolarIcons.LineDuotone.Download.imageVector,
                        null,
                        tint = cs.onSurface,
                        modifier = Modifier.size(18.dp),
                    )
                    Downloads.Status.QUEUED -> AppLoadingIndicator(Modifier.size(16.dp))
                    Downloads.Status.DOWNLOADING ->
                        if (currentDownload.percent >= 0f) {
                            SmallWavyProgress(
                                progress = { (currentDownload.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            AppLoadingIndicator(Modifier.size(16.dp))
                        }
                    Downloads.Status.PAUSED ->
                        Icon(
                            SolarIcons.LineDuotone.Pause.imageVector,
                            null,
                            tint = cs.onSurface,
                            modifier = Modifier.size(16.dp),
                        )
                    Downloads.Status.COMPLETED ->
                        Icon(
                            SolarIcons.LineDuotone.CheckCircle.imageVector,
                            null,
                            tint = cs.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    Downloads.Status.FAILED ->
                        Icon(
                            SolarIcons.LineDuotone.DangerCircle.imageVector,
                            null,
                            tint = cs.error,
                            modifier = Modifier.size(18.dp),
                        )
                }
                Text(
                    dlLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (dlHighlighted) cs.onSecondaryContainer else cs.onSurface,
                    maxLines = 1,
                )
            }
            AppDropdownMenu(expanded = dlMenu, onDismissRequest = { dlMenu = false }) {
                val item = currentDownload ?: return@AppDropdownMenu
                val id = item.id
                when (item.status) {
                    Downloads.Status.QUEUED, Downloads.Status.DOWNLOADING -> {
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.action_pause)) },
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.pause(ctx, id)
                            },
                        )
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.str_cancel)) },
                            isDestructive = true,
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.remove(ctx, id)
                            },
                        )
                    }
                    Downloads.Status.PAUSED -> {
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.str_resume)) },
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.resume(ctx, id)
                            },
                        )
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.action_delete)) },
                            isDestructive = true,
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.remove(ctx, id)
                            },
                        )
                    }
                    Downloads.Status.FAILED -> {
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.str_try_again)) },
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.retry(ctx, id)
                            },
                        )
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.action_delete)) },
                            isDestructive = true,
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.remove(ctx, id)
                            },
                        )
                    }
                    Downloads.Status.COMPLETED ->
                        FloatingGlassMenuItem(
                            text = { Text(AppStrings.get(R.string.str_delete_download)) },
                            isDestructive = true,
                            onClick = hapticClick {
                                dlMenu = false
                                Downloads.remove(ctx, id)
                            },
                        )
                }
            }
        }

        if (onCreateCuplix != null) {
            YouTubePillActionChip(
                icon = SolarIcons.LineDuotone.ClapperboardPlay.imageVector,
                label = AppStrings.get(R.string.str_cuplix_create),
                onClick = onCreateCuplix,
            )
        }

        if (onReportEpisode != null) {
            YouTubePillActionChip(
                icon = SolarIcons.LineDuotone.Flag.imageVector,
                label = AppStrings.get(R.string.str_report_episode),
                onClick = onReportEpisode,
            )
        }

        chips.forEach { chip ->
            Box {
                YouTubePillActionChip(
                    icon = chip.icon,
                    label = chip.label,
                    highlighted = chip.highlighted,
                    onClick = chip.onClick,
                )
                chip.menu?.invoke()
            }
        }
    }
}

@Composable
private fun YouTubePillActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (highlighted) cs.secondaryContainer else cs.surfaceContainer
    val fg = if (highlighted) cs.onSecondaryContainer else cs.onSurface
    Row(
        Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = hapticClick(block = onClick))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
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
