@file:OptIn(ExperimentalMaterial3Api::class)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import kotlin.math.abs
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.uwu.animex.ui.common.LocalSheetHeaderPadding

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
    val scrollState = rememberScrollState()
    AppModalBottomSheet(
        modifier = Modifier.statusBarsPadding(),
        onDismissRequest = onDismiss,
        title = AppStrings.get(R.string.str_episode),
        scrollOffset = { scrollState.value.toFloat() },
        sheetState = sheetState,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(top = LocalSheetHeaderPadding.current.calculateTopPadding(), bottom = 24.dp),
        ) {
            val actions =
                buildList {
                    add(Triple(Icons.Outlined.OpenInBrowser, AppStrings.get(R.string.str_play_in_browser), onBrowser))
                    add(
                        Triple(
                            Icons.AutoMirrored.Outlined.OpenInNew,
                            AppStrings.get(R.string.str_play_in_external_player),
                            onExternal,
                        ),
                    )
                    if (onDiscussion != null) {
                        add(Triple(Icons.Outlined.Forum, AppStrings.get(R.string.str_episode_comments), onDiscussion))
                    }
                    if (!watched) {
                        add(
                            Triple(
                                Icons.Outlined.Visibility,
                                AppStrings.get(R.string.str_mark_as_watched),
                                onToggleWatched,
                            ),
                        )
                    } else if (canUnwatch) {
                        add(
                            Triple(
                                Icons.Outlined.VisibilityOff,
                                AppStrings.get(R.string.str_mark_as_unwatched),
                                onToggleWatched,
                            ),
                        )
                    }
                    if (canMarkUpTo && (!watched || canUnwatch)) {
                        add(
                            Triple(
                                Icons.Outlined.DoneAll,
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
