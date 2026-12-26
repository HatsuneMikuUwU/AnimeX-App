package com.uwu.animex.ui.cuplix

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uwu.animex.R
import com.uwu.animex.core.network.runSuspendCatching
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.download.Downloads
import com.uwu.animex.data.local.AnimeinAccountPrefs
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.ShadowIcon
import com.uwu.animex.ui.common.UserAvatar
import com.uwu.animex.ui.common.cuplixCountText
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberHideStats
import com.uwu.animex.ui.download.DownloadStatusButton
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Bookmark
import io.github.wolfeleo2.solaricons.lineduotone.Dialog2
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import io.github.wolfeleo2.solaricons.lineduotone.Share
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import kotlin.math.min
import kotlin.math.roundToInt
import io.github.wolfeleo2.solaricons.boldduotone.Bookmark as BookmarkBold
import io.github.wolfeleo2.solaricons.boldduotone.Like as LikeBold

@Composable
internal fun ClipInfo(
    clip: Cuplix,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenAnime: () -> Unit,
    onPlayEpisode: () -> Unit,
    onOpenProfile: (userId: String, username: String?, avatar: String?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val name = clip.username?.takeIf { it.isNotBlank() } ?: clip.anime?.takeIf { it.isNotBlank() }
    val creatorId = clip.id_user?.takeIf { it.isNotBlank() }
    val caption = clip.caption?.takeIf { it.isNotBlank() }
    val pill = clip.anime?.takeIf { it.isNotBlank() }
    val episode = clip.episode?.takeIf { it.isNotBlank() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (name != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .then(
                                if (creatorId != null) {
                                    Modifier.hapticClick { onOpenProfile(creatorId, clip.username, clip.pokemon) }
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    UserAvatar(name, size = 32.dp, pokemon = clip.pokemon)
                    Text(
                        "@$name",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(shadow = OverlayShadow),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                if (episode != null) {
                    Box(
                        Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .hapticClick(onClick = onPlayEpisode),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .height(32.dp)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                episode,
                                color = Color.Black,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        if (caption != null) {
            Text(
                caption,
                Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onToggleExpanded()
                    },
                color = Color.White,
                fontSize = 14.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(shadow = OverlayShadow),
            )
        }
        if (pill != null) {
            Row(
                Modifier
                    .hapticClick(onClick = onOpenAnime)
                    .clip(RoundedCornerShape(50))
                    .background(OverlayChipColor)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ShadowIcon(SolarIcons.LineDuotone.PlayCircle.imageVector, null, size = 16.dp)
                Text(
                    pill,
                    color = Color.White,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(shadow = OverlayShadow),
                )
            }
        }
    }
}

@Composable
internal fun ClipRail(
    clip: Cuplix,
    liked: Boolean,
    onToggleLike: () -> Unit,
    onComment: () -> Unit,
    onShare: () -> Unit,
    saved: Boolean,
    onToggleSave: () -> Unit,
    download: Downloads.Item?,
    onDownload: () -> Unit,
    onOpenAnime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val animeinAccountEnabled by AnimeinAccountPrefs.enabled.collectAsStateWithLifecycle()
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (animeinAccountEnabled) {
            RailAction(
                bounceKey = liked,
                icon = if (liked) SolarIcons.BoldDuotone.LikeBold.imageVector else SolarIcons.LineDuotone.Like.imageVector,
                label =
                    if (rememberHideStats()) {
                        AppStrings.get(R.string.str_like)
                    } else {
                        cuplixCountText(clip.count_likes, (if (liked) 1 else 0) - (if (clip.likedByMe) 1 else 0))
                            ?: AppStrings.get(R.string.str_like)
                    },
                onClick = onToggleLike,
            )
            RailAction(
                icon = SolarIcons.LineDuotone.Dialog2.imageVector,
                label =
                    if (rememberHideStats()) {
                        AppStrings.get(R.string.str_comments)
                    } else {
                        cuplixCountText(clip.count_comments) ?: AppStrings.get(R.string.str_comments)
                    },
                onClick = onComment,
            )
        }
        RailAction(
            icon = SolarIcons.LineDuotone.Share.imageVector,
            label = AppStrings.get(R.string.str_share),
            onClick = onShare,
        )
        RailAction(
            icon = if (saved) SolarIcons.BoldDuotone.BookmarkBold.imageVector else SolarIcons.LineDuotone.Bookmark.imageVector,
            label = if (saved) AppStrings.get(R.string.str_saved) else AppStrings.get(R.string.str_save),
            onClick = onToggleSave,
        )
        RailSlot(label = downloadLabel(download), onClick = null) {
            CompositionLocalProvider(LocalContentColor provides Color.White) {
                DownloadStatusButton(download, onStart = onDownload, iconShadow = true)
            }
        }
        val movieId = clip.id_movie
        var posterUrl by remember(movieId, clip.poster) {
            mutableStateOf(
                clip.poster?.takeIf { it.isNotBlank() }
                    ?: movieId?.let { posterCache[it] ?: Api.peekDetail(it)?.movie?.image_poster },
            )
        }
        LaunchedEffect(movieId) {
            if (movieId.isNullOrBlank() || !posterUrl.isNullOrBlank()) return@LaunchedEffect
            val url = runSuspendCatching { Api.detail(movieId) }.getOrNull()?.image_poster
            if (!url.isNullOrBlank()) {
                posterCache[movieId] = url
                posterUrl = url
            }
        }
        Box(
            Modifier
                .padding(top = 10.dp)
                .size(width = 42.dp, height = 58.dp)
                .hapticClick(onClick = onOpenAnime)
                .squircleClip(10.dp)
                .squircleBorder(2.dp, Color.White, 10.dp),
        ) {
            Poster(posterUrl?.takeIf { it.isNotBlank() } ?: clip.url_thumbnail, Modifier.fillMaxSize(), radius = 10.dp)
        }
    }
}

private fun downloadLabel(item: Downloads.Item?): String =
    when (item?.status) {
        null -> AppStrings.get(R.string.str_download)
        Downloads.Status.QUEUED -> AppStrings.get(R.string.str_queued_short)
        Downloads.Status.DOWNLOADING -> if (item.percent >=
            0f
        ) {
            "${item.percent.toInt()}%"
        } else {
            AppStrings.get(R.string.str_download)
        }
        Downloads.Status.PAUSED -> AppStrings.get(R.string.action_pause)
        Downloads.Status.COMPLETED -> AppStrings.get(R.string.str_downloaded_short)
        Downloads.Status.FAILED -> AppStrings.get(R.string.str_failed)
    }

@Composable
private fun RailAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    bounceKey: Boolean = false,
) {
    val scale = remember { Animatable(1f) }
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(bounceKey) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        if (bounceKey) {
            scale.snapTo(0.6f)
            scale.animateTo(1f, spec)
        }
    }
    RailSlot(label = label, onClick = onClick) {
        ShadowIcon(
            icon,
            contentDescription = label,
            size = 26.dp,
            modifier =
                Modifier.graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

@Composable
private fun RailSlot(
    label: String,
    onClick: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.width(60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Box(
            Modifier
                .size(48.dp)
                .then(if (onClick != null) Modifier.hapticClick(onClick = onClick) else Modifier)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Text(
            label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(shadow = OverlayShadow),
        )
    }
}

@Composable
internal fun ClipProgressBar(
    progress: () -> Float,
    expanded: Boolean,
    scrubbing: Boolean,
    onScrubStart: () -> Unit,
    onScrubEnd: () -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val thickness by animateDpAsState(if (expanded) 6.dp else 2.dp, tween(150), label = "cuplixBarThickness")
    val thumb by animateDpAsState(if (scrubbing) 14.dp else 0.dp, tween(150), label = "cuplixBarThumb")
    val latestSeek by rememberUpdatedState(onSeek)
    val latestStart by rememberUpdatedState(onScrubStart)
    val latestEnd by rememberUpdatedState(onScrubEnd)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val width = size.width.toFloat()
                    latestStart()
                    latestSeek((down.position.x / width).coerceIn(0f, 1f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        latestSeek((change.position.x / width).coerceIn(0f, 1f))
                    }
                    latestEnd()
                }
            },
    ) {
        val t = thickness.toPx()
        val y = size.height - 4.dp.toPx() - t
        val x = size.width * progress().coerceIn(0f, 1f)
        drawRect(Color.White.copy(alpha = 0.3f), Offset(0f, y), Size(size.width, t))
        drawRect(Color.White, Offset(0f, y), Size(x, t))
        if (thumb > 0.dp) drawCircle(Color.White, thumb.toPx() / 2f, Offset(x, y + t / 2f))
    }
}

@Composable
internal fun HeartBurstView(
    burst: HeartBurst,
    onFinished: () -> Unit,
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, tween(HEART_DURATION_MS))
        onFinished()
    }
    val halfSize = 44.dp
    ShadowIcon(
        imageVector = SolarIcons.BoldDuotone.LikeBold.imageVector,
        contentDescription = null,
        size = halfSize * 2,
        modifier =
            Modifier
                .offset {
                    val half = halfSize.roundToPx()
                    IntOffset(burst.x.roundToInt() - half, burst.y.roundToInt() - half)
                }.graphicsLayer {
                    val t = anim.value
                    val pop = min(1f, t * 3f)
                    val scale = 0.5f + 0.7f * pop
                    scaleX = scale
                    scaleY = scale
                    alpha = if (t < 0.6f) 1f else 1f - (t - 0.6f) / 0.4f
                    rotationZ = burst.tilt
                    translationY = -90f * t
                },
    )
}

internal fun formatClock(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000).toInt()
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}
