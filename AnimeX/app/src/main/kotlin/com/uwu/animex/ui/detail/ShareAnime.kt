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

private const val APP_LINK = "https://github.com/HatsuneMikuUwU/AnimeX-App"

private const val SHARE_LINK = "https://hatsunemikuuwu.github.io/AnimeX-App/anime.html?id="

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
    val genres = movie.genre?.trim()?.takeIf { it.isNotEmpty() }
    val text =
        buildString {
            append(AppStrings.get(R.string.fmt_watch_on_animex, title))
            if (meta.isNotEmpty()) append("\n$meta")
            if (genres != null) append("\n$genres")
            val id = movie.id?.trim()?.takeIf { it.isNotEmpty() }
            if (id != null) append(AppStrings.get(R.string.fmt_n_nopen_in_animex, SHARE_LINK + Uri.encode(id)))
            append("\n\n$APP_LINK")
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
    val link =
        buildString {
            append(SHARE_LINK).append(Uri.encode(movieId))
            append("&ep=").append(Uri.encode(epId))
            if (idx != null) append("&idx=").append(Uri.encode(idx))
            append("&t=").append(Uri.encode(title))
        }
    val text = AppStrings.get(R.string.fmt_watch_on_animex_n_nopen_this, label, link, APP_LINK)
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
    val link =
        buildString {
            append(SHARE_LINK).append(Uri.encode(movieId))
            append("&ep=").append(Uri.encode(epId))
            if (idx != null) append("&idx=").append(Uri.encode(idx))
            append("&t=").append(Uri.encode(title))
            if (startMs > 0L) append("&ms=").append(startMs)
        }
    val captionLine =
        clip.caption
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(title, ignoreCase = true) }
    val text =
        buildString {
            append(AppStrings.get(R.string.fmt_watch_clip_on_animex, label))
            if (captionLine != null) append("\n$captionLine")
            append("\n\nBuka cuplikan ini: $link\n\n$APP_LINK")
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
