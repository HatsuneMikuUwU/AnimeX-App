@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.gallery

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.api.AniZip
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.model.MovieArtworkMine
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalMiniPlayerInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun CoverGalleryScreen(
    movieId: String,
    movieTitle: String? = null,
    currentCoverUrl: String? = null,
    onBack: () -> Unit,
    onNeedLogin: () -> Unit = {},
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()

    var sort by rememberSaveable(movieId) { mutableStateOf(GallerySort.Top) }
    var showSortSheet by remember { mutableStateOf(false) }
    val fabExpanded = isListScrollingUp(listState)
    val artworkOverrides by ArtworkOverrides.overrides.collectAsState()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsState()
    val customCoverUrl = artworkOverrides[movieId]?.cover
    val activeCoverUrl = customCoverUrl ?: currentCoverUrl

    var items by remember(movieId) { mutableStateOf<List<MovieArtwork>>(emptyList()) }
    var aniZipItems by remember(movieId) { mutableStateOf<List<MovieArtwork>>(emptyList()) }
    var aniZipLoaded by remember(movieId) { mutableStateOf(false) }
    var mine by remember(movieId) { mutableStateOf<MovieArtworkMine?>(null) }
    val displayItems =
        remember(items, aniZipItems) {
            if (aniZipItems.isEmpty()) {
                items
            } else {
                val seen = aniZipItems.mapNotNull { it.image?.trim()?.lowercase() }.toHashSet()
                aniZipItems + items.filter { it.image?.trim()?.lowercase() !in seen }
            }
        }
    var page by remember(movieId) { mutableIntStateOf(0) }
    var loading by remember(movieId) { mutableStateOf(true) }
    var refreshing by remember(movieId) { mutableStateOf(false) }
    var loadingMore by remember(movieId) { mutableStateOf(false) }
    var hasMore by remember(movieId) { mutableStateOf(true) }
    var errorMsg by remember(movieId) { mutableStateOf<String?>(null) }
    var viewerItem by remember { mutableStateOf<Pair<String, MovieArtwork?>?>(null) }
    var saving by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    fun loadPage(
        targetPage: Int,
        reset: Boolean,
        isRefresh: Boolean = false,
    ) {
        scope.launch {
            if (reset) {
                if (isRefresh) refreshing = true else loading = true
                errorMsg = null
            } else {
                loadingMore = true
            }
            val fetchAniZip = reset && (isRefresh || !aniZipLoaded)
            val aniZipDeferred =
                if (fetchAniZip) {
                    async {
                        runSuspendCatching {
                            if (isRefresh) {
                                AniZip.refresh(movieId, force = true) ?: AniZip.load(movieId)
                            } else {
                                AniZip.load(movieId)
                            }
                        }.getOrNull()
                    }
                } else {
                    null
                }
            val communityDeferred =
                async {
                    runSuspendCatching {
                        UserApi.movieCovers(movieId, targetPage, sort.apiValue, forceRefresh = isRefresh)
                    }
                }

            val aniZipInfo = aniZipDeferred?.await()
            val communityResult = communityDeferred.await()

            if (fetchAniZip) {
                aniZipItems = aniZipInfo?.covers?.toAniZipArtworks("cover").orEmpty()
                aniZipLoaded = true
            }
            communityResult
                .onSuccess { res ->
                    val merged =
                        if (reset) {
                            res.items
                        } else {
                            val seen = items.mapNotNull { it.id ?: it.image }.toHashSet()
                            items + res.items.filter { (it.id ?: it.image) !in seen }
                        }
                    items = merged
                    if (reset || res.mine != null) mine = res.mine
                    page = targetPage
                    hasMore = res.items.isNotEmpty()
                }.onFailure { err ->
                    val msg = err.toUserMessage()
                    if (reset && items.isEmpty()) {
                        errorMsg = msg
                    } else {
                        snackbar.show(scope, msg)
                    }
                    hasMore = false
                }
            loading = false
            refreshing = false
            loadingMore = false
        }
    }

    LaunchedEffect(movieId, sort) {
        items = emptyList()
        hasMore = true
        loadPage(targetPage = 0, reset = true)
    }

    val pickImage =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                uploading = true
                val picked = readArtworkUploadBytes(ctx, uri, "cover")
                if (picked == null) {
                    uploading = false
                    snackbar.show(scope, ctx.getString(R.string.gallery_upload_read_failed))
                    return@launch
                }
                val (fileName, bytes) = picked
                runSuspendCatching { UserApi.uploadMovieCover(movieId, fileName, bytes) }
                    .onSuccess {
                        snackbar.show(scope, ctx.getString(R.string.gallery_upload_success))
                        loadPage(targetPage = 0, reset = true, isRefresh = true)
                    }.onFailure { err ->
                        snackbar.show(scope, err.toUserMessage())
                    }
                uploading = false
            }
        }

    fun handleUploadClick() {
        if (uploading) return
        if (!UserSession.isLoggedIn()) {
            snackbar.show(scope, ctx.getString(R.string.gallery_login_required))
            onNeedLogin()
            return
        }
        if (mine != null) {
            snackbar.show(scope, ctx.getString(R.string.gallery_upload_exists))
            return
        }
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val nearEnd by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
            total > 0 && last >= total - 3
        }
    }
    LaunchedEffect(nearEnd, loading, loadingMore, hasMore) {
        if (nearEnd && !loading && !loadingMore && hasMore && items.isNotEmpty()) {
            loadPage(targetPage = page + 1, reset = false)
        }
    }

    fun handleVote(
        artwork: MovieArtwork,
        target: String,
    ) {
        if (!UserSession.isLoggedIn()) {
            snackbar.show(scope, ctx.getString(R.string.gallery_login_required))
            onNeedLogin()
            return
        }
        val coverId = artwork.id?.takeIf { it.isNotBlank() } ?: return
        val (updated, nextAction) = artwork.withToggledVote(target)
        val prev = items
        items = items.map { if (it.id == coverId) updated else it }
        if (viewerItem?.second?.id == coverId) {
            viewerItem = viewerItem?.first?.let { it to updated }
        }
        scope.launch {
            runSuspendCatching { UserApi.movieCoverAction(coverId, nextAction) }
                .onFailure { err ->
                    items = prev
                    if (viewerItem?.second?.id == coverId) {
                        viewerItem = viewerItem?.first?.let { it to artwork }
                    }
                    snackbar.show(scope, err.toUserMessage())
                }
        }
    }

    fun handleReport(coverId: String) {
        if (!UserSession.isLoggedIn()) {
            snackbar.show(scope, ctx.getString(R.string.gallery_login_required))
            onNeedLogin()
            return
        }
        scope.launch {
            runSuspendCatching { UserApi.movieCoverReport(coverId) }
                .onSuccess {
                    snackbar.show(scope, ctx.getString(R.string.gallery_reported))
                }.onFailure { err ->
                    snackbar.show(scope, err.toUserMessage())
                }
        }
    }

    fun handleDelete(coverId: String) {
        if (!UserSession.isLoggedIn()) {
            snackbar.show(scope, ctx.getString(R.string.gallery_login_required))
            onNeedLogin()
            return
        }
        scope.launch {
            runSuspendCatching { UserApi.movieCoverDelete(coverId) }
                .onSuccess {
                    items = items.filterNot { it.id == coverId }
                    if (mine?.id == coverId) mine = null
                    if (viewerItem?.second?.id == coverId) viewerItem = null
                    snackbar.show(scope, ctx.getString(R.string.gallery_deleted))
                }.onFailure { err ->
                    snackbar.show(scope, err.toUserMessage())
                }
        }
    }

    Scaffold(
        containerColor = screenContainerColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = movieTitle?.takeIf { it.isNotBlank() } ?: stringResource(R.string.gallery_cover_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (customCoverUrl != null) {
                        IconButton(
                            onClick =
                                hapticClick {
                                    ArtworkOverrides.clearCover(movieId)
                                    snackbar.show(scope, ctx.getString(R.string.gallery_cover_reset))
                                },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                Icons.Outlined.RestartAlt,
                                contentDescription = stringResource(R.string.gallery_reset_default),
                            )
                        }
                    }
                    if (animeinAccountEnabled) {
                        IconButton(
                            onClick = hapticClick { handleUploadClick() },
                            enabled = !uploading,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            if (uploading) {
                                AppLoadingIndicator(Modifier.size(20.dp))
                            } else {
                                Icon(
                                    Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = stringResource(R.string.gallery_upload_cover),
                                )
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            val motion = MaterialTheme.motionScheme
            ExtendedFloatingActionButton(
                onClick = hapticClick { showSortSheet = true },
                expanded = fabExpanded,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(bottom = LocalMiniPlayerInset.current),
                icon = {
                    AnimatedContent(
                        targetState = sort,
                        transitionSpec = { AppMotion.crossfade(motion) },
                        label = "cover-sort-icon",
                    ) { s ->
                        Icon(s.icon, contentDescription = null)
                    }
                },
                text = {
                    AnimatedContent(
                        targetState = sort,
                        transitionSpec = { AppMotion.crossfade(motion) },
                        label = "cover-sort-text",
                    ) { s ->
                        Text(stringResource(s.labelRes))
                    }
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { loadPage(targetPage = 0, reset = true, isRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                val topInset = LocalTopInset.current
                val bottomInset = LocalBottomInset.current
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                    contentPadding =
                        PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = topInset + 16.dp,
                            bottom = bottomInset + fabClearance() + if (isLandscape()) 0.dp else 8.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    mine?.let { m ->
                        item(key = "mine") {
                            GalleryMineCard(
                                mine = m,
                                isPortrait = false,
                                onView = { url -> viewerItem = url to null },
                                onDelete = { id -> handleDelete(id) },
                            )
                        }
                    }

                    when {
                        loading && !refreshing -> {
                            items(
                                count = 4,
                                key = { "cover-ph-$it" },
                            ) {
                                CoverArtworkCardPlaceholder()
                            }
                        }

                        displayItems.isEmpty() -> {
                            item(key = "empty") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    AnimatedEmptyState(
                                        icon = Icons.Outlined.Collections,
                                        title = stringResource(R.string.gallery_cover_empty_title),
                                        message = errorMsg ?: stringResource(R.string.gallery_cover_empty_desc),
                                    )
                                    if (!activeCoverUrl.isNullOrBlank()) {
                                        Poster(
                                            url = activeCoverUrl,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(24.dp))
                                                    .clickable(
                                                        onClick =
                                                            hapticClick {
                                                                viewerItem = activeCoverUrl to null
                                                            },
                                                    ),
                                            radius = 24.dp,
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            itemsIndexed(
                                items = displayItems,
                                key = { index, item -> item.id ?: "${item.image.orEmpty()}_$index" },
                            ) { _, artwork ->
                                CoverArtworkCard(
                                    artwork = artwork,
                                    isActive = sameArtworkUrl(artwork.image, activeCoverUrl),
                                    onClick = {
                                        artwork.image?.takeIf { it.isNotBlank() }?.let { url ->
                                            viewerItem = url to artwork
                                        }
                                    },
                                    onOpenProfile = onOpenProfile,
                                    onVote = if (animeinAccountEnabled) {
                                        { target -> handleVote(artwork, target) }
                                    } else {
                                        null
                                    },
                                )
                            }

                            if (loadingMore) {
                                item(key = "cover-more-ph") {
                                    CoverArtworkCardPlaceholder()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        GallerySortSheet(
            current = sort,
            onDismiss = { showSortSheet = false },
            onSelect = { selected ->
                sort = selected
                showSortSheet = false
            },
        )
    }

    val activeViewer = viewerItem
    if (activeViewer != null) {
        val (url, art) = activeViewer
        ArtworkViewerDialog(
            imageUrl = url,
            artwork = art,
            saving = saving,
            onDismiss = { viewerItem = null },
            onOpenProfile = onOpenProfile,
            onSave = {
                scope.launch {
                    saving = true
                    val ok = saveArtworkToGallery(ctx, url, "animex_cover")
                    saving = false
                    snackbar.show(
                        scope,
                        ctx.getString(if (ok) R.string.gallery_saved else R.string.gallery_save_failed),
                    )
                }
            },
            onShare = { shareArtworkUrl(ctx, movieTitle, url) },
            onVote = if (animeinAccountEnabled) {
                art?.takeUnless { it.isExternal }?.let { a ->
                    { target -> handleVote(a, target) }
                }
            } else {
                null
            },
            onReport =
                if (animeinAccountEnabled) {
                    art
                        ?.takeUnless { it.isExternal }
                        ?.id
                        ?.takeIf { it.isNotBlank() && !art.isOwnedByCurrentUser() }
                        ?.let { cid -> { handleReport(cid) } }
                } else {
                    null
                },
            onDelete =
                if (animeinAccountEnabled) {
                    art
                        ?.takeUnless { it.isExternal }
                        ?.id
                        ?.takeIf { it.isNotBlank() && art.isOwnedByCurrentUser() }
                        ?.let { cid -> { handleDelete(cid) } }
                } else {
                    null
                },
            isApplied = sameArtworkUrl(url, activeCoverUrl),
            applyLabel = stringResource(R.string.gallery_set_cover),
            onApply = {
                ArtworkOverrides.setCover(movieId, url)
                snackbar.show(scope, ctx.getString(R.string.gallery_cover_applied))
            },
            onReset =
                if (customCoverUrl != null && sameArtworkUrl(url, customCoverUrl)) {
                    {
                        ArtworkOverrides.clearCover(movieId)
                        snackbar.show(scope, ctx.getString(R.string.gallery_cover_reset))
                    }
                } else {
                    null
                },
        )
    }
}

@Composable
private fun CoverArtworkCard(
    artwork: MovieArtwork,
    isActive: Boolean,
    onClick: () -> Unit,
    onVote: ((String) -> Unit)?,
    onOpenProfile: ((userId: String, username: String?, avatar: String?) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClick = hapticClick(block = onClick)),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
            ) {
                Poster(
                    url = artwork.image,
                    modifier = Modifier.fillMaxSize(),
                    radius = 24.dp,
                )
                ArtworkBadgesOverlay(
                    item = artwork,
                    isActive = isActive,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                )
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (artwork.isExternal) {
                    Box(
                        modifier =
                            Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(cs.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Public,
                            contentDescription = null,
                            tint = cs.onSecondaryContainer,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = artwork.externalSourceLabel(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        artwork.cover_type?.trim()?.takeIf { it.isNotEmpty() }?.let { kind ->
                            Surface(
                                shape = CircleShape,
                                color = cs.secondaryContainer,
                                contentColor = cs.onSecondaryContainer,
                            ) {
                                Text(
                                    text = kind,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                } else {
                    val uploaderId = artwork.id_user?.takeIf { it.isNotBlank() }
                    Row(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .then(
                                    if (uploaderId != null && onOpenProfile != null) {
                                        Modifier.clickable(
                                            onClick =
                                                hapticClick {
                                                    onOpenProfile(uploaderId, artwork.username, artwork.pokemon)
                                                },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        UploaderAvatar(
                            url = artwork.pokemon,
                            modifier = Modifier.size(26.dp),
                        )
                        Text(
                            text =
                                artwork.username?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.gallery_unknown_user),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (artwork.isPro) {
                            Surface(
                                shape = CircleShape,
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (onVote != null) {
                        Surface(
                            shape = CircleShape,
                            color = if (artwork.isLiked) cs.primaryContainer else cs.surfaceContainerHighest,
                            contentColor = if (artwork.isLiked) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier =
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = hapticClick { onVote("Y") }),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    if (artwork.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = stringResource(R.string.gallery_upvote),
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = artwork.pointValue.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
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
private fun CoverArtworkCardPlaceholder() {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(24.dp))
                        .defaultPlaceholder(),
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .defaultPlaceholder(),
                )
                Box(
                    modifier =
                        Modifier
                            .width(110.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .defaultPlaceholder(),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier =
                        Modifier
                            .width(54.dp)
                            .height(26.dp)
                            .clip(CircleShape)
                            .defaultPlaceholder(),
                )
            }
        }
    }
}
