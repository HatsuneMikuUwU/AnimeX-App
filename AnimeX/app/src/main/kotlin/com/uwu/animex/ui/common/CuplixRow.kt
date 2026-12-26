package com.uwu.animex.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.R
import com.uwu.animex.data.api.cuplixKey
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Cuplix
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.Like
import io.github.wolfeleo2.solaricons.lineduotone.ListOrdered
import io.github.wolfeleo2.solaricons.lineduotone.Play
import top.yukonga.miuix.kmp.squircle.squircleClip

internal const val CUPLIX_POSTER_RATIO = 154f / 218f

@Composable
fun CuplixRow(
    clips: List<Cuplix>,
    onPlay: (Cuplix) -> Unit,
    hasMore: Boolean = false,
    loadingMore: Boolean = false,
    loadMoreFailed: Boolean = false,
    onLoadMore: () -> Unit = {},
    onRetryLoadMore: () -> Unit = {},
) {
    val scale = rememberHomeCardScale()
    val listState = rememberLazyListState()
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(nearEnd, hasMore, loadingMore, loadMoreFailed, clips.size) {
        if (nearEnd && hasMore && !loadingMore && !loadMoreFailed) onLoadMore()
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(clips, key = { cuplixKey(it) }) { clip ->
            CuplixCard(
                clip = clip,
                onPlay = onPlay,
                modifier = Modifier.width(154.dp * scale),
            )
        }
        if (loadingMore && !loadMoreFailed) {
            item(key = "cuplix:load-more") { CuplixCardPlaceholder(Modifier.width(154.dp * scale)) }
        }
        if (loadMoreFailed) {
            item(key = "cuplix:load-more-retry") {
                Box(
                    Modifier.width(154.dp * scale).aspectRatio(CUPLIX_POSTER_RATIO),
                    contentAlignment = Alignment.Center,
                ) {
                    TextButton(
                        onClick = onRetryLoadMore,
                    ) { Text(AppStrings.get(R.string.str_failed_to_load_more_try_again)) }
                }
            }
        }
    }
}

enum class CuplixCardBadge {
    Views,
    Likes,
    Episode,
}

@Composable
fun CuplixCard(
    clip: Cuplix,
    onPlay: (Cuplix) -> Unit,
    modifier: Modifier = Modifier,
    showUploader: Boolean = false,
    onOpenProfile: ((userId: String, username: String?, avatar: String?) -> Unit)? = null,
    badge: CuplixCardBadge = CuplixCardBadge.Views,
) {
    Column(
        modifier
            .hapticClick {
                if (!clip.id_episode.isNullOrBlank()) onPlay(clip)
            }.squircleClip(22.dp)
            .cardBackground()
            .padding(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(CUPLIX_POSTER_RATIO)
                .squircleClip(16.dp),
        ) {
            Poster(clip.url_thumbnail, Modifier.fillMaxSize(), radius = 16.dp)
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            startY = 120f,
                        ),
                    ),
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SolarIcons.LineDuotone.Play.imageVector,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            val hideStats = rememberHideStats()
            val badgeContent: Pair<ImageVector, String>? =
                when (badge) {
                    CuplixCardBadge.Views ->
                        if (hideStats) {
                            null
                        } else {
                            cuplixCountText(clip.count_views)?.let {
                                SolarIcons.LineDuotone.Eye.imageVector to
                                    it
                            }
                        }
                    CuplixCardBadge.Likes ->
                        if (hideStats) {
                            null
                        } else {
                            cuplixCountText(clip.count_likes)?.let {
                                SolarIcons.LineDuotone.Like.imageVector to
                                    it
                            }
                        }
                    CuplixCardBadge.Episode ->
                        clip.episode
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let { ep ->
                                val label = if (ep.startsWith("Ep", ignoreCase = true)) ep else "Ep $ep"
                                SolarIcons.LineDuotone.ListOrdered.imageVector to label
                            }
                }
            if (badgeContent != null) {
                val (badgeIcon, badgeText) = badgeContent
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(start = 7.dp, end = 9.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        badgeIcon,
                        null,
                        Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Text(
                        badgeText,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            Text(
                clip.caption?.takeIf { it.isNotBlank() } ?: clip.anime.orEmpty(),
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showUploader) {
            val uploaderId = clip.id_user?.takeIf { it.isNotBlank() }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 2.dp, top = 8.dp)
                        .clip(RoundedCornerShape(50))
                        .then(
                            if (uploaderId != null && onOpenProfile != null) {
                                Modifier.clickable(
                                    onClick =
                                        hapticClick {
                                            onOpenProfile(uploaderId, clip.username, clip.pokemon)
                                        },
                                )
                            } else {
                                Modifier
                            },
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                UploaderAvatar(
                    url = clip.pokemon,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text =
                        clip.username?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.gallery_unknown_user),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Text(
                clip.anime.orEmpty(),
                Modifier.padding(start = 3.dp, top = 8.dp),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun cuplixCountText(
    raw: String?,
    extra: Int = 0,
): String? {
    val parsed = raw
        ?.trim()
        ?.replace(".", "")
        ?.replace(",", "")
        ?.toLongOrNull()
    if (parsed == null) return raw?.takeIf { it.isNotBlank() }
    val value = parsed + extra
    return if (value <= 0L) null else fmtNum(value.toString())
}
