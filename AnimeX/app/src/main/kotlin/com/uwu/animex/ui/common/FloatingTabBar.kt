package com.uwu.animex.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastFirstOrNull
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.BarEffect
import com.uwu.animex.data.local.NavigationBarStyle
import com.uwu.animex.ui.liquid.LiquidFloatingTabBar
import com.uwu.animex.ui.theme.GlassStyle
import com.uwu.animex.ui.theme.barGlass
import com.uwu.animex.ui.theme.blurEffect
import com.uwu.animex.ui.theme.bottomScrim
import com.uwu.animex.ui.theme.isProgressiveBlurActive
import com.uwu.animex.ui.theme.progressiveBlurEffect
import com.uwu.animex.ui.theme.resolveGlassStyle
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

val FloatingTabBarHeight = 64.dp

val FloatingTabBarMargin = 12.dp

val MaterialNavBarHeight = 80.dp

@Composable
fun floatingTabBarSpace(): Dp {
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    val barHeight =
        if (appearance.navigationBarStyle == NavigationBarStyle.MATERIAL) {
            MaterialNavBarHeight
        } else {
            FloatingTabBarMargin + FloatingTabBarHeight
        }
    return stableNavBarBottomPadding() + barHeight
}

@Composable
fun FloatingTabBarFade(
    modifier: Modifier = Modifier,
    extra: Dp = 24.dp,
    backdrop: LayerBackdrop? = null,
) {
    val bg = MaterialTheme.colorScheme.background
    val total = floatingTabBarSpace() + extra
    val brush = remember(bg) { bottomScrim(bg) }
    val useProgressiveBlur = isProgressiveBlurActive(backdrop)
    Box(
        modifier
            .fillMaxWidth()
            .height(total)
            .then(
                if (useProgressiveBlur) {
                    Modifier.progressiveBlurEffect(backdrop, ProgressiveBlur.Bottom)
                } else {
                    Modifier.background(brush)
                },
            ),
    )
}

@Composable
fun <T> BoxScope.FloatingTabBarOverlay(
    items: List<T>,
    selectedIndex: () -> Int,
    onSelected: (index: Int) -> Unit,
    backdrop: LayerBackdrop?,
    label: (T) -> String,
    icon: @Composable (item: T, index: Int) -> Unit,
    fadeExtra: Dp = 24.dp,
    trailing: (@Composable () -> Unit)? = null,
) {
    val appearance by Appearance.settings.collectAsStateWithLifecycle()
    if (appearance.navigationBarStyle == NavigationBarStyle.MATERIAL) {
        val current = selectedIndex()
        NavigationBar(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .blurEffect(
                        backdrop = backdrop,
                        blendColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
            containerColor =
                if (backdrop != null) {
                    Color.Transparent
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
        ) {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = current == index,
                    onClick = hapticClick { onSelected(index) },
                    icon = { icon(item, index) },
                    label = {
                        Text(
                            text = label(item),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
        return
    }
    FloatingTabBarFade(Modifier.align(Alignment.BottomCenter), extra = fadeExtra, backdrop = backdrop)
    val glassStyle = resolveGlassStyle(backdrop, appearance.barEffect)
    val barModifier = Modifier
    val tabMinWidth = if (trailing != null) 60.dp else 76.dp
    val labelContent: @Composable (T, Int) -> Unit = { item, _ ->
        Text(
            text = label(item),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
    Row(
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = FloatingTabBarMargin)
                .navigationBarsPadding(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glassStyle == GlassStyle.Liquid && backdrop != null) {
            LiquidFloatingTabBar(
                items = items,
                selectedIndex = selectedIndex,
                onSelected = onSelected,
                backdrop = backdrop,
                modifier = barModifier,
                tabMinWidth = tabMinWidth,
                iconContent = icon,
                labelContent = labelContent,
            )
        } else {
            FloatingTabBar(
                items = items,
                selectedIndex = selectedIndex,
                onSelected = onSelected,
                backdrop = backdrop,
                modifier = barModifier,
                tabMinWidth = tabMinWidth,
                iconContent = icon,
                labelContent = labelContent,
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun <T> FloatingTabBar(
    items: List<T>,
    selectedIndex: () -> Int,
    onSelected: (index: Int) -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    activeContentColor: Color = indicatorColor,
    tabMinWidth: Dp = 76.dp,
    iconContent: @Composable (item: T, index: Int) -> Unit,
    labelContent: @Composable (item: T, index: Int) -> Unit,
) {
    val pillShape = CircleShape
    val glassStyle = resolveGlassStyle(backdrop, BarEffect.BLUR)
    val density = LocalDensity.current
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val scope = rememberCoroutineScope()
    val tabsCount = items.size

    var tabWidthPx by remember { mutableFloatStateOf(0f) }
    var totalWidthPx by remember { mutableFloatStateOf(0f) }
    var isPressed by remember { mutableStateOf(false) }

    val pillPressScale by animateFloatAsState(
        targetValue = if (isPressed) 1.019f else 1f,
        animationSpec = tween(AppMotion.AOIGRAM_TAB_SCALE_MS, easing = AppMotion.EaseOutQuint),
        label = "floatingTabBarPressScale",
    )

    val offsetAnimation = remember { Animatable(0f) }
    val rubberBandPx = with(density) { 4.dp.toPx() }
    val panelOffset by remember(rubberBandPx) {
        derivedStateOf {
            if (totalWidthPx == 0f) {
                0f
            } else {
                val fraction = (offsetAnimation.value / totalWidthPx).coerceIn(-1f, 1f)
                rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }

    var currentIndex by remember { mutableIntStateOf(selectedIndex().coerceIn(0, (tabsCount - 1).coerceAtLeast(0))) }
    val selectedIndexUpdated by rememberUpdatedState(selectedIndex)
    val onSelectedUpdated by rememberUpdatedState(onSelected)
    val performHaptic = rememberHapticAction()

    val valueAnimation = remember { Animatable(currentIndex.toFloat()) }
    val valueSpec = remember {
        spring<Float>(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 550f,
            visibilityThreshold = 0.001f,
        )
    }
    val settleSpec = remember { spring<Float>(Spring.DampingRatioLowBouncy, 360f, 0.5f) }

    fun indexAt(positionX: Float): Int {
        if (tabWidthPx == 0f) return currentIndex
        val horizontalPaddingPx = with(density) { 4.dp.toPx() }
        val logicalX = if (isLtr) positionX else totalWidthPx - positionX
        return ((logicalX - horizontalPaddingPx) / tabWidthPx).toInt().coerceIn(0, tabsCount - 1)
    }

    fun settleOffset() {
        scope.launch { offsetAnimation.animateTo(0f, settleSpec) }
    }

    LaunchedEffect(Unit) {
        snapshotFlow { selectedIndexUpdated() }.collectLatest { index ->
            val safe = index.coerceIn(0, (tabsCount - 1).coerceAtLeast(0))
            if (currentIndex != safe) {
                currentIndex = safe
                valueAnimation.animateTo(safe.toFloat(), valueSpec)
            }
        }
    }

    fun activateTab(index: Int) {
        if (currentIndex != index) {
            performHaptic()
            currentIndex = index
            onSelectedUpdated(index)
        }
        scope.launch { valueAnimation.animateTo(index.toFloat(), valueSpec) }
    }

    val dragModifier =
        Modifier.pointerInput(tabsCount, isLtr) {
            inspectDragGestures(
                consume = true,
                onDragStart = { down ->
                    isPressed = true
                    scope.launch { valueAnimation.animateTo(indexAt(down.position.x).toFloat(), valueSpec) }
                },
                onDragEnd = {
                    isPressed = false
                    val target = valueAnimation.targetValue.roundToInt().coerceIn(0, tabsCount - 1)
                    if (currentIndex != target) {
                        performHaptic()
                        currentIndex = target
                        onSelectedUpdated(target)
                    }
                    scope.launch { valueAnimation.animateTo(target.toFloat(), valueSpec) }
                    settleOffset()
                },
                onDragCancel = {
                    isPressed = false
                    scope.launch { valueAnimation.animateTo(currentIndex.toFloat(), valueSpec) }
                    settleOffset()
                },
            ) { change, dragAmount ->
                val inside = change.position.x in 0f..totalWidthPx && change.previousPosition.x in 0f..totalWidthPx
                if (inside && tabWidthPx > 0f && dragAmount.x != 0f) {
                    val next =
                        (valueAnimation.targetValue + dragAmount.x / tabWidthPx * if (isLtr) 1f else -1f)
                            .coerceIn(0f, (tabsCount - 1).toFloat())
                    scope.launch { valueAnimation.animateTo(next, valueSpec) }
                    scope.launch { offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x) }
                }
            }
        }

    val tabsContent: @Composable RowScope.(Color) -> Unit = { color ->
        CompositionLocalProvider(LocalContentColor provides color) {
            items.forEachIndexed { index, item ->
                val isSelected = index == currentIndex
                val tabScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.04f else 1f,
                    animationSpec = tween(320, easing = AppMotion.EaseOutQuint),
                    label = "floatingTabItemScale",
                )
                Column(
                    modifier =
                        Modifier
                            .defaultMinSize(minWidth = tabMinWidth)
                            .semantics(mergeDescendants = true) {
                                selected = isSelected
                                role = Role.Tab
                                onClick {
                                    activateTab(index)
                                    true
                                }
                            }.fillMaxHeight()
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = tabScale
                                scaleY = tabScale
                            },
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    iconContent(item, index)
                    labelContent(item, index)
                }
            }
        }
    }

    Box(
        modifier =
            modifier
                .width(IntrinsicSize.Min)
                .systemGestureExclusion()
                .graphicsLayer {
                    scaleX = pillPressScale
                    scaleY = pillPressScale
                },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier
                .onGloballyPositioned { coords ->
                    totalWidthPx = coords.size.width.toFloat()
                    val contentWidthPx = totalWidthPx - with(density) { 8.dp.toPx() }
                    tabWidthPx = (contentWidthPx / tabsCount).coerceAtLeast(0f)
                }.graphicsLayer { translationX = panelOffset }
                .barGlass(glassStyle, backdrop, pillShape, containerColor)
                .then(dragModifier)
                .height(FloatingTabBarHeight)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabsContent(contentColor)
        }

        if (tabWidthPx > 0f) {
            val tabWidthDp = with(density) { tabWidthPx.toDp() }
            Box(
                modifier =
                    Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            val progressOffset = valueAnimation.value * tabWidthPx
                            translationX = if (isLtr) progressOffset + panelOffset else -progressOffset + panelOffset
                        }.clip(pillShape)
                        .background(indicatorColor.copy(alpha = 0.15f), pillShape)
                        .height(FloatingTabBarHeight - 8.dp)
                        .width(tabWidthDp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    Modifier
                        .clearAndSetSemantics {}
                        .wrapContentWidth(align = Alignment.Start, unbounded = true)
                        .requiredWidth(with(density) { (totalWidthPx - 8.dp.toPx()).toDp() })
                        .height(FloatingTabBarHeight - 8.dp)
                        .graphicsLayer {
                            val progressOffset = valueAnimation.value * tabWidthPx
                            translationX = if (isLtr) -progressOffset else progressOffset
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabsContent(activeContentColor)
                }
            }
        }
    }
}

internal suspend fun PointerInputScope.inspectDragGestures(
    consume: Boolean = false,
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: (change: PointerInputChange) -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) {
    awaitEachGesture {
        val initialDown = awaitFirstDown(false, PointerEventPass.Initial)
        val down = awaitFirstDown(false)
        if (consume) down.consume()

        onDragStart(down)
        onDrag(initialDown, Offset.Zero)
        val upEvent =
            drag(
                pointerId = initialDown.id,
                onDrag = { change ->
                    val delta = change.positionChange()
                    if (consume) change.consume()
                    onDrag(change, delta)
                },
            )
        if (upEvent == null) {
            onDragCancel()
        } else {
            if (consume) upEvent.consume()
            onDragEnd(upEvent)
        }
    }
}

private suspend inline fun AwaitPointerEventScope.drag(
    pointerId: PointerId,
    onDrag: (PointerInputChange) -> Unit,
): PointerInputChange? {
    val isPointerUp = currentEvent.changes.fastFirstOrNull { it.id == pointerId }?.pressed != true
    if (isPointerUp) return null
    var pointer = pointerId
    while (true) {
        val change = awaitDragOrUp(pointer) ?: return null
        if (change.isConsumed) return null
        if (change.changedToUpIgnoreConsumed()) return change
        onDrag(change)
        pointer = change.id
    }
}

private suspend inline fun AwaitPointerEventScope.awaitDragOrUp(pointerId: PointerId): PointerInputChange? {
    var pointer = pointerId
    while (true) {
        val event = awaitPointerEvent()
        val dragEvent = event.changes.fastFirstOrNull { it.id == pointer } ?: return null
        if (dragEvent.changedToUpIgnoreConsumed()) {
            val otherDown = event.changes.fastFirstOrNull { it.pressed }
            if (otherDown == null) {
                return dragEvent
            } else {
                pointer = otherDown.id
            }
        } else {
            val hasDragged = dragEvent.previousPosition != dragEvent.position
            if (hasDragged) return dragEvent
        }
    }
}
