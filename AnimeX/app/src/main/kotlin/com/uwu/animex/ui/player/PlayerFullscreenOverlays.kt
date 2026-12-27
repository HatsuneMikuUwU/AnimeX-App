@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.SimilarMovie
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Episode
import com.uwu.animex.data.model.Server
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.FloatingBulletinHost
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.viewmodel.DiscussionViewModel
import com.uwu.animex.ui.viewmodel.PlayerViewModel

@Composable
internal fun BoxScope.PlayerQuickActionPills(
    fullscreen: Boolean,
    autoNextSeconds: Int?,
    showSkipFiller: Boolean,
    fillerTargetIndex: String,
    onPlayFillerTarget: () -> Unit,
    onDismissSkipFiller: () -> Unit,
    onPlayAutoNext: () -> Unit,
    onCancelAutoNext: () -> Unit,
) {
    val pillModifier =
        Modifier
            .align(Alignment.BottomEnd)
            .then(if (fullscreen) Modifier.safeDrawingPadding() else Modifier)
            .padding(end = 12.dp, bottom = if (fullscreen) 132.dp else 44.dp)

    if (autoNextSeconds == null && showSkipFiller) {
        Surface(
            modifier = pillModifier,
            shape = RoundedCornerShape(24.dp),
            color = PlayerGlassHudFill,
            border = PlayerGlassBorder,
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    AppStrings.get(R.string.fmt_skip_filler_to_ep, fillerTargetIndex),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
                TextButton(
                    onClick = hapticClick { onPlayFillerTarget() },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppStrings.get(R.string.str_play)) }
                TextButton(
                    onClick = hapticClick { onDismissSkipFiller() },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppStrings.get(R.string.str_cancel)) }
            }
        }
    }

    autoNextSeconds?.let { n ->
        Surface(
            modifier = pillModifier,
            shape = RoundedCornerShape(24.dp),
            color = PlayerGlassHudFill,
            border = PlayerGlassBorder,
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (fullscreen) {
                        AppStrings.get(R.string.fmt_next_episode_starts_in, n)
                    } else {
                        AppStrings.get(R.string.fmt_continuing_in, n)
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
                TextButton(
                    onClick = hapticClick { onPlayAutoNext() },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppStrings.get(R.string.str_play)) }
                TextButton(
                    onClick = hapticClick { onCancelAutoNext() },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(AppStrings.get(R.string.str_cancel)) }
            }
        }
    }
}

@Composable
internal fun BoxScope.PlayerFullscreenOverlays(
    expanded: Boolean,
    fullscreen: Boolean,
    animeinAccountEnabled: Boolean,
    curMovieId: String?,
    curEpId: String,
    curIndex: String?,
    activeTitle: String,
    viewModel: PlayerViewModel,
    commentsViewModel: DiscussionViewModel,
    showEpisodes: Boolean,
    onDismissEpisodes: () -> Unit,
    onPickEpisode: (Episode) -> Unit,
    directPlaylist: List<DirectMediaItem> = emptyList(),
    directPlaylistIndex: Int = 0,
    onPickDirectIndex: (Int) -> Unit = {},
    showComments: Boolean,
    onDismissComments: () -> Unit,
    onOpenProfile: (String, String?, String?) -> Unit,
    showEndSuggestions: Boolean,
    similar: List<SimilarMovie>,
    similarLoading: Boolean,
    onOpenAnime: (String) -> Unit,
    onDismissEndSuggestions: () -> Unit,
    showSpeed: Boolean,
    speed: Float,
    onDismissSpeed: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    showSleep: Boolean,
    sleepDeadlineMs: Long,
    sleepNow: Long,
    sleepAfterEpisode: Boolean,
    onDismissSleep: () -> Unit,
    onApplySleep: (Long, Boolean, String) -> Unit,
    showVideoEffect: Boolean,
    videoEffect: VideoEffectPreset,
    onDismissVideoEffect: () -> Unit,
    showQualityDialog: Boolean,
    servers: List<Server>,
    selectedServerIndex: Int,
    onDismissQualityDialog: () -> Unit,
    onSelectServer: (Int) -> Unit,
    snackbar: SnackbarHostState,
) {
    AnimatedVisibility(
        visible = showEpisodes && (directPlaylist.isNotEmpty() || curMovieId != null) && fullscreen,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        if (directPlaylist.isNotEmpty()) {
            PlayerOptionPanel(
                title = AppStrings.get(R.string.str_themes_title),
                options = directPlaylist.map { it.label },
                selected = directPlaylistIndex.coerceIn(0, directPlaylist.lastIndex),
                onDismiss = onDismissEpisodes,
                onSelect = onPickDirectIndex,
            )
        } else if (curMovieId != null) {
            EpisodePanel(
                movieId = curMovieId,
                currentEpId = curEpId,
                currentIndex = curIndex,
                viewModel = viewModel,
                onPick = onPickEpisode,
                onDismiss = onDismissEpisodes,
            )
        }
    }

    AnimatedVisibility(
        visible = showComments && fullscreen && animeinAccountEnabled,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        CommentsPanel(
            viewModel = commentsViewModel,
            onDismiss = onDismissComments,
            onOpenProfile = { uid, uname, av ->
                onDismissComments()
                onOpenProfile(uid, uname, av)
            },
        )
    }

    if (showEndSuggestions && expanded) {
        EndSuggestions(
            animeTitle = activeTitle.substringBeforeLast(" - Ep ", activeTitle),
            movies = similar,
            loading = similarLoading,
            onOpen = onOpenAnime,
            onDismiss = onDismissEndSuggestions,
            modifier = Modifier.fillMaxSize(),
        )
    }

    SpeedPanel(
        visible = showSpeed && fullscreen,
        speed = speed,
        onDismiss = onDismissSpeed,
        onSelect = onSelectSpeed,
    )

    SleepTimerPanel(
        visible = showSleep && fullscreen,
        deadlineMs = sleepDeadlineMs,
        nowMs = sleepNow,
        afterEpisode = sleepAfterEpisode,
        onDismiss = onDismissSleep,
        onSelect = onApplySleep,
    )

    VideoEffectPanel(
        visible = showVideoEffect && fullscreen,
        selected = videoEffect,
        onDismiss = onDismissVideoEffect,
    ) { preset ->
        PlayerPrefs.setVideoEffect(preset.id)
        onDismissVideoEffect()
    }

    AnimatedVisibility(
        visible = showQualityDialog && servers.isNotEmpty() && fullscreen,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        if (servers.isNotEmpty()) {
            PlayerOptionPanel(
                title = AppStrings.get(R.string.str_quality),
                options = servers.map { it.label() },
                selected = selectedServerIndex,
                onDismiss = onDismissQualityDialog,
                onSelect = onSelectServer,
            )
        }
    }

    if (expanded) {
        FloatingBulletinHost(
            hostState = snackbar,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(bottom = if (fullscreen) 72.dp else 0.dp),
        )
    }
}
