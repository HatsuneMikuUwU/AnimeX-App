package com.uwu.animex.data.manra

enum class ManraMode {
    STORY,
    CHOICE,
    ;

    companion object {
        fun fromRaw(raw: String?): ManraMode =
            if (raw.equals("choice", ignoreCase = true)) CHOICE else STORY
    }
}

enum class ManraLineType {
    NARRATION,
    ATMOSPHERIC,
    NPC_ACTION,
    NPC_DIALOG,
    BG_ONLY,
    VIDEO_SHORT,
    CHOOSE,
    NPC_ONLY,
    ;

    companion object {
        fun fromRaw(raw: String?): ManraLineType =
            when (raw?.trim()?.uppercase()) {
                "CHOICE", "CHOOSE" -> CHOOSE
                "NPC_DIALOG" -> NPC_DIALOG
                "NPC_ACTION" -> NPC_ACTION
                "NPC_ONLY" -> NPC_ONLY
                "BG_ONLY" -> BG_ONLY
                "VIDEO_SHORT" -> VIDEO_SHORT
                "ATMOSPHERIC" -> ATMOSPHERIC
                else -> NARRATION
            }
    }
}

data class ManraSummary(
    val id: String,
    val title: String,
    val status: String = "",
    val mode: ManraMode = ManraMode.STORY,
    val synopsis: String = "",
    val airedStart: String = "",
    val airedEnd: String = "",
    val author: String = "",
    val views: String = "0",
    val viewsText: String = "",
    val likes: String = "0",
    val likesText: String = "",
    val liked: Boolean = false,
    val imagePoster: String? = null,
    val imageCover: String? = null,
    val genres: String = "",
    val chapterCount: Int = 0,
) {
    val resolvedViews: String
        get() = viewsText.ifBlank { views }

    val resolvedLikes: String
        get() = likesText.ifBlank { likes }

    val coverOrPoster: String?
        get() = imageCover?.takeIf { it.isNotBlank() } ?: imagePoster?.takeIf { it.isNotBlank() }

    val posterOrCover: String?
        get() = imagePoster?.takeIf { it.isNotBlank() } ?: imageCover?.takeIf { it.isNotBlank() }
}

data class ManraChapter(
    val id: String,
    val index: Int,
    val indexLabel: String,
    val title: String,
    val releaseDate: String = "",
    val views: String = "0",
    val likes: String = "0",
    val imageUrl: String? = null,
    val locked: Boolean = false,
    val finished: Boolean = false,
)

data class ManraCast(
    val castId: String,
    val npcId: String = "",
    val fullName: String,
    val role: String = "Support",
    val likes: String = "0",
    val imageUrl: String? = null,
    val locked: Boolean = false,
)

data class ManraDetail(
    val id: String,
    val title: String,
    val status: String = "",
    val mode: ManraMode = ManraMode.STORY,
    val synopsis: String = "",
    val genres: String = "",
    val airedStart: String = "",
    val airedEnd: String = "",
    val author: String = "",
    val views: String = "0",
    val likes: String = "0",
    val liked: Boolean = false,
    val imageCover: String? = null,
    val imagePoster: String? = null,
    val heroDarkText: Boolean = false,
    val chapters: List<ManraChapter> = emptyList(),
    val casts: List<ManraCast> = emptyList(),
)

data class ManraProgress(
    val chapterId: String = "",
    val lastLineId: String = "",
    val lastLineSequence: Int = 0,
)

data class ManraChoice(
    val id: String,
    val text: String,
    val flag: String? = null,
    val point: Int = 0,
)

data class ManraLine(
    val id: String,
    val sequence: Int,
    val type: ManraLineType,
    val text: String = "",
    val npcName: String = "",
    val npcId: String = "",
    val npcPoseId: String = "",
    val heartLvNpc: Int = 3,
    val imageBgUrl: String? = null,
    val imageNpcUrl: String? = null,
    val soundBgUrl: String? = null,
    val videoUrl: String? = null,
    val videoUseSound: Boolean = false,
    val choices: List<ManraChoice> = emptyList(),
)

data class ManraPlayData(
    val lines: List<ManraLine> = emptyList(),
    val nextLastLineId: String? = null,
    val chapterLiked: Boolean = false,
    val chapterLikes: Int = 0,
    val commentCount: Int = 0,
)

data class ManraChapterComment(
    val id: String,
    val userId: String = "",
    val username: String = "-",
    val pokemon: String = "025",
    val text: String = "",
    val time: String = "",
    val likeCount: Int = 0,
    val dislikeCount: Int = 0,
    val replyCount: Int = 0,
    val liked: Boolean = false,
    val disliked: Boolean = false,
)

data class ManraChapterCommentPage(
    val items: List<ManraChapterComment> = emptyList(),
    val total: Int = 0,
    val hasMore: Boolean = false,
)

data class ManraCastPanel(
    val castId: String,
    val npcId: String = "",
    val name: String = "",
    val role: String = "",
    val idlePoseUrl: String? = null,
    val shyPoseUrl: String? = null,
    val greeting: String = "",
    val heartLevel: Int = 0,
    val liked: Boolean = false,
    val likes: Int = 0,
    val lineLike: String = "",
    val lineUnlike: String = "",
    val lineCommentClose: String = "",
    val lineGalleryClose: String = "",
)

data class ManraCastGalleryItem(
    val id: String,
    val imageUrl: String,
    val thumbUrl: String,
    val width: Int = 0,
    val height: Int = 0,
    val uploaderName: String = "-",
    val pointCount: Int = 0,
    val upped: Boolean = false,
)

data class ManraCastGalleryPage(
    val items: List<ManraCastGalleryItem> = emptyList(),
    val hasMore: Boolean = false,
)

data class ManraCastComment(
    val id: String,
    val text: String,
    val time: String = "",
    val senderName: String = "-",
    val senderType: String = "user",
    val senderUserId: String = "",
) {
    val isCharacter: Boolean
        get() = senderType.equals("character", ignoreCase = true)
}

data class ManraCastCommentPage(
    val items: List<ManraCastComment> = emptyList(),
    val hasMore: Boolean = false,
)

data class ManraCastGift(
    val id: String,
    val name: String,
    val iconUrl: String? = null,
    val affectionPoint: Int = 0,
    val coinPrice: Int = 0,
    val gemPrice: Int = 0,
    val heartLv: Int = 0,
)
