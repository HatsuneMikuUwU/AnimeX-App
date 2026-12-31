@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.crash

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.crash.AppLogEntry
import com.uwu.animex.core.crash.AppLogManager
import com.uwu.animex.core.crash.CrashLogEntry
import com.uwu.animex.core.crash.CrashLogManager
import com.uwu.animex.core.crash.LogLevel
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isListScrollingUp
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Broom
import io.github.wolfeleo2.solaricons.lineduotone.Bug
import io.github.wolfeleo2.solaricons.lineduotone.Copy
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.Programming
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinMinimalistic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun logItemShape(
    index: Int,
    count: Int,
): Shape =
    when {
        count <= 1 -> RoundedCornerShape(24.dp)
        index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
        index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(4.dp)
    }

@Composable
fun CrashLogsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val snackbar = remember { SnackbarHostState() }
    val snackScope = rememberCoroutineScope()

    // 0 = Live log, 1 = Crash logs
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedLevel by remember { mutableStateOf<LogLevel?>(null) }
    val paused by AppLogManager.paused.collectAsStateWithLifecycle()
    val liveListState = rememberLazyListState()
    val fabExpanded = isListScrollingUp(liveListState)

    val liveEntries by AppLogManager.entries.collectAsStateWithLifecycle()
    val filteredLive =
        remember(liveEntries, selectedLevel) {
            val lvl = selectedLevel
            if (lvl == null) {
                liveEntries
            } else {
                liveEntries.filter { it.level.ordinal >= lvl.ordinal }
            }
        }

    var crashLogs by remember { mutableStateOf(CrashLogManager.listLogs(ctx)) }
    var selectedCrash by remember { mutableStateOf<CrashLogEntry?>(null) }
    val locale = Locale.getDefault()
    val dateFormat = remember(locale) { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", locale) }

    BackHandler(enabled = selectedCrash != null) { selectedCrash = null }

    val currentCrash = selectedCrash
    val currentCrashText =
        remember(currentCrash?.file?.absolutePath) {
            currentCrash?.let { CrashLogManager.readLog(it.file) }.orEmpty()
        }

    Scaffold(
        topBar = {
            val singleClearLive =
                currentCrash == null && activeTab == 0 && filteredLive.isEmpty() && liveEntries.isNotEmpty()
            val singleClearCrash = currentCrash == null && activeTab != 0 && crashLogs.isNotEmpty()
            FloatingTopBar(
                backdrop = backdrop,
                onBack = {
                    if (currentCrash != null) {
                        selectedCrash = null
                    } else {
                        onBack()
                    }
                },
                trailingIcon =
                    if (singleClearLive || singleClearCrash) {
                        SolarIcons.LineDuotone.Broom.imageVector
                    } else {
                        null
                    },
                trailingDescription = stringResource(R.string.str_clear_all),
                trailingTint = cs.error,
                onTrailingClick = {
                    if (singleClearLive) {
                        AppLogManager.clear()
                    } else if (singleClearCrash) {
                        CrashLogManager.clearAll(ctx)
                        crashLogs = emptyList()
                    }
                },
                actions =
                    when {
                        currentCrash != null -> {
                            {
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            CrashLogManager.copyToClipboard(ctx, currentCrashText)
                                            snackbar.show(snackScope, ctx.getString(R.string.crash_log_copied))
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Copy.imageVector,
                                        contentDescription = stringResource(R.string.crash_log_copy),
                                    )
                                }
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            val share = CrashLogManager.createShareIntent(
                                                ctx,
                                                currentCrash.file,
                                                currentCrashText,
                                            )
                                            ctx.startActivity(
                                                Intent.createChooser(share, ctx.getString(R.string.str_share)),
                                            )
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Share.imageVector,
                                        contentDescription = stringResource(R.string.str_share),
                                    )
                                }
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            CrashLogManager.deleteLog(currentCrash.file)
                                            selectedCrash = null
                                            crashLogs = CrashLogManager.listLogs(ctx)
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = cs.error,
                                    )
                                }
                            }
                        }

                        activeTab == 0 && filteredLive.isNotEmpty() -> {
                            {
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            CrashLogManager.copyToClipboard(
                                                ctx,
                                                AppLogManager.exportText(filteredLive),
                                            )
                                            snackbar.show(snackScope, ctx.getString(R.string.live_log_copied))
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Copy.imageVector,
                                        contentDescription = stringResource(R.string.crash_log_copy),
                                    )
                                }
                                IconButton(
                                    onClick =
                                        hapticClick {
                                            val share =
                                                CrashLogManager.createShareIntent(
                                                    ctx,
                                                    null,
                                                    AppLogManager.exportText(filteredLive),
                                                )
                                            ctx.startActivity(
                                                Intent.createChooser(
                                                    share,
                                                    ctx.getString(R.string.str_share),
                                                ),
                                            )
                                        },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        SolarIcons.LineDuotone.Share.imageVector,
                                        contentDescription = stringResource(R.string.str_share),
                                    )
                                }
                                if (liveEntries.isNotEmpty()) {
                                    IconButton(
                                        onClick =
                                            hapticClick {
                                                AppLogManager.clear()
                                            },
                                        shapes = IconButtonDefaults.shapes(),
                                    ) {
                                        Icon(
                                            SolarIcons.LineDuotone.Broom.imageVector,
                                            contentDescription = stringResource(R.string.str_clear_all),
                                            tint = cs.error,
                                        )
                                    }
                                }
                            }
                        }

                        else -> null
                    },
            )
        },
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        floatingActionButton = {
            if (activeTab == 0 && currentCrash == null) {
                ExtendedFloatingActionButton(
                    onClick = hapticClick { AppLogManager.togglePaused() },
                    expanded = fabExpanded,
                    shape = RoundedCornerShape(16.dp),
                    icon = {
                        Icon(
                            if (paused) SolarIcons.LineDuotone.Play.imageVector else SolarIcons.LineDuotone.Pause.imageVector,
                            contentDescription =
                                stringResource(
                                    if (paused) R.string.live_log_resume else R.string.live_log_pause,
                                ),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    text = {
                        Text(
                            stringResource(
                                if (paused) R.string.str_cuplix_start else R.string.action_pause,
                            ),
                        )
                    },
                )
            }
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop, contentAlignment = Alignment.TopCenter) {
                val topInset = LocalTopInset.current
                val bottomInset = LocalBottomInset.current

                if (currentCrash != null) {
                    Column(
                        Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                    ) {
                        Spacer(Modifier.height(topInset + 16.dp))
                        Text(
                            text = dateFormat.format(Date(currentCrash.timestamp)),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Text(
                            text = currentCrash.file.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cs.surfaceContainer,
                            tonalElevation = 1.dp,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                        ) {
                            SelectionContainer {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .horizontalScroll(rememberScrollState())
                                        .padding(14.dp),
                                ) {
                                    Text(
                                        text = currentCrashText.ifBlank { stringResource(R.string.crash_log_empty) },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp,
                                        color = cs.onSurface,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(bottomInset + 16.dp))
                    }
                } else {
                    Column(
                        Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize(),
                    ) {
                        Spacer(Modifier.height(topInset + 16.dp))

                        // Segmented pill switcher: Live vs Crash
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainer)
                                    .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            LogTabPill(
                                label = stringResource(R.string.live_log_tab),
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                modifier = Modifier.weight(1f),
                            )
                            LogTabPill(
                                label = stringResource(R.string.crash_log_tab, crashLogs.size),
                                selected = activeTab == 1,
                                onClick = {
                                    activeTab = 1
                                    crashLogs = CrashLogManager.listLogs(ctx)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }

                        if (activeTab == 0) {
                            // Log level filter row
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterPill(
                                    label = stringResource(R.string.str_season_all),
                                    selected = selectedLevel == null,
                                    onClick = { selectedLevel = null },
                                )
                                listOf(
                                    LogLevel.VERBOSE to R.string.live_log_level_verbose,
                                    LogLevel.DEBUG to R.string.live_log_level_debug,
                                    LogLevel.INFO to R.string.str_notif_type_info,
                                    LogLevel.WARN to R.string.live_log_level_warn,
                                    LogLevel.ERROR to R.string.live_log_level_error,
                                    LogLevel.FATAL to R.string.live_log_level_fatal,
                                ).forEach { (lvl, labelRes) ->
                                    FilterPill(
                                        label = stringResource(labelRes),
                                        selected = selectedLevel == lvl,
                                        onClick = { selectedLevel = if (selectedLevel == lvl) null else lvl },
                                    )
                                }
                            }

                            if (filteredLive.isEmpty()) {
                                AnimatedEmptyState(
                                    icon = SolarIcons.LineDuotone.Programming.imageVector,
                                    title = stringResource(R.string.live_log_empty),
                                    message = stringResource(R.string.live_log_empty_message),
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                LazyColumn(
                                    state = liveListState,
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    contentPadding =
                                        PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 2.dp,
                                            bottom = bottomInset + 88.dp,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    itemsIndexed(filteredLive, key = {
                                        _,
                                        entry,
                                        ->
                                        entry.id
                                    }, contentType = { _, _ -> "liveLog" }) { index, entry ->
                                        val shape = logItemShape(index, filteredLive.size)
                                        LiveLogRow(
                                            entry = entry,
                                            shape = shape,
                                            onCopy = {
                                                CrashLogManager.copyToClipboard(ctx, AppLogManager.formatLine(entry))
                                                snackbar.show(snackScope, ctx.getString(R.string.live_log_copied))
                                            },
                                        )
                                    }
                                }
                            }
                        } else {
                            if (crashLogs.isEmpty()) {
                                AnimatedEmptyState(
                                    icon = SolarIcons.LineDuotone.Bug.imageVector,
                                    title = stringResource(R.string.crash_log_empty),
                                    message = stringResource(R.string.crash_log_empty_message),
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    contentPadding =
                                        PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = 12.dp,
                                            bottom = bottomInset + 16.dp,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    itemsIndexed(crashLogs, key = {
                                        _,
                                        entry,
                                        ->
                                        entry.file.absolutePath
                                    }, contentType = {
                                        _,
                                        _,
                                        ->
                                        "crashLog"
                                    }) { index, entry ->
                                        val shape = logItemShape(index, crashLogs.size)
                                        Surface(
                                            shape = shape,
                                            color = cs.surfaceContainer,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .hapticClick { selectedCrash = entry },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .size(40.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .background(cs.errorContainer),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        SolarIcons.LineDuotone.Bug.imageVector,
                                                        contentDescription = null,
                                                        tint = cs.onErrorContainer,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = dateFormat.format(Date(entry.timestamp)),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = cs.onSurface,
                                                    )
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        text = entry.summary,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = cs.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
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
            }
            ScrollEdgeButtons(
                listState = liveListState,
                backdrop = backdrop,
                bottomPadding = 84.dp + LocalBottomInset.current,
            )
        }
    }
}

@Composable
private fun LogTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .height(40.dp)
                .clip(CircleShape)
                .background(if (selected) cs.primaryContainer else Color.Transparent)
                .clickable(onClick = hapticClick(block = onClick))
                .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .clip(CircleShape)
                .background(if (selected) cs.secondaryContainer else cs.surfaceContainer)
                .clickable(onClick = hapticClick(block = onClick))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
        )
    }
}

@Composable
private fun LiveLogRow(
    entry: AppLogEntry,
    shape: Shape,
    onCopy: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val (badgeBg, badgeFg) =
        when (entry.level) {
            LogLevel.ERROR, LogLevel.FATAL -> cs.errorContainer to cs.onErrorContainer
            LogLevel.WARN -> cs.tertiaryContainer to cs.onTertiaryContainer
            LogLevel.INFO -> cs.primaryContainer to cs.onPrimaryContainer
            else -> cs.secondaryContainer to cs.onSecondaryContainer
        }

    Surface(
        shape = shape,
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .hapticClick(onClick = onCopy),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = entry.level.code,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeBg)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = entry.tag,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = entry.timeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = cs.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
