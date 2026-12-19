@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.manra.ManraApi
import com.uwu.animex.data.manra.ManraCastComment
import com.uwu.animex.data.manra.ManraCastGalleryItem
import com.uwu.animex.data.manra.ManraCastGift
import com.uwu.animex.data.manra.ManraCastPanel
import com.uwu.animex.data.user.UserSession
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.common.stableStatusBarTopPadding
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class CastSheetTab {
    NONE,
    GALLERY,
    COMMENTS,
    GIFTS,
}

@Composable
fun ManraCastScreen(
    castId: String,
    initialNpcId: String = "",
    initialName: String = "",
    initialImage: String = "",
    onBack: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit = { _, _ -> },
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val loggedIn by UserSession.loggedIn.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)

    var panel by remember(castId) { mutableStateOf<ManraCastPanel?>(null) }
    var loading by remember(castId) { mutableStateOf(true) }
    var error by remember(castId) { mutableStateOf<String?>(null) }
    var likeBusy by remember(castId) { mutableStateOf(false) }
    var isShy by remember(castId) { mutableStateOf(false) }
    var speechText by remember(castId) { mutableStateOf("") }
    var activeSheet by remember(castId) { mutableStateOf(CastSheetTab.NONE) }

    fun loadPanel() {
        scope.launch {
            loading = true
            error = null
            runSuspendCatching { ManraApi.castPanel(castId) }
                .onSuccess { fetched ->
                    panel = fetched
                    if (speechText.isBlank()) speechText = fetched.greeting
                }.onFailure { err ->
                    error = err.message ?: "Gagal memuat profil karakter"
                }
            loading = false
        }
    }

    LaunchedEffect(castId, loggedIn) { loadPanel() }

    LaunchedEffect(isShy) {
        if (isShy) {
            delay(2200L)
            isShy = false
        }
    }

    fun toggleLike() {
        val current = panel ?: return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        val npcId = current.npcId.ifBlank { initialNpcId }
        if (npcId.isBlank() || likeBusy) return
        scope.launch {
            likeBusy = true
            runSuspendCatching { ManraApi.toggleCastLike(npcId) }
                .onSuccess { (liked, likes) ->
                    val nextLikes = likes ?: (current.likes + if (liked) 1 else -1).coerceAtLeast(0)
                    panel = current.copy(liked = liked, likes = nextLikes)
                    val reaction = if (liked) current.lineLike else current.lineUnlike
                    if (reaction.isNotBlank()) speechText = reaction
                    if (liked) isShy = true
                }.onFailure { err ->
                    snackbar.show(scope, err.message ?: "Gagal menyukai karakter")
                }
            likeBusy = false
        }
    }

    val statusTop = stableStatusBarTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val displayName = panel?.name?.ifBlank { initialName }.orEmpty().ifBlank { initialName }
    val activePoseUrl =
        when {
            isShy && !panel?.shyPoseUrl.isNullOrBlank() -> panel?.shyPoseUrl
            !panel?.idlePoseUrl.isNullOrBlank() -> panel?.idlePoseUrl
            initialImage.isNotBlank() -> initialImage
            else -> null
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(cs.surfaceContainerHighest, cs.surfaceContainer, cs.background),
                    ),
                ),
    ) {
        when {
            loading && panel == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ContainedLoadingIndicator()
                }
            }
            error != null && panel == null -> {
                ErrorState(message = error!!, onRetry = ::loadPanel)
            }
            else -> {
                if (!activePoseUrl.isNullOrBlank()) {
                    Crossfade(
                        targetState = activePoseUrl,
                        label = "cast-pose",
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .fillMaxHeight(0.72f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = hapticClick { isShy = true },
                                ),
                    ) { poseUrl ->
                        AsyncImage(
                            model = poseUrl,
                            contentDescription = displayName,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Person,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(96.dp),
                        )
                    }
                }

                if (speechText.isNotBlank()) {
                    val bubbleShape = remember { ManraSpeechBubbleShape(showPointer = true) }
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .padding(top = statusTop + 96.dp, start = 20.dp, end = 20.dp),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = bubbleShape,
                            color = cs.surfaceContainer.copy(alpha = 0.94f),
                            border = BorderStroke(1.2.dp, cs.outlineVariant.copy(alpha = 0.7f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 26.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = speechText,
                                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                                    color = cs.onSurface,
                                )
                                if (displayName.isNotBlank()) {
                                    Surface(
                                        modifier = Modifier.align(Alignment.End),
                                        shape = CircleShape,
                                        color = cs.primaryContainer,
                                    ) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom glass action dock
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = bottomInset + 18.dp)
                            .barGlass(
                                glassStyle,
                                backdrop,
                                RoundedCornerShape(28.dp),
                                cs.surfaceContainer,
                                strokeCornerRadius = 28.dp,
                            ).clip(RoundedCornerShape(28.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = hapticClick { activeSheet = CastSheetTab.GALLERY },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Outlined.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.str_manra_cast_gallery))
                    }
                    FilledTonalButton(
                        onClick = hapticClick { activeSheet = CastSheetTab.COMMENTS },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Comment,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.str_manra_comments))
                    }
                    FilledTonalButton(
                        onClick = hapticClick { activeSheet = CastSheetTab.GIFTS },
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Outlined.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.str_manra_cast_gifts))
                    }
                }
            }
        }

        // Top floating glass bar
        val barSize = 48.dp
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 8.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_back),
                onClick = hapticClick(block = onBack),
                backdrop = backdrop,
                size = barSize,
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, tint = cs.onSurface)
            }
            Spacer(Modifier.weight(1f))
            panel?.let { p ->
                Row(
                    modifier =
                        Modifier
                            .height(barSize)
                            .barGlass(
                                glassStyle,
                                backdrop,
                                CircleShape,
                                cs.surfaceContainer,
                                strokeCornerRadius = barSize / 2,
                            ).clip(CircleShape)
                            .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = cs.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Lv.${p.heartLevel}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
                FloatingGlassButton(
                    contentDescription = stringResource(R.string.str_like),
                    onClick = hapticClick { toggleLike() },
                    backdrop = backdrop,
                    size = barSize,
                ) {
                    Icon(
                        imageVector = if (p.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = if (p.liked) cs.error else cs.onSurface,
                    )
                }
            }
        }

        FloatingBulletinHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = statusTop + 66.dp),
        )
    }

    when (activeSheet) {
        CastSheetTab.GALLERY -> {
            ManraCastGallerySheet(
                castId = castId,
                castName = displayName,
                loggedIn = loggedIn,
                onDismiss = {
                    activeSheet = CastSheetTab.NONE
                    panel?.lineGalleryClose?.takeIf { it.isNotBlank() }?.let { speechText = it }
                },
                onNeedLogin = onNeedLogin,
                onNotify = { snackbar.show(scope, it) },
            )
        }
        CastSheetTab.COMMENTS -> {
            ManraCastCommentsSheet(
                castId = castId,
                loggedIn = loggedIn,
                onDismiss = {
                    activeSheet = CastSheetTab.NONE
                    panel?.lineCommentClose?.takeIf { it.isNotBlank() }?.let { speechText = it }
                },
                onNeedLogin = onNeedLogin,
                onOpenUserProfile = onOpenUserProfile,
            )
        }
        CastSheetTab.GIFTS -> {
            ManraCastGiftsSheet(
                castId = castId,
                loggedIn = loggedIn,
                onDismiss = { activeSheet = CastSheetTab.NONE },
                onNeedLogin = onNeedLogin,
                onGiftSent = { newHeart ->
                    isShy = true
                    if (newHeart != null) {
                        panel = panel?.copy(heartLevel = newHeart)
                    }
                    snackbar.show(scope, "Hadiah terkirim!")
                },
                onNotify = { snackbar.show(scope, it) },
            )
        }
        CastSheetTab.NONE -> Unit
    }
}

@Composable
private fun ManraCastGallerySheet(
    castId: String,
    castName: String,
    loggedIn: Boolean,
    onDismiss: () -> Unit,
    onNeedLogin: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sort by remember(castId) { mutableStateOf("newest") }
    var items by remember(castId) { mutableStateOf<List<ManraCastGalleryItem>>(emptyList()) }
    var page by remember(castId) { mutableIntStateOf(1) }
    var hasMore by remember(castId) { mutableStateOf(false) }
    var loading by remember(castId) { mutableStateOf(true) }
    var uploading by remember(castId) { mutableStateOf(false) }
    var previewUrl by remember { mutableStateOf<String?>(null) }

    fun load(
        reset: Boolean,
        targetSort: String = sort,
    ) {
        scope.launch {
            if (reset) loading = true
            val nextPage = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.castGallery(castId, page = nextPage, sort = targetSort) }
                .onSuccess { res ->
                    if (reset) {
                        items = res.items
                        page = 1
                    } else {
                        val seen = items.mapTo(HashSet()) { it.id }
                        items = items + res.items.filter { seen.add(it.id) }
                        page = nextPage
                    }
                    hasMore = res.hasMore
                }.onFailure { err ->
                    onNotify(err.message ?: "Gagal memuat galeri")
                }
            loading = false
        }
    }

    LaunchedEffect(castId, sort) { load(reset = true, targetSort = sort) }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                uploading = true
                val bytes =
                    withContext(Dispatchers.IO) {
                        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                    }
                if (bytes == null || bytes.isEmpty()) {
                    onNotify("Gambar tidak dapat dibaca.")
                    uploading = false
                    return@launch
                }
                runSuspendCatching {
                    ManraApi.uploadCastGallery(
                        castId = castId,
                        fileName = "fanart_${System.currentTimeMillis()}.jpg",
                        bytes = bytes,
                    )
                }.onSuccess {
                    onNotify("Fan art berhasil diunggah!")
                    load(reset = true)
                }.onFailure { err ->
                    onNotify(err.message ?: "Gagal mengunggah gambar")
                }
                uploading = false
            }
        }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 380.dp, max = 600.dp)
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.str_manra_cast_gallery),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                FilledTonalButton(
                    enabled = !uploading,
                    onClick =
                        hapticClick {
                            if (!loggedIn) {
                                onNeedLogin()
                            } else {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    if (uploading) {
                        AppLoadingIndicator(Modifier.size(16.dp))
                    } else {
                        Icon(
                            Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.str_manra_upload))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sort == "newest",
                    onClick = hapticClick { sort = "newest" },
                    label = { Text(stringResource(R.string.str_manra_sort_newest)) },
                )
                FilterChip(
                    selected = sort == "top",
                    onClick = hapticClick { sort = "top" },
                    label = { Text(stringResource(R.string.str_manra_sort_top)) },
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.Collections,
                                title = stringResource(R.string.str_manra_gallery_empty),
                                message =
                                    stringResource(
                                        R.string.fmt_manra_gallery_upload_hint,
                                        castName.ifBlank { "karakter ini" },
                                    ),
                            )
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(items, key = { it.id }) { item ->
                                Column(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(cs.surfaceContainer)
                                            .clickable { previewUrl = item.imageUrl },
                                ) {
                                    AsyncImage(
                                        model = item.thumbUrl,
                                        contentDescription = item.uploaderName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(0.82f),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = item.uploaderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(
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
                                                                scope.launch {
                                                                    runSuspendCatching {
                                                                        ManraApi.toggleCastGalleryUp(item.id)
                                                                    }.onSuccess { (upped, pts) ->
                                                                        items =
                                                                            items.map { cur ->
                                                                                if (cur.id != item.id) {
                                                                                    cur
                                                                                } else {
                                                                                    cur.copy(
                                                                                        upped = upped,
                                                                                        pointCount =
                                                                                            pts ?: (
                                                                                                cur.pointCount +
                                                                                                    if (upped) 1 else -1
                                                                                            ).coerceAtLeast(0),
                                                                                    )
                                                                                }
                                                                            }
                                                                    }
                                                                }
                                                            },
                                                    ).padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Icon(
                                                imageVector =
                                                    if (item.upped) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                                contentDescription = null,
                                                tint = if (item.upped) cs.primary else cs.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = item.pointCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurface,
                                            )
                                        }
                                    }
                                }
                            }
                            if (hasMore) {
                                item {
                                    TextButton(onClick = { load(reset = false) }) {
                                        Text(stringResource(R.string.str_load_more))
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
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.92f))
                        .clickable { previewUrl = null },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                )
                IconButton(
                    onClick = { previewUrl = null },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ManraCastCommentsSheet(
    castId: String,
    loggedIn: Boolean,
    onDismiss: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenUserProfile: (userId: String, username: String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val draftState = rememberTextFieldState()

    var items by remember(castId) { mutableStateOf<List<ManraCastComment>>(emptyList()) }
    var page by remember(castId) { mutableIntStateOf(1) }
    var hasMore by remember(castId) { mutableStateOf(false) }
    var loading by remember(castId) { mutableStateOf(true) }
    var sending by remember(castId) { mutableStateOf(false) }

    fun load(reset: Boolean) {
        scope.launch {
            if (reset) loading = true
            val target = if (reset) 1 else page + 1
            runSuspendCatching { ManraApi.castComments(castId, page = target) }
                .onSuccess { res ->
                    if (reset) {
                        items = res.items
                        page = 1
                    } else {
                        val seen = items.mapTo(HashSet()) { it.id }
                        items = items + res.items.filter { seen.add(it.id) }
                        page = target
                    }
                    hasMore = res.hasMore
                }
            loading = false
        }
    }

    LaunchedEffect(castId) { load(reset = true) }

    fun send() {
        val text = draftState.text.toString().trim()
        if (text.isEmpty() || sending) return
        if (!loggedIn) {
            onNeedLogin()
            return
        }
        scope.launch {
            sending = true
            runSuspendCatching { ManraApi.sendCastComment(castId, text) }
                .onSuccess {
                    draftState.clearText()
                    load(reset = true)
                }
            sending = false
        }
    }

    val imeBottom = WindowInsets.ime.union(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 360.dp, max = 560.dp)
                    .padding(bottom = imeBottom),
        ) {
            Text(
                text = stringResource(R.string.str_manra_comments),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }
                    items.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = Icons.AutoMirrored.Outlined.Comment,
                                title = stringResource(R.string.str_manra_comments_empty),
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(items, key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color =
                                        if (item.isCharacter) {
                                            cs.primaryContainer.copy(alpha = 0.6f)
                                        } else {
                                            cs.surfaceContainer
                                        },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = item.senderName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (item.isCharacter) cs.primary else cs.onSurface,
                                                modifier =
                                                    if (!item.isCharacter && item.senderUserId.isNotBlank()) {
                                                        Modifier.clickable {
                                                            onOpenUserProfile(item.senderUserId, item.senderName)
                                                        }
                                                    } else {
                                                        Modifier
                                                    },
                                            )
                                            if (item.time.isNotBlank()) {
                                                Text(
                                                    text = item.time,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurface,
                                        )
                                    }
                                }
                            }
                            if (hasMore) {
                                item(key = "more") {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        TextButton(onClick = { load(reset = false) }) {
                                            Text(stringResource(R.string.str_load_more))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = cs.surfaceContainerHigh,
                ) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        BasicTextField(
                            state = draftState,
                            enabled = !sending,
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 3),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                            cursorBrush = SolidColor(cs.primary),
                            modifier = Modifier.fillMaxWidth(),
                            decorator = { inner ->
                                if (draftState.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.str_manra_write_comment),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                }
                IconButton(
                    enabled = !sending && draftState.text.isNotBlank(),
                    onClick = hapticClick { send() },
                ) {
                    if (sending) {
                        AppLoadingIndicator(Modifier.size(22.dp))
                    } else {
                        Icon(
                            Icons.AutoMirrored.Outlined.Send,
                            contentDescription = stringResource(R.string.str_send),
                            tint =
                                if (draftState.text.isNotBlank()) {
                                    cs.primary
                                } else {
                                    cs.onSurface.copy(alpha = 0.38f)
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManraCastGiftsSheet(
    castId: String,
    loggedIn: Boolean,
    onDismiss: () -> Unit,
    onNeedLogin: () -> Unit,
    onGiftSent: (Int?) -> Unit,
    onNotify: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var gifts by remember(castId) { mutableStateOf<List<ManraCastGift>>(emptyList()) }
    var loading by remember(castId) { mutableStateOf(true) }
    var sendingId by remember(castId) { mutableStateOf<String?>(null) }

    LaunchedEffect(castId) {
        loading = true
        runSuspendCatching { ManraApi.castGifts(castId) }
            .onSuccess { gifts = it }
            .onFailure { onNotify(it.message ?: "Gagal memuat daftar hadiah") }
        loading = false
    }

    AppModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 520.dp)
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.str_manra_cast_gifts),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }
                    gifts.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            AnimatedEmptyState(
                                icon = Icons.Outlined.CardGiftcard,
                                title = stringResource(R.string.str_manra_gifts_empty),
                            )
                        }
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(bottom = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(gifts, key = { it.id }) { gift ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = cs.surfaceContainer,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (!gift.iconUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = gift.iconUrl,
                                                contentDescription = gift.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(56.dp),
                                            )
                                        } else {
                                            Icon(
                                                Icons.Outlined.CardGiftcard,
                                                contentDescription = null,
                                                tint = cs.primary,
                                                modifier = Modifier.size(44.dp),
                                            )
                                        }
                                        Text(
                                            text = gift.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val priceText =
                                            when {
                                                gift.gemPrice > 0 -> "${gift.gemPrice} Gem"
                                                gift.coinPrice > 0 -> "${gift.coinPrice} Coin"
                                                else -> "+${gift.affectionPoint} ❤️"
                                            }
                                        Text(
                                            text = "+${gift.affectionPoint} ❤️ • $priceText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                        Button(
                                            enabled = sendingId == null,
                                            onClick =
                                                hapticClick {
                                                    if (!loggedIn) {
                                                        onNeedLogin()
                                                        return@hapticClick
                                                    }
                                                    scope.launch {
                                                        sendingId = gift.id
                                                        runSuspendCatching {
                                                            ManraApi.sendCastGift(castId, gift.id)
                                                        }.onSuccess { heartLv ->
                                                            onGiftSent(heartLv)
                                                        }.onFailure { err ->
                                                            onNotify(err.message ?: "Gagal mengirim hadiah")
                                                        }
                                                        sendingId = null
                                                    }
                                                },
                                            modifier = Modifier.fillMaxWidth().height(36.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                        ) {
                                            if (sendingId == gift.id) {
                                                AppLoadingIndicator(Modifier.size(16.dp))
                                            } else {
                                                Text(
                                                    text = stringResource(R.string.str_send),
                                                    style = MaterialTheme.typography.labelMedium,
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
}
