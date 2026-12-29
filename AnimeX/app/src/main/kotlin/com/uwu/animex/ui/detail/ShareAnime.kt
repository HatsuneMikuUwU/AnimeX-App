package com.uwu.animex.ui.detail

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Cuplix
import com.uwu.animex.data.model.Movie
import com.uwu.animex.data.model.toEpisodeIndex
import com.uwu.animex.ui.cuplix.clipStartTimeMs

private const val SHARE_BASE = "https://hatsunemikuuwu.github.io/AnimeX-App/"
private val COMPACT_TOKEN_RE = Regex("^[\\w-]+$")

private fun buildShareLink(
    movieId: String,
    epId: String? = null,
    epIndex: String? = null,
    startMs: Long = 0L,
): String {
    val cleanIdx = epIndex?.trim()?.takeIf { it.isNotEmpty() }
    val startSec = if (startMs > 0L) startMs / 1_000L else 0L
    val canCompact =
        COMPACT_TOKEN_RE.matches(movieId) &&
            (epId == null || COMPACT_TOKEN_RE.matches(epId)) &&
            (cleanIdx == null || COMPACT_TOKEN_RE.matches(cleanIdx))
    if (canCompact) {
        val token =
            buildString {
                append(movieId)
                if (epId != null) {
                    append('.').append(epId)
                    if (cleanIdx != null || startSec > 0L) {
                        append('.').append(cleanIdx.orEmpty())
                        if (startSec > 0L) append('.').append(startSec)
                    }
                }
            }
        return "$SHARE_BASE?id=$token"
    }
    return buildString {
        append(SHARE_BASE).append("?id=").append(Uri.encode(movieId))
        if (epId != null) {
            append("&ep=").append(Uri.encode(epId))
            if (cleanIdx != null) append("&idx=").append(Uri.encode(cleanIdx))
            if (startMs > 0L) append("&ms=").append(startMs)
        }
    }
}

private fun formatGenres(raw: String?): String? =
    raw
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.take(4)
        ?.takeIf { it.isNotEmpty() }
        ?.joinToString(", ")

internal fun shareAnime(
    context: Context,
    movie: Movie,
) {
    val title = movie.title?.trim().orEmpty()
    if (title.isEmpty()) return
    val meta =
        listOfNotNull(
            movie.type
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.let(AppStrings::animeType),
            movie.year?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" • ")
    val genres = formatGenres(movie.genre)
    val id = movie.id?.trim()?.takeIf { it.isNotEmpty() }
    val text =
        buildString {
            append(AppStrings.get(R.string.fmt_watch_on_animex, title))
            if (meta.isNotEmpty()) append("\n$meta")
            if (genres != null) append("\n$genres")
            if (id != null) append("\n\n").append(buildShareLink(id))
        }
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
    val chooser = Intent.createChooser(send, AppStrings.get(R.string.str_share_anime))
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val _ = runCatching { context.startActivity(chooser) }
}

internal fun shareEpisode(
    context: Context,
    animeTitle: String,
    movieId: String,
    epId: String,
    epIndex: String?,
) {
    val title = animeTitle.trim()
    if (title.isEmpty() || movieId.isBlank() || epId.isBlank()) return
    val idx = epIndex?.trim()?.takeIf { it.isNotEmpty() }
    val label = if (idx != null) "$title - Ep $idx" else title
    val link = buildShareLink(movieId.trim(), epId.trim(), idx)
    val text =
        buildString {
            append(AppStrings.get(R.string.fmt_watch_on_animex, label))
            append("\n\n").append(link)
        }
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, label)
            putExtra(Intent.EXTRA_TEXT, text)
        }
    val chooser = Intent.createChooser(send, AppStrings.get(R.string.str_share_episode))
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val _ = runCatching { context.startActivity(chooser) }
}

internal fun shareCuplix(
    context: Context,
    clip: Cuplix,
) {
    val movieId = clip.id_movie?.trim()?.takeIf { it.isNotEmpty() }
    val epId = clip.id_episode?.trim()?.takeIf { it.isNotEmpty() }
    val title = (clip.anime ?: clip.caption)?.trim().orEmpty()
    if (title.isEmpty()) return
    if (movieId == null || epId == null) {
        shareAnime(context, Movie(id = movieId, title = title))
        return
    }
    val idx = clip.episode.toEpisodeIndex()?.takeIf { it.isNotEmpty() }
    val startMs = clip.clipStartTimeMs()
    val label = if (idx != null) "$title - Ep $idx" else title
    val link = buildShareLink(movieId, epId, idx, startMs)
    val captionLine =
        clip.caption
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(title, ignoreCase = true) }
    val text =
        buildString {
            append(AppStrings.get(R.string.fmt_watch_clip_on_animex, label))
            if (captionLine != null) append("\n$captionLine")
            append("\n\n").append(link)
        }
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, label)
            putExtra(Intent.EXTRA_TEXT, text)
        }
    val chooser = Intent.createChooser(send, AppStrings.get(R.string.str_share_cuplix))
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val _ = runCatching { context.startActivity(chooser) }
}
