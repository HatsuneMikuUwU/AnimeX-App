package com.uwu.animex.ui.cuplix

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.AppDialog
import com.uwu.animex.ui.common.DialogCancelButton
import com.uwu.animex.ui.common.DialogDestructiveButton
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Broom

@Composable
internal fun CuplixClearDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AppDialog(
        icon = SolarIcons.LineDuotone.Broom.imageVector,
        onDismiss = onDismiss,
        title = title,
        text = { Text(message) },
        confirmButton = { DialogDestructiveButton(AppStrings.get(R.string.action_delete), onClick = onConfirm) },
        dismissButton = { DialogCancelButton(onClick = onDismiss) },
    )
}
