@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.search

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.api.TitleMatcher
import com.uwu.animex.data.api.TraceMoe
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.SearchHistory
import com.uwu.animex.data.model.ExploreData
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.ExplorePlaceholder
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.common.UiState
import com.uwu.animex.ui.common.UiStateContent
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.fabBottomInset
import com.uwu.animex.ui.common.groupedItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.isListScrollingUp
import com.uwu.animex.ui.common.show
import com.uwu.animex.ui.navigation.LocalIsTopNavEntry
import com.uwu.animex.ui.viewmodel.ExploreViewModel
import com.uwu.animex.ui.viewmodel.ExploreViewModels
import com.uwu.animex.ui.viewmodel.SearchViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeftUp
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.GalleryCheck
import io.github.wolfeleo2.solaricons.lineduotone.History
import io.github.wolfeleo2.solaricons.lineduotone.MagnifierSlash
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.squircle.squircleSurface

private val ExploreFabClearance = 96.dp

internal fun searchSuggestionItemKey(
    index: Int,
    id: String?,
): String = "s:${id?.takeIf { it.isNotBlank() } ?: "missing"}:$index"

@Composable
fun ExploreScreen(
    onFilter: (kind: String, id: String, title: String) -> Unit = { _, _, _ -> },
    onOpen: (String) -> Unit = {},
    onOpenCategory: () -> Unit = {},
    onOpenStudio: () -> Unit = {},
    onOpenYear: () -> Unit = {},
    onOpenType: () -> Unit = {},
    onOpenExploreChar: () -> Unit = {},
    onOpenCharTalk: (npcId: String, npcName: String, npcImage: String) -> Unit = { _, _, _ -> },
) {
    BrowseCategories(
        onFilter = onFilter,
        onOpen = onOpen,
        onOpenCategory = onOpenCategory,
        onOpenStudio = onOpenStudio,
        onOpenYear = onOpenYear,
        onOpenType = onOpenType,
        onOpenExploreChar = onOpenExploreChar,
        onOpenCharTalk = onOpenCharTalk,
    )
}

private const val SUGGEST_DEBOUNCE_MS = 300L

private const val SUGGEST_MIN_CHARS = 2

@Composable
fun SearchHistoryList(
    typed: String,
    onPick: (String) -> Unit,
    onFill: (String) -> Unit = onPick,
    onOpenSuggestion: (Movie) -> Unit = { onPick(it.title.orEmpty()) },
    onOpenUser: (userId: String, username: String, avatar: String) -> Unit = { _, _, _ -> },
    topContentPadding: Dp = 4.dp,
    searchViewModel: SearchViewModel = viewModel(),
) {
    val all by SearchHistory.items.collectAsStateWithLifecycle()
    val shown =
        remember(all, typed) {
            val t = typed.trim()
            if (t.isEmpty()) all else all.filter { it.contains(t, ignoreCase = true) }
        }

    val suggestionsState by searchViewModel.suggestions.collectAsStateWithLifecycle()
    val userSuggestions by searchViewModel.userSuggestions.collectAsStateWithLifecycle()
    LaunchedEffect(typed) {
        searchViewModel.onQueryChanged(typed, SUGGEST_DEBOUNCE_MS, SUGGEST_MIN_CHARS)
    }
    val suggestions = (suggestionsState as? UiState.Ready)?.value.orEmpty()
    val loading = suggestionsState is UiState.Loading

    if (shown.isEmpty() && suggestions.isEmpty() && userSuggestions.isEmpty()) {
        when {
            loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(32.dp))
                }
            all.isEmpty() && typed.isBlank() ->
                AnimatedEmptyState(
                    icon = SolarIcons.LineDuotone.History.imageVector,
                    title = AppStrings.get(R.string.str_nothing_searched_yet),
                    message = AppStrings.get(R.string.str_your_search_history_will_appear_here),
                )
            else ->
                AnimatedEmptyState(
                    icon = SolarIcons.LineDuotone.MagnifierSlash.imageVector,
                    title = AppStrings.get(R.string.str_no_connection),
                    message = AppStrings.get(R.string.str_try_using_different_keywords),
                )
        }
        return
    }
    val cs = MaterialTheme.colorScheme
    val cardColor = cs.surfaceContainer
    val historyBadgeShape = MaterialShapes.Cookie9Sided.toShape()
    val bottomInset = WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .asPaddingValues()
        .calculateBottomPadding()
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .appScrollEndHaptic(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topContentPadding,
                bottom = bottomInset + 16.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (userSuggestions.isNotEmpty()) {
            item(key = "user-suggest-header") {
                Text(
                    AppStrings.get(R.string.str_search_users_header),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                )
            }
            itemsIndexed(
                userSuggestions,
                key = { index, user -> "user-$index-${user.id}" },
                contentType = { _, _ -> "user-suggestion" },
            ) { index, user ->
                val shape = groupedItemShape(index, userSuggestions.size)
                Surface(
                    shape = shape,
                    color = cardColor,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable(
                                onClick =
                                    hapticClick {
                                        onOpenUser(user.id, user.username, user.avatar.orEmpty())
                                    },
                            ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        UserAvatar(
                            username = user.username,
                            size = 38.dp,
                            pokemon = user.avatar,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "@${user.username}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = user.rank
                                ?.takeIf { it.isNotBlank() }
                                ?.let { "Rank $it" }
                                .orEmpty()
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = SolarIcons.LineDuotone.AltArrowRight.imageVector,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        if (suggestions.isNotEmpty()) {
            item(key = "suggest-header") {
                Text(
                    AppStrings.get(R.string.str_suggestions),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
                )
            }
            itemsIndexed(
                suggestions,
                key = { index, movie -> searchSuggestionItemKey(index, movie.id) },
                contentType = { _, _ -> "suggestion" },
            ) { index, movie ->
                val title = movie.title.orEmpty()
                val meta =
                    listOfNotNull(
                        movie.type?.takeIf { it.isNotBlank() }?.let(AppStrings::animeType),
                        movie.year?.takeIf { it.isNotBlank() },
                    ).joinToString(" • ")
                val shape = pixelSearchGroupShape(index, suggestions.size)
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .hapticClick { onOpenSuggestion(movie) }
                            .clip(shape)
                            .background(cardColor)
                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = Api.absUrl(movie.image_poster),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .size(width = 42.dp, height = 58.dp)
                                .squircleSurface(color = cs.surfaceContainerHighest, cornerRadius = 12.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (meta.isNotEmpty()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = hapticClick { onFill(title) }, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            SolarIcons.LineDuotone.ArrowLeftUp.imageVector,
                            contentDescription = null,
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        if (shown.isNotEmpty()) {
            if (typed.isBlank()) {
                item(key = "history-header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            AppStrings.get(R.string.str_history),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = hapticClick { SearchHistory.clear() },
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(AppStrings.get(R.string.str_clear_all)) }
                    }
                }
            } else if (suggestions.isNotEmpty()) {
                item(key = "history-header-typed") {
                    Text(
                        AppStrings.get(R.string.str_history),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
                    )
                }
            }
            itemsIndexed(shown, key = { _, item -> "h:$item" }, contentType = { _, _ -> "history" }) { index, item ->
                val shape = pixelSearchGroupShape(index, shown.size)
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .hapticClick { onPick(item) }
                            .clip(shape)
                            .background(cardColor)
                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(historyBadgeShape)
                            .background(cs.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.History.imageVector,
                            contentDescription = null,
                            tint = cs.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        item,
                        style = MaterialTheme.typography.bodyLarge,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = hapticClick { SearchHistory.remove(item) },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            SolarIcons.LineDuotone.CloseCircle.imageVector,
                            contentDescription = AppStrings.get(R.string.action_delete),
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun pixelSearchGroupShape(
    index: Int,
    count: Int,
): Shape =
    RoundedCornerShape(
        topStart = if (index == 0) 24.dp else 4.dp,
        topEnd = if (index == 0) 24.dp else 4.dp,
        bottomStart = if (index == count - 1) 24.dp else 4.dp,
        bottomEnd = if (index == count - 1) 24.dp else 4.dp,
    )

@Composable
private fun BrowseCategories(
    onFilter: (kind: String, id: String, title: String) -> Unit,
    onOpen: (String) -> Unit,
    onOpenCategory: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenYear: () -> Unit,
    onOpenType: () -> Unit,
    onOpenExploreChar: () -> Unit,
    onOpenCharTalk: (npcId: String, npcName: String, npcImage: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val fabExpanded = isListScrollingUp(listState)

    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<TraceMoe.Result>?>(null) }
    var resolvingId by remember { mutableStateOf<String?>(null) }
    var cropUri by remember { mutableStateOf<Uri?>(null) }

    val picker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            cropUri = uri
        }

    fun searchCroppedImage(bitmap: Bitmap) {
        scope.launch {
            searching = true
            results = null
            try {
                val jpeg =
                    withContext(Dispatchers.IO) {
                        val maxSide = 1280
                        val largest = maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
                        val scaled =
                            if (largest <= maxSide) {
                                bitmap
                            } else {
                                val ratio = maxSide.toFloat() / largest.toFloat()
                                Bitmap.createScaledBitmap(
                                    bitmap,
                                    (bitmap.width * ratio).toInt().coerceAtLeast(1),
                                    (bitmap.height * ratio).toInt().coerceAtLeast(1),
                                    true,
                                )
                            }
                        try {
                            java.io.ByteArrayOutputStream().use { out ->
                                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                                out.toByteArray()
                            }
                        } finally {
                            if (scaled !== bitmap) scaled.recycle()
                        }
                    }
                val hits = TraceMoe.search(jpeg)
                if (hits.isEmpty()) {
                    snackbar.show(scope, AppStrings.get(R.string.str_no_anime_found_from_that_image))
                } else {
                    results = hits
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbar.show(scope, e.message?.take(120) ?: AppStrings.get(R.string.str_image_search_failed))
            } finally {
                searching = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        val exploreVm: ExploreViewModel = viewModel(factory = ExploreViewModels.exploreFactory())
        val exploreState by exploreVm.state.collectAsStateWithLifecycle()
        val exploreRefreshing by exploreVm.isRefreshing.collectAsStateWithLifecycle()
        ExpressivePullToRefreshBox(
            isRefreshing = exploreRefreshing,
            onRefresh = {
                TypeCardPalette.reshuffle()
                exploreVm.refresh()
            },
            errors = exploreVm.refreshError,
            modifier = Modifier.fillMaxSize(),
        ) {
            UiStateContent(
                state = exploreState,
                onRetry = { exploreVm.refresh() },
                loading = { ExplorePlaceholder() },
                error = {
                    CategoryContent(
                        ExploreData(),
                        listState,
                        onFilter,
                        onOpenCategory,
                        onOpenStudio,
                        onOpenYear,
                        onOpenType,
                        onOpenExploreChar,
                        onOpenCharTalk,
                    )
                },
            ) { data ->
                CategoryContent(
                    data,
                    listState,
                    onFilter,
                    onOpenCategory,
                    onOpenStudio,
                    onOpenYear,
                    onOpenType,
                    onOpenExploreChar,
                    onOpenCharTalk,
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = hapticClick {
                if (!searching) {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            },
            expanded = fabExpanded && !searching,
            shape = RoundedCornerShape(16.dp),
            icon = {
                if (searching) {
                    LoadingIndicator(
                        Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Icon(
                        SolarIcons.LineDuotone.GalleryCheck.imageVector,
                        contentDescription = AppStrings.get(R.string.str_search_by_image),
                    )
                }
            },
            text = {
                Text(
                    if (searching) {
                        AppStrings.get(
                            R.string.str_searching,
                        )
                    } else {
                        AppStrings.get(R.string.str_search_by_image)
                    },
                )
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).padding(bottom = fabBottomInset()),
        )
        ScrollEdgeButtons(
            listState = listState,
            bottomPadding = 84.dp + fabBottomInset(),
        )

        val shown = results
        val isTopEntry = LocalIsTopNavEntry.current
        BackHandler(enabled = isTopEntry && cropUri != null) { cropUri = null }
        BackHandler(enabled = isTopEntry && shown != null) { results = null }
        AnimatedVisibility(
            visible = shown != null,
            enter = AppMotion.fadeEnter(),
            exit = AppMotion.fadeExit(),
        ) {
            if (shown != null) {
                ImageSearchResults(
                    results = shown,
                    resolvingTitle = resolvingId,
                    onPick = { hit ->
                        scope.launch {
                            resolvingId = hit.displayTitle
                            try {
                                val candidateTitles =
                                    listOfNotNull(
                                        hit.anilist?.title?.romaji,
                                        hit.anilist?.title?.english,
                                        hit.anilist?.title?.native,
                                        hit.displayTitle,
                                    ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                                val matched = TitleMatcher.find(candidateTitles)
                                val id =
                                    matched.best?.id
                                        ?: matched.guess?.id
                                        ?: Api.search(hit.displayTitle).firstOrNull()?.id
                                if (id != null) {
                                    results = null
                                    onOpen(id)
                                } else {
                                    snackbar.show(
                                        scope,
                                        AppStrings.get(R.string.fmt_is_not_in_the_catalog_yet, hit.displayTitle),
                                    )
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                snackbar.show(
                                    scope,
                                    e.message?.take(100) ?: AppStrings.get(R.string.str_failed_to_open_in_catalog),
                                )
                            } finally {
                                resolvingId = null
                            }
                        }
                    },
                )
            }
        }

        FloatingBulletinHost(
            hostState = snackbar,
            modifier =
                Modifier.align(Alignment.BottomCenter).padding(bottom = ExploreFabClearance + LocalBottomInset.current),
        )

        cropUri?.let { uri ->
            ImageCropScreen(
                uri = uri,
                onBack = { cropUri = null },
                onCrop = { bitmap ->
                    cropUri = null
                    searchCroppedImage(bitmap)
                },
            )
        }
    }
}
