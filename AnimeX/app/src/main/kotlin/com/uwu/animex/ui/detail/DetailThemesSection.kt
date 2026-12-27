@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.uwu.animex.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uwu.animex.R
import com.uwu.animex.data.api.AnimeThemeEntry
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Server
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.player.MiniPlayerController
import io.github.wolfeleo2.solaricons.SolarIcons
import io.github.wolfeleo2.solaricons.lineduotone.HeadphonesRound
import io.github.wolfeleo2.solaricons.lineduotone.MusicNote
import io.github.wolfeleo2.solaricons.lineduotone.Play

internal const val ANIMETHEMES_SERVER_DOMAIN = "animethemes"
internal const val ANIMETHEMES_VIDEO_SERVER_ID = "animethemes-video"
internal const val ANIMETHEMES_AUDIO_SERVER_ID = "animethemes-audio"

@Composable
internal fun DetailThemesSection(
    movie: Movie?,
    themes: List<AnimeThemeEntry>,
    loading: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!loading && themes.isEmpty()) return

    val cs = MaterialTheme.colorScheme
    Surface(
        shape = InfoCardShape,
        color = cs.surfaceContainer,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CardLabel(
                    label = AppStrings.get(R.string.str_themes_title),
                    icon = SolarIcons.LineDuotone.MusicNote.imageVector,
                )
                if (themes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = cs.surfaceContainerHighest,
                    ) {
                        Text(
                            text = "${themes.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (loading && themes.isEmpty()) {
                repeat(2) { idx ->
                    if (idx > 0) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .size(width = 44.dp, height = 26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .defaultPlaceholder(),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .defaultPlaceholder(),
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .defaultPlaceholder(),
                            )
                        }
                    }
                }
            } else {
                themes.forEachIndexed { index, theme ->
                    if (index > 0) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.35f))
                    }
                    ThemeEntryRow(
                        theme = theme,
                        onPlayVideo = {
                            playThemeInMainPlayer(
                                movie = movie,
                                theme = theme,
                                preferAudio = false,
                            )
                        },
                        onPlayAudio = {
                            playThemeInMainPlayer(
                                movie = movie,
                                theme = theme,
                                preferAudio = true,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeEntryRow(
    theme: AnimeThemeEntry,
    onPlayVideo: () -> Unit,
    onPlayAudio: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isOp = theme.type == "OP"
    val badgeBg = if (isOp) cs.primaryContainer else cs.tertiaryContainer
    val badgeFg = if (isOp) cs.onPrimaryContainer else cs.onTertiaryContainer
    val hasVideo = !theme.videoUrl.isNullOrBlank()
    val hasAudio = !theme.audioUrl.isNullOrBlank()

    val metaLine =
        buildList {
            theme.episodes.takeIf { it.isNotBlank() }?.let {
                add(AppStrings.get(R.string.fmt_theme_episodes, it))
            }
            theme.tags.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ")

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    onClick =
                        hapticClick {
                            if (hasVideo) onPlayVideo() else if (hasAudio) onPlayAudio()
                        },
                ).padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = badgeBg,
        ) {
            Text(
                text = theme.slug,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }

        Spacer(Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = theme.songTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (theme.artists.isNotBlank()) {
                Text(
                    text = theme.artists,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasVideo) {
                FilledTonalIconButton(
                    onClick = hapticClick { onPlayVideo() },
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        ),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.Play.imageVector,
                        contentDescription = AppStrings.get(R.string.str_theme_play_video),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (hasAudio) {
                FilledTonalIconButton(
                    onClick = hapticClick { onPlayAudio() },
                    modifier = Modifier.size(36.dp),
                    colors =
                        IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = cs.secondaryContainer,
                            contentColor = cs.onSecondaryContainer,
                        ),
                ) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.HeadphonesRound.imageVector,
                        contentDescription = AppStrings.get(R.string.str_theme_play_audio),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun playThemeInMainPlayer(
    movie: Movie?,
    theme: AnimeThemeEntry,
    preferAudio: Boolean,
) {
    val servers =
        buildList {
            theme.videoUrl?.takeIf { it.isNotBlank() }?.let { url ->
                val resLabel = if (theme.resolution > 0) "${theme.resolution}p" else AppStrings.get(R.string.str_theme_video_label)
                val fullLabel =
                    if (theme.tags.isNotBlank()) {
                        "${AppStrings.get(R.string.str_theme_video_label)} · ${theme.tags}"
                    } else {
                        "${AppStrings.get(R.string.str_theme_video_label)} · $resLabel"
                    }
                add(
                    Server(
                        id = ANIMETHEMES_VIDEO_SERVER_ID,
                        link = url,
                        quality = resLabel,
                        name = fullLabel,
                        type = "direct",
                        domain = ANIMETHEMES_SERVER_DOMAIN,
                    ),
                )
            }
            theme.audioUrl?.takeIf { it.isNotBlank() }?.let { url ->
                val audioLabel = AppStrings.get(R.string.str_theme_audio_only)
                add(
                    Server(
                        id = ANIMETHEMES_AUDIO_SERVER_ID,
                        link = url,
                        quality = audioLabel,
                        name = "$audioLabel · OGG",
                        type = "direct",
                        domain = ANIMETHEMES_SERVER_DOMAIN,
                    ),
                )
            }
        }
    if (servers.isEmpty()) return

    val initialIdx =
        if (preferAudio) {
            servers.indexOfFirst { it.id == ANIMETHEMES_AUDIO_SERVER_ID }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
    val animeTitle = movie?.title?.trim().orEmpty()
    val themeSubtitle =
        if (theme.artists.isNotBlank()) {
            "${theme.slug} · ${theme.songTitle} — ${theme.artists}"
        } else {
            "${theme.slug} · ${theme.songTitle}"
        }
    val displayTitle =
        if (animeTitle.isNotBlank()) {
            "$animeTitle - ${theme.slug} · ${theme.songTitle}"
        } else {
            themeSubtitle
        }
    val poster =
        movie?.image_poster?.takeIf { it.isNotBlank() }
            ?: movie?.image_cover?.takeIf { it.isNotBlank() }

    MiniPlayerController.openDirect(
        mediaId = theme.id,
        title = displayTitle,
        subtitle = themeSubtitle,
        animeTitle = animeTitle.ifBlank { theme.songTitle },
        servers = servers,
        initialServerIndex = initialIdx,
        movieId = movie?.id,
        poster = poster,
    )
}
