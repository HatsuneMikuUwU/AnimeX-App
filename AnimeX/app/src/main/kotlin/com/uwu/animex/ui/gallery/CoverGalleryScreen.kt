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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.OptionSelectionSheet
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.SortFloatingActionButton
import com.uwu.animex.ui.common.UploaderAvatar
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fabClearance
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isLandscape
import com.uwu.animex.ui.common.isListScrollingUp
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.ArtworkGalleryKind
import com.uwu.animex.ui.viewmodel.ArtworkGalleryViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Earth
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.GalleryAdd
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.RestartCircle
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.squircle.squircleClip
import io.github.wolfeleo2.solaricons.boldduotone.Like as LikeBold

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

    val viewModel: ArtworkGalleryViewModel =
        viewModel(
            factory = ArtworkGalleryViewModel.factory(movieId, ArtworkGalleryKind.COVER),
            key = "cover:$movieId",
        )
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg -> snackbar.show(scope, msg) }
    }

    var showSortSheet by remember { mutableStateOf(false) }
    val fabExpanded = isListScrollingUp(listState)
    val artworkOverrides by ArtworkOverrides.overrides.collectAsStateWithLifecycle()
    val clearLogoEnabled by ArtworkOverrides.clearLogoEnabled.collectAsStateWithLifecycle()
    val clearLogoEnglish by ArtworkOverrides.clearLogoEnglish.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val customCoverUrl = artworkOverrides[movieId]?.cover
    val activeCoverUrl = customCoverUrl ?: currentCoverUrl

    var viewerItem by remember { mutableStateOf<Pair<String, MovieArtwork?>?>(null) }
    var saving by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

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
            val total = listState.layoutInfo.totalItemsCount
            val last = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: -1
            total > 0 && last >= total - 3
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
        voteApi = UserApi::movieCoverAction,
    )

    fun handleReport(coverId: String) =
        executeGalleryReport(ctx, snackbar, scope, onNeedLogin, coverId, UserApi::movieCoverReport)

    fun handleDelete(coverId: String) =
        executeGalleryDelete(
            ctx = ctx,
            snackbar = snackbar,
            scope = scope,
            onNeedLogin = onNeedLogin,
            artworkId = coverId,
            onDeleted = {
                viewModel.onDeleted(coverId)
                if (viewerItem?.second?.id == coverId) viewerItem = null
            },
            deleteApi = UserApi::movieCoverDelete,
        )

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
                                SolarIcons.LineDuotone.RestartCircle.imageVector,
                                contentDescription = stringResource(R.string.settings_home_reset_default),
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
                                    SolarIcons.LineDuotone.GalleryAdd.imageVector,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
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
                animationLabel = "cover-sort",
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = ui.refreshing,
                onRefresh = { viewModel.refresh() },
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
                    item(key = "clear-logo-toggle", contentType = "toggle") {
                        CoverClearLogoControls(
                            enabled = clearLogoEnabled,
                            english = clearLogoEnglish,
                            onToggleEnabled = { ArtworkOverrides.setClearLogoEnabled(!clearLogoEnabled) },
                            onToggleEnglish = { ArtworkOverrides.setClearLogoEnglish(!clearLogoEnglish) },
                        )
                    }

                    ui.mine?.let { m ->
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
                        ui.loading && !ui.refreshing -> {
                            items(
                                count = 4,
                                key = { "cover-ph-$it" },
                                contentType = { "placeholder" },
                            ) {
                                CoverArtworkCardPlaceholder()
                            }
                        }

                        ui.displayItems.isEmpty() -> {
                            item(key = "empty") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    AnimatedEmptyState(
                                        icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                        title = stringResource(R.string.gallery_cover_empty_title),
                                        message = ui.errorMsg ?: stringResource(R.string.gallery_cover_empty_desc),
                                    )
                                    if (!activeCoverUrl.isNullOrBlank()) {
                                        Poster(
                                            url = activeCoverUrl,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .hapticClick {
                                                        viewerItem = activeCoverUrl to null
                                                    }.squircleClip(24.dp),
                                            radius = 24.dp,
                                        )
                                    }
                                }
                            }
                        }

                        else -> {
                            itemsIndexed(
                                items = ui.displayItems,
                                key = { index, item -> item.id ?: "${item.image.orEmpty()}_$index" },
                                contentType = { _, _ -> "cover" },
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

                            if (ui.loadingMore) {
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
private fun CoverClearLogoControls(
    enabled: Boolean,
    english: Boolean,
    onToggleEnabled: () -> Unit,
    onToggleEnglish: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        CoverToggleRow(
            icon = SolarIcons.LineDuotone.Gallery.imageVector,
            title = stringResource(R.string.gallery_cover_clear_logo_title),
            subtitle = stringResource(R.string.gallery_cover_clear_logo_desc),
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
            checked = enabled,
            enabled = true,
            onToggle = onToggleEnabled,
        )
        CoverToggleRow(
            icon = SolarIcons.LineDuotone.Earth.imageVector,
            title = stringResource(R.string.gallery_cover_clear_logo_english_title),
            subtitle = stringResource(R.string.gallery_cover_clear_logo_english_desc),
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 22.dp, bottomEnd = 22.dp),
            checked = english,
            enabled = enabled,
            onToggle = onToggleEnglish,
        )
    }
}

@Composable
private fun CoverToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    shape: Shape,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = shape,
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(enabled = enabled, onClick = hapticClick(block = onToggle))
                .alpha(if (enabled) 1f else 0.5f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = {
                    Icon(
                        imageVector =
                            if (checked) {
                                SolarIcons.LineDuotone.CheckCircle.imageVector
                            } else {
                                SolarIcons.LineDuotone.CloseCircle.imageVector
                            },
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                },
            )
        }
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
                .hapticClick(onClick = onClick),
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
                            SolarIcons.LineDuotone.Earth.imageVector,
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
                                    if (artwork.isLiked) SolarIcons.BoldDuotone.LikeBold.imageVector else SolarIcons.LineDuotone.Like.imageVector,
                                    contentDescription = null,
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
                        .squircleClip(24.dp)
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
