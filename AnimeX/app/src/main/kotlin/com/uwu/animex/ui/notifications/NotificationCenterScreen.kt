@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.notifications

import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.AnimeinNotification
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppBadgedBox
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.NotificationCenterViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bell
import io.github.wolfeleo2.solaricons.lineduotone.BellOff
import io.github.wolfeleo2.solaricons.lineduotone.Broom
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClapperboardPlay
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Confetti
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.GalleryMinimalistic
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.Inbox
import io.github.wolfeleo2.solaricons.lineduotone.Megaphone

private enum class CenterTab(
    private val labelProvider: () -> String,
    val icon: ImageVector,
) {
    History({ AppStrings.get(R.string.str_history) }, SolarIcons.LineDuotone.History.imageVector),
    Watching({ AppStrings.get(R.string.str_watched) }, SolarIcons.LineDuotone.Bell.imageVector),
    Inbox({ AppStrings.get(R.string.str_animein_inbox) }, SolarIcons.LineDuotone.Inbox.imageVector),

    ;

    val label: String
        get() = labelProvider()
}

@Composable
fun NotificationCenterScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenGlobalChat: () -> Unit = {},
    viewModel: NotificationCenterViewModel = viewModel(),
) {
    val history by viewModel.history.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val artworkOverrides by viewModel.artworkOverrides.collectAsStateWithLifecycle()
    val animeinAccountEnabled by viewModel.animeinAccountEnabled.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val inbox by viewModel.inbox.collectAsStateWithLifecycle()
    val loggedIn = animeinAccountEnabled && session?.isAuthenticated == true

    var tab by rememberSaveable { mutableStateOf(CenterTab.History.name) }
    var filterMenuOpen by remember { mutableStateOf(false) }
    val current =
        CenterTab.valueOf(tab).let {
            if (!animeinAccountEnabled && it == CenterTab.Inbox) CenterTab.History else it
        }
    val watching = remember(alerts) { alerts.values.sortedByDescending { it.createdAt } }

    LaunchedEffect(loggedIn) {
        viewModel.ensureInboxLoaded(loggedIn)
    }

    val historyState = rememberLazyListState()
    val watchingState = rememberLazyListState()
    val inboxState = rememberLazyListState()
    val availableTabs =
        remember(animeinAccountEnabled) {
            if (animeinAccountEnabled) CenterTab.entries else listOf(CenterTab.History, CenterTab.Watching)
        }
    val inboxUnread = remember(inbox.items) { inbox.items.count { it.flag_read != "1" } }
    val counts =
        mapOf(
            CenterTab.History to history.size,
            CenterTab.Watching to watching.size,
            CenterTab.Inbox to if (inboxUnread > 0) inboxUnread else inbox.items.size,
        )

    val ctx = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            if (msg.isNotBlank()) Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }
    val backdrop = rememberBlurBackdrop()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.notifications_center_cd),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon =
                    if (current == CenterTab.History && history.isNotEmpty()) {
                        SolarIcons.LineDuotone.Broom.imageVector
                    } else {
                        null
                    },
                trailingDescription = AppStrings.get(R.string.str_clear_all_history),
                onTrailingClick = { viewModel.clearHistory() },
                trailingButton = {
                    val cs = MaterialTheme.colorScheme
                    Box {
                        val filterBadgeCount =
                            when {
                                current != CenterTab.Inbox && loggedIn && inboxUnread > 0 -> inboxUnread
                                current != CenterTab.History && history.isNotEmpty() -> history.size
                                else -> 0
                            }
                        FloatingGlassButton(
                            contentDescription = "Filter",
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            AppBadgedBox(count = filterBadgeCount) {
                                Icon(
                                    imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                    contentDescription = null,
                                    tint = if (current != CenterTab.History) cs.primary else cs.onSurface,
                                )
                            }
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            availableTabs.forEach { t ->
                                val selected = t == current
                                val count = counts.getValue(t)
                                val highlightBadge =
                                    (t == CenterTab.Inbox && inboxUnread > 0) ||
                                        (t == CenterTab.History && history.isNotEmpty())
                                FloatingGlassMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = t.icon,
                                            contentDescription = null,
                                        )
                                    },
                                    text = {
                                        Text(t.label)
                                    },
                                    trailingIcon =
                                        if (count > 0 || selected) {
                                            {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    if (count > 0) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color =
                                                                if (highlightBadge) {
                                                                    cs.primary
                                                                } else {
                                                                    cs.secondaryContainer
                                                                },
                                                            contentColor =
                                                                if (highlightBadge) {
                                                                    cs.onPrimary
                                                                } else {
                                                                    cs.onSecondaryContainer
                                                                },
                                                        ) {
                                                            Text(
                                                                text = if (count > 99) "99+" else count.toString(),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier =
                                                                    Modifier.padding(
                                                                        horizontal = 7.dp,
                                                                        vertical = 2.dp,
                                                                    ),
                                                            )
                                                        }
                                                    }
                                                    if (selected) {
                                                        Icon(
                                                            imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                                            contentDescription = null,
                                                            tint = cs.primary,
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    onClick = {
                                        filterMenuOpen = false
                                        tab = t.name
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop, contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize(),
                ) {
                    val contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp + LocalTopInset.current,
                            bottom = 16.dp + LocalBottomInset.current,
                        )
                    when (current) {
                        CenterTab.History ->
                            if (history.isEmpty()) {
                                AnimatedEmptyState(
                                    icon = CenterTab.History.icon,
                                    title = AppStrings.get(R.string.str_no_new_episode_alerts_yet),
                                    message = AppStrings.get(R.string.str_mark_an_anime_as_watching_or),
                                )
                            } else {
                                LazyColumn(
                                    state = historyState,
                                    contentPadding = contentPadding,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) {
                                    items(
                                        history,
                                        key = { "${it.mediaId}-${it.time}" },
                                        contentType = { "history" },
                                    ) { item ->
                                        val relativeTime =
                                            remember(item.time) {
                                                DateUtils
                                                    .getRelativeTimeSpanString(
                                                        item.time,
                                                        System.currentTimeMillis(),
                                                        DateUtils.MINUTE_IN_MILLIS,
                                                    ).toString()
                                            }
                                        NotificationCard(
                                            imageUrl =
                                                artworkOverrides[item.mediaId.trim()]
                                                    ?.poster
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?: item.image,
                                            label = relativeTime,
                                            title = item.title,
                                            body = item.content,
                                            actionIcon = SolarIcons.LineDuotone.CloseCircle.imageVector,
                                            actionDescription = AppStrings.get(R.string.str_remove_from_history),
                                            onClick = { onOpen(item.mediaId) },
                                            onAction = { viewModel.removeHistory(item) },
                                        )
                                    }
                                }
                            }

                        CenterTab.Watching ->
                            if (watching.isEmpty()) {
                                AnimatedEmptyState(
                                    icon = CenterTab.Watching.icon,
                                    title = AppStrings.get(R.string.str_no_watched_anime_yet),
                                    message = AppStrings.get(R.string.str_tap_the_bell_icon_on_an),
                                )
                            } else {
                                LazyColumn(
                                    state = watchingState,
                                    contentPadding = contentPadding,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) {
                                    items(watching, key = { it.movieId }, contentType = { "watching" }) { item ->
                                        NotificationCard(
                                            imageUrl =
                                                artworkOverrides[item.movieId.trim()]
                                                    ?.poster
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?: item.imagePoster,
                                            label = AppStrings.get(R.string.str_watched),
                                            title = item.title ?: "Anime",
                                            body =
                                                if (item.lastEpisode > 0) {
                                                    AppStrings.get(R.string.fmt_last_known_episode, item.lastEpisode)
                                                } else {
                                                    AppStrings.get(R.string.str_no_episode_data_yet)
                                                },
                                            actionIcon = SolarIcons.LineDuotone.BellOff.imageVector,
                                            actionDescription = AppStrings.get(R.string.str_stop_watching),
                                            onClick = { onOpen(item.movieId) },
                                            onAction = { viewModel.disableAlert(item.movieId) },
                                        )
                                    }
                                }
                            }

                        CenterTab.Inbox ->
                            if (!loggedIn) {
                                AnimatedEmptyState(
                                    icon = CenterTab.Inbox.icon,
                                    title = AppStrings.get(R.string.str_animein_inbox),
                                    message = AppStrings.get(R.string.str_animein_inbox_login),
                                )
                            } else {
                                ExpressivePullToRefreshBox(
                                    isRefreshing = inbox.refreshing,
                                    onRefresh = { viewModel.refreshInbox(loggedIn) },
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) {
                                    when {
                                        inbox.loading && inbox.items.isEmpty() -> {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                AppLoadingIndicator()
                                            }
                                        }
                                        inbox.error != null && inbox.items.isEmpty() -> {
                                            Box(
                                                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                ErrorState(
                                                    message = inbox.error.orEmpty(),
                                                    onRetry = { viewModel.refreshInbox(loggedIn) },
                                                )
                                            }
                                        }
                                        inbox.items.isEmpty() -> {
                                            Box(
                                                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                AnimatedEmptyState(
                                                    icon = CenterTab.Inbox.icon,
                                                    title = AppStrings.get(R.string.str_animein_inbox_empty),
                                                    message = AppStrings.get(R.string.str_animein_inbox_empty_desc),
                                                )
                                            }
                                        }
                                        else -> {
                                            val hasClaimable = inbox.items.any { it.hasClaimableBonus }
                                            val shouldLoadMoreInbox by remember {
                                                derivedStateOf {
                                                    val info = inboxState.layoutInfo
                                                    val total = info.totalItemsCount
                                                    if (total == 0) return@derivedStateOf false
                                                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                                                    lastVisible >= total - 4
                                                }
                                            }
                                            LaunchedEffect(
                                                shouldLoadMoreInbox,
                                                inbox.hasMore,
                                                inbox.loadingMore,
                                                inbox.items.size,
                                                loggedIn,
                                            ) {
                                                if (shouldLoadMoreInbox && inbox.hasMore && !inbox.loadingMore) {
                                                    viewModel.loadMoreInbox(loggedIn)
                                                }
                                            }
                                            LazyColumn(
                                                state = inboxState,
                                                contentPadding = contentPadding,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                if (hasClaimable) {
                                                    item(key = "inbox-claim-all", contentType = "claim-all") {
                                                        val cs = MaterialTheme.colorScheme
                                                        Row(
                                                            modifier =
                                                                Modifier
                                                                    .fillMaxWidth()
                                                                    .clip(RoundedCornerShape(24.dp))
                                                                    .cardBackground()
                                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                        ) {
                                                            Surface(
                                                                shape = MaterialShapes.Cookie9Sided.toShape(),
                                                                color = cs.primaryContainer,
                                                                contentColor = cs.onPrimaryContainer,
                                                                modifier = Modifier.size(40.dp),
                                                            ) {
                                                                Box(contentAlignment = Alignment.Center) {
                                                                    Icon(
                                                                        imageVector = SolarIcons.LineDuotone.Confetti.imageVector,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(20.dp),
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = AppStrings.get(R.string.str_claim_bonus),
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = cs.onSurface,
                                                                modifier = Modifier.weight(1f),
                                                            )
                                                            FilledTonalButton(
                                                                onClick = hapticClick { viewModel.claimAllBonuses() },
                                                                enabled = !inbox.claimingAll,
                                                                shapes = ButtonDefaults.shapes(),
                                                                contentPadding = PaddingValues(
                                                                    horizontal = 14.dp,
                                                                    vertical = 6.dp,
                                                                ),
                                                            ) {
                                                                if (inbox.claimingAll) {
                                                                    AppLoadingIndicator(Modifier.size(16.dp))
                                                                } else {
                                                                    Text(
                                                                        AppStrings.get(R.string.str_claim_all_bonus),
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                itemsIndexed(
                                                    inbox.items,
                                                    key = { idx, item ->
                                                        item.id
                                                            ?: "${item.code}-${item.date}-${item.message.hashCode()}-$idx"
                                                    },
                                                    contentType = { _, _ -> "inbox" },
                                                ) { _, item ->
                                                    val claiming = item.id != null && item.id in inbox.claimingIds
                                                    AnimeinInboxCard(
                                                        item = item,
                                                        claiming = claiming || inbox.claimingAll,
                                                        onClaim = { item.id?.let(viewModel::claimBonus) },
                                                        onClick = {
                                                            if (item.code.equals("chat", true)) {
                                                                onOpenGlobalChat()
                                                            }
                                                        },
                                                    )
                                                }
                                                if (inbox.loadingMore) {
                                                    items(
                                                        count = 2,
                                                        key = { "inbox-load-more-placeholder-$it" },
                                                        contentType = { "inbox-placeholder" },
                                                    ) {
                                                        Box(
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .height(72.dp)
                                                                .clip(RoundedCornerShape(24.dp))
                                                                .defaultPlaceholder(),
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
                listState =
                    when (current) {
                        CenterTab.History -> historyState
                        CenterTab.Watching -> watchingState
                        CenterTab.Inbox -> inboxState
                    },
                backdrop = backdrop,
                bottomPadding = 16.dp + LocalBottomInset.current,
            )
        }
    }
}

@Composable
private fun AnimeinInboxCard(
    item: AnimeinNotification,
    claiming: Boolean = false,
    onClaim: () -> Unit = {},
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val unread = item.flag_read != "1"
    val (typeIcon, typeLabel) =
        when (item.code?.lowercase()) {
            "chat" -> SolarIcons.LineDuotone.Dialog2.imageVector to AppStrings.get(R.string.global_chat_title)
            "comment" -> SolarIcons.LineDuotone.Dialog2.imageVector to AppStrings.get(R.string.str_notif_type_comment)
            "episode" -> SolarIcons.LineDuotone.ClapperboardPlay.imageVector to AppStrings.get(R.string.str_episode)
            "poster" ->
                SolarIcons.LineDuotone.GalleryMinimalistic.imageVector to
                    AppStrings.get(R.string.str_notif_type_poster)
            "cover" ->
                SolarIcons.LineDuotone.GalleryMinimalistic.imageVector to
                    AppStrings.get(R.string.str_notif_type_cover)
            else -> SolarIcons.LineDuotone.Megaphone.imageVector to AppStrings.get(R.string.str_notif_type_info)
        }
    val meta = listOfNotNull(typeLabel, item.date?.takeIf { it.isNotBlank() }).joinToString(" · ")

    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(enabled = item.code.equals("chat", true), onClick = onClick)
            .clip(RoundedCornerShape(24.dp))
            .cardBackground()
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = if (unread) cs.primaryContainer else cs.surfaceContainerHighest,
            contentColor = if (unread) cs.onPrimaryContainer else cs.onSurfaceVariant,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(typeIcon, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (unread) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(cs.primary))
                }
            }
            Text(
                text = item.message.orEmpty().ifBlank { typeLabel },
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface,
                fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
            )
            val bonuses = item.data_bonus.orEmpty().filter { !it.type.isNullOrBlank() || !it.value.isNullOrBlank() }
            if (bonuses.isNotEmpty() || item.hasClaimableBonus || item.isClaimed) {
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    bonuses.take(3).forEach { bonus ->
                        val label = listOfNotNull(
                            bonus.value?.takeIf {
                                it.isNotBlank()
                            },
                            bonus.type?.takeIf { it.isNotBlank() },
                        ).joinToString(" ")
                        if (label.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cs.secondaryContainer,
                                contentColor = cs.onSecondaryContainer,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    if (item.hasClaimableBonus && !item.id.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = hapticClick(block = onClaim),
                            enabled = !claiming,
                            shapes = ButtonDefaults.shapes(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                        ) {
                            if (claiming) {
                                AppLoadingIndicator(Modifier.size(14.dp))
                            } else {
                                Text(
                                    text = AppStrings.get(R.string.str_claim_bonus),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    } else if (item.isClaimed) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = cs.surfaceContainerHighest,
                            contentColor = cs.onSurfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = AppStrings.get(R.string.str_bonus_claimed),
                                    style = MaterialTheme.typography.labelSmall,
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
private fun NotificationCard(
    imageUrl: String?,
    label: String,
    title: String,
    body: String,
    actionIcon: ImageVector,
    actionDescription: String,
    onClick: () -> Unit,
    onAction: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(onClick = onClick)
            .clip(RoundedCornerShape(24.dp))
            .cardBackground()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Poster(imageUrl, Modifier.size(70.dp, 99.dp), 16.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                label,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = hapticClick(block = onAction), shapes = IconButtonDefaults.shapes()) {
            Icon(
                actionIcon,
                contentDescription = actionDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
