package com.uwu.animex.ui.common

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eygraber.compose.placeholder.PlaceholderHighlight
import com.eygraber.compose.placeholder.material3.fade
import com.eygraber.compose.placeholder.material3.placeholder
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.HomeSection
import com.uwu.animex.data.local.HomeSectionPrefs

fun Modifier.defaultPlaceholder(visible: Boolean = true): Modifier =
    composed {
        this.placeholder(
            visible = visible,
            color = MaterialTheme.colorScheme.outline,
            highlight = PlaceholderHighlight.fade(),
        )
    }

@Composable
private fun Ph(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    Box(modifier.clip(shape).defaultPlaceholder())
}

@Composable
private fun PhLine(
    modifier: Modifier = Modifier,
    fraction: Float = 1f,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    Text(
        "Placeholder",
        modifier.fillMaxWidth(fraction).defaultPlaceholder().clearAndSetSemantics {
        },
        style = style,
        maxLines = 1,
    )
}

@Composable
private fun MetaLinesPlaceholder(
    modifier: Modifier = Modifier,
    fractions: List<Float> = listOf(0.7f, 0.5f, 0.6f),
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fractions.forEach { f ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ph(Modifier.size(20.dp), CircleShape)
                Spacer(Modifier.width(8.dp))
                PhLine(fraction = f, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun PosterCardPlaceholder(modifier: Modifier = Modifier) {
    val hideStats = rememberHideStats()
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Ph(Modifier.fillMaxWidth().aspectRatio(2f / 3f), RoundedCornerShape(12.dp))
        Spacer(Modifier.height(4.dp))
        PhLine(fraction = 0.55f, style = MaterialTheme.typography.labelSmall)
        PhLine(style = MaterialTheme.typography.bodySmall)
        PhLine(fraction = 0.72f, style = MaterialTheme.typography.bodySmall)
        if (!hideStats) {
            PhLine(fraction = 0.48f, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun NewTitleCardPlaceholder(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ph(Modifier.size(70.dp * scale, 99.dp * scale), RoundedCornerShape(14.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PhLine(fraction = 0.3f, style = MaterialTheme.typography.labelSmall)
            PhLine(style = MaterialTheme.typography.titleSmall)
            PhLine(fraction = 0.6f, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun EpisodeRowPlaceholder(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Ph(Modifier.size(126.dp, 72.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(
            Modifier.weight(1f).heightIn(min = 72.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            PhLine(style = MaterialTheme.typography.titleSmall)
            PhLine(fraction = 0.5f, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun DiscussionRowPlaceholder(
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Ph(Modifier.size(36.dp), CircleShape)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(
                Modifier
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PhLine(fraction = 0.4f, style = MaterialTheme.typography.labelLarge)
                PhLine(style = MaterialTheme.typography.bodyMedium)
                PhLine(fraction = 0.6f, style = MaterialTheme.typography.bodyMedium)
            }
            PhLine(Modifier.padding(start = 6.dp), fraction = 0.3f, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun DiscussionListPlaceholder() {
    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp + LocalTopInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        listOf(0.7f, 0.5f, 0.8f, 0.6f, 0.45f, 0.75f, 0.55f).forEach { fraction ->
            DiscussionRowPlaceholder(fraction)
        }
    }
}

@Composable
fun GridPlaceholder(
    topPadding: Dp = contentTopPadding(),
    bottomPadding: Dp = 16.dp,
    asList: Boolean = false,
) {
    val scale = rememberHomeCardScale()
    LazyVerticalGrid(
        columns = if (asList) GridCells.Adaptive(300.dp) else GridCells.Adaptive(100.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding =
            PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topPadding,
                bottom = bottomPadding + LocalBottomInset.current,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        if (asList) {
            items(10) { NewTitleCardPlaceholder(Modifier.fillMaxWidth(), scale = scale) }
        } else {
            items(18) { PosterCardPlaceholder(Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun SectionHeaderPlaceholder(topPadding: Dp = 18.dp) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = topPadding, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ph(Modifier.size(44.dp), CircleShape)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            Ph(Modifier.fillMaxWidth(0.4f).height(24.dp), RoundedCornerShape(8.dp))
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Ph(Modifier.size(40.dp), CircleShape)
        }
    }
}

@Composable
private fun PosterRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(5) { PosterCardPlaceholder(Modifier.width(105.dp * scale)) }
    }
}

@Composable
private fun ContinueCardPlaceholder(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ph(Modifier.size(126.dp * scale, 72.dp * scale), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PhLine(style = MaterialTheme.typography.titleSmall)
            PhLine(fraction = 0.5f, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ContinueRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(2) { ContinueCardPlaceholder(Modifier.width(280.dp * scale), scale = scale) }
    }
}

@Composable
fun HotCardPlaceholder(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
    ) {
        Ph(Modifier.fillMaxWidth().height(150.dp * scale), RoundedCornerShape(16.dp))
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ph(Modifier.size(70.dp * scale, 99.dp * scale), RoundedCornerShape(16.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PhLine(fraction = 0.5f, style = MaterialTheme.typography.labelMedium)
                PhLine(style = MaterialTheme.typography.bodyMedium)
                PhLine(fraction = 0.7f, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PopularCardPlaceholder(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(3) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
                    Ph(Modifier.size(22.dp), RoundedCornerShape(6.dp))
                }
                Spacer(Modifier.width(6.dp))
                Ph(Modifier.size(54.dp * scale, 76.dp * scale), RoundedCornerShape(12.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PhLine(fraction = 0.45f, style = MaterialTheme.typography.labelSmall)
                    PhLine(fraction = 0.88f, style = MaterialTheme.typography.bodyMedium)
                    PhLine(fraction = 0.55f, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun PopularRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        items(2) { PopularCardPlaceholder(Modifier.width(308.dp * scale), scale = scale) }
    }
}

@Composable
fun WaitingCardPlaceholder(
    modifier: Modifier = Modifier,
    scale: Float = 1f,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
    ) {
        Ph(Modifier.fillMaxWidth().height(118.dp * scale), RoundedCornerShape(16.dp))
        Column(
            Modifier.padding(horizontal = 4.dp).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PhLine(fraction = 0.3f, style = MaterialTheme.typography.labelSmall)
            PhLine(fraction = 0.7f, style = MaterialTheme.typography.bodyMedium)
            PhLine(style = MaterialTheme.typography.bodySmall)
            PhLine(fraction = 0.6f, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun CuplixCardPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(8.dp),
    ) {
        Ph(Modifier.fillMaxWidth().aspectRatio(CUPLIX_POSTER_RATIO), RoundedCornerShape(16.dp))
        Column(
            Modifier.padding(start = 3.dp, top = 8.dp, bottom = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PhLine(fraction = 0.8f, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun CuplixRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        userScrollEnabled = false,
    ) {
        items(3) { CuplixCardPlaceholder(Modifier.width(154.dp * scale)) }
    }
}

@Composable
private fun HotRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(2) { HotCardPlaceholder(Modifier.width(280.dp * scale), scale = scale) }
    }
}

@Composable
private fun HeroBannerPlaceholder() {
    if (isLandscape()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
        ) {
            items(3) { Ph(Modifier.width(420.dp).aspectRatio(1.5f), RoundedCornerShape(32.dp)) }
        }
    } else {
        Ph(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1.5f), RoundedCornerShape(32.dp))
    }
}

@Composable
private fun NewTitleRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(2) {
            Column(Modifier.width(280.dp * scale), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(2) { NewTitleCardPlaceholder(Modifier.fillMaxWidth(), scale = scale) }
            }
        }
    }
}

@Composable
private fun WaitingRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(2) { WaitingCardPlaceholder(Modifier.width(280.dp * scale), scale = scale) }
    }
}

@Composable
internal fun NewsHomeCardPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .cardBackground(),
    ) {
        Ph(Modifier.fillMaxWidth().aspectRatio(16f / 9f), RoundedCornerShape(0.dp))
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PhLine(fraction = 0.92f, style = MaterialTheme.typography.titleSmall)
            PhLine(fraction = 0.65f, style = MaterialTheme.typography.titleSmall)
            PhLine(fraction = 0.35f, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun NewsRowPlaceholder(scale: Float = 1f) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(2) { NewsHomeCardPlaceholder(Modifier.width(264.dp * scale)) }
    }
}

@Composable
fun HomePlaceholder() {
    val layout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    val scale = rememberHomeCardScale()
    Column(Modifier.fillMaxSize().clipToBounds().padding(top = 16.dp + LocalTopInset.current)) {
        HeroBannerPlaceholder()
        layout.order.filter(layout::isVisible).forEach { section ->
            when (section) {
                HomeSection.Cuplix -> {
                    SectionHeaderPlaceholder()
                    CuplixRowPlaceholder(scale)
                }
                HomeSection.Manra -> if (animeinAccountEnabled) {
                    SectionHeaderPlaceholder()
                    PosterRowPlaceholder(scale)
                }
                HomeSection.ContinueWatching -> {
                    SectionHeaderPlaceholder()
                    ContinueRowPlaceholder(scale)
                }
                HomeSection.NewEpisodes -> {
                    SectionHeaderPlaceholder()
                    PosterRowPlaceholder(scale)
                }
                HomeSection.Hot -> {
                    SectionHeaderPlaceholder()
                    HotRowPlaceholder(scale)
                }
                HomeSection.Popular -> {
                    SectionHeaderPlaceholder()
                    PopularRowPlaceholder(scale)
                }
                HomeSection.NewTitles -> {
                    SectionHeaderPlaceholder()
                    NewTitleRowPlaceholder(scale)
                }
                HomeSection.Today -> {
                    SectionHeaderPlaceholder()
                    PosterRowPlaceholder(scale)
                }
                HomeSection.Waiting -> {
                    SectionHeaderPlaceholder()
                    WaitingRowPlaceholder(scale)
                }
                HomeSection.News -> {
                    SectionHeaderPlaceholder()
                    NewsRowPlaceholder(scale)
                }
            }
        }
    }
}

@Composable
private fun BannerPlaceholder(
    modifier: Modifier = Modifier,
    height: Dp = 92.dp,
) {
    Ph(modifier.fillMaxWidth().height(height), RoundedCornerShape(26.dp))
}

@Composable
fun ExplorePlaceholder() {
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().clipToBounds().padding(top = 12.dp + LocalTopInset.current)) {
        @Composable
        fun banners() {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(3) { BannerPlaceholder() }
            }
        }

        @Composable
        fun pills() {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false,
            ) {
                items(4) { Ph(Modifier.size(150.dp, 68.dp), RoundedCornerShape(28.dp)) }
            }
        }

        SectionHeaderPlaceholder(topPadding = 4.dp)
        banners()
        SectionHeaderPlaceholder()
        pills()
        SectionHeaderPlaceholder()
        banners()
        SectionHeaderPlaceholder()
        pills()
        if (animeinAccountEnabled) {
            SectionHeaderPlaceholder()
            banners()
        }
    }
}

@Composable
fun ExploreListPlaceholder(
    cardHeight: Dp = 92.dp,
    itemSpacing: Dp = 8.dp,
    grouped: Boolean = false,
) {
    val count = 10
    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp + LocalTopInset.current),
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        repeat(count) { index ->
            if (grouped) {
                Ph(
                    modifier = Modifier.fillMaxWidth().height(cardHeight),
                    shape = groupedItemShape(index, count),
                )
            } else {
                BannerPlaceholder(height = cardHeight)
            }
        }
    }
}

@Composable
fun CharacterListPlaceholder() {
    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(horizontal = 12.dp)
            .padding(top = 6.dp + LocalTopInset.current),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(10) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Ph(Modifier.size(64.dp), RoundedCornerShape(10.dp))
                Column(
                    Modifier.weight(1f).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PhLine(fraction = 0.7f, style = MaterialTheme.typography.bodyLarge)
                    PhLine(fraction = 0.38f, style = MaterialTheme.typography.bodySmall)
                    PhLine(fraction = 0.55f, style = MaterialTheme.typography.bodySmall)
                }
                Ph(Modifier.size(48.dp), CircleShape)
            }
        }
    }
}

@Composable
private fun DetailEntryRowPlaceholder(
    twoColumns: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Ph(Modifier.weight(1f).height(72.dp), RoundedCornerShape(24.dp))
        if (twoColumns) {
            Ph(Modifier.weight(1f).height(72.dp), RoundedCornerShape(24.dp))
        }
    }
}

@Composable
private fun DetailLandscapePlaceholder(cuplixEnabled: Boolean) {
    Row(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(top = LocalTopInset.current, bottom = LocalBottomInset.current)
            .padding(16.dp),
    ) {
        Ph(Modifier.width(170.dp).aspectRatio(2f / 3f), RoundedCornerShape(18.dp))
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f).clipToBounds().verticalScroll(rememberScrollState(), enabled = false)) {
            PhLine(fraction = 0.7f, style = MaterialTheme.typography.headlineSmall)
            MetaLinesPlaceholder(Modifier.padding(top = 8.dp))
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clipToBounds(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(72, 88, 64, 80).forEach { w -> Ph(Modifier.size(w.dp, 32.dp), CircleShape) }
            }
            Ph(Modifier.padding(top = 16.dp).width(220.dp).height(56.dp), CircleShape)
            Row(
                Modifier.padding(top = 16.dp).fillMaxWidth().clipToBounds(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(112, 120, 140, 160).forEach { w -> Ph(Modifier.size(w.dp, 72.dp), RoundedCornerShape(20.dp)) }
            }
            DetailEntryRowPlaceholder(twoColumns = true, modifier = Modifier.padding(top = 8.dp))
            DetailEntryRowPlaceholder(twoColumns = cuplixEnabled, modifier = Modifier.padding(top = 8.dp))

            val tile = RoundedCornerShape(24.dp)
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Ph(Modifier.fillMaxWidth().height(140.dp), tile)
                Ph(Modifier.fillMaxWidth().height(180.dp), tile)
            }
        }
    }
}

@Composable
fun DetailPlaceholder() {
    val homeLayout by HomeSectionPrefs.layout.collectAsStateWithLifecycle()
    val cuplixEnabled = homeLayout.isVisible(HomeSection.Cuplix)
    if (isLandscape()) {
        DetailLandscapePlaceholder(cuplixEnabled)
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .verticalScroll(rememberScrollState(), enabled = false)
            .padding(top = 8.dp + LocalTopInset.current, bottom = 8.dp + LocalBottomInset.current),
    ) {
        Ph(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).fillMaxWidth().aspectRatio(16f / 9f),
            RoundedCornerShape(28.dp),
        )
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ph(Modifier.size(120.dp, 180.dp), RoundedCornerShape(18.dp))
            Column(Modifier.weight(1f)) {
                PhLine(style = MaterialTheme.typography.headlineSmall)
                MetaLinesPlaceholder(Modifier.padding(top = 8.dp))
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clipToBounds(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(72, 88, 64).forEach { w ->
                Ph(Modifier.size(w.dp, 32.dp), CircleShape)
            }
        }
        Ph(Modifier.padding(16.dp).fillMaxWidth().height(56.dp), CircleShape)
        Row(
            Modifier.padding(horizontal = 16.dp).padding(top = 4.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) { Ph(Modifier.weight(1f).height(72.dp), RoundedCornerShape(20.dp)) }
        }
        DetailEntryRowPlaceholder(
            twoColumns = true,
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
        )
        DetailEntryRowPlaceholder(
            twoColumns = cuplixEnabled,
            modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
        )

        val tile = RoundedCornerShape(24.dp)
        Column(
            Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Ph(Modifier.fillMaxWidth().height(140.dp), tile)
            Ph(Modifier.fillMaxWidth().height(180.dp), tile)
        }
    }
}

@Composable
fun ManraDetailPlaceholder() {
    Column(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .verticalScroll(rememberScrollState(), enabled = false)
            .padding(top = 8.dp + LocalTopInset.current, bottom = 8.dp + LocalBottomInset.current),
    ) {
        Ph(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).fillMaxWidth().aspectRatio(16f / 9f),
            RoundedCornerShape(28.dp),
        )
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Ph(Modifier.size(120.dp, 180.dp), RoundedCornerShape(18.dp))
            Column(Modifier.weight(1f)) {
                PhLine(style = MaterialTheme.typography.headlineSmall)
                MetaLinesPlaceholder(Modifier.padding(top = 8.dp))
            }
        }
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().clipToBounds(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(72, 88, 64).forEach { w ->
                Ph(Modifier.size(w.dp, 32.dp), CircleShape)
            }
        }
        Ph(Modifier.padding(16.dp).fillMaxWidth().height(56.dp), CircleShape)
        Row(
            Modifier.padding(horizontal = 16.dp).padding(top = 4.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(3) { Ph(Modifier.weight(1f).height(72.dp), RoundedCornerShape(20.dp)) }
        }
        Ph(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().height(160.dp),
            RoundedCornerShape(24.dp),
        )
    }
}
