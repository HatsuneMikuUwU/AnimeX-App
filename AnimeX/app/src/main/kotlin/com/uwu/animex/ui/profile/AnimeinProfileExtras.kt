@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.AnimeinLoveUser
import com.uwu.animex.data.model.AnimeinMedal
import com.uwu.animex.data.model.AnimeinProfileGalleryItem
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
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
import com.uwu.animex.ui.common.SteadyAsyncImage
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.boldduotone.MedalRibbonStar
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.Star
import kotlinx.coroutines.launch

@Composable
fun ProfileGalleryScreen(
    userId: String = "",
    username: String = "",
    onBack: () -> Unit,
    onOpenDetail: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val resolvedTargetId = userId.ifBlank { UserSession.session.value?.id.orEmpty() }
    val screenTitle =
        if (username.isNotBlank()) {
            "${AppStrings.get(R.string.str_profile_gallery)} \u2022 $username"
        } else {
            AppStrings.get(R.string.str_profile_gallery)
        }

    var loading by remember(resolvedTargetId) { mutableStateOf(true) }
    var refreshing by remember(resolvedTargetId) { mutableStateOf(false) }
    var error by remember(resolvedTargetId) { mutableStateOf<String?>(null) }
    var items by remember(resolvedTargetId) { mutableStateOf<List<AnimeinProfileGalleryItem>>(emptyList()) }
    var filterTab by remember(resolvedTargetId) { mutableIntStateOf(0) } // 0=All, 1=Posters, 2=Covers
    var filterMenuOpen by remember { mutableStateOf(false) }

    fun load(isPullRefresh: Boolean) {
        if (resolvedTargetId.isBlank()) {
            loading = false
            refreshing = false
            items = emptyList()
            return
        }
        if (isPullRefresh) refreshing = true else loading = true
        error = null
        scope.launch {
            runSuspendCatching { UserApi.profileGallery(resolvedTargetId) }
                .onSuccess { items = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(resolvedTargetId) { load(isPullRefresh = false) }

    val filtered =
        remember(items, filterTab) {
            when (filterTab) {
                1 -> items.filter { it.type == "poster" }
                2 -> items.filter { it.type == "cover" }
                else -> items
            }
        }

    val filterOptions =
        listOf(
            0 to AppStrings.get(R.string.str_gallery_all),
            1 to AppStrings.get(R.string.str_gallery_posters),
            2 to AppStrings.get(R.string.str_gallery_covers),
        )

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        screenTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = "Filter",
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (filterTab != 0) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            filterOptions.forEach { (index, label) ->
                                val selected = filterTab == index
                                FloatingGlassMenuItem(
                                    text = { Text(label) },
                                    trailingIcon =
                                        if (selected) {
                                            {
                                                Icon(
                                                    imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    onClick = {
                                        filterMenuOpen = false
                                        filterTab = index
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
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AppLoadingIndicator()
                        }
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(
                            message = error ?: AppStrings.get(R.string.str_server_returned_error),
                            onRetry = { load(isPullRefresh = false) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    filtered.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                title = AppStrings.get(R.string.str_profile_gallery_empty),
                            )
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = LocalTopInset.current + 8.dp,
                                    bottom = LocalBottomInset.current + 16.dp,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(filtered, key = { "${it.type}:${it.id}" }) { item ->
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(if (item.type == "cover") 16f / 10f else 0.72f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(cs.surfaceContainerHigh)
                                        .hapticClick {
                                            if (item.movieId.isNotBlank()) {
                                                onOpenDetail(item.movieId)
                                            }
                                        },
                                ) {
                                    SteadyAsyncImage(
                                        model = item.image,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (item.adminChoice) {
                                        Surface(
                                            color = cs.primary,
                                            shape = CircleShape,
                                            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                                        ) {
                                            Icon(
                                                SolarIcons.LineDuotone.Star.imageVector,
                                                contentDescription = null,
                                                tint = cs.onPrimary,
                                                modifier = Modifier.padding(4.dp).size(12.dp),
                                            )
                                        }
                                    }
                                    if (item.point > 0) {
                                        Surface(
                                            color = cs.surface.copy(alpha = 0.82f),
                                            shape = CircleShape,
                                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                                        ) {
                                            Text(
                                                "${item.point} pts",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurface,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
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
}

@Composable
fun ProfileMedalsScreen(
    userId: String = "",
    username: String = "",
    onBack: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    val myId = UserSession.session.value?.id.orEmpty()
    val isSelf = userId.isBlank() || userId == myId
    val screenTitle =
        if (!isSelf && username.isNotBlank()) {
            "${AppStrings.get(R.string.str_profile_medals)} \u2022 $username"
        } else {
            AppStrings.get(R.string.str_profile_medals)
        }

    var loading by remember(userId) { mutableStateOf(true) }
    var refreshing by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var medals by remember(userId) { mutableStateOf<List<AnimeinMedal>>(emptyList()) }

    fun load(isPullRefresh: Boolean) {
        if (isPullRefresh) refreshing = true else loading = true
        error = null
        scope.launch {
            runSuspendCatching {
                if (isSelf) UserApi.myMedals() else UserApi.otherProfileMedals(userId)
            }
                .onSuccess { medals = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(userId) { load(isPullRefresh = false) }

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        screenTitle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && medals.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AppLoadingIndicator()
                        }
                    }
                    error != null && medals.isEmpty() -> {
                        ErrorState(
                            message = error ?: AppStrings.get(R.string.str_server_returned_error),
                            onRetry = { load(isPullRefresh = false) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    medals.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                title = AppStrings.get(R.string.str_profile_medals_empty),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = LocalTopInset.current + 8.dp,
                                    bottom = LocalBottomInset.current + 16.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(medals, key = { i, m -> "${m.id}:$i" }) { index, medal ->
                                val shape = groupedItemShape(index, medals.size)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(shape)
                                        .background(cardBackground())
                                        .alpha(if (medal.active) 1f else 0.58f)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (medal.active) {
                                                    cs.primaryContainer
                                                } else {
                                                    cs.surfaceContainerHighest
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!medal.image.isNullOrBlank()) {
                                            SteadyAsyncImage(
                                                model = medal.image,
                                                contentDescription = medal.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                SolarIcons.BoldDuotone.MedalRibbonStar.imageVector,
                                                contentDescription = null,
                                                tint = if (medal.active) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            medal.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (medal.desc.isNotBlank()) {
                                            Text(
                                                medal.desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (medal.progress.isNotBlank()) {
                                            Text(
                                                medal.progress,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.primary,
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
}

@Composable
fun ProfileLoveScreen(
    onBack: () -> Unit,
    onOpenUser: (userId: String, username: String?, avatar: String?) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val backdrop = rememberBlurBackdrop()
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0=lopers (who loved me), 1=loping (who I loved)
    var filterMenuOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var users by remember { mutableStateOf<List<AnimeinLoveUser>>(emptyList()) }

    fun load(targetTab: Int, isPullRefresh: Boolean) {
        if (isPullRefresh) refreshing = true else loading = true
        error = null
        scope.launch {
            runSuspendCatching { UserApi.loveUsers(loping = targetTab == 1, page = 0) }
                .onSuccess { users = it }
                .onFailure { error = it.message }
            loading = false
            refreshing = false
        }
    }

    LaunchedEffect(tab) { load(tab, isPullRefresh = false) }

    val tabOptions =
        listOf(
            0 to AppStrings.get(R.string.str_profile_love_received),
            1 to AppStrings.get(R.string.str_profile_love_given),
        )

    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_profile_love_list),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    Box {
                        FloatingGlassButton(
                            contentDescription = "Filter",
                            onClick = hapticClick { filterMenuOpen = true },
                            backdrop = backdrop,
                            size = 56.dp,
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.Filter.imageVector,
                                contentDescription = null,
                                tint = if (tab != 0) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            tabOptions.forEach { (index, label) ->
                                val selected = tab == index
                                FloatingGlassMenuItem(
                                    text = { Text(label) },
                                    trailingIcon =
                                        if (selected) {
                                            {
                                                Icon(
                                                    imageVector = SolarIcons.LineDuotone.CheckCircle.imageVector,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    onClick = {
                                        filterMenuOpen = false
                                        tab = index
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
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { load(tab, isPullRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    loading && users.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AppLoadingIndicator()
                        }
                    }
                    error != null && users.isEmpty() -> {
                        ErrorState(
                            message = error ?: AppStrings.get(R.string.str_server_returned_error),
                            onRetry = { load(tab, isPullRefresh = false) },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    users.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Heart.imageVector,
                                title = AppStrings.get(R.string.str_profile_love_empty),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = LocalTopInset.current + 8.dp,
                                    bottom = LocalBottomInset.current + 16.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            itemsIndexed(users, key = { i, u -> "${u.userId}:$i" }) { index, user ->
                                val shape = groupedItemShape(index, users.size)
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(shape)
                                        .background(cardBackground())
                                        .hapticClick {
                                            if (user.userId.isNotBlank()) {
                                                onOpenUser(user.userId, user.username, user.avatar)
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    UserAvatar(
                                        username = user.username,
                                        size = 40.dp,
                                        pokemon = user.avatar,
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            user.username,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val meta =
                                            buildList {
                                                if (!user.rank.isNullOrBlank()) add("Rank #${user.rank}")
                                                if (user.likes > 0L) add("${fmtNum(user.likes)} love")
                                                if (user.views > 0L) add("${fmtNum(user.views)} views")
                                            }.joinToString(" \u2022 ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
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
}
