@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.uwu.animex.R
import com.uwu.animex.core.network.ConnectivityMonitor
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.api.Api
import com.uwu.animex.data.local.Appearance
import com.uwu.animex.data.local.ArtworkOverride
import com.uwu.animex.data.local.ArtworkOverrides
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.hapticClick
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.CheckCircle
import io.github.wolfeleo2.solaricons.lineduotone.AltArrowRight
import io.github.wolfeleo2.solaricons.lineduotone.Calendar
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle
import io.github.wolfeleo2.solaricons.lineduotone.GalleryRemove
import io.github.wolfeleo2.solaricons.lineduotone.Heart
import io.github.wolfeleo2.solaricons.lineduotone.Play
import io.github.wolfeleo2.solaricons.lineduotone.PlayCircle
import top.yukonga.miuix.kmp.squircle.squircleSurface
import java.text.NumberFormat
import java.util.Locale

internal val EpisodePrefix = Regex("^Episode\\s*", RegexOption.IGNORE_CASE)

private val numFmt: NumberFormat by lazy {
    NumberFormat.getIntegerInstance(
        Locale
            .Builder()
            .setLanguage("id")
            .setRegion("ID")
            .build(),
    )
}

@Composable
fun fmtNum(s: String?): String {
    val n = s?.toLongOrNull() ?: return s.orEmpty()
    val compact = Appearance.settings
        .collectAsStateWithLifecycle()
        .value.compactNumbers
    return when {
        !compact || n < 1_000L -> numFmt.format(n)
        n < 1_000_000L -> compactNum(n / 100L, "k")
        else -> compactNum(n / 100_000L, "M")
    }
}

private fun compactNum(
    tenths: Long,
    suffix: String,
): String {
    val whole = tenths / 10
    val frac = tenths % 10
    return if (frac == 0L) "$whole$suffix" else "$whole,$frac$suffix"
}

fun Movie.resolvedPoster(overrides: Map<String, ArtworkOverride> = ArtworkOverrides.overrides.value): String? =
    id?.trim()?.let { overrides[it]?.poster }?.takeIf { it.isNotBlank() }
        ?: image_poster?.takeIf { it.isNotBlank() }

fun Movie.coverOrPoster(overrides: Map<String, ArtworkOverride> = ArtworkOverrides.overrides.value): String? =
    id?.trim()?.let { overrides[it]?.cover }?.takeIf { it.isNotBlank() }
        ?: image_cover?.takeIf { it.isNotBlank() }
        ?: resolvedPoster(overrides)

internal fun formatGenres(
    raw: String?,
    maxCount: Int? = null,
): String? =
    raw
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.let { if (maxCount != null) it.take(maxCount) else it }
        ?.takeIf { it.isNotEmpty() }
        ?.joinToString(" · ")

fun Movie.label(): String? =
    episode_index?.takeIf { it.isNotBlank() }?.let { "Ep $it" } ?: formatGenres(genre, maxCount = 3)

@Composable
fun Poster(
    url: String?,
    modifier: Modifier,
    radius: Dp = 20.dp,
    keepPrevious: Boolean = false,
) {
    val ctx = LocalPlatformContext.current
    var failed by remember(url) { mutableStateOf(false) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    var lastCacheKey by remember { mutableStateOf<MemoryCache.Key?>(null) }
    val domain = Api.activeDomain
    val data = remember(url, domain) { Api.absUrl(url) }
    val request =
        remember(data, attempt, ctx, keepPrevious) {
            ImageRequest
                .Builder(ctx)
                .data(data)
                .apply {
                    if (keepPrevious) {
                        val _ = placeholderMemoryCacheKey(Snapshot.withoutReadObservation { lastCacheKey })
                    }
                    if (attempt > 0) {
                        val _ = memoryCacheKeyExtra("retry", attempt.toString())
                    }
                }.crossfade(AppMotion.IMAGE_CROSSFADE_MS)
                .build()
        }
    Box(
        modifier
            .squircleSurface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                cornerRadius = radius,
            ),
    ) {
        if (data != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = {
                    failed = false
                    if (keepPrevious) lastCacheKey = it.result.memoryCacheKey
                },
                onError = { failed = true },
            )
        }
        if (failed && data != null) {
            RetryOnReconnect {
                failed = false
                attempt++
            }
            Icon(
                SolarIcons.LineDuotone.GalleryRemove.imageVector,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .clickable(
                        onClick = hapticClick {
                            failed = false
                            attempt++
                        },
                    ).padding(10.dp),
            )
        }
    }
}

@Composable
private fun RetryOnReconnect(onRetry: () -> Unit) {
    val online by ConnectivityMonitor.online.collectAsStateWithLifecycle()
    val latest by rememberUpdatedState(onRetry)
    var sawOffline by remember { mutableStateOf(false) }
    LaunchedEffect(online) {
        if (!online) {
            sawOffline = true
        } else if (sawOffline) {
            latest()
        }
    }
}

@Composable
fun Modifier.cardBackground(): Modifier = background(MaterialTheme.colorScheme.surfaceContainer)

@Composable
internal fun OverlayChip(
    icon: ImageVector,
    text: String,
    iconTint: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    cornerRadius: Dp = 10.dp,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .padding(start = 6.dp, end = 7.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(12.dp), tint = iconTint)
        Text(
            text,
            modifier = Modifier.padding(start = 4.dp),
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun OverlayChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    cornerRadius: Dp = 10.dp,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun List<Movie>.distinctById(): List<Movie> = distinctBy { it.id ?: Any() }

internal fun Movie.listKey(): Any = id ?: System.identityHashCode(this)

@Composable
fun SectionHeader(
    title: String,
    onMore: (() -> Unit)?,
    topPadding: Dp = 22.dp,
    icon: ImageVector? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = topPadding, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val spin = rememberInfiniteTransition(label = "header-spin")
            val angle by spin.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
                label = "header-angle",
            )
            Box(Modifier.size(40.dp), Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = angle }
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onMore != null) {
            FilledTonalIconButton(onClick = hapticClick(block = onMore), shapes = IconButtonDefaults.shapes()) {
                Icon(
                    SolarIcons.LineDuotone.AltArrowRight.imageVector,
                    contentDescription = AppStrings.get(R.string.str_more),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun StatLine(
    badge: @Composable () -> Unit,
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        badge()
        Spacer(Modifier.width(5.dp))
        Text(
            text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            lineHeight = lineHeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ViewsBadge() =
    Icon(
        SolarIcons.LineDuotone.PlayCircle.imageVector,
        null,
        Modifier.size(14.dp),
        tint = MaterialTheme.colorScheme.error,
    )

@Composable
internal fun StarBadge() =
    Icon(
        SolarIcons.LineDuotone.Heart.imageVector,
        null,
        Modifier.size(14.dp),
        tint = MaterialTheme.colorScheme.tertiary,
    )

@Composable
internal fun ScheduleBadge() =
    Icon(
        SolarIcons.LineDuotone.ClockCircle.imageVector,
        null,
        Modifier.size(14.dp),
        tint = MaterialTheme.colorScheme.secondary,
    )

@Composable
internal fun CalendarBadge() =
    Icon(
        SolarIcons.LineDuotone.Calendar.imageVector,
        null,
        Modifier.size(14.dp),
        tint = MaterialTheme.colorScheme.secondary,
    )

@Composable
fun EpisodeMetaChip(
    label: String,
    containerColor: Color,
    contentColor: Color,
    emphasized: Boolean = false,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
        color = contentColor,
        maxLines = 1,
        softWrap = false,
        modifier =
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(containerColor)
                .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
internal fun PlayOverlayBadge(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    completed: Boolean = false,
    containerColor: Color = Color.Black.copy(alpha = 0.6f),
    iconTint: Color = Color.White,
) {
    Box(
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector =
                if (completed) {
                    SolarIcons.LineDuotone.CheckCircle.imageVector
                } else {
                    SolarIcons.LineDuotone.Play.imageVector
                },
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}
