@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.nekopoi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uwu.animex.data.nekopoi.NekopoiItem
import com.uwu.animex.ui.common.Poster
import com.uwu.animex.ui.common.cardBackground
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.common.rememberHomeCardScale
import top.yukonga.miuix.kmp.squircle.squircleClip

@Composable
fun NekopoiRow(
    list: List<NekopoiItem>,
    onOpenItem: (NekopoiItem) -> Unit,
) {
    val scale = rememberHomeCardScale()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(list, key = { "${it.type}:${it.id}" }, contentType = { "nekopoi-portrait" }) { item ->
            NekopoiPosterCard(
                item = item,
                onClick = { onOpenItem(item) },
                modifier = Modifier.width(105.dp * scale),
            )
        }
    }
}

@Composable
fun NekopoiPosterCard(
    item: NekopoiItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val metaLabel =
        item.category
            ?.takeIf { it.isNotBlank() }
            ?: item.date?.takeIf { it.isNotBlank() }
            ?: item.type?.takeIf { it.isNotBlank() }?.uppercase()
            ?: " "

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
            Poster(item.image, Modifier.fillMaxSize(), radius = 12.dp)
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
    }
}
