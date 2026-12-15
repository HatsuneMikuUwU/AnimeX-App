package com.uwu.animex.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings

private val ItemOuter = 19.dp

private val ItemInner = 4.dp

fun groupedItemShape(
    index: Int,
    count: Int,
): Shape =
    RoundedCornerShape(
        topStart = if (index == 0) ItemOuter else ItemInner,
        topEnd = if (index == 0) ItemOuter else ItemInner,
        bottomStart = if (index == count - 1) ItemOuter else ItemInner,
        bottomEnd = if (index == count - 1) ItemOuter else ItemInner,
    )

val SingleItemShape: Shape = RoundedCornerShape(ItemOuter)

enum class BadgeStyle { Default, Selected, Tertiary, Error }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShapedIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    style: BadgeStyle = BadgeStyle.Default,
    size: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    contentDescription: String? = null,
) {
    val cs = LocalSheetBaseColorScheme.current ?: MaterialTheme.colorScheme
    val (container, tint) =
        when (style) {
            BadgeStyle.Default -> cs.primary to cs.onPrimary
            BadgeStyle.Selected -> cs.onSecondaryContainer to cs.secondaryContainer
            BadgeStyle.Tertiary -> cs.tertiary to cs.onTertiary
            BadgeStyle.Error -> cs.error to cs.onError
        }
    Box(
        modifier.size(size).clip(MaterialShapes.Cookie9Sided.toShape()).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize), tint = tint)
    }
}

@Composable
fun SheetItemSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    container: Color = MaterialTheme.colorScheme.surfaceContainer,
    hapticType: HapticFeedbackType = HapticFeedbackType.ContextClick,
    content: @Composable () -> Unit,
) {
    val outer = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
    Surface(
        shape = shape,
        color = container,
        modifier =
            if (onClick != null) {
                outer.hapticClick(enabled = enabled, hapticType = hapticType, onClick = onClick)
            } else {
                outer
            },
        content = content,
    )
}

@Composable
fun SheetOptionItem(
    index: Int,
    count: Int,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    val container = if (selected) cs.primaryContainer else cs.surfaceContainer
    val content =
        when {
            selected -> cs.onPrimaryContainer
            highlight -> cs.tertiary
            else -> cs.onSurface
        }
    SheetItemSurface(
        shape = groupedItemShape(index, count),
        modifier = modifier,
        onClick = onClick,
        container = container,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(
                icon = icon,
                style =
                    when {
                        selected -> BadgeStyle.Selected
                        highlight -> BadgeStyle.Tertiary
                        else -> BadgeStyle.Default
                    },
            )
            Text(
                label,
                modifier = Modifier.weight(1f).padding(start = 16.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = content,
            )
            if (trailing != null) {
                trailing()
            } else if (selected) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = content)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> OptionSelectionSheet(
    options: List<T>,
    current: T,
    iconOf: (T) -> ImageVector,
    labelOf: @Composable (T) -> String,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
    title: String = AppStrings.get(R.string.str_sort),
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val scrollState = rememberScrollState()
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        title = title,
        scrollOffset = { scrollState.value.toFloat() },
        sheetState = sheetState,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(top = LocalSheetHeaderPadding.current.calculateTopPadding(), bottom = 24.dp),
        ) {
            options.forEachIndexed { index, option ->
                SheetOptionItem(
                    index = index,
                    count = options.size,
                    icon = iconOf(option),
                    label = labelOf(option),
                    selected = option == current,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> SortFloatingActionButton(
    current: T,
    expanded: Boolean,
    iconOf: (T) -> ImageVector,
    labelOf: @Composable (T) -> String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    animationLabel: String = "sort-fab",
) {
    val motion = MaterialTheme.motionScheme
    ExtendedFloatingActionButton(
        onClick = hapticClick(block = onClick),
        expanded = expanded,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.padding(bottom = LocalMiniPlayerInset.current),
        icon = {
            AnimatedContent(
                targetState = current,
                transitionSpec = { AppMotion.crossfade(motion) },
                label = "$animationLabel-icon",
            ) { s ->
                Icon(iconOf(s), contentDescription = null)
            }
        },
        text = {
            AnimatedContent(
                targetState = current,
                transitionSpec = { AppMotion.crossfade(motion) },
                label = "$animationLabel-text",
            ) { s ->
                Text(labelOf(s))
            }
        },
    )
}
