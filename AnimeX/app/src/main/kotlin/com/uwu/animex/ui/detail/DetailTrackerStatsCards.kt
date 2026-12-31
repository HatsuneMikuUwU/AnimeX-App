@file:OptIn(ExperimentalLayoutApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.profile.statusColors
import com.uwu.animex.ui.viewmodel.TrackerRanking
import com.uwu.animex.ui.viewmodel.TrackerScoreBucket
import com.uwu.animex.ui.viewmodel.TrackerStatusBucket
import com.uwu.animex.ui.viewmodel.TrackerTag
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.Chart2
import io.github.wolfeleo2.solaricons.lineduotone.CupStar
import io.github.wolfeleo2.solaricons.lineduotone.Eye
import io.github.wolfeleo2.solaricons.lineduotone.EyeClosed
import io.github.wolfeleo2.solaricons.lineduotone.Hashtag
import io.github.wolfeleo2.solaricons.lineduotone.Ranking
import java.util.Locale

@Composable
internal fun TrackerStatsCard(
    title: String,
    entries: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(title, SolarIcons.LineDuotone.Ranking.imageVector)
            StaggeredTwoColumnGrid(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                spacing = 8.dp,
            ) {
                entries.forEach { (label, value) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackerRankingsCard(
    rankings: List<TrackerRanking>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            CardLabel(AppStrings.get(R.string.str_rankings), SolarIcons.LineDuotone.CupStar.imageVector)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                rankings.forEach { item ->
                    val suffix =
                        buildString {
                            item.season?.let { append(" ").append(formatSeason(it)) }
                            item.year?.let { append(" ").append(it) }
                        }
                    val label =
                        item.context.replaceFirstChar {
                            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                        } + suffix
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color =
                            if (item.allTime) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "#${item.rank}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color =
                                    if (item.allTime) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color =
                                    if (item.allTime) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackerDistributionCard(
    scoreDistribution: List<TrackerScoreBucket>,
    statusDistribution: List<TrackerStatusBucket>,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (scoreDistribution.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardLabel(
                        AppStrings.get(R.string.str_score_distribution),
                        SolarIcons.LineDuotone.Chart2.imageVector,
                    )
                    val maxAmount = scoreDistribution.maxOf { it.amount }.coerceAtLeast(1)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(92.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        scoreDistribution.forEach { bucket ->
                            val frac = (bucket.amount.toFloat() / maxAmount.toFloat()).coerceIn(0.06f, 1f)
                            val isPeak = bucket.amount == maxAmount
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height((68f * frac).dp)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(
                                                if (isPeak) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                                },
                                            ),
                                )
                                Text(
                                    text = bucket.score.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color =
                                        if (isPeak) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (statusDistribution.isNotEmpty()) {
                val cs = MaterialTheme.colorScheme
                val total = statusDistribution.sumOf { it.amount }
                val colorMap = statusColors()
                var selectedIdx by remember(statusDistribution) { mutableStateOf<Int?>(null) }

                fun bucketColor(raw: String) =
                    when (raw.uppercase(Locale.US).trim()) {
                        "WATCHING" -> colorMap["CURRENT"]
                        "ON_HOLD" -> colorMap["PAUSED"]
                        "PLAN_TO_WATCH" -> colorMap["PLANNING"]
                        else -> colorMap[raw.uppercase(Locale.US).trim()]
                    } ?: cs.outline

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CardLabel(
                            AppStrings.get(R.string.str_status_distribution),
                            SolarIcons.LineDuotone.Ranking.imageVector,
                        )
                        if (total > 0) {
                            Text(
                                text = fmtNum(total.toString()),
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    if (total > 0) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(CircleShape),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            statusDistribution.forEachIndexed { idx, bucket ->
                                if (bucket.amount > 0) {
                                    val isDim = selectedIdx != null && selectedIdx != idx
                                    Box(
                                        modifier =
                                            Modifier
                                                .weight(bucket.amount.toFloat())
                                                .fillMaxHeight()
                                                .alpha(if (isDim) 0.35f else 1f)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(bucketColor(bucket.status))
                                                .hapticClick {
                                                    selectedIdx = if (selectedIdx == idx) null else idx
                                                },
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(cs.surfaceContainerHighest),
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        statusDistribution.forEachIndexed { idx, bucket ->
                            val selected = selectedIdx == idx
                            val percent =
                                if (total > 0) "%.0f".format(Locale.US, bucket.amount * 100f / total) else "0"
                            Row(
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                cs.primaryContainer.copy(alpha = 0.45f)
                                            } else {
                                                cs.surfaceContainerHigh
                                            },
                                        ).then(
                                            if (selected) {
                                                Modifier.border(BorderStroke(1.dp, cs.primary), CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        ).hapticClick {
                                            selectedIdx = if (selectedIdx == idx) null else idx
                                        }.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(bucketColor(bucket.status)),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = statusBucketLabel(bucket.status),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurface,
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = fmtNum(bucket.amount.toString()),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackerTagsCard(
    tags: List<TrackerTag>,
    modifier: Modifier = Modifier,
) {
    var showSpoilers by rememberSaveable { mutableStateOf(false) }
    var selectedTagName by remember { mutableStateOf<String?>(null) }
    val spoilerCount = remember(tags) { tags.count { it.isSpoiler } }
    val visibleTags = remember(tags, showSpoilers) { if (showSpoilers) tags else tags.filter { !it.isSpoiler } }
    val selectedTag = remember(visibleTags, selectedTagName) { visibleTags.firstOrNull { it.name == selectedTagName } }

    Surface(
        shape = InfoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardLabel(AppStrings.get(R.string.str_tags), SolarIcons.LineDuotone.Hashtag.imageVector)
                if (spoilerCount > 0) {
                    Surface(
                        onClick = hapticClick { showSpoilers = !showSpoilers },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (showSpoilers) SolarIcons.LineDuotone.EyeClosed.imageVector else SolarIcons.LineDuotone.Eye.imageVector,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text =
                                    if (showSpoilers) {
                                        AppStrings.get(R.string.str_hide_spoilers)
                                    } else {
                                        AppStrings.get(R.string.str_show_spoilers, spoilerCount)
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                visibleTags.forEach { tag ->
                    val isSelected = selectedTagName == tag.name
                    val chipBg =
                        when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            tag.isSpoiler -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        modifier =
                            Modifier.hapticClick(role = Role.Button) {
                                if (!tag.description.isNullOrBlank()) {
                                    selectedTagName = if (isSelected) null else tag.name
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = tag.name,
                                style = MaterialTheme.typography.labelLarge,
                                color =
                                    if (tag.isSpoiler && !isSelected) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${tag.rank}%",
                                style = MaterialTheme.typography.labelSmall,
                                color =
                                    if (tag.isSpoiler && !isSelected) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            if (selectedTag != null && !selectedTag.description.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        val header =
                            buildString {
                                append(selectedTag.name)
                                selectedTag.category?.let { append(" · ").append(it) }
                                if (selectedTag.isSpoiler) append(" · ").append(AppStrings.get(R.string.str_spoiler))
                            }
                        Text(
                            text = header,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = selectedTag.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
