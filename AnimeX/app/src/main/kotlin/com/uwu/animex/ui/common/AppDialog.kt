@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uwu.animex.R
import com.uwu.animex.ui.theme.UiScaled
import com.uwu.animex.ui.theme.isMiuixUi
import com.uwu.animex.ui.util.WindowBlurEffect
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox as MiuixCheckbox
import top.yukonga.miuix.kmp.basic.RadioButton as MiuixRadioButton
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppDialog(
    icon: ImageVector,
    title: String,
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier =
        Modifier
            .padding(horizontal = 24.dp)
            .widthIn(max = 560.dp),
    dismissButton: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    if (isMiuixUi()) {
        val miuixColors = MiuixTheme.colorScheme
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            WindowBlurEffect()
            UiScaled {
                MiuixCard(
                    modifier =
                        modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    cornerRadius = 28.dp,
                    insideMargin = PaddingValues(24.dp),
                    colors = MiuixCardDefaults.defaultColors(
                        color = miuixColors.surfaceContainer,
                        contentColor = miuixColors.onSurfaceContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(miuixColors.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = miuixColors.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = title,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = miuixColors.onSurfaceContainer,
                        )
                        if (text != null) {
                            Spacer(Modifier.height(16.dp))
                            Box(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                                text()
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (dismissButton != null) {
                                Box(Modifier.weight(1f)) { dismissButton() }
                            }
                            Box(Modifier.weight(1f)) { confirmButton() }
                        }
                    }
                }
            }
        }
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { UiScaled { confirmButton() } },
        modifier = modifier,
        dismissButton = dismissButton?.let(::scaledSlot),
        icon = { UiScaled { Icon(icon, contentDescription = null) } },
        title = {
            WindowBlurEffect()
            UiScaled { Text(title, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
        },
        text = text?.let(::scaledSlot),
        shape = MaterialTheme.shapes.extraLarge,
    )
}

@Composable
fun DialogOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val onHapticClick = hapticClick(block = onClick)
    if (isMiuixUi()) {
        val miuixColors = MiuixTheme.colorScheme
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (selected) miuixColors.tertiaryContainer else Color.Transparent)
                .clickable(onClick = onHapticClick)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixRadioButton(selected = selected, onClick = null)
            Text(
                text = label,
                modifier = Modifier.padding(start = 14.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = if (selected) miuixColors.onTertiaryContainer else miuixColors.onSurface,
            )
        }
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onHapticClick)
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
    val onHapticClick = hapticToggle(checked = checked, block = onClick)
    if (isMiuixUi()) {
        val miuixColors = MiuixTheme.colorScheme
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (checked) miuixColors.tertiaryContainer else Color.Transparent)
                .clickable(onClick = onHapticClick)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixCheckbox(state = ToggleableState(checked), onClick = null)
            Text(
                text = label,
                modifier = Modifier.padding(start = 14.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                color = if (checked) miuixColors.onTertiaryContainer else miuixColors.onSurface,
            )
        }
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (checked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .clickable(onClick = onHapticClick)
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
    if (isMiuixUi()) {
        MiuixTextButton(
            text = label,
            onClick = hapticClick(block = onClick),
            modifier = Modifier.fillMaxWidth(),
            colors = MiuixButtonDefaults.textButtonColors(),
        )
        return
    }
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
    onClick: () -> Unit,
) {
    if (isMiuixUi()) {
        MiuixTextButton(
            text = label,
            onClick = hapticClick(block = onClick),
            modifier = Modifier.fillMaxWidth(),
            colors = MiuixButtonDefaults.textButtonColorsPrimary(),
        )
        return
    }
    FilledTonalButton(
        onClick = hapticClick(block = onClick),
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
    if (isMiuixUi()) {
        val miuixColors = MiuixTheme.colorScheme
        MiuixTextButton(
            text = label,
            onClick = hapticClick(block = onClick),
            modifier = Modifier.fillMaxWidth(),
            colors =
                MiuixButtonDefaults.textButtonColors(
                    color = miuixColors.error,
                    textColor = miuixColors.onError,
                ),
        )
        return
    }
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
