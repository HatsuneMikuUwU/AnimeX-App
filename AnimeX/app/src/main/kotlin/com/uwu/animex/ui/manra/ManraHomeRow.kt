@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.manra

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.manra.ManraMode
import com.uwu.animex.data.manra.ManraSummary
import com.uwu.animex.ui.common.OverlayChip
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.StatLine
import com.uwu.animex.ui.common.ViewsBadge
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberHideStats
import com.uwu.animex.ui.common.rememberHomeCardScale
import top.yukonga.miuix.kmp.squircle.squircleClip

@Composable
fun ManraRow(
    list: List<ManraSummary>,
    onOpen: (String) -> Unit,
) {
    val scale = rememberHomeCardScale()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(list, key = { it.id }, contentType = { "manra-portrait" }) { item ->
            ManraPosterCard(
                item = item,
                onClick = { onOpen(item.id) },
                modifier = Modifier.width(105.dp * scale),
            )
        }
    }
}

@Composable
fun ManraPosterCard(
    item: ManraSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val hideStats = rememberHideStats()
    val isChoice = item.mode == ManraMode.CHOICE
    val modeLabel =
        stringResource(
            if (isChoice) R.string.str_manra_mode_choice else R.string.str_manra_mode_story,
        )
    val metaLabel =
        when {
            item.chapterCount > 0 -> stringResource(R.string.fmt_manra_chapters, item.chapterCount)
            item.status.isNotBlank() && item.status != "-" -> item.status
            else -> " "
        }

    Column(
        modifier =
            modifier
                .hapticClick(onClick = onClick)
                .squircleClip(20.dp)
                .cardBackground()
                .padding(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .squircleClip(12.dp),
        ) {
            Poster(item.posterOrCover, Modifier.fillMaxSize(), radius = 12.dp)
            if (!hideStats) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(64.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)),
                                ),
                            ),
                )
            }
            Text(
                text = modeLabel,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .squircleClip(10.dp)
                        .background(if (isChoice) cs.tertiaryContainer else cs.primaryContainer)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                color = if (isChoice) cs.onTertiaryContainer else cs.onPrimaryContainer,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!hideStats) {
                OverlayChip(
                    Icons.Outlined.FavoriteBorder,
                    fmtNum(item.resolvedLikes),
                    cs.tertiary,
                    Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    compact = true,
                )
            }
        }
        Text(
            text = metaLabel,
            color = cs.primary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = item.title,
            modifier = Modifier.padding(top = 2.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 16.sp,
        )
        if (!hideStats) {
            Spacer(Modifier.height(4.dp))
            StatLine(
                { ViewsBadge() },
                AppStrings.get(R.string.fmt_views, fmtNum(item.resolvedViews)),
                cs.onSurfaceVariant,
                lineHeight = 14.sp,
            )
        }
    }
}

internal class ManraSpeechBubbleShape(
    private val cornerRadius: Dp = 24.dp,
    private val pointerWidth: Dp = 22.dp,
    private val pointerHeight: Dp = 12.dp,
    private val showPointer: Boolean = true,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = with(density) { cornerRadius.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val pw = if (showPointer) with(density) { pointerWidth.toPx() } else 0f
        val ph = if (showPointer) with(density) { pointerHeight.toPx() } else 0f
        val bodyH = (size.height - ph).coerceAtLeast(r * 2f)
        val cx = size.width / 2f
        val path =
            Path().apply {
                moveTo(r, 0f)
                lineTo(size.width - r, 0f)
                arcTo(Rect(size.width - 2 * r, 0f, size.width, 2 * r), -90f, 90f, false)
                lineTo(size.width, bodyH - r)
                arcTo(Rect(size.width - 2 * r, bodyH - 2 * r, size.width, bodyH), 0f, 90f, false)
                if (showPointer && pw > 0f && ph > 0f) {
                    lineTo(cx + pw / 2f, bodyH)
                    lineTo(cx, size.height)
                    lineTo(cx - pw / 2f, bodyH)
                }
                lineTo(r, bodyH)
                arcTo(Rect(0f, bodyH - 2 * r, 2 * r, bodyH), 90f, 90f, false)
                lineTo(0f, r)
                arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false)
                close()
            }
        return Outline.Generic(path)
    }
}
