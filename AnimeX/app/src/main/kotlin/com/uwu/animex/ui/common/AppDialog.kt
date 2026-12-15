@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.ui.theme.UiScaled
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

@Composable
fun AppDialog(
    icon: ImageVector,
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier.widthIn(max = 560.dp),
    dismissButton: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    RegisterDialogOverlay()
    val backdrop = LocalDialogBackdrop.current ?: LocalSheetBackdrop.current
    val cs = LocalSheetBaseColorScheme.current ?: MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val glassActive = backdrop != null && isRuntimeShaderSupported()
    val material = rememberAppGlassMaterial(cs, isDark)
    val stroke = appGlassEdgeStroke(isDark)
    val dialogColorScheme = rememberAppGlassColorScheme(cs, glassActive, isDark)
    var visible by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(Unit) { visible = true }

    GlassDialog(
        onDismissRequest = { visible = false },
        show = visible,
        backdrop = backdrop,
        modifier = modifier,
        renderInRootScaffold = true,
        largeScreen = true,
        cornerRadius = 32.dp,
        maxWidth = 560.dp,
        outsideMargin = DpSize(24.dp, 24.dp),
        insideMargin = DpSize(24.dp, 24.dp),
        material = material,
        stroke = stroke,
        containerColor = cs.background,
        onDismissFinished = { latestOnDismiss() },
    ) {
        MaterialTheme(colorScheme = dialogColorScheme) {
            CompositionLocalProvider(
                LocalSheetBaseColorScheme provides cs,
                LocalContentColor provides cs.onSurface,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    UiScaled {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = cs.secondary,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    UiScaled {
                        Text(
                            title,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.headlineSmall,
                            color = cs.onSurface,
                        )
                    }
                    if (text != null) {
                        Spacer(Modifier.height(16.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            CompositionLocalProvider(
                                LocalContentColor provides cs.onSurfaceVariant,
                            ) {
                                ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                    UiScaled { text() }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissButton != null) {
                            UiScaled { dismissButton() }
                        }
                        UiScaled { confirmButton() }
                    }
                }
            }
        }
    }
}

@Composable
fun DialogOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, modifier = Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun DialogCheckRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .hapticClick(hapticType = toggleHaptic(checked), onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, modifier = Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun DialogCancelButton(
    label: String = stringResource(R.string.action_cancel),
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
    ) {
        Text(label)
    }
}

@Composable
fun DialogConfirmButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
    ) {
        Text(label)
    }
}

@Composable
fun DialogDestructiveButton(
    label: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
        shapes = ButtonDefaults.shapes(),
        colors =
            ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
    ) {
        Text(label)
    }
}
