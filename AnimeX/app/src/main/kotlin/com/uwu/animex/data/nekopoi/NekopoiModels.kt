package com.uwu.animex.data.nekopoi

data class NekopoiItem(
    val id: Int,
    val title: String,
    val image: String? = null,
    val date: String? = null,
    val description: String? = null,
    val slug: String? = null,
    val type: String? = null,
    val category: String? = null,
) {
    val isSeries: Boolean
        get() = type.equals("hentai", ignoreCase = true) || type.equals("series", ignoreCase = true)
}

data class NekopoiCategorySection(
    val category: String,
    val items: List<NekopoiItem>,
)

data class NekopoiRecent(
    val carousel: List<NekopoiItem>,
    val sections: List<NekopoiCategorySection>,
) {
    val featured: List<NekopoiItem>
        get() =
            (carousel + sections.flatMap { it.items })
                .distinctBy { it.id }
}

data class NekopoiPage(
    val items: List<NekopoiItem>,
    val total: Int,
    val totalPages: Int,
)

data class NekopoiGenre(
    val id: Int,
    val name: String,
    val active: Boolean = true,
)

data class NekopoiDownloadLink(
    val name: String,
    val link: String,
)

data class NekopoiDownloadGroup(
    val type: String,
    val links: List<NekopoiDownloadLink>,
)

data class NekopoiSeriesRef(
    val id: Int,
    val title: String,
    val image: String? = null,
    val content: String? = null,
    val genre: String? = null,
)

data class NekopoiPostDetail(
    val id: Int,
    val title: String,
    val slug: String? = null,
    val date: String? = null,
    val image: String? = null,
    val content: String? = null,
    val note: String? = null,
    val streamNote: String? = null,
    val streams: List<String> = emptyList(),
    val downloads: List<NekopoiDownloadGroup> = emptyList(),
    val series: NekopoiSeriesRef? = null,
)

data class NekopoiSeriesMeta(
    val aliases: String? = null,
    val duration: String? = null,
    val episodeCount: String? = null,
    val producer: String? = null,
    val score: String? = null,
    val status: String? = null,
    val aired: String? = null,
    val genres: List<NekopoiGenre> = emptyList(),
)

data class NekopoiSeriesEpisode(
    val id: Int,
    val title: String,
    val date: String? = null,
    val image: String? = null,
    val slug: String? = null,
)

data class NekopoiSeriesDetail(
    val id: Int,
    val title: String,
    val date: String? = null,
    val image: String? = null,
    val description: String? = null,
    val meta: NekopoiSeriesMeta? = null,
    val episodes: List<NekopoiSeriesEpisode> = emptyList(),
)
