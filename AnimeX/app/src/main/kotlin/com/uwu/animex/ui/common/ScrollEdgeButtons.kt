package com.uwu.animex.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowDown
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowUp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop

private const val RESTING_HIDE_DELAY_MS = 3_000L

@Composable
fun BoxScope.ScrollEdgeButtons(
    listState: LazyListState,
    backdrop: LayerBackdrop? = null,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") firstVisibleItemThreshold: Int = 3,
    @Suppress("UNUSED_PARAMETER") bottomPadding: Dp = 16.dp,
    endPadding: Dp = 12.dp,
) {
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf(false) }
    val inMiddle by remember(listState) {
        derivedStateOf { listState.canScrollBackward && listState.canScrollForward }
    }

    LaunchedEffect(listState) {
        var prev = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { current ->
                if (current != prev) {
                    active = true
                    prev = current
                }
            }
    }

    LaunchedEffect(active, inMiddle, listState.isScrollInProgress) {
        if (!inMiddle) {
            active = false
        } else if (active && !listState.isScrollInProgress) {
            delay(RESTING_HIDE_DELAY_MS)
            active = false
        }
    }

    ScrollEdgeControls(
        visible = active && inMiddle,
        backdrop = backdrop,
        modifier = modifier,
        endPadding = endPadding,
        onScrollTop = {
            active = false
            scope.launch { listState.animateScrollToItem(0) }
        },
        onScrollBottom = {
            active = false
            scope.launch {
                val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                listState.animateScrollToItem(lastIndex)
            }
        },
    )
}

@Composable
fun BoxScope.ScrollEdgeButtons(
    gridState: LazyGridState,
    backdrop: LayerBackdrop? = null,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") firstVisibleItemThreshold: Int = 4,
    @Suppress("UNUSED_PARAMETER") bottomPadding: Dp = 16.dp,
    endPadding: Dp = 12.dp,
) {
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf(false) }
    val inMiddle by remember(gridState) {
        derivedStateOf { gridState.canScrollBackward && gridState.canScrollForward }
    }

    LaunchedEffect(gridState) {
        var prev = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { current ->
                if (current != prev) {
                    active = true
                    prev = current
                }
            }
    }

    LaunchedEffect(active, inMiddle, gridState.isScrollInProgress) {
        if (!inMiddle) {
            active = false
        } else if (active && !gridState.isScrollInProgress) {
            delay(RESTING_HIDE_DELAY_MS)
            active = false
        }
    }

    ScrollEdgeControls(
        visible = active && inMiddle,
        backdrop = backdrop,
        modifier = modifier,
        endPadding = endPadding,
        onScrollTop = {
            active = false
            scope.launch { gridState.animateScrollToItem(0) }
        },
        onScrollBottom = {
            active = false
            scope.launch {
                val lastIndex = (gridState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                gridState.animateScrollToItem(lastIndex)
            }
        },
    )
}

@Composable
fun BoxScope.ScrollEdgeButtons(
    scrollState: ScrollState,
    backdrop: LayerBackdrop? = null,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") scrollThresholdPx: Int = 360,
    @Suppress("UNUSED_PARAMETER") bottomPadding: Dp = 16.dp,
    endPadding: Dp = 12.dp,
) {
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf(false) }
    val inMiddle by remember(scrollState) {
        derivedStateOf { scrollState.canScrollBackward && scrollState.canScrollForward }
    }

    LaunchedEffect(scrollState) {
        var prev = scrollState.value
        snapshotFlow { scrollState.value }
            .distinctUntilChanged()
            .collect { current ->
                if (current != prev) {
                    active = true
                    prev = current
                }
            }
    }

    LaunchedEffect(active, inMiddle, scrollState.isScrollInProgress) {
        if (!inMiddle) {
            active = false
        } else if (active && !scrollState.isScrollInProgress) {
            delay(RESTING_HIDE_DELAY_MS)
            active = false
        }
    }

    ScrollEdgeControls(
        visible = active && inMiddle,
        backdrop = backdrop,
        modifier = modifier,
        endPadding = endPadding,
        onScrollTop = {
            active = false
            scope.launch { scrollState.animateScrollTo(0) }
        },
        onScrollBottom = {
            active = false
            scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
        },
    )
}

@Composable
private fun BoxScope.ScrollEdgeControls(
    visible: Boolean,
    backdrop: LayerBackdrop?,
    modifier: Modifier,
    endPadding: Dp,
    onScrollTop: () -> Unit,
    onScrollBottom: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally { it / 2 } + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + slideOutHorizontally { it / 2 } + scaleOut(targetScale = 0.85f),
        modifier = modifier
            .align(Alignment.CenterEnd)
            .padding(end = endPadding),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_scroll_to_top),
                backdrop = backdrop,
                size = 44.dp,
                onClick = hapticClick(block = onScrollTop),
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.AltArrowUp.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            FloatingGlassButton(
                contentDescription = stringResource(R.string.str_scroll_to_bottom),
                backdrop = backdrop,
                size = 44.dp,
                onClick = hapticClick(block = onScrollBottom),
            ) {
                Icon(
                    imageVector = SolarIcons.LineDuotone.AltArrowDown.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
