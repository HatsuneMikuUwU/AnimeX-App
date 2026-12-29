@file:OptIn(ExperimentalMaterial3Api::class)

package com.uwu.animex.ui.cuplix

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.CuplixSaved
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.ui.background.screenContainerColor
import com.uwu.animex.ui.common.AnimatedEmptyState
import com.uwu.animex.ui.common.BlurContentBox
import com.uwu.animex.ui.common.CuplixCard
import com.uwu.animex.ui.common.FloatingTopBar
import com.uwu.animex.ui.common.LocalBottomInset
import com.uwu.animex.ui.common.LocalTopInset
import com.uwu.animex.ui.common.ScrollEdgeButtons
import com.uwu.animex.ui.theme.rememberBlurBackdrop
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.Broom

@Composable
fun CuplixSavedScreen(
    onBack: () -> Unit,
    onPlay: (Cuplix) -> Unit,
) {
    val ctx = LocalContext.current
    val saved by CuplixSaved.clips.collectAsStateWithLifecycle()
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val backdrop = rememberBlurBackdrop()
    val gridState = rememberLazyGridState()
    Scaffold(
        topBar = {
            FloatingTopBar(
                backdrop = backdrop,
                onBack = onBack,
                title = {
                    Text(
                        AppStrings.get(R.string.str_saved_cuplix_2),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = if (saved.isNotEmpty()) SolarIcons.LineDuotone.Broom.imageVector else null,
                trailingDescription = AppStrings.get(R.string.str_clear_all_saved),
                onTrailingClick = { confirmClear = true },
            )
        },
        containerColor = screenContainerColor(),
    ) { pad ->
        Box(Modifier.fillMaxSize()) {
            BlurContentBox(pad, backdrop) {
                if (saved.isEmpty()) {
                    AnimatedEmptyState(
                        icon = SolarIcons.LineDuotone.Bookmark.imageVector,
                        title = AppStrings.get(R.string.str_no_saved_cuplix_yet),
                        message = AppStrings.get(R.string.str_tap_the_save_icon_on_cuplix),
                    )
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 16.dp + LocalTopInset.current,
                                bottom = 16.dp + LocalBottomInset.current,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(saved, key = { cuplixKey(it) }, contentType = { "cuplix-card" }) { clip ->
                            CuplixCard(clip = clip, onPlay = onPlay, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            ScrollEdgeButtons(
                gridState = gridState,
                backdrop = backdrop,
                bottomPadding =
                    16.dp + LocalBottomInset.current,
            )
        }
    }

    if (confirmClear) {
        CuplixClearDialog(
            title = AppStrings.get(R.string.str_clear_all_saved_2),
            message = AppStrings.get(R.string.str_all_saved_cuplix_will_be_removed),
            onConfirm = {
                confirmClear = false
                CuplixSaved.clear()
                Toast.makeText(ctx, AppStrings.get(R.string.str_all_saved_cuplix_deleted), Toast.LENGTH_SHORT).show()
            },
            onDismiss = { confirmClear = false },
        )
    }
}
