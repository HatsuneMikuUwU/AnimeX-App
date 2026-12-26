@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingGlassMenu
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.discussion.formatDiscussionTime
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.ManraCastUi
import com.uwu.animex.ui.viewmodel.ManraCastViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ChatRoundLine
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Gallery
import io.github.wolfeleo2.solaricons.lineduotone.GalleryAdd
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.MenuDots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.blur.layerBackdrop
import io.github.wolfeleo2.solaricons.boldduotone.Like as LikeBold

@Composable
internal fun ManraCastGalleryPanel(
    castId: String,
    castName: String,
    ui: ManraCastUi,
    loggedIn: Boolean,
    statusTop: Dp,
    bottomInset: Dp,
    onNeedLogin: () -> Unit,
    onNotify: (String) -> Unit,
    onLoad: (Boolean) -> Unit,
    onSortChange: (String) -> Unit,
    onUpload: (ByteArray) -> Unit,
    onToggleUp: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()

    val sort = ui.gallerySort
    val items = ui.galleryItems
    val hasMore = ui.galleryHasMore
    val loading = ui.galleryLoading
    val loadingMore = ui.galleryLoadingMore
    val uploading = ui.galleryUploading
    val error = ui.galleryError
    var menuExpanded by remember { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(castId) {
        if (items.isEmpty()) onLoad(true)
    }

    val shouldLoadMore by remember(hasMore, loading, loadingMore) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3 && hasMore && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoad(false)
    }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val bytes =
                    withContext(Dispatchers.IO) {
                        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                    }
                if (bytes == null || bytes.isEmpty()) {
                    onNotify(AppStrings.get(R.string.str_failed_to_read_image))
                    return@launch
                }
                onUpload(bytes)
            }
        }

    val panelBackdrop = rememberBlurBackdrop()
    Surface(
        modifier =
            Modifier
                .fillMaxSize()
                .then(if (panelBackdrop != null) Modifier.layerBackdrop(panelBackdrop) else Modifier),
        shape = RoundedCornerShape(topStart = 28.dp),
        color = cs.surfaceContainer,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 14.dp, start = 18.dp, end = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.gallery_section_label),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(
                        enabled = !uploading,
                        onClick = hapticClick { menuExpanded = true },
                    ) {
                        if (uploading) {
                            AppLoadingIndicator(Modifier.size(20.dp))
                        } else {
                            Icon(
                                SolarIcons.LineDuotone.MenuDots.imageVector,
                                contentDescription = stringResource(R.string.str_more),
                                tint = cs.onSurface,
                            )
                        }
                    }
                    FloatingGlassMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        backdrop = panelBackdrop,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.str_manra_upload)) },
                            leadingIcon = {
                                Icon(
                                    SolarIcons.LineDuotone.GalleryAdd.imageVector,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                if (!loggedIn) {
                                    onNeedLogin()
                                } else {
                                    picker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_sort_new)) },
                            trailingIcon =
                                if (sort == "newest") {
                                    { Icon(SolarIcons.LineDuotone.CheckCircle.imageVector, contentDescription = null) }
                                } else {
                                    null
                                },
                            onClick = {
                                menuExpanded = false
                                onSortChange("newest")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.gallery_sort_top)) },
                            trailingIcon =
                                if (sort == "top") {
                                    { Icon(SolarIcons.LineDuotone.CheckCircle.imageVector, contentDescription = null) }
                                } else {
                                    null
                                },
                            onClick = {
                                menuExpanded = false
                                onSortChange("top")
                            },
                        )
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        LazyColumn(
                            contentPadding =
                                PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomInset + 84.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            userScrollEnabled = false,
                        ) {
                            items(3) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.66f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .defaultPlaceholder(),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Box(
                                            Modifier
                                                .fillMaxWidth(0.5f)
                                                .height(14.dp)
                                                .clip(CircleShape)
                                                .defaultPlaceholder(),
                                        )
                                        Box(
                                            Modifier
                                                .size(width = 48.dp, height = 24.dp)
                                                .clip(CircleShape)
                                                .defaultPlaceholder(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(
                            message = error,
                            onRetry = { onLoad(true) },
                        )
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Gallery.imageVector,
                                title = stringResource(R.string.str_manra_gallery_empty),
                                message =
                                    stringResource(
                                        R.string.fmt_manra_gallery_upload_hint,
                                        castName.ifBlank { stringResource(R.string.str_manra_this_character) },
                                    ),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding =
                                PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = bottomInset + 84.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(items, key = { it.id }, contentType = { "gallery" }) { item ->
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    AsyncImage(
                                        model = item.thumbUrl,
                                        contentDescription = item.uploaderName,
                                        contentScale = ContentScale.FillWidth,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(cs.surfaceContainerHigh)
                                                .clickable { previewUrl = item.imageUrl },
                                    )
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(top = 8.dp, start = 4.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = item.uploaderName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (item.upped) cs.primaryContainer else cs.surfaceContainerHighest,
                                            contentColor =
                                                if (item.upped) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                            modifier =
                                                Modifier
                                                    .clip(CircleShape)
                                                    .clickable(
                                                        onClick =
                                                            hapticClick {
                                                                if (!loggedIn) {
                                                                    onNeedLogin()
                                                                    return@hapticClick
                                                                }
                                                                onToggleUp(item.id)
                                                            },
                                                    ),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(
                                                    imageVector =
                                                        if (item.upped) {
                                                            SolarIcons.BoldDuotone.LikeBold.imageVector
                                                        } else {
                                                            SolarIcons.LineDuotone.Like.imageVector
                                                        },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Text(
                                                    text = fmtNum(item.pointCount.toString()),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (loadingMore) {
                                item(key = "gallery-loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ContainedLoadingIndicator(Modifier.size(36.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewUrl?.let { url ->
        Dialog(
            onDismissRequest = { previewUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.92f))
                            .then(
                                if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier,
                            ).clickable { previewUrl = null },
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                    )
                }
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_back),
                    onClick = hapticClick { previewUrl = null },
                    backdrop = backdrop,
                    size = 56.dp,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = statusTop + 8.dp, end = 12.dp),
                ) {
                    Icon(SolarIcons.LineDuotone.CloseCircle.imageVector, contentDescription = null, tint = cs.onSurface)
                }
            }
        }
    }
}

@Composable
internal fun ManraCastCommentsPanel(
    castId: String,
    characterImageUrl: String?,
    ui: ManraCastUi,
    viewModel: ManraCastViewModel,
    loggedIn: Boolean,
    statusTop: Dp,
    bottomInset: Dp,
    onNeedLogin: () -> Unit,
    onWriteComment: () -> Unit,
    onLoad: (Boolean) -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val session by UserSession.user.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val panelBackdrop = rememberBlurBackdrop()

    val items = ui.commentItems
    val hasMore = ui.commentHasMore
    val loading = ui.commentLoading
    val loadingMore = ui.commentLoadingMore
    val error = ui.commentError
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(castId) {
        if (items.isEmpty()) onLoad(true)
    }

    LaunchedEffect(viewModel) {
        viewModel.commentSent.collect {
            try {
                listState.requestScrollToItem(0)
            } catch (_: Throwable) {
            }
        }
    }

    val shouldLoadMore by remember(hasMore, loading, loadingMore) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3 && hasMore && !loading && !loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoad(false)
    }

    Surface(
        modifier =
            Modifier
                .fillMaxSize()
                .then(if (panelBackdrop != null) Modifier.layerBackdrop(panelBackdrop) else Modifier),
        shape = RoundedCornerShape(topStart = 28.dp),
        color = cs.surfaceContainer,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 14.dp, start = 18.dp, end = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.str_comments),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = hapticClick { menuExpanded = true }) {
                        Icon(
                            SolarIcons.LineDuotone.MenuDots.imageVector,
                            contentDescription = stringResource(R.string.str_more),
                            tint = cs.onSurface,
                        )
                    }
                    FloatingGlassMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        backdrop = panelBackdrop,
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.str_write_comment)) },
                            leadingIcon = {
                                Icon(SolarIcons.LineDuotone.ChatRoundLine.imageVector, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                if (!loggedIn) {
                                    onNeedLogin()
                                } else {
                                    onWriteComment()
                                }
                            },
                        )
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        ManraCastCommentsPlaceholder()
                    }
                    error != null && items.isEmpty() -> {
                        ErrorState(
                            message = error,
                            onRetry = { onLoad(true) },
                        )
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                                title = stringResource(R.string.str_no_comments_yet),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding =
                                PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 4.dp,
                                    bottom = bottomInset + 84.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(items, key = {
                                index,
                                c,
                                ->
                                c.id.ifBlank { "cast-$index" }
                            }, contentType = {
                                _,
                                _,
                                ->
                                "comment"
                            }) { _, item ->
                                val isMine =
                                    !session?.id.isNullOrBlank() &&
                                        !item.isCharacter &&
                                        item.senderUserId == session?.id
                                val canOpenProfile = !item.isCharacter && item.senderUserId.isNotBlank()
                                val displayTime = formatDiscussionTime(item.time) ?: item.time
                                val bubbleShape = RoundedCornerShape(18.dp)
                                Surface(
                                    shape = bubbleShape,
                                    color =
                                        when {
                                            item.isCharacter -> cs.secondaryContainer
                                            isMine -> cs.primaryContainer
                                            else -> cs.surfaceContainerHigh
                                        },
                                    modifier =
                                        animateItemExpressive()
                                            .fillMaxWidth()
                                            .clip(bubbleShape)
                                            .then(
                                                if (canOpenProfile) {
                                                    Modifier.hapticClick {
                                                        onOpenUserProfile(item.senderUserId, item.senderName)
                                                    }
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            if (item.isCharacter && !characterImageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = characterImageUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    alignment = Alignment.TopCenter,
                                                    modifier = Modifier.size(22.dp).clip(CircleShape),
                                                )
                                            }
                                            Text(
                                                text = item.senderName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color =
                                                    when {
                                                        item.isCharacter -> cs.onSecondaryContainer
                                                        isMine -> cs.onPrimaryContainer
                                                        else -> cs.primary
                                                    },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (displayTime.isNotBlank()) {
                                                Text(
                                                    text = displayTime,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                        if (item.text.isNotBlank()) {
                                            Text(
                                                text = item.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color =
                                                    when {
                                                        item.isCharacter -> cs.onSecondaryContainer
                                                        isMine -> cs.onPrimaryContainer
                                                        else -> cs.onSurface
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                            if (loadingMore) {
                                item(key = "loading-more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ContainedLoadingIndicator(Modifier.size(36.dp))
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
internal fun ManraCastCommentsPlaceholder() {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(5) { idx ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.fillMaxWidth(0.45f).height(12.dp).defaultPlaceholder())
                        Box(Modifier.size(width = 32.dp, height = 10.dp).defaultPlaceholder())
                    }
                    Box(Modifier.fillMaxWidth(if (idx % 2 == 0) 0.92f else 0.78f).height(13.dp).defaultPlaceholder())
                    if (idx % 2 == 0) {
                        Box(Modifier.fillMaxWidth(0.55f).height(13.dp).defaultPlaceholder())
                    }
                }
            }
        }
    }
}
