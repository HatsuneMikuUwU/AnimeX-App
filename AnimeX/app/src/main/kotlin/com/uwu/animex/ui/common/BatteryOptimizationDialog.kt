package com.uwu.animex.ui.common

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.uwu.animex.R
import com.uwu.animex.core.notification.BatteryOptimization
import com.uwu.animex.data.local.AppStrings
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.BatteryCharge

@Composable
fun BatteryOptimizationDialog(
    onDismiss: () -> Unit,
    title: String = AppStrings.get(R.string.str_so_episode_alerts_arrive_on_time),
    message: String =
        AppStrings.get(R.string.str_battery_saver_may_stop_animex_from) +
            AppStrings.get(R.string.str_disable_battery_restrictions_for_animex_so),
) {
    val ctx = LocalContext.current
    AppDialog(
        icon = SolarIcons.LineDuotone.BatteryCharge.imageVector,
        title = title,
        onDismiss = onDismiss,
        confirmButton = {
            DialogConfirmButton(label = AppStrings.get(R.string.str_allow)) {
                BatteryOptimization.requestIgnore(ctx)
                onDismiss()
            }
        },
        dismissButton = {
            DialogCancelButton {
                BatteryOptimization.markDismissed(ctx)
                onDismiss()
            }
        },
        text = { Text(message) },
    )
}
