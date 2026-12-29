@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.gallery

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.core.network.toUserMessage
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.MovieArtwork
import com.uwu.animex.data.user.UserApi
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.OptionSelectionSheet
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.SortFloatingActionButton
import com.uwu.animex.ui.common.UploaderAvatar
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isGridScrollingUp
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.ArtworkGalleryKind
import com.uwu.animex.ui.viewmodel.ArtworkGalleryViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.GalleryAdd
import io.github.wolfeleo2.solaricons.lineduotone.GalleryWide
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.RestartCircle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.squircle.squircleClip
import io.github.wolfeleo2.solaricons.boldduotone.Like as LikeBold

@Composable
fun PosterGalleryScreen(
    movieId: String,
    movieTitle: String? = null,
    currentPosterUrl: String? = null,
    onBack: () -> Unit,
    onNeedLogin: () -> Unit = {},
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val backdrop = rememberBlurBackdrop()
    val gridState = rememberLazyGridState()

    val viewModel: ArtworkGalleryViewModel =
        viewModel(
            factory = ArtworkGalleryViewModel.factory(movieId, ArtworkGalleryKind.POSTER),
            key = "poster:$movieId",
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    var showSortSheet by remember { mutableStateOf(false) }
    val fabExpanded = isGridScrollingUp(gridState)
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val customPosterUrl = artworkOverrides[movieId]?.poster
    val activePosterUrl = customPosterUrl ?: currentPosterUrl

    var viewerItem by remember { mutableStateOf<Pair<String, MovieArtwork?>?>(null) }
    var saving by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    val pickImage =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                uploading = true
                val picked = readArtworkUploadBytes(ctx, uri, "poster")
                if (picked == null) {
                    uploading = false
                    snackbar.show(scope, ctx.getString(R.string.gallery_upload_read_failed))
                    return@launch
                }
                val (fileName, bytes) = picked
                runSuspendCatching { UserApi.uploadMoviePoster(movieId, fileName, bytes) }
                    .onSuccess {
                        snackbar.show(scope, ctx.getString(R.string.gallery_upload_success))
                        viewModel.onUploaded()
                    }.onFailure { err ->
                        snackbar.show(scope, err.toUserMessage())
                    }
                uploading = false
            }
        }

    fun handleUploadClick() {
        if (uploading) return
        if (!requireGalleryLogin(ctx, snackbar, scope, onNeedLogin)) return
        if (ui.mine != null) {
            snackbar.show(scope, ctx.getString(R.string.gallery_upload_exists))
            return
        }
        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val nearEnd by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val last = gridState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
            total > 0 && last >= total - 4
        }
    }
    LaunchedEffect(nearEnd, ui.loading, ui.loadingMore, ui.hasMore, ui.items.size) {
        if (nearEnd) {
            viewModel.loadNextPage()
        }
    }

    fun handleVote(
        artwork: MovieArtwork,
        target: String,
    ) = executeGalleryVote(
        ctx = ctx,
        snackbar = snackbar,
        scope = scope,
        onNeedLogin = onNeedLogin,
        artwork = artwork,
        target = target,
        getItems = { viewModel.ui.value.items },
        setItems = { next -> viewModel.updateItems { next } },
        getViewerItem = { viewerItem },
        setViewerItem = { viewerItem = it },
        voteApi = UserApi::moviePosterAction,
    )

    fun handleReport(posterId: String) =
        executeGalleryReport(ctx, snackbar, scope, onNeedLogin, posterId, UserApi::moviePosterReport)

    fun handleDelete(posterId: String) =
        executeGalleryDelete(
            ctx = ctx,
            snackbar = snackbar,
            scope = scope,
            onNeedLogin = onNeedLogin,
            artworkId = posterId,
            onDeleted = {
                viewModel.onDeleted(posterId)
                if (viewerItem?.second?.id == posterId) viewerItem = null
            },
            deleteApi = UserApi::moviePosterDelete,
        )

    Scaffold(
        containerColor = screenContainerColor(),
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { FloatingBulletinHost(snackbar, backdrop = backdrop) },
        topBar = {
            val hasReset = customPosterUrl != null
            val hasUpload = animeinAccountEnabled
            val hasMultipleActions = hasReset && hasUpload
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = movieTitle?.takeIf { it.isNotBlank() } ?: stringResource(R.string.gallery_poster_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon =
                    if (hasReset && !hasUpload) {
                        SolarIcons.LineDuotone.RestartCircle.imageVector
                    } else {
                        null
                    },
                trailingDescription = stringResource(R.string.settings_home_reset_default),
                onTrailingClick = {
                    ArtworkOverrides.clearPoster(movieId)
                    snackbar.show(scope, ctx.getString(R.string.gallery_poster_reset))
                },
                trailingButton =
                    if (hasUpload && !hasReset) {
                        {
                            FloatingGlassButton(
                                contentDescription = null,
                                onClick = hapticClick { handleUploadClick() },
                                backdrop = backdrop,
                                size = 56.dp,
                                enabled = !uploading,
                            ) {
                                if (uploading) {
                                    AppLoadingIndicator(Modifier.size(20.dp))
                                } else {
                                    Icon(
                                        SolarIcons.LineDuotone.GalleryAdd.imageVector,
                                        contentDescription = null,
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                actions =
                    if (hasMultipleActions) {
                        {
                            IconButton(
                                onClick =
                                    hapticClick {
                                        ArtworkOverrides.clearPoster(movieId)
                                        snackbar.show(scope, ctx.getString(R.string.gallery_poster_reset))
                                    },
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    SolarIcons.LineDuotone.RestartCircle.imageVector,
                                    contentDescription = stringResource(R.string.settings_home_reset_default),
                                )
                            }
                            IconButton(
                                onClick = hapticClick { handleUploadClick() },
                                enabled = !uploading,
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                if (uploading) {
                                    AppLoadingIndicator(Modifier.size(20.dp))
                                } else {
                                    Icon(
                                        SolarIcons.LineDuotone.GalleryAdd.imageVector,
                                        contentDescription = null,
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
            )
        },
        floatingActionButton = {
            SortFloatingActionButton(
                current = ui.sort,
                expanded = fabExpanded,
                iconOf = { it.icon },
                labelOf = { stringResource(it.labelRes) },
                onClick = { showSortSheet = true },
                animationLabel = "poster-sort",
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop) {
                ExpressivePullToRefreshBox(
                    isRefreshing = ui.refreshing,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val topInset = LocalTopInset.current
                    val bottomInset = LocalBottomInset.current
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        state = gridState,
                        modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = topInset + 16.dp,
                                bottom = bottomInset + fabClearance() + if (isLandscape()) 0.dp else 8.dp,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ui.mine?.let { m ->
                            item(key = "mine", span = { GridItemSpan(maxLineSpan) }) {
                                GalleryMineCard(
                                    mine = m,
                                    isPortrait = true,
                                    onView = { url -> viewerItem = url to null },
                                    onDelete = { id -> handleDelete(id) },
                                )
                            }
                        }

                        when {
                            ui.loading && !ui.refreshing -> {
                                items(
                                    count = 6,
                                    key = { "poster-ph-$it" },
                                    contentType = { "placeholder" },
                                ) {
                                    PosterArtworkCardPlaceholder()
                                }
                            }

                            ui.displayItems.isEmpty() -> {
                                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        AnimatedEmptyState(
                                            icon = SolarIcons.LineDuotone.GalleryWide.imageVector,
                                            title = stringResource(R.string.gallery_poster_empty_title),
                                            message = ui.errorMsg ?: stringResource(R.string.gallery_poster_empty_desc),
                                        )
                                        if (!activePosterUrl.isNullOrBlank()) {
                                            Poster(
                                                url = activePosterUrl,
                                                modifier =
                                                    Modifier
                                                        .size(160.dp, 240.dp)
                                                        .hapticClick {
                                                            viewerItem = activePosterUrl to null
                                                        }.squircleClip(20.dp),
                                                radius = 20.dp,
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                itemsIndexed(
                                    items = ui.displayItems,
                                    key = { index, item -> item.id ?: "${item.image.orEmpty()}_$index" },
                                    contentType = { _, _ -> "poster" },
                                ) { _, artwork ->
                                    PosterArtworkCard(
                                        artwork = artwork,
                                        isActive = sameArtworkUrl(artwork.image, activePosterUrl),
                                        onClick = {
                                            artwork.image?.takeIf { it.isNotBlank() }?.let { url ->
                                                viewerItem = url to artwork
                                            }
                                        },
                                        onOpenProfile = onOpenProfile,
                                        onVote = if (animeinAccountEnabled) {
                                            { handleVote(artwork, "Y") }
                                        } else {
                                            null
                                        },
                                    )
                                }

                                if (ui.loadingMore) {
                                    items(
                                        count = 2,
                                        key = { "poster-more-ph-$it" },
                                        contentType = { "placeholder" },
                                    ) {
                                        PosterArtworkCardPlaceholder()
                                    }
                                }
                            }
                        }
                    }
                }
            }
            ScrollEdgeButtons(
                gridState = gridState,
                backdrop = backdrop,
                bottomPadding =
                    16.dp + LocalBottomInset.current,
            )
        }
    }

    if (showSortSheet) {
        OptionSelectionSheet(
            options = GallerySort.entries,
            current = ui.sort,
            iconOf = { it.icon },
            labelOf = { stringResource(it.labelRes) },
            onDismiss = { showSortSheet = false },
            onSelect = { selected ->
                viewModel.setSort(selected)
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
                    val ok = saveArtworkToGallery(ctx, url, "animex_poster")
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
                        ?.let { pid -> { handleReport(pid) } }
                } else {
                    null
                },
            onDelete =
                if (animeinAccountEnabled) {
                    art
                        ?.takeUnless { it.isExternal }
                        ?.id
                        ?.takeIf { it.isNotBlank() && art.isOwnedByCurrentUser() }
                        ?.let { pid -> { handleDelete(pid) } }
                } else {
                    null
                },
            isApplied = sameArtworkUrl(url, activePosterUrl),
            applyLabel = stringResource(R.string.gallery_set_poster),
            onApply = {
                ArtworkOverrides.setPoster(movieId, url)
                snackbar.show(scope, ctx.getString(R.string.gallery_poster_applied))
            },
            onReset =
                if (customPosterUrl != null && sameArtworkUrl(url, customPosterUrl)) {
                    {
                        ArtworkOverrides.clearPoster(movieId)
                        snackbar.show(scope, ctx.getString(R.string.gallery_poster_reset))
                    }
                } else {
                    null
                },
        )
    }
}

@Composable
private fun PosterArtworkCard(
    artwork: MovieArtwork,
    isActive: Boolean,
    onClick: () -> Unit,
    onVote: (() -> Unit)?,
    onOpenProfile: ((userId: String, username: String?, avatar: String?) -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .hapticClick(onClick = onClick),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
            ) {
                Poster(
                    url = artwork.image,
                    modifier = Modifier.fillMaxSize(),
                    radius = 22.dp,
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
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (artwork.isExternal) {
                    Box(
                        modifier =
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(cs.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.Earth.imageVector,
                            contentDescription = null,
                            tint = cs.onSecondaryContainer,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = artwork.externalSourceLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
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
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text =
                                artwork.username?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.gallery_unknown_user),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (onVote != null) {
                        Surface(
                            shape = CircleShape,
                            color = if (artwork.isLiked) cs.primaryContainer else cs.surfaceContainerHighest,
                            contentColor = if (artwork.isLiked) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier =
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(onClick = hapticClick(block = onVote)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    if (artwork.isLiked) SolarIcons.BoldDuotone.LikeBold.imageVector else SolarIcons.LineDuotone.Like.imageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = artwork.pointValue.toString(),
                                    style = MaterialTheme.typography.labelSmall,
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
private fun PosterArtworkCardPlaceholder() {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .squircleClip(22.dp)
                        .defaultPlaceholder(),
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .defaultPlaceholder(),
                )
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .defaultPlaceholder(),
                )
                Box(
                    modifier =
                        Modifier
                            .width(42.dp)
                            .height(22.dp)
                            .clip(CircleShape)
                            .defaultPlaceholder(),
                )
            }
        }
    }
}
