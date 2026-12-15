package com.uwu.animex.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.uwu.animex.ui.theme.UiScaled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial

val LocalSheetBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden),
    content: @Composable ColumnScope.() -> Unit,
) {
    val _ = sheetState
    val backdrop = LocalSheetBackdrop.current
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val material =
        remember(cs.background, isDark) {
            GlassMaterial(
                blurRadius = 60.dp,
                first =
                    GlassColorLayer(
                        color = cs.background.copy(alpha = if (isDark) 0.78f else 0.76f),
                        mode = GlassColorBlendMode.SrcOver,
                    ),
            )
        }
    val stroke =
        GlassEdgeStrokes.forTheme(
            isDark = isDark,
            light = GlassEdgeStrokes.MiddleLight,
            dark = GlassEdgeStrokes.MiddleDark,
        )
    var visible by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    LaunchedEffect(Unit) { visible = true }

    GlassBottomSheet(
        onDismissRequest = { visible = false },
        show = visible,
        backdrop = backdrop,
        modifier = modifier,
        insideMargin = DpSize(0.dp, 0.dp),
        dragHandleColor = cs.onSurfaceVariant.copy(alpha = 0.35f),
        material = material,
        stroke = stroke,
        containerColor = cs.background,
        onDismissFinished = { latestOnDismiss() },
    ) {
        CompositionLocalProvider(
            LocalContentColor provides cs.onSurface,
        ) {
            Column(Modifier.fillMaxWidth()) {
                val scope = this
                UiScaled { scope.content() }
            }
        }
    }
}

@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    FloatingGlassMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        val scope = this
        UiScaled { scope.content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    shape: Shape,
    content: @Composable ColumnScope.() -> Unit,
) {
    DatePickerDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { UiScaled { confirmButton() } },
        modifier = modifier,
        dismissButton = dismissButton?.let(::scaledSlot),
        shape = shape,
    ) {
        val scope = this
        UiScaled { scope.content() }
    }
}

internal fun scaledSlot(slot: @Composable () -> Unit): @Composable () -> Unit = { UiScaled { slot() } }
