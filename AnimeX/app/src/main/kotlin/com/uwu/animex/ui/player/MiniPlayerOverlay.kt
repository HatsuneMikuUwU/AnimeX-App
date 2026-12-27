@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.ui.common.AppLoadingIndicator
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.theme.glassStroke
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.PanelBottom
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.Restart
import io.github.wolfeleo2.solaricons.lineduotone.Rows2
import io.github.wolfeleo2.solaricons.lineduotone.SkipNext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
internal fun MiniPlayerOverlay(
    miniFloating: Boolean,
    miniAlpha: Float,
    miniGlassActive: Boolean,
    containerCorner: Dp,
    animeSub: String,
    epBadge: String,
    miniPos: Long,
    miniBuffered: Long,
    miniDur: Long,
    miniBuffering: Boolean,
    miniEnded: Boolean,
    miniPlayWhenReady: Boolean,
    showNext: Boolean,
    miniTonalBtnContainer: Color,
    collapseDistPx: Float,
    screenWPx: Float,
    floatWPx: Float,
    marginPx: Float,
    minFloatY: Float,
    maxFloatY: Float,
    expandAnim: Animatable<Float, AnimationVector1D>,
    floatXAnim: Animatable<Float, AnimationVector1D>,
    floatYAnim: Animatable<Float, AnimationVector1D>,
    dismissDragX: () -> Float,
    dismissDragY: () -> Float,
    onDismissDragXChange: (Float) -> Unit,
    onDismissDragYChange: (Float) -> Unit,
    animScope: CoroutineScope,
    onExpand: (() -> Unit)?,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val progressFrac = if (miniDur > 0L) (miniPos.toFloat() / miniDur).coerceIn(0f, 1f) else 0f
    val bufferedFrac = if (miniDur > 0L) (miniBuffered.toFloat() / miniDur).coerceIn(0f, 1f) else 0f

    if (!miniFloating) {
        DockedMiniPlayerOverlay(
            miniAlpha = miniAlpha,
            animeSub = animeSub,
            epBadge = epBadge,
            progressFrac = progressFrac,
            bufferedFrac = bufferedFrac,
            miniBuffering = miniBuffering,
            miniEnded = miniEnded,
            miniPlayWhenReady = miniPlayWhenReady,
            showNext = showNext,
            miniTonalBtnContainer = miniTonalBtnContainer,
            collapseDistPx = collapseDistPx,
            expandAnim = expandAnim,
            dismissDragX = dismissDragX,
            dismissDragY = dismissDragY,
            onDismissDragXChange = onDismissDragXChange,
            onDismissDragYChange = onDismissDragYChange,
            animScope = animScope,
            onExpand = onExpand,
            onTogglePlayback = onTogglePlayback,
            onNext = onNext,
            onClose = onClose,
        )
    } else {
        FloatingMiniPlayerOverlay(
            miniAlpha = miniAlpha,
            animeSub = animeSub,
            epBadge = epBadge,
            progressFrac = progressFrac,
            bufferedFrac = bufferedFrac,
            miniBuffering = miniBuffering,
            miniEnded = miniEnded,
            miniPlayWhenReady = miniPlayWhenReady,
            showNext = showNext,
            miniTonalBtnContainer = miniTonalBtnContainer,
            screenWPx = screenWPx,
            floatWPx = floatWPx,
            marginPx = marginPx,
            minFloatY = minFloatY,
            maxFloatY = maxFloatY,
            floatXAnim = floatXAnim,
            floatYAnim = floatYAnim,
            animScope = animScope,
            onExpand = onExpand,
            onTogglePlayback = onTogglePlayback,
            onNext = onNext,
            onClose = onClose,
        )
    }

    if (!miniGlassActive) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = miniAlpha }
                .glassStroke(cornerRadius = containerCorner),
        )
    }
}

@Composable
private fun DockedMiniPlayerOverlay(
    miniAlpha: Float,
    animeSub: String,
    epBadge: String,
    progressFrac: Float,
    bufferedFrac: Float,
    miniBuffering: Boolean,
    miniEnded: Boolean,
    miniPlayWhenReady: Boolean,
    showNext: Boolean,
    miniTonalBtnContainer: Color,
    collapseDistPx: Float,
    expandAnim: Animatable<Float, AnimationVector1D>,
    dismissDragX: () -> Float,
    dismissDragY: () -> Float,
    onDismissDragXChange: (Float) -> Unit,
    onDismissDragYChange: (Float) -> Unit,
    animScope: CoroutineScope,
    onExpand: (() -> Unit)?,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val dismissYThreshold = with(density) { 52.dp.toPx() }
    val dismissXThreshold = with(density) { 96.dp.toPx() }
    val expandYThreshold = with(density) { 64.dp.toPx() }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = miniAlpha }
            .pointerInput(collapseDistPx) {
                var mode = 0
                var accX = 0f
                var accY = 0f
                detectDragGestures(
                    onDragStart = {
                        mode = 0
                        accX = 0f
                        accY = 0f
                    },
                    onDragEnd = {
                        when (mode) {
                            1 -> {
                                if (-accY > expandYThreshold || expandAnim.value > 0.25f) {
                                    onExpand?.invoke()
                                    animScope.launch {
                                        expandAnim.animateTo(
                                            1f,
                                            spring(
                                                dampingRatio = 0.88f,
                                                stiffness = Spring.StiffnessMediumLow,
                                            ),
                                        )
                                    }
                                } else {
                                    animScope.launch { expandAnim.animateTo(0f) }
                                }
                            }
                            2 -> {
                                val shouldDismiss = dismissDragY() > dismissYThreshold
                                onDismissDragYChange(0f)
                                if (shouldDismiss) onClose()
                            }
                            3 -> {
                                val shouldDismiss = abs(dismissDragX()) > dismissXThreshold
                                onDismissDragXChange(0f)
                                if (shouldDismiss) onClose()
                            }
                        }
                        mode = 0
                    },
                    onDragCancel = {
                        onDismissDragXChange(0f)
                        onDismissDragYChange(0f)
                        if (mode == 1) animScope.launch { expandAnim.animateTo(0f) }
                        mode = 0
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        accX += amount.x
                        accY += amount.y
                        if (mode == 0 && (abs(accX) > 12f || abs(accY) > 12f)) {
                            mode =
                                if (abs(accX) > abs(accY)) {
                                    3
                                } else if (accY < 0f) {
                                    1
                                } else {
                                    2
                                }
                        }
                        when (mode) {
                            1 -> {
                                val f = (-accY / collapseDistPx).coerceIn(0f, 1f)
                                animScope.launch { expandAnim.snapTo(f) }
                            }
                            2 -> onDismissDragYChange(accY.coerceAtLeast(0f))
                            3 -> onDismissDragXChange(accX)
                        }
                    },
                )
            }.clickable(onClick = hapticClick { onExpand?.invoke() }),
    ) {
        MiniPlayerVideoProgressOverlay(
            width = DockedMiniVideoWidth,
            height = DockedMiniVideoHeight,
            progressFrac = progressFrac,
            bufferedFrac = bufferedFrac,
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(
                    start = MiniPlayerVideoInset + DockedMiniVideoWidth + 10.dp,
                    end = 10.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            MiniPlayerTitleRow(
                animeSub = animeSub,
                epBadge = epBadge,
            epBadge = epBadge,
            )
            MiniPlayerControlRow(
                modeIcon = SolarIcons.LineDuotone.PanelBottom.imageVector,
                modeIconSize = 16.dp,
                sideButtonSize = 30.dp,
                playButtonWidth = 44.dp,
                playButtonHeight = 30.dp,
                playIconSize = 16.dp,
                nextIconSize = 14.dp,
                closeContentDescription = null,
                miniBuffering = miniBuffering,
                miniEnded = miniEnded,
                miniPlayWhenReady = miniPlayWhenReady,
                showNext = showNext,
                miniTonalBtnContainer = miniTonalBtnContainer,
                onSwitchMode = { PlayerPrefs.setMiniPlayerFloating(true) },
                onTogglePlayback = onTogglePlayback,
                onNext = onNext,
                onClose = onClose,
            )
        }
    }
}

@Composable
private fun FloatingMiniPlayerOverlay(
    miniAlpha: Float,
    animeSub: String,
    epBadge: String,
    progressFrac: Float,
    bufferedFrac: Float,
    miniBuffering: Boolean,
    miniEnded: Boolean,
    miniPlayWhenReady: Boolean,
    showNext: Boolean,
    miniTonalBtnContainer: Color,
    screenWPx: Float,
    floatWPx: Float,
    marginPx: Float,
    minFloatY: Float,
    maxFloatY: Float,
    floatXAnim: Animatable<Float, AnimationVector1D>,
    floatYAnim: Animatable<Float, AnimationVector1D>,
    animScope: CoroutineScope,
    onExpand: (() -> Unit)?,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = miniAlpha }
            .pointerInput(screenWPx, minFloatY, maxFloatY) {
                fun settleAndPersistFloatPosition() {
                    val rightX = (screenWPx - floatWPx - marginPx).coerceAtLeast(marginPx)
                    val snapRight = floatXAnim.value + floatWPx / 2f >= screenWPx / 2f
                    val snapX = if (snapRight) rightX else marginPx
                    val ySpan = (maxFloatY - minFloatY).coerceAtLeast(1f)
                    val yFrac = ((floatYAnim.value - minFloatY) / ySpan).coerceIn(0f, 1f)
                    PlayerPrefs.setMiniPlayerFloatPosition(
                        snapRight = snapRight,
                        yFraction = yFrac,
                    )
                    animScope.launch {
                        floatXAnim.animateTo(
                            snapX,
                            spring(
                                dampingRatio = 0.8f,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                }
                detectDragGestures(
                    onDragEnd = { settleAndPersistFloatPosition() },
                    onDragCancel = { settleAndPersistFloatPosition() },
                ) { change, amount ->
                    change.consume()
                    val rightX = (screenWPx - floatWPx - marginPx).coerceAtLeast(marginPx)
                    val nextX = (floatXAnim.value + amount.x).coerceIn(marginPx, rightX)
                    val nextY = (floatYAnim.value + amount.y).coerceIn(minFloatY, maxFloatY)
                    animScope.launch {
                        floatXAnim.snapTo(nextX)
                        floatYAnim.snapTo(nextY)
                    }
                }
            },
    ) {
        MiniPlayerVideoProgressOverlay(
            width = FloatingMiniVideoWidth,
            height = FloatingMiniVideoHeight,
            progressFrac = progressFrac,
            bufferedFrac = bufferedFrac,
            onClick = { onExpand?.invoke() },
        )

        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(FloatingMiniBarHeight)
                .padding(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            MiniPlayerTitleRow(
                animeSub = animeSub,
                epBadge = epBadge,
            epBadge = epBadge,
                modifier = Modifier.clickable(onClick = hapticClick { onExpand?.invoke() }),
            )
            MiniPlayerControlRow(
                modeIcon = SolarIcons.LineDuotone.Rows2.imageVector,
                modeIconSize = 16.dp,
                sideButtonSize = 32.dp,
                playButtonWidth = 48.dp,
                playButtonHeight = 34.dp,
                playIconSize = 17.dp,
                nextIconSize = 14.dp,
                closeContentDescription = AppStrings.get(R.string.str_close),
                miniBuffering = miniBuffering,
                miniEnded = miniEnded,
                miniPlayWhenReady = miniPlayWhenReady,
                showNext = showNext,
                miniTonalBtnContainer = miniTonalBtnContainer,
                onSwitchMode = { PlayerPrefs.setMiniPlayerFloating(false) },
                onTogglePlayback = onTogglePlayback,
                onNext = onNext,
                onClose = onClose,
            )
        }
    }
}

@Composable
private fun MiniPlayerVideoProgressOverlay(
    width: Dp,
    height: Dp,
    progressFrac: Float,
    bufferedFrac: Float,
    onClick: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier
            .offset(MiniPlayerVideoInset, MiniPlayerVideoInset)
            .size(width, height)
            .clip(RoundedCornerShape(MiniPlayerVideoCorner))
            .then(if (onClick != null) Modifier.clickable(onClick = hapticClick { onClick() }) else Modifier),
    ) {
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.28f)),
        ) {
            if (bufferedFrac > 0f) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(bufferedFrac)
                        .background(Color.White.copy(alpha = 0.5f)),
                )
            }
            if (progressFrac > 0f) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressFrac)
                        .background(cs.primary),
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerTitleRow(
    animeSub: String,
    epBadge: String,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            animeSub,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = CircleShape,
            color = cs.primaryContainer.copy(alpha = 0.8f),
        ) {
            Text(
                epBadge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun MiniPlayerControlRow(
    modeIcon: ImageVector,
    modeIconSize: Dp,
    sideButtonSize: Dp,
    playButtonWidth: Dp,
    playButtonHeight: Dp,
    playIconSize: Dp,
    nextIconSize: Dp,
    closeContentDescription: String?,
    miniBuffering: Boolean,
    miniEnded: Boolean,
    miniPlayWhenReady: Boolean,
    showNext: Boolean,
    miniTonalBtnContainer: Color,
    onSwitchMode: () -> Unit,
    onTogglePlayback: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tonalColors =
        IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = miniTonalBtnContainer,
            contentColor = cs.onSurface,
        )

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        FilledTonalIconButton(
            onClick = hapticClick { onSwitchMode() },
            modifier = Modifier.size(sideButtonSize),
            shapes = IconButtonDefaults.shapes(),
            colors = tonalColors,
        ) {
            Icon(modeIcon, contentDescription = null, modifier = Modifier.size(modeIconSize))
        }

        FilledIconButton(
            onClick = hapticClick { onTogglePlayback() },
            modifier = Modifier.size(width = playButtonWidth, height = playButtonHeight),
            shapes = IconButtonDefaults.shapes(),
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = cs.primaryContainer,
                    contentColor = cs.onPrimaryContainer,
                ),
        ) {
            if (miniBuffering) {
                AppLoadingIndicator(Modifier.size(16.dp))
            } else {
                Icon(
                    when {
                        miniEnded -> SolarIcons.LineDuotone.Restart.imageVector
                        miniPlayWhenReady -> SolarIcons.LineDuotone.Pause.imageVector
                        else -> SolarIcons.LineDuotone.Play.imageVector
                    },
                    contentDescription = null,
                    modifier = Modifier.size(playIconSize),
                )
            }
        }

        if (showNext) {
            FilledTonalIconButton(
                onClick = hapticClick { onNext() },
                modifier = Modifier.size(sideButtonSize),
                shapes = IconButtonDefaults.shapes(),
                colors = tonalColors,
            ) {
                Icon(
                    SolarIcons.LineDuotone.SkipNext.imageVector,
                    contentDescription = null,
                    modifier = Modifier.size(nextIconSize),
                )
            }
        }

        FilledTonalIconButton(
            onClick = hapticClick { onClose() },
            modifier = Modifier.size(sideButtonSize),
            shapes = IconButtonDefaults.shapes(),
            colors = tonalColors,
        ) {
            Icon(
                SolarIcons.LineDuotone.CloseCircle.imageVector,
                contentDescription = closeContentDescription,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
