@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.uwu.animex.ui.tv

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.uwu.animex.R
import com.uwu.animex.data.local.PlayerButton
import com.uwu.animex.data.tv.TvSource
import com.uwu.animex.data.tv.TvState
import com.uwu.animex.ui.common.AppMotion
import com.uwu.animex.ui.common.WavyLinearProgress
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.player.PipHelper
import com.uwu.animex.ui.player.PlayerOptionPanel
import com.uwu.animex.ui.player.VideoEffectPanel
import com.uwu.animex.ui.player.VideoEffectPreset
import com.uwu.animex.ui.player.VideoEffectsSupported
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ArrowLeft
import io.github.wolfeleo2.solaricons.lineduotone.ChatRound
import io.github.wolfeleo2.solaricons.lineduotone.Checklist
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.HighQuality
import io.github.wolfeleo2.solaricons.lineduotone.Lock
import io.github.wolfeleo2.solaricons.lineduotone.MaximizeSquare2
import io.github.wolfeleo2.solaricons.lineduotone.MoonSleep
import io.github.wolfeleo2.solaricons.lineduotone.Pause
import io.github.wolfeleo2.solaricons.lineduotone.Pip2
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.Refresh
import io.github.wolfeleo2.solaricons.lineduotone.SmartphoneRotateOrientation
import io.github.wolfeleo2.solaricons.lineduotone.SquareShareLine
import io.github.wolfeleo2.solaricons.lineduotone.Stars
import io.github.wolfeleo2.solaricons.lineduotone.VolumeCross
import io.github.wolfeleo2.solaricons.lineduotone.VolumeLoud
import top.yukonga.miuix.kmp.squircle.squircleClip
import io.github.wolfeleo2.solaricons.boldduotone.Heart as HeartBold

@Composable
internal fun NobarControlsOverlay(
    visible: Boolean,
    imeVisible: Boolean,
    onAir: Boolean,
    st: TvState?,
    viewerCount: Int,
    commentsEnabled: Boolean,
    hiddenButtons: Set<PlayerButton>,
    sleepRemainingSec: Int,
    videoEffect: VideoEffectPreset,
    activity: Activity?,
    currentSources: List<TvSource>,
    activeSource: TvSource?,
    resizeMode: Int,
    liveElapsedMs: Long,
    liveDurationMs: Long,
    isPlaying: Boolean,
    muted: Boolean,
    loggedIn: Boolean,
    hasActiveVote: Boolean,
    commentState: TextFieldState,
    onBack: () -> Unit,
    onResyncLive: () -> Unit,
    onOpenDetail: (String) -> Unit,
    onToggleComments: () -> Unit,
    onLock: () -> Unit,
    onToggleRotate: () -> Unit,
    onOpenSleep: () -> Unit,
    onOpenEffects: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenQuality: () -> Unit,
    onCycleResizeMode: () -> Unit,
    onRefresh: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onSendComment: () -> Unit,
    onNeedLogin: () -> Unit,
    onOpenVote: () -> Unit,
    onTapLove: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(220)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!imeVisible) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                                ),
                            ).displayCutoutPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NobarGlassCircleButton(
                        icon = SolarIcons.LineDuotone.ArrowLeft.imageVector,
                        contentDescription = stringResource(R.string.str_back),
                        onClick = onBack,
                    )

                    Surface(
                        onClick = hapticClick(block = onResyncLive),
                        shape = CircleShape,
                        color = if (onAir) Color(0xFFE53935) else GlassFill,
                        border = if (onAir) null else GlassBorder,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                            )
                            Text(
                                text =
                                    if (onAir) {
                                        stringResource(R.string.nobar_live_badge)
                                    } else {
                                        stringResource(R.string.nobar_off_air_badge)
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = GlassFill,
                        border = GlassBorder,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                SolarIcons.LineDuotone.Eye.imageVector,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = formatViewerCount(viewerCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Text(
                        text =
                            st?.channelTitle?.takeIf { it.isNotBlank() } ?: stringResource(
                                R.string.nobar_title,
                            ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    val movieId = st?.current?.movieId?.takeIf { it.isNotBlank() }
                    if (movieId != null) {
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.SquareShareLine.imageVector,
                            contentDescription = null,
                            onClick = { onOpenDetail(movieId) },
                        )
                    }

                    NobarGlassCircleButton(
                        icon = SolarIcons.LineDuotone.ChatRound.imageVector,
                        contentDescription = null,
                        tint = if (commentsEnabled) Color.White else Color.White.copy(alpha = 0.42f),
                        onClick = onToggleComments,
                    )

                    if (PlayerButton.LOCK !in hiddenButtons) {
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.Lock.imageVector,
                            contentDescription = stringResource(R.string.str_lock),
                            onClick = onLock,
                        )
                    }

                    if (PlayerButton.ROTATE !in hiddenButtons) {
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.SmartphoneRotateOrientation.imageVector,
                            contentDescription = null,
                            onClick = onToggleRotate,
                        )
                    }

                    if (PlayerButton.SLEEP !in hiddenButtons) {
                        NobarGlassPillButton(
                            icon = SolarIcons.LineDuotone.MoonSleep.imageVector,
                            label =
                                if (sleepRemainingSec > 0) {
                                    "${(sleepRemainingSec + 59) / 60}m"
                                } else {
                                    stringResource(R.string.str_sleep_timer)
                                },
                            active = sleepRemainingSec > 0,
                            onClick = onOpenSleep,
                        )
                    }

                    if (VideoEffectsSupported && PlayerButton.VIDEO_EFFECT !in hiddenButtons) {
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.Stars.imageVector,
                            contentDescription = stringResource(R.string.str_video_effects),
                            tint =
                                if (videoEffect != VideoEffectPreset.OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White
                                },
                            onClick = onOpenEffects,
                        )
                    }

                    if (PipHelper.isSupported(activity)) {
                        NobarGlassCircleButton(
                            icon = SolarIcons.LineDuotone.Pip2.imageVector,
                            contentDescription = null,
                            onClick = onEnterPip,
                        )
                    }

                    if (PlayerButton.QUALITY !in hiddenButtons && currentSources.size > 1) {
                        NobarGlassPillButton(
                            icon = SolarIcons.LineDuotone.HighQuality.imageVector,
                            label = activeSource?.label() ?: "Auto",
                            onClick = onOpenQuality,
                        )
                    }

                    if (PlayerButton.RESIZE !in hiddenButtons) {
                        NobarGlassPillButton(
                            icon = SolarIcons.LineDuotone.MaximizeSquare2.imageVector,
                            label = resizeModeLabel(resizeMode),
                            onClick = onCycleResizeMode,
                        )
                    }

                    NobarGlassCircleButton(
                        icon = SolarIcons.LineDuotone.Refresh.imageVector,
                        contentDescription = null,
                        onClick = onRefresh,
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f)),
                            ),
                        ).displayCutoutPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onAir && !imeVisible && st != null) {
                    val currentProg = st.current
                    val currentMovieId = currentProg?.movieId?.takeIf { it.isNotBlank() }
                    val currentEp = currentProg?.episodeNumber?.takeIf { it.isNotBlank() }
                    val currentTitle =
                        currentProg?.movieTitle?.takeIf { it.isNotBlank() }
                            ?: st.channelTitle?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.nobar_title)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .then(
                                    if (currentMovieId != null) {
                                        Modifier.clickable { onOpenDetail(currentMovieId) }
                                    } else {
                                        Modifier
                                    },
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val posterUrl = currentProg?.imagePoster?.takeIf { it.isNotBlank() }
                        if (posterUrl != null) {
                            AsyncImage(
                                model = posterUrl,
                                contentDescription = currentTitle,
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .size(width = 44.dp, height = 60.dp)
                                        .squircleClip(10.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.str_now_playing),
                                style = MaterialTheme.typography.labelSmall.copy(shadow = NobarTextShadow),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                            if (currentEp != null) {
                                Text(
                                    text = stringResource(R.string.nobar_episode_label, currentEp),
                                    style = MaterialTheme.typography.titleLarge.copy(shadow = NobarTextShadow),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = currentTitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(shadow = NobarTextShadow),
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    text = currentTitle,
                                    style = MaterialTheme.typography.titleLarge.copy(shadow = NobarTextShadow),
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    val nextProg = st.next
                    val remainingMs =
                        if (liveDurationMs > 0L) (liveDurationMs - liveElapsedMs).coerceAtLeast(0L) else 0L
                    if ((nextProg != null && !nextProg.movieTitle.isNullOrBlank()) || remainingMs > 0L) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (nextProg != null && !nextProg.movieTitle.isNullOrBlank()) {
                                val nextLine =
                                    buildString {
                                        append(stringResource(R.string.nobar_next_up))
                                        nextProg.episodeNumber?.takeIf { it.isNotBlank() }?.let {
                                            append(" · ")
                                            append(stringResource(R.string.nobar_episode_label, it))
                                        }
                                        append(" · ")
                                        append(nextProg.movieTitle)
                                    }
                                Text(
                                    text = nextLine,
                                    style = MaterialTheme.typography.labelSmall.copy(shadow = NobarTextShadow),
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                            if (remainingMs > 0L) {
                                Text(
                                    text = stringResource(R.string.nobar_changes_in, formatTimeMs(remainingMs)),
                                    style = MaterialTheme.typography.labelSmall.copy(shadow = NobarTextShadow),
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    if (liveDurationMs > 0L) {
                        val progress =
                            (liveElapsedMs.toFloat() / liveDurationMs.toFloat()).coerceIn(0f, 1f)
                        WavyLinearProgress(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFE53935),
                            trackColor = Color.White.copy(alpha = 0.24f),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (onAir && !imeVisible) {
                        NobarGlassCircleButton(
                            icon = if (isPlaying) SolarIcons.LineDuotone.Pause.imageVector else SolarIcons.LineDuotone.Play.imageVector,
                            contentDescription = null,
                            onClick = onTogglePlayPause,
                        )
                        NobarGlassCircleButton(
                            icon =
                                if (muted) {
                                    SolarIcons.LineDuotone.VolumeCross.imageVector
                                } else {
                                    SolarIcons.LineDuotone.VolumeLoud.imageVector
                                },
                            contentDescription = null,
                            onClick = onToggleMute,
                        )
                    }

                    NobarOverlayInputBar(
                        loggedIn = loggedIn,
                        canComment = st?.permissions?.canComment != false,
                        textState = commentState,
                        onSend = onSendComment,
                        onNeedLogin = onNeedLogin,
                        modifier = Modifier.weight(1f),
                    )

                    if (!imeVisible && loggedIn) {
                        NobarGlassPillButton(
                            icon = SolarIcons.LineDuotone.Checklist.imageVector,
                            label = stringResource(R.string.nobar_vote_open),
                            active = hasActiveVote,
                            onClick = onOpenVote,
                        )
                    }

                    Surface(
                        onClick = hapticClick(block = onTapLove),
                        enabled = st?.permissions?.canLove != false,
                        shape = CircleShape,
                        color = Color(0xFFFF4D6D).copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, Color(0xFFFF4D6D).copy(alpha = 0.55f)),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector =
                                    if (loggedIn) SolarIcons.BoldDuotone.HeartBold.imageVector else SolarIcons.LineDuotone.Heart.imageVector,
                                contentDescription = stringResource(R.string.str_like),
                                tint = Color(0xFFFF4D6D),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NobarOptionPanels(
    showQualityDialog: Boolean,
    showEffectDialog: Boolean,
    showSleepDialog: Boolean,
    currentSources: List<TvSource>,
    preferredQuality: Int,
    activeSource: TvSource?,
    videoEffect: VideoEffectPreset,
    sleepRemainingSec: Int,
    onDismissQuality: () -> Unit,
    onSelectQuality: (Int) -> Unit,
    onDismissEffect: () -> Unit,
    onSelectEffect: (VideoEffectPreset) -> Unit,
    onDismissSleep: () -> Unit,
    onSelectSleep: (Int) -> Unit,
) {
    AnimatedVisibility(
        visible = showQualityDialog && currentSources.isNotEmpty(),
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        val selectedIdx =
            currentSources.indexOfFirst { src ->
                val qNum = src.qualityNumber()
                (preferredQuality > 0 && qNum == preferredQuality) ||
                    (preferredQuality == 0 && src.url == activeSource?.url)
            }
        PlayerOptionPanel(
            title = stringResource(R.string.nobar_quality_title),
            options = currentSources.map { it.label() },
            selected = selectedIdx,
            onDismiss = onDismissQuality,
        ) { index ->
            val src = currentSources.getOrNull(index) ?: return@PlayerOptionPanel
            onSelectQuality(src.qualityNumber())
        }
    }

    if (VideoEffectsSupported) {
        VideoEffectPanel(
            visible = showEffectDialog,
            selected = videoEffect,
            onDismiss = onDismissEffect,
            onSelect = onSelectEffect,
        )
    }

    AnimatedVisibility(
        visible = showSleepDialog,
        enter = AppMotion.slideInEnd(),
        exit = AppMotion.slideOutEnd(),
    ) {
        val offLabel = stringResource(R.string.str_off)
        val sleepLabels = SleepTimerOptionsMin.map { mins -> if (mins == 0) offLabel else "${mins}m" }
        val selectedIdx =
            SleepTimerOptionsMin.indexOfFirst { mins ->
                (mins == 0 && sleepRemainingSec <= 0) ||
                    (mins > 0 && sleepRemainingSec in ((mins - 1) * 60 + 1)..(mins * 60))
            }
        PlayerOptionPanel(
            title = stringResource(R.string.str_sleep_timer),
            options = sleepLabels,
            selected = selectedIdx,
            onDismiss = onDismissSleep,
        ) { index ->
            val mins = SleepTimerOptionsMin.getOrNull(index) ?: return@PlayerOptionPanel
            onSelectSleep(mins * 60)
        }
    }
}
