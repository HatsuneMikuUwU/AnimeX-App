package com.uwu.animex.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.uwu.animex.R
import com.uwu.animex.data.local.AppStrings
import com.uwu.animex.data.model.Movie
import com.uwu.animex.ui.common.fmtNum
import com.uwu.animex.ui.viewmodel.AnimeScoreInfo
import com.uwu.animex.ui.viewmodel.TrackerLink
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun buildTrackerLinks(
    info: AnimeScoreInfo,
    showMal: Boolean,
    showAni: Boolean,
): List<TrackerLink> {
    val out = mutableListOf<TrackerLink>()
    if (showMal) {
        info.malId?.takeIf { it > 0 }?.let { id ->
            out.add(TrackerLink(site = "MyAnimeList", url = "https://myanimelist.net/anime/$id"))
        }
    }
    if (showAni) {
        val aniUrl = info.aniListSiteUrl ?: info.aniListId?.takeIf { it > 0 }?.let { "https://anilist.co/anime/$it" }
        if (!aniUrl.isNullOrBlank()) {
            out.add(TrackerLink(site = "AniList", url = aniUrl))
        }
        out.addAll(info.externalLinks)
    }
    return out.distinctBy { it.url.trimEnd('/').lowercase(Locale.US) }
}

@Composable
internal fun buildTrackerStatEntries(
    info: AnimeScoreInfo,
    showMal: Boolean,
    showAni: Boolean,
): List<Pair<String, String>> {
    val rankVal =
        when {
            showMal -> info.malRank?.let { "#$it" }
            showAni -> info.aniListRank?.let { "#$it" }
            else -> null
        }

    val popVal =
        when {
            showMal -> info.malPopularity?.let { "#$it" }
            showAni -> info.aniListPopularityRank?.let { "#$it" }
            else -> null
        }

    val membersVal =
        when {
            showMal -> info.malMembers?.let { fmtNum(it.toString()) }
            showAni -> info.aniListMembers?.let { fmtNum(it.toString()) }
            else -> null
        }

    val scoredByVal = if (showMal) info.malScoringUsers?.let { fmtNum(it.toString()) } else null

    val rawSource =
        (if (showMal) info.malSource else null)
            ?: (if (showAni) info.aniListSource else null)
    val sourceVal = rawSource?.let(::formatTrackerSource)
    val ratingVal = if (showMal) info.malRating?.let(::formatMalRating) else null
    val nsfwVal = if (showMal) info.malNsfw?.let(::formatMalNsfw) else null

    val meanScoreVal = if (showAni) info.aniListMeanScore?.let { "$it%" } else null
    val favouritesVal = if (showAni) info.aniListFavourites?.let { fmtNum(it.toString()) } else null
    val trendingVal = if (showAni) info.aniListTrending?.let { fmtNum(it.toString()) } else null
    val countryVal = if (showAni) info.aniListCountry?.let { formatCountry(it) } else null
    val producersVal = if (showAni) info.aniListProducers.takeIf { it.isNotEmpty() }?.joinToString(", ") else null
    val hashtagVal = if (showAni) info.aniListHashtag?.takeIf { it.isNotBlank() } else null
    val licensedVal =
        if (showAni) {
            info.aniListIsLicensed?.let { licensed ->
                AppStrings.get(if (licensed) R.string.str_yes else R.string.str_no)
            }
        } else {
            null
        }
    val adultVal =
        if (showAni && info.aniListIsAdult) {
            AppStrings.get(R.string.str_yes)
        } else {
            null
        }

    return listOfNotNull(
        rankVal?.let { AppStrings.get(R.string.str_rank) to it },
        popVal?.let { AppStrings.get(R.string.str_popularity) to it },
        meanScoreVal?.let { AppStrings.get(R.string.str_mean_score) to it },
        membersVal?.let { AppStrings.get(R.string.str_members) to it },
        favouritesVal?.let { AppStrings.get(R.string.str_favorites) to it },
        trendingVal?.let { AppStrings.get(R.string.str_trending) to it },
        scoredByVal?.let { AppStrings.get(R.string.str_scored_by) to it },
        sourceVal?.let { AppStrings.get(R.string.str_source_material) to it },
        countryVal?.let { AppStrings.get(R.string.str_country_of_origin) to it },
        producersVal?.let { AppStrings.get(R.string.str_producers) to it },
        hashtagVal?.let { AppStrings.get(R.string.str_hashtag) to it },
        licensedVal?.let { AppStrings.get(R.string.str_licensed) to it },
        ratingVal?.let { AppStrings.get(R.string.str_age_rating) to it },
        nsfwVal?.let { AppStrings.get(R.string.str_content_classification) to it },
        adultVal?.let { AppStrings.get(R.string.str_adult_content) to it },
    )
}

internal fun formatCountdown(airingAtSec: Long): String {
    val diff = (airingAtSec - System.currentTimeMillis() / 1000L).coerceAtLeast(0L)
    val days = diff / 86400L
    val hours = (diff % 86400L) / 3600L
    val mins = (diff % 3600L) / 60L
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${mins}m"
        else -> "${mins}m"
    }
}

internal fun formatLocalAiringDate(airingAtSec: Long): String =
    runCatching {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy · HH:mm", Locale.getDefault())
        fmt.format(Date(airingAtSec * 1000L))
    }.getOrDefault("")

internal fun formatMediaFormat(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "TV" -> "TV"
        "TV_SHORT" -> "TV Short"
        "MOVIE" -> "Movie"
        "SPECIAL" -> "Special"
        "OVA" -> "OVA"
        "ONA" -> "ONA"
        "MUSIC" -> "Music"
        "MANGA" -> "Manga"
        "NOVEL" -> "Novel"
        "ONE_SHOT" -> "One-Shot"
        else -> raw.replace('_', ' ').toTitleCase()
    }

internal fun formatSeason(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "WINTER" -> AppStrings.get(R.string.str_season_winter)
        "SPRING" -> AppStrings.get(R.string.str_season_spring)
        "SUMMER" -> AppStrings.get(R.string.str_season_summer)
        "FALL" -> AppStrings.get(R.string.str_season_fall)
        else -> raw.replace('_', ' ').toTitleCase()
    }

internal fun formatCountry(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "JP" -> AppStrings.get(R.string.str_country_japan)
        "CN" -> AppStrings.get(R.string.str_country_china)
        "KR" -> AppStrings.get(R.string.str_country_south_korea)
        "TW" -> AppStrings.get(R.string.str_country_taiwan)
        else -> raw.uppercase(Locale.US)
    }

internal fun formatRelationType(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "ADAPTATION" -> "Adaptation"
        "PREQUEL" -> "Prequel"
        "SEQUEL" -> "Sequel"
        "PARENT" -> "Parent"
        "SIDE_STORY" -> "Side Story"
        "CHARACTER" -> "Character"
        "SUMMARY" -> "Summary"
        "ALTERNATIVE" -> "Alternative"
        "SPIN_OFF" -> "Spin-Off"
        "SOURCE" -> "Source"
        "COMPILATION" -> "Compilation"
        "CONTAINS" -> "Contains"
        "SAME_UNIVERSE" -> "Same Universe"
        "OTHER" -> "Other"
        else -> raw.replace('_', ' ').toTitleCase()
    }

internal fun statusBucketLabel(raw: String): String =
    when (raw.uppercase(Locale.US).trim()) {
        "CURRENT" -> AppStrings.get(R.string.str_watching)
        "COMPLETED" -> AppStrings.get(R.string.str_completed)
        "PLANNING" -> AppStrings.get(R.string.str_planning)
        "PAUSED" -> AppStrings.get(R.string.str_paused)
        "DROPPED" -> AppStrings.get(R.string.str_dropped)
        else -> raw.replace('_', ' ').toTitleCase()
    }

internal fun statusBucketColor(raw: String): Color =
    when (raw.uppercase(Locale.US).trim()) {
        "CURRENT" -> Color(0xFF4CAF50)
        "COMPLETED" -> Color(0xFF2196F3)
        "PLANNING" -> Color(0xFF9C27B0)
        "PAUSED" -> Color(0xFFFF9800)
        "DROPPED" -> Color(0xFFF44336)
        else -> Color(0xFF607D8B)
    }

internal fun formatTrackerSource(raw: String): String =
    when (raw.lowercase(Locale.US).trim()) {
        "manga" -> "Manga"
        "light_novel" -> "Light Novel"
        "web_novel" -> "Web Novel"
        "visual_novel" -> "Visual Novel"
        "novel" -> "Novel"
        "original" -> "Original"
        "video_game", "game" -> "Video Game"
        "4_koma_manga" -> "4-Koma Manga"
        "web_manga" -> "Web Manga"
        "digital_manga" -> "Digital Manga"
        "music" -> "Music"
        "card_game" -> "Card Game"
        "mixed_media", "multimedia_project" -> "Mixed Media"
        "picture_book" -> "Picture Book"
        "live_action" -> "Live Action"
        "book" -> "Book"
        "comic" -> "Comic"
        "other" -> "Other"
        else -> raw.replace('_', ' ').toTitleCase()
    }

internal fun formatMalRating(raw: String): String =
    when (raw.lowercase(Locale.US).trim()) {
        "g" -> "G (All Ages)"
        "pg" -> "PG (Children)"
        "pg_13" -> "PG-13"
        "r" -> "R - 17+"
        "r+" -> "R+ (Mild Nudity)"
        "rx" -> "Rx (Hentai)"
        else -> raw.uppercase(Locale.US)
    }

internal fun formatMalNsfw(raw: String): String? =
    when (raw.lowercase(Locale.US).trim()) {
        "gray" -> "Gray (Mild)"
        "black" -> "Black (NSFW)"
        else -> null
    }
