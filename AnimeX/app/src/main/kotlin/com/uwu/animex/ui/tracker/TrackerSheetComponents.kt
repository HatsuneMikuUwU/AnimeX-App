@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.WatchStatus
import com.uwu.animex.ui.common.BadgeStyle
import com.uwu.animex.ui.common.ShapedIconBadge
import com.uwu.animex.ui.common.SheetItemSurface
import com.uwu.animex.ui.common.SingleItemShape
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.label
import com.uwu.animex.ui.common.rememberHapticAction
import com.uwu.animex.ui.common.toggleHaptic
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.AddCircle
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.CloseCircle
import io.github.wolfeleo2.solaricons.lineduotone.MinusCircle
import io.github.wolfeleo2.solaricons.lineduotone.PauseCircle
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.TrashBinMinimalistic
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal val STATUS_ORDER: List<Pair<WatchStatus?, androidx.compose.ui.graphics.vector.ImageVector>> =
    listOf(
        null to SolarIcons.LineDuotone.MinusCircle.imageVector,
        WatchStatus.WATCHING to SolarIcons.LineDuotone.PlayCircle.imageVector,
        WatchStatus.PLAN_TO_WATCH to SolarIcons.LineDuotone.ClockCircle.imageVector,
        WatchStatus.COMPLETED to SolarIcons.LineDuotone.CheckCircle.imageVector,
        WatchStatus.ON_HOLD to SolarIcons.LineDuotone.PauseCircle.imageVector,
        WatchStatus.DROPPED to SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector,
    )

internal val SCORE_LABELS: List<String>
    get() =
        listOf(
            "—",
            AppStrings.get(R.string.str_score_appalling),
            AppStrings.get(R.string.str_score_horrible),
            AppStrings.get(R.string.str_score_very_bad),
            AppStrings.get(R.string.str_score_bad),
            AppStrings.get(R.string.str_score_average),
            AppStrings.get(R.string.str_score_fine),
            AppStrings.get(R.string.str_score_good),
            AppStrings.get(R.string.str_score_very_good),
            AppStrings.get(R.string.str_score_great),
            AppStrings.get(R.string.str_score_masterpiece),
        )

internal val PRIORITY_LABELS: List<String>
    get() = listOf(
        AppStrings.get(R.string.str_low),
        AppStrings.get(R.string.str_medium),
        AppStrings.get(R.string.str_high),
    )

private fun dateFmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

internal fun millisOf(date: String?): Long? = date?.let { runCatching { dateFmt().parse(it)?.time }.getOrNull() }

internal fun dateOf(millis: Long): String = dateFmt().format(Date(millis))

internal fun todayStr(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

internal fun displayDate(date: String): String {
    val ms = millisOf(date) ?: return date
    val fmt =
        DateFormat
            .getDateInstance(
                DateFormat.MEDIUM,
                Locale.getDefault(),
            ).apply { timeZone = TimeZone.getTimeZone("UTC") }
    return fmt.format(Date(ms))
}

@Composable
internal fun Notice(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun ProgressRow(
    icon: ImageVector,
    value: Int,
    total: Int?,
    label: String,
    max: Int?,
    onValueChange: (Int) -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = SingleItemShape,
) {
    SheetItemSurface(shape = shape, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                ShapedIconBadge(icon, contentDescription = label)
                Spacer(Modifier.width(16.dp))
                val numState = rememberTextFieldState(initialText = value.toString())
                val latestValue by rememberUpdatedState(value)
                val latestOnValueChange by rememberUpdatedState(onValueChange)
                LaunchedEffect(value) {
                    val target = value.toString()
                    if (numState.text.toString() != target) {
                        numState.setTextAndPlaceCursorAtEnd(target)
                    }
                }
                LaunchedEffect(numState) {
                    snapshotFlow { numState.text.toString() }.collect { raw ->
                        val digits = raw.filter(Char::isDigit)
                        if (digits != raw) numState.setTextAndPlaceCursorAtEnd(digits)
                        val parsed = digits.toIntOrNull() ?: 0
                        if (parsed != latestValue) latestOnValueChange(parsed)
                    }
                }
                BasicTextField(
                    state = numState,
                    modifier = Modifier.width(IntrinsicSize.Min),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                )
                if (total != null) {
                    Text(
                        "/$total",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (label.isNotEmpty()) {
                    Text(
                        label,
                        modifier = Modifier.padding(start = if (total == null) 8.dp else 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            FilledTonalIconButton(
                onClick = hapticClick {
                    onMinus()
                },
                enabled = value > 0,
                shapes = IconButtonDefaults.shapes(),
            ) { Icon(SolarIcons.LineDuotone.MinusCircle.imageVector, contentDescription = null) }
            FilledTonalIconButton(
                onClick = hapticClick {
                    onPlus()
                },
                enabled = max == null || value < max,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    SolarIcons.LineDuotone.AddCircle.imageVector,
                    contentDescription = AppStrings.get(R.string.str_add),
                )
            }
        }
    }
}

@Composable
internal fun ValueRow(
    icon: ImageVector,
    label: String,
    minusEnabled: Boolean,
    plusEnabled: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = SingleItemShape,
) {
    SheetItemSurface(shape = shape, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                ShapedIconBadge(icon, contentDescription = label)
                Text(
                    label,
                    modifier = Modifier.padding(start = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledTonalIconButton(
                onClick = hapticClick {
                    onMinus()
                },
                enabled = minusEnabled,
                shapes = IconButtonDefaults.shapes(),
            ) { Icon(SolarIcons.LineDuotone.MinusCircle.imageVector, contentDescription = null) }
            FilledTonalIconButton(
                onClick = hapticClick {
                    onPlus()
                },
                enabled = plusEnabled,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    SolarIcons.LineDuotone.AddCircle.imageVector,
                    contentDescription = AppStrings.get(R.string.str_add),
                )
            }
        }
    }
}

@Composable
internal fun DateField(
    icon: ImageVector,
    label: String,
    date: String?,
    onClick: () -> Unit,
    onClear: () -> Unit,
    shape: Shape = SingleItemShape,
) {
    SheetItemSurface(shape = shape, onClick = onClick) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                ShapedIconBadge(icon, contentDescription = label)
                Column(
                    Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(label, color = MaterialTheme.colorScheme.onSurface)
                    if (date != null) {
                        Text(
                            displayDate(date),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (date != null) {
                IconButton(onClick = hapticClick(block = onClear), shapes = IconButtonDefaults.shapes()) {
                    Icon(SolarIcons.LineDuotone.CloseCircle.imageVector, contentDescription = null)
                }
            }
        }
    }
}

@Composable
internal fun SwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    shape: Shape = SingleItemShape,
) {
    SheetItemSurface(
        shape = shape,
        onClick = { onChange(!checked) },
        hapticType = toggleHaptic(checked),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                ShapedIconBadge(icon)
                Text(
                    title,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) SolarIcons.LineDuotone.CheckCircle.imageVector else SolarIcons.LineDuotone.CloseCircle.imageVector,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                },
            )
        }
    }
}

@Composable
internal fun TextRow(
    icon: ImageVector,
    placeholder: String,
    value: String,
    onChange: (String) -> Unit,
    shape: Shape = SingleItemShape,
) {
    SheetItemSurface(shape = shape) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(icon, contentDescription = placeholder)
            val textState = rememberTextFieldState(initialText = value)
            val latestVal by rememberUpdatedState(value)
            val latestOnChange by rememberUpdatedState(onChange)
            LaunchedEffect(value) {
                if (textState.text.toString() != value) {
                    textState.setTextAndPlaceCursorAtEnd(value)
                }
            }
            LaunchedEffect(textState) {
                snapshotFlow { textState.text.toString() }.collect { current ->
                    if (current != latestVal) latestOnChange(current)
                }
            }
            OutlinedTextField(
                state = textState,
                placeholder = { Text(placeholder) },
                lineLimits = TextFieldLineLimits.MultiLine(),
                modifier = Modifier.weight(1f),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                    ),
            )
        }
    }
}

@Composable
internal fun DeleteRow(
    enabled: Boolean,
    shape: Shape,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val tint = cs.error.copy(alpha = if (enabled) 1f else 0.38f)
    SheetItemSurface(shape = shape, onClick = onClick, enabled = enabled) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(SolarIcons.LineDuotone.TrashBinMinimalistic.imageVector, style = BadgeStyle.Error)
            Text(
                AppStrings.get(R.string.action_delete),
                Modifier.padding(horizontal = 16.dp),
                color = tint,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

internal val SheetGroupGap = 12.dp

@Composable
internal fun TrackerStatusToggleRow(
    isSelected: (WatchStatus?) -> Boolean,
    onSelect: (WatchStatus?) -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val scope = rememberCoroutineScope()
    val doHaptic = rememberHapticAction(HapticFeedbackType.ToggleOn)
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        STATUS_ORDER.forEach { (option, icon) ->
            val label = option?.label ?: AppStrings.get(R.string.str_empty)
            val tooltipState = rememberTooltipState()
            TooltipBox(
                positionProvider =
                    TooltipDefaults.rememberTooltipPositionProvider(
                        positioning = TooltipAnchorPosition.Above,
                    ),
                tooltip = { PlainTooltip { Text(label) } },
                focusable = false,
                state = tooltipState,
            ) {
                FilledIconToggleButton(
                    checked = isSelected(option),
                    onCheckedChange = {
                        doHaptic()
                        scope.launch { tooltipState.show() }
                        onSelect(option)
                    },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors =
                        IconButtonDefaults.filledIconToggleButtonColors(
                            containerColor = containerColor,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) { Icon(icon, contentDescription = label) }
            }
        }
    }
}
