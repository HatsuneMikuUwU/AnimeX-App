package com.uwu.animex.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.update.AppUpdate
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.ClockCircle

private enum class ChangeCategory {
    NEW,
    UI,
    FIX,
    OTHER,
}

private data class ChangeEntry(
    val category: ChangeCategory,
    val text: String,
)

private data class ChangeSection(
    val title: String?,
    val category: ChangeCategory,
    val items: List<ChangeEntry>,
)

@Composable
internal fun ChangelogTimelineItem(
    release: AppUpdate.Release,
    isLatest: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val sections = remember(release.body) { parseChangelogSections(release.body) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(if (isLatest) 18.dp else 12.dp)
                    .clip(CircleShape)
                    .background(if (isLatest) cs.primary.copy(alpha = 0.22f) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isLatest) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(if (isLatest) cs.primary else cs.outlineVariant),
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .width(2.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(1.dp))
                        .background(cs.outlineVariant.copy(alpha = 0.55f)),
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 4.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "v${release.tag}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                )
                if (isLatest) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.primaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.str_changelog_latest),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            if (release.publishedAt.isNotBlank() || (release.sizeBytes > 0 && isLatest)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (release.publishedAt.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = SolarIcons.LineDuotone.ClockCircle.imageVector,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = cs.onSurfaceVariant,
                            )
                            Text(
                                text = release.publishedAt,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                    if (release.sizeBytes > 0 && isLatest) {
                        Text(
                            text = formatReleaseSize(release.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = if (isLatest) cs.surfaceContainer else cs.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (sections.isEmpty()) {
                        Text(
                            text = AppStrings.get(R.string.str_no_changelog_available),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    } else {
                        sections.forEach { section ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!section.title.isNullOrBlank()) {
                                    CategoryChip(
                                        label = section.title,
                                        category = section.category,
                                    )
                                }
                                section.items.forEach { entry ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 7.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(categoryAccent(entry.category)),
                                        )
                                        Text(
                                            text = entry.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = cs.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    category: ChangeCategory,
) {
    val accent = categoryAccent(category)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun categoryAccent(category: ChangeCategory): Color {
    val cs = MaterialTheme.colorScheme
    return when (category) {
        ChangeCategory.NEW -> cs.primary
        ChangeCategory.UI -> cs.tertiary
        ChangeCategory.FIX -> cs.secondary
        ChangeCategory.OTHER -> cs.onSurfaceVariant
    }
}

private fun parseChangelogSections(body: String): List<ChangeSection> {
    val trimmed = body.trim()
    if (trimmed.isBlank()) return emptyList()

    val sections = mutableListOf<ChangeSection>()
    var currentTitle: String? = null
    var currentCategory = ChangeCategory.OTHER
    var currentItems = mutableListOf<ChangeEntry>()

    fun flush() {
        if (currentItems.isNotEmpty()) {
            sections += ChangeSection(currentTitle, currentCategory, currentItems.toList())
            currentItems = mutableListOf()
        }
    }

    trimmed.lines().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@forEach

        if (line.startsWith("#")) {
            flush()
            val heading = line.trimStart('#').trim()
            currentTitle = heading
            currentCategory = inferCategory(heading)
        } else {
            val cleaned =
                when {
                    line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ") ->
                        line.drop(2).trim()
                    line.startsWith("-") || line.startsWith("*") || line.startsWith("•") ->
                        line.drop(1).trim()
                    else -> line
                }
            if (cleaned.isNotBlank()) {
                val entryCat =
                    if (currentTitle == null) inferCategory(cleaned) else currentCategory
                currentItems += ChangeEntry(entryCat, cleaned)
            }
        }
    }
    flush()
    return sections
}

private fun inferCategory(text: String): ChangeCategory {
    val lower = text.lowercase()
    return when {
        lower.contains("fix") ||
            lower.contains("bug") ||
            lower.contains("perbaik") ||
            lower.contains("crash") ||
            lower.contains("patch") -> ChangeCategory.FIX
        lower.contains("ui") ||
            lower.contains("ux") ||
            lower.contains("design") ||
            lower.contains("tampilan") ||
            lower.contains("tema") ||
            lower.contains("theme") ||
            lower.contains("anim") -> ChangeCategory.UI
        lower.contains("feat") ||
            lower.contains("new") ||
            lower.contains("add") ||
            lower.contains("baru") ||
            lower.contains("fitur") ||
            lower.contains("tambah") -> ChangeCategory.NEW
        else -> ChangeCategory.OTHER
    }
}

private fun formatReleaseSize(bytes: Long): String =
    when {
        bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        bytes >= 1_000 -> "%.0f KB".format(bytes / 1_000.0)
        else -> "$bytes B"
    }
