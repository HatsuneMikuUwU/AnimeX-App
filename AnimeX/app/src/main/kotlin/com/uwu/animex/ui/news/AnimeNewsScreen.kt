@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.uwu.animex.ui.news

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeNewsArticle
import com.uwu.animex.data.api.AnimeNewsSource
import com.uwu.animex.data.api.Translator
import com.uwu.animex.data.local.AppLanguagePrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.AppDropdownMenu
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.ErrorState
import com.uwu.animex.ui.common.ExpressivePullToRefreshBox
import com.uwu.animex.ui.common.FloatingGlassMenuItem
import com.uwu.animex.ui.common.FloatingGlassButton
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.animateItemExpressive
import com.uwu.animex.ui.common.appScrollEndHaptic
import com.uwu.animex.ui.common.contentTopPadding
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import com.uwu.animex.ui.viewmodel.AnimeNewsViewModel
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.DocumentText
import io.github.wolfeleo2.solaricons.lineduotone.Filter
import io.github.wolfeleo2.solaricons.lineduotone.Share
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import kotlinx.coroutines.delay

@Composable
fun AnimeNewsHomeRow(
    articles: List<AnimeNewsArticle>,
    onOpenArticle: (AnimeNewsArticle) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth().appScrollEndHaptic(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(articles.take(10), key = { it.id }, contentType = { "news-home-card" }) { article ->
            NewsHomeCard(
                article = article,
                onClick = { onOpenArticle(article) },
            )
        }
    }
}

@Composable
private fun NewsHomeCard(
    article: AnimeNewsArticle,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val displayTitle = rememberNewsText(article.title)
    val relTime = remember(article.publishedAtMs) { formatNewsRelativeTime(article.publishedAtMs) }

    Surface(
        shape = shape,
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .width(264.dp)
                .clip(shape)
                .clickable(onClick = hapticClick(block = onClick)),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(
                            Brush.linearGradient(
                                listOf(cs.primaryContainer.copy(alpha = 0.55f), cs.surfaceContainerHighest),
                            ),
                        ),
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent),
                                ),
                            ),
                    )
                } else {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.DocumentText.imageVector,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.Center).size(32.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.58f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                ) {
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.ClockCircle.imageVector,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = relTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun AnimeNewsScreen(
    onBack: () -> Unit,
    viewModel: AnimeNewsViewModel = viewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val backdrop = rememberBlurBackdrop()
    val listState = rememberLazyListState()
    var activeArticle by remember { mutableStateOf<AnimeNewsArticle?>(null) }
    var filterMenuOpen by remember { mutableStateOf(false) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 4 && ui.hasMore && !ui.loading && !ui.loadingMore
        }
    }
    LaunchedEffect(shouldLoadMore, ui.selectedSourceId) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Scaffold(
        containerColor = screenContainerColor(),
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        text = stringResource(R.string.str_anime_news),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingButton = {
                    val cs = MaterialTheme.colorScheme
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
                                tint = if (ui.selectedSourceId != null) cs.primary else cs.onSurface,
                            )
                        }
                        AppDropdownMenu(
                            expanded = filterMenuOpen,
                            onDismissRequest = { filterMenuOpen = false },
                        ) {
                            FloatingGlassMenuItem(
                                text = { Text(stringResource(R.string.str_news_all_sources)) },
                                trailingIcon =
                                    if (ui.selectedSourceId == null) {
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
                                    viewModel.selectSource(null)
                                },
                            )
                            AnimeNewsSource.entries.forEach { source ->
                                val selected = ui.selectedSourceId == source.id
                                FloatingGlassMenuItem(
                                    text = { Text(source.label) },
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
                                        viewModel.selectSource(source.id)
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { pad ->
        BlurContentBox(pad, backdrop) {
            ExpressivePullToRefreshBox(
                isRefreshing = ui.refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    ui.loading && ui.items.isEmpty() -> {
                        AnimeNewsPlaceholder()
                    }
                    ui.error != null && ui.items.isEmpty() -> {
                        ErrorState(
                            message = ui.error ?: stringResource(R.string.str_news_load_failed),
                            onRetry = viewModel::refresh,
                        )
                    }
                    else -> {
                        val articles = ui.filtered
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().appScrollEndHaptic(),
                            contentPadding =
                                PaddingValues(
                                    top = contentTopPadding(),
                                    bottom = 20.dp + LocalBottomInset.current,
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (articles.isEmpty()) {
                                item(key = "empty") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().padding(
                                            vertical = 48.dp,
                                            horizontal = 24.dp,
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AnimatedEmptyState(
                                            icon = SolarIcons.LineDuotone.DocumentText.imageVector,
                                            title = stringResource(R.string.str_news_empty_title),
                                            message = stringResource(R.string.str_news_empty_subtitle),
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = articles,
                                    key = { _, item -> item.id },
                                    contentType = { idx, _ -> if (idx == 0) "news-hero" else "news-row" },
                                ) { idx, article ->
                                    Box(animateItemExpressive().padding(horizontal = 16.dp)) {
                                        if (idx == 0) {
                                            NewsHeroCard(
                                                article = article,
                                                onClick = { activeArticle = article },
                                            )
                                        } else {
                                            NewsListCard(
                                                article = article,
                                                onClick = { activeArticle = article },
                                            )
                                        }
                                    }
                                }
                                if (ui.loadingMore) {
                                    items(
                                        count = 3,
                                        key = { "load-more-placeholder-$it" },
                                        contentType = { "news-row-placeholder" },
                                    ) {
                                        NewsListCardPlaceholder(Modifier.padding(horizontal = 16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    activeArticle?.let { article ->
        AnimeNewsDetailSheet(
            article = article,
            onDismiss = { activeArticle = null },
        )
    }
}

@Composable
private fun NewsHeroCard(
    article: AnimeNewsArticle,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    val displayTitle = rememberNewsText(article.title)
    val displaySummary = rememberNewsText(article.summary, debounceMs = 300L)
    val relTime = remember(article.publishedAtMs) { formatNewsRelativeTime(article.publishedAtMs) }

    Surface(
        shape = shape,
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = hapticClick(block = onClick)),
    ) {
        Column {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(
                            Brush.linearGradient(
                                listOf(cs.primaryContainer.copy(alpha = 0.6f), cs.surfaceContainerHighest),
                            ),
                        ),
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.DocumentText.imageVector,
                        contentDescription = null,
                        tint = cs.onPrimaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.Center).size(42.dp),
                    )
                }
                FlowRow(
                    modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                    ) {
                        Text(
                            text = article.sourceName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    if (article.category.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = cs.primaryContainer.copy(alpha = 0.92f),
                        ) {
                            Text(
                                text = article.category,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (displaySummary.isNotBlank()) {
                    Text(
                        text = displaySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.ClockCircle.imageVector,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = relTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsListCard(
    article: AnimeNewsArticle,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    val displayTitle = rememberNewsText(article.title)
    val relTime = remember(article.publishedAtMs) { formatNewsRelativeTime(article.publishedAtMs) }

    Surface(
        shape = shape,
        color = cs.surfaceContainer,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = hapticClick(block = onClick)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.surfaceContainerHighest,
                    ) {
                        Text(
                            text = article.sourceName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = relTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!article.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .size(width = 96.dp, height = 74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.surfaceContainerHighest),
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .size(width = 76.dp, height = 74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.DocumentText.imageVector,
                        contentDescription = null,
                        tint = cs.primary.copy(alpha = 0.75f),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AnimeNewsDetailSheet(
    article: AnimeNewsArticle,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val displayTitle = rememberNewsText(article.title, debounceMs = 0L)
    val displaySummary = rememberNewsText(article.summary, debounceMs = 100L)
    val relTime = remember(article.publishedAtMs) { formatNewsRelativeTime(article.publishedAtMs) }

    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!article.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(cs.surfaceContainerHighest),
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = cs.primaryContainer,
                ) {
                    Text(
                        text = article.sourceName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (article.category.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = cs.surfaceContainerHighest,
                    ) {
                        Text(
                            text = article.category,
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.ClockCircle.imageVector,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = relTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
            )

            if (displaySummary.isNotBlank()) {
                val formattedSummary =
                    remember(displaySummary) {
                        val t = displaySummary.trim()
                        val last = t.lastOrNull()
                        val ended =
                            last == '.' || last == '!' || last == '?' || last == '…' || last == '"' || last == '”'
                        if (ended) t else "${t.trimEnd(',', ';', ':', '-', ' ')}..."
                    }
                Text(
                    text = formattedSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick =
                        hapticClick {
                            val _ = runCatching {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(article.url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.SquareShareLine.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.str_news_read_full),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FilledTonalButton(
                    onClick =
                        hapticClick {
                            val shareText = "$displayTitle\n${article.url}"
                            val shareIntent =
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                            val _ = runCatching {
                                ctx.startActivity(
                                    Intent
                                        .createChooser(shareIntent, AppStrings.get(R.string.str_share))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.Share.imageVector,
                        contentDescription = stringResource(R.string.str_share),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimeNewsPlaceholder() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(top = contentTopPadding(), start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(24.dp))
                .defaultPlaceholder(),
        )
        repeat(4) {
            NewsListCardPlaceholder()
        }
    }
}

@Composable
private fun NewsListCardPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(98.dp)
            .clip(RoundedCornerShape(22.dp))
            .defaultPlaceholder(),
    )
}

@Composable
private fun rememberNewsText(
    raw: String,
    debounceMs: Long = 200L,
): String {
    val autoTranslate by AppLanguagePrefs.autoTranslate.collectAsStateWithLifecycle()
    val normalized = raw.trim()
    if (normalized.isEmpty()) return normalized
    var translated by remember(normalized) { mutableStateOf(Translator.cached(normalized)) }

    LaunchedEffect(autoTranslate, normalized) {
        if (!autoTranslate || translated != null) return@LaunchedEffect
        val cached = Translator.cached(normalized)
        if (cached != null) {
            translated = cached
            return@LaunchedEffect
        }
        if (debounceMs > 0L) delay(debounceMs)
        val result = Translator.toIndonesian(normalized, skipRecentlyFailed = true)
        if (result != null) translated = result
    }

    return if (autoTranslate) translated ?: normalized else normalized
}

internal fun formatNewsRelativeTime(publishedAtMs: Long): String {
    if (publishedAtMs <= 0L) return AppStrings.get(R.string.str_news_just_now)
    val diffSec = ((System.currentTimeMillis() - publishedAtMs) / 1_000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> AppStrings.get(R.string.str_news_just_now)
        diffSec < 3_600L -> {
            val mins = (diffSec / 60L).toInt()
            val unit = AppStrings.get(if (mins == 1) R.string.str_time_minute_one else R.string.str_time_minute_other)
            AppStrings.get(R.string.fmt_ago, mins.toString(), unit)
        }
        diffSec < 86_400L -> {
            val hours = (diffSec / 3_600L).toInt()
            val unit = AppStrings.get(if (hours == 1) R.string.str_time_hour_one else R.string.str_time_hour_other)
            AppStrings.get(R.string.fmt_ago, hours.toString(), unit)
        }
        diffSec < 7L * 86_400L -> {
            val days = (diffSec / 86_400L).toInt()
            val unit = AppStrings.get(if (days == 1) R.string.str_time_day_one else R.string.str_time_day_other)
            AppStrings.get(R.string.fmt_ago, days.toString(), unit)
        }
        diffSec < 30L * 86_400L -> {
            val weeks = (diffSec / (7L * 86_400L)).toInt()
            val unit = AppStrings.get(if (weeks == 1) R.string.str_time_week_one else R.string.str_time_week_other)
            AppStrings.get(R.string.fmt_ago, weeks.toString(), unit)
        }
        else -> {
            val months = (diffSec / (30L * 86_400L)).toInt().coerceAtLeast(1)
            val unit = AppStrings.get(if (months == 1) R.string.str_time_month_one else R.string.str_time_month_other)
            AppStrings.get(R.string.fmt_ago, months.toString(), unit)
        }
    }
}
