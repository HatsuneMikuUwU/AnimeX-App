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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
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
import com.uwu.animex.data.local.PlayerPrefs
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.Server
import com.uwu.animex.ui.common.defaultPlaceholder
import com.uwu.animex.ui.common.hapticClick
import com.uwu.animex.ui.player.DirectMediaItem
import com.uwu.animex.ui.player.MiniPlayerController
import io.github.wolfeleo2.solaricons.SolarIcons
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
            CardLabel(
                label = AppStrings.get(R.string.str_themes_title),
                icon = SolarIcons.LineDuotone.MusicNote.imageVector,
            )

            if (loading && themes.isEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(2) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = cs.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .defaultPlaceholder(),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth(0.6f)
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
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .defaultPlaceholder(),
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    themes.forEach { theme ->
                        val hasVideo = !theme.videoUrl.isNullOrBlank()
                        ThemeEntryCard(
                            theme = theme,
                            onPlayFullscreen = {
                                playThemeInMainPlayer(
                                    movie = movie,
                                    themes = themes,
                                    theme = theme,
                                    preferAudio = !hasVideo || PlayerPrefs.themeAudioOnly.value,
                                    startExpanded = true,
                                )
                            },
                            onPlayMini = {
                                playThemeInMainPlayer(
                                    movie = movie,
                                    themes = themes,
                                    theme = theme,
                                    preferAudio = !hasVideo || PlayerPrefs.themeAudioOnly.value,
                                    startExpanded = false,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeEntryCard(
    theme: AnimeThemeEntry,
    onPlayFullscreen: () -> Unit,
    onPlayMini: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val isOp = theme.type == "OP"
    val badgeBg = if (isOp) cs.primaryContainer else cs.tertiaryContainer
    val badgeFg = if (isOp) cs.onPrimaryContainer else cs.onTertiaryContainer

    val subLine =
        buildList {
            theme.artists.takeIf { it.isNotBlank() }?.let { add(it) }
            theme.episodes.takeIf { it.isNotBlank() }?.let {
                add(AppStrings.get(R.string.fmt_theme_episodes, it))
            }
        }.joinToString(" · ")

    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        shape = cardShape,
        color = cs.surfaceContainerHighest,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .clickable(onClick = hapticClick { onPlayFullscreen() }),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = badgeBg,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = theme.slug,
                        style =
                            if (theme.slug.length > 4) {
                                MaterialTheme.typography.labelSmall
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = theme.songTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subLine.isNotBlank()) {
                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (theme.tags.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        shape = CircleShape,
                        color = cs.surface,
                    ) {
                        Text(
                            text = theme.tags,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Surface(
                shape = CircleShape,
                color = cs.primary,
                contentColor = cs.onPrimary,
                modifier =
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = hapticClick { onPlayMini() }),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = SolarIcons.LineDuotone.Play.imageVector,
                        contentDescription = AppStrings.get(R.string.str_theme_play_video),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

private fun buildThemeServers(theme: AnimeThemeEntry): List<Server> =
    buildList {
        theme.videoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            val resLabel =
                if (theme.resolution > 0) "${theme.resolution}p" else AppStrings.get(R.string.str_theme_video_label)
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

private fun playThemeInMainPlayer(
    movie: Movie?,
    themes: List<AnimeThemeEntry>,
    theme: AnimeThemeEntry,
    preferAudio: Boolean,
    startExpanded: Boolean = true,
) {
    val animeTitle = movie?.title?.trim().orEmpty()
    val playlist =
        themes.mapNotNull { entry ->
            val entryServers = buildThemeServers(entry)
            if (entryServers.isEmpty()) return@mapNotNull null
            val badge = entry.slug.ifBlank { entry.type }
            val fullTitle =
                if (animeTitle.isNotBlank()) {
                    "$animeTitle - $badge · ${entry.songTitle}"
                } else {
                    "$badge · ${entry.songTitle}"
                }
            val listLabel =
                if (entry.artists.isNotBlank()) {
                    "$badge · ${entry.songTitle} — ${entry.artists}"
                } else {
                    "$badge · ${entry.songTitle}"
                }
            val entryInitialIdx =
                if (entry.videoUrl.isNullOrBlank() || preferAudio) {
                    entryServers.indexOfFirst { it.id == ANIMETHEMES_AUDIO_SERVER_ID }.takeIf { it >= 0 } ?: 0
                } else {
                    0
                }
            DirectMediaItem(
                id = entry.id,
                title = fullTitle,
                label = listLabel,
                badge = badge,
                servers = entryServers,
                initialServerIndex = entryInitialIdx,
            )
        }

    val pickedIdx = playlist.indexOfFirst { it.id == theme.id }
    val pickedItem = playlist.getOrNull(pickedIdx) ?: return
    val servers = pickedItem.servers

    val initialIdx =
        if (preferAudio) {
            servers.indexOfFirst { it.id == ANIMETHEMES_AUDIO_SERVER_ID }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }
    val poster =
        movie?.image_poster?.takeIf { it.isNotBlank() }
            ?: movie?.image_cover?.takeIf { it.isNotBlank() }

    MiniPlayerController.openDirect(
        mediaId = pickedItem.id,
        title = pickedItem.title,
        subtitle = pickedItem.badge,
        animeTitle = animeTitle.ifBlank { theme.songTitle },
        servers = servers,
        initialServerIndex = initialIdx,
        movieId = movie?.id,
        poster = poster,
        startExpanded = startExpanded,
        playlist = playlist,
        playlistIndex = pickedIdx,
    )
}
