@file:OptIn(ExperimentalMaterial3Api::class)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Server
import com.uwu.animex.ui.common.AppModalBottomSheet
import com.uwu.animex.ui.common.SheetOptionItem
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckRead
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Export
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.EyeClosed
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import kotlin.math.abs

internal fun List<Server>.bestDirect(): Server? {
    val direct = filter { it.isDirect && !it.link.isNullOrBlank() }
    val preferred = PlayerPrefs.quality
    if (preferred <= 0) return direct.maxByOrNull { it.qualityValue }
    return direct
        .filter { it.qualityValue > 0 }
        .minWithOrNull(compareBy<Server>({ abs(it.qualityValue - preferred) }, { it.qualityValue }))
        ?: direct.firstOrNull()
}

internal fun List<Server>.browserLink(): String? =
    (firstOrNull { !it.isDirect && !it.link.isNullOrBlank() } ?: bestDirect())?.link

@Composable
internal fun EpisodeActionSheet(
    watched: Boolean,
    canUnwatch: Boolean,
    canMarkUpTo: Boolean,
    onDismiss: () -> Unit,
    onBrowser: () -> Unit,
    onExternal: () -> Unit,
    onToggleWatched: () -> Unit,
    onWatchedUpTo: () -> Unit,
    onDiscussion: (() -> Unit)? = null,
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            val actions =
                buildList {
                    add(
                        Triple(
                            SolarIcons.LineDuotone.Export.imageVector,
                            AppStrings.get(R.string.str_play_in_browser),
                            onBrowser,
                        ),
                    )
                    add(
                        Triple(
                            SolarIcons.LineDuotone.SquareShareLine.imageVector,
                            AppStrings.get(R.string.str_play_in_external_player),
                            onExternal,
                        ),
                    )
                    if (onDiscussion != null) {
                        add(
                            Triple(
                                SolarIcons.LineDuotone.Dialog2.imageVector,
                                AppStrings.get(R.string.str_episode_comments),
                                onDiscussion,
                            ),
                        )
                    }
                    if (!watched) {
                        add(
                            Triple(
                                SolarIcons.LineDuotone.Eye.imageVector,
                                AppStrings.get(R.string.str_mark_as_watched),
                                onToggleWatched,
                            ),
                        )
                    } else if (canUnwatch) {
                        add(
                            Triple(
                                SolarIcons.LineDuotone.EyeClosed.imageVector,
                                AppStrings.get(R.string.str_mark_as_unwatched),
                                onToggleWatched,
                            ),
                        )
                    }
                    if (canMarkUpTo && (!watched || canUnwatch)) {
                        add(
                            Triple(
                                SolarIcons.LineDuotone.CheckRead.imageVector,
                                AppStrings.get(R.string.str_mark_watched_up_to_this_episode),
                                onWatchedUpTo,
                            ),
                        )
                    }
                }
            actions.forEachIndexed { index, (icon, label, action) ->
                SheetOptionItem(
                    index = index,
                    count = actions.size,
                    icon = icon,
                    label = label,
                    selected = false,
                    onClick = action,
                )
            }
        }
    }
}
