package com.uwu.animex.data.api

data class TenraiRecommendation(
    val malId: Int,
    val title: String,
    val votes: Int,
)

data class TenraiEpisodeFlags(
    val filler: Set<Int> = emptySet(),
    val recap: Set<Int> = emptySet(),
) {
    val hasAny: Boolean get() = filler.isNotEmpty() || recap.isNotEmpty()

    fun isFiller(episodeNumber: Int?): Boolean = episodeNumber != null && episodeNumber in filler

    fun isRecap(episodeNumber: Int?): Boolean = episodeNumber != null && episodeNumber in recap
}

data class TenraiEpisodeInfo(
    val number: Int,
    val title: String? = null,
    val aired: String? = null,
    val score: Double? = null,
    val filler: Boolean = false,
    val recap: Boolean = false,
)

data class TenraiRelationEntry(
    val malId: Int,
    val type: String,
    val name: String,
)

data class TenraiRelationGroup(
    val relation: String,
    val entries: List<TenraiRelationEntry>,
)

data class TenraiExternalLink(
    val name: String,
    val url: String,
)

data class TenraiAnimeFull(
    val malId: Int,
    val title: String,
    val titleEnglish: String? = null,
    val synopsis: String? = null,
    val posterUrl: String? = null,
    val score: Double? = null,
    val scoredBy: Int? = null,
    val rank: Int? = null,
    val popularity: Int? = null,
    val members: Int? = null,
    val favorites: Int? = null,
    val type: String? = null,
    val status: String? = null,
    val episodes: Int? = null,
    val year: Int? = null,
    val season: String? = null,
    val studios: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val openings: List<String> = emptyList(),
    val endings: List<String> = emptyList(),
    val relations: List<TenraiRelationGroup> = emptyList(),
    val external: List<TenraiExternalLink> = emptyList(),
)

data class TenraiScoreBucket(
    val score: Int,
    val votes: Int,
    val percentage: Double,
)

data class TenraiStatistics(
    val watching: Int = 0,
    val completed: Int = 0,
    val onHold: Int = 0,
    val dropped: Int = 0,
    val planToWatch: Int = 0,
    val total: Int = 0,
    val scores: List<TenraiScoreBucket> = emptyList(),
) {
    val hasData: Boolean get() = total > 0 || scores.isNotEmpty()
}

data class TenraiReview(
    val malId: Int,
    val username: String,
    val score: Int? = null,
    val date: String? = null,
    val review: String,
    val tags: List<String> = emptyList(),
    val isSpoiler: Boolean = false,
    val helpfulCount: Int = 0,
)

data class TenraiVideo(
    val title: String,
    val youtubeId: String,
    val thumbnail: String? = null,
    val kind: String = "PV",
)

data class TenraiStaff(
    val malId: Int,
    val name: String,
    val image: String? = null,
    val positions: List<String> = emptyList(),
)

data class TenraiNews(
    val malId: Int,
    val title: String,
    val url: String,
    val date: String? = null,
    val author: String? = null,
    val excerpt: String? = null,
)

data class TenraiBroadcast(
    val day: String? = null,
    val time: String? = null,
    val timezone: String? = null,
)

data class TenraiAnimeSummary(
    val malId: Int,
    val title: String,
    val titleEnglish: String? = null,
    val posterUrl: String? = null,
    val synopsis: String? = null,
    val score: Double? = null,
    val type: String? = null,
    val status: String? = null,
    val year: Int? = null,
    val season: String? = null,
    val episodes: Int? = null,
    val genres: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val members: Int? = null,
    val favorites: Int? = null,
    val broadcast: TenraiBroadcast? = null,
)
