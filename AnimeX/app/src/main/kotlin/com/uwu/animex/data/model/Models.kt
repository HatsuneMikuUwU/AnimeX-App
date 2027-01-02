package com.uwu.animex.data.model

import com.google.gson.JsonElement
import com.google.gson.TypeAdapter
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.google.gson.stream.JsonWriter
import com.uwu.animex.data.api.AnimeNewsArticle
import com.uwu.animex.data.manra.ManraSummary

class FlexibleGenreAdapter : TypeAdapter<String?>() {
    override fun write(
        out: JsonWriter,
        value: String?,
    ) {
        if (value == null) out.nullValue() else out.value(value)
    }

    override fun read(input: JsonReader): String? =
        when (input.peek()) {
            JsonToken.NULL -> {
                input.nextNull()
                null
            }
            JsonToken.STRING -> input.nextString()
            JsonToken.BEGIN_ARRAY -> {
                val names = ArrayList<String>()
                input.beginArray()
                while (input.hasNext()) {
                    when (input.peek()) {
                        JsonToken.STRING -> {
                            input
                                .nextString()
                                .trim()
                                .takeIf { it.isNotEmpty() }
                                ?.let(names::add)
                        }
                        JsonToken.BEGIN_OBJECT -> {
                            readGenreObjectName(input)?.let(names::add)
                        }
                        JsonToken.NULL -> input.nextNull()
                        else -> input.skipValue()
                    }
                }
                input.endArray()
                names.takeIf { it.isNotEmpty() }?.joinToString(", ")
            }
            JsonToken.BEGIN_OBJECT -> readGenreObjectName(input)
            else -> {
                input.skipValue()
                null
            }
        }

    private fun readGenreObjectName(input: JsonReader): String? {
        var name: String? = null
        input.beginObject()
        while (input.hasNext()) {
            val field = input.nextName()
            if ((field == "name" || field == "title" || field == "label") && input.peek() == JsonToken.STRING) {
                val value = input.nextString().trim()
                if (name == null && value.isNotEmpty()) name = value
            } else {
                input.skipValue()
            }
        }
        input.endObject()
        return name
    }
}

data class Envelope<T>(
    val status: Int? = null,
    val error: Boolean? = null,
    val data: T? = null,
    val message: String? = null,
    val code: String? = null,
)

data class Movie(
    val id: String? = null,
    val title: String? = null,
    val synopsis: String? = null,
    val synonyms: String? = null,
    val image_poster: String? = null,
    val image_cover: String? = null,
    val type: String? = null,
    val year: String? = null,
    val status: String? = null,
    @JsonAdapter(FlexibleGenreAdapter::class)
    val genre: String? = null,
    val studio: String? = null,
    val views: String? = null,
    val favorites: String? = null,
    val aired_start: String? = null,
    val aired_end: String? = null,
    val day: String? = null,
    val time: String? = null,
    val episode_index: String? = null,
    val episode_id: String? = null,
    val episode_title: String? = null,
    val key_time_update: String? = null,
    val key_time: String? = null,
    val season: String? = null,
    val score: String? = null,
    val duration: String? = null,
    val is_fav: JsonElement? = null,
)

data class Episode(
    val id: String? = null,
    val index: String? = null,
    val title: String? = null,
    val image: String? = null,
    val views: String? = null,
    val key_time: String? = null,
    val id_movie: String? = null,
)

data class Server(
    val id: String? = null,
    val link: String? = null,
    val quality: String? = null,
    val name: String? = null,
    val type: String? = null,
    val domain: String? = null,
) {
    val isDirect: Boolean
        get() {
            val l = link.orEmpty().lowercase()
            return type.equals("direct", true) ||
                type.equals("hls", true) ||
                type.equals("mp4", true) ||
                ".mp4" in l ||
                ".m3u8" in l ||
                ".webm" in l ||
                ".ogg" in l
        }
    val qualityValue: Int get() = quality.orEmpty().filter(Char::isDigit).toIntOrNull() ?: 0
}

data class MovieListData(
    val movie: List<Movie>? = null,
)

data class MovieDetailData(
    val movie: Movie? = null,
    val season: List<Movie>? = null,
    val episode: Episode? = null,
    val is_fav: JsonElement? = null,
) {
    val isFavorited: Boolean
        get() {
            val el = movie?.is_fav ?: is_fav ?: return false
            if (!el.isJsonPrimitive) return false
            val p = el.asJsonPrimitive
            return when {
                p.isBoolean -> p.asBoolean
                p.isNumber -> p.asInt == 1
                else -> {
                    val s = p.asString.trim()
                    s == "1" || s.equals("true", ignoreCase = true) || s.equals("Y", ignoreCase = true)
                }
            }
        }
}

data class EpisodeListData(
    val episode: List<Episode>? = null,
)

data class StreamData(
    val episode: Episode? = null,
    val episode_next: Episode? = null,
    val server: List<Server>? = null,
)

data class Trailer(
    val id: String? = null,
    val title: String? = null,
    val url_youtube: String? = null,
    val image: String? = null,
) {
    val youtubeUrl: String?
        get() {
            val raw = url_youtube?.trim()?.takeIf { it.isNotBlank() } ?: return null
            return when {
                raw.startsWith("https://", true) -> raw
                raw.startsWith("http://", true) -> "https://" + raw.substring(7)
                raw.startsWith("//") -> "https:$raw"
                raw.startsWith("www.", true) -> "https://$raw"
                raw.contains("youtu.be/", true) || raw.contains("youtube.com/", true) ->
                    "https://${raw.trimStart('/')}"
                else -> "https://www.youtube.com/watch?v=$raw"
            }
        }
}

data class TrailerListData(
    val trailer: List<Trailer>? = null,
)

data class Slider(
    val id: String? = null,
    val image: String? = null,
    val type: String? = null,
    val link: String? = null,
)

fun String?.toEpisodeIndex(): String? {
    val raw = this?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return Regex("""\d+(?:\.\d+)?""").findAll(raw).lastOrNull()?.value ?: raw
}

data class Cuplix(
    val id: String? = null,
    val caption: String? = null,
    val url_thumbnail: String? = null,
    val id_episode: String? = null,
    val count_views: String? = null,
    val count_likes: String? = null,
    val count_comments: String? = null,
    val anime: String? = null,
    val episode: String? = null,
    val time_start: String? = null,
    val time_end: String? = null,
    val id_movie: String? = null,
    val id_user: String? = null,
    val username: String? = null,
    @SerializedName(value = "pokemon", alternate = ["user_pokemon"]) val pokemon: String? = null,
    val key_time: String? = null,
    val poster: String? = null,
    val episode_poster: String? = null,
    val is_like: String? = null,
) {
    val likedByMe: Boolean get() = is_like?.trim() == "1"
}

data class CuplixListData(
    val fyp: List<Cuplix>? = null,
)

data class CuplixNext(
    val cursor: Map<String, String> = emptyMap(),
    val idFyp: String = "",
    val legacy: Boolean = false,
)

data class HomeData(
    val slider: List<Slider> = emptyList(),
    val update: List<Movie> = emptyList(),
    val hot: List<Movie> = emptyList(),
    val new: List<Movie> = emptyList(),
    val today: List<Movie> = emptyList(),
    val random: List<Movie> = emptyList(),
    val waiting: List<Movie> = emptyList(),
    val popular: List<Movie> = emptyList(),
    val cuplix: List<Cuplix> = emptyList(),
    val cuplixNext: CuplixNext? = null,
    val cuplixToken: Long = 0L,
    val manra: List<ManraSummary> = emptyList(),
    val news: List<AnimeNewsArticle> = emptyList(),
    val newsToken: Long = 0L,
)

data class ExploreItem(
    val id: String? = null,
    val name: String? = null,
    val title: String? = null,
    val label: String? = null,
    val type: String? = null,
    val group: String? = null,
    val image: String? = null,
    val image_poster: String? = null,
    val color: String? = null,
) {
    val displayName: String get() = name ?: title ?: label ?: id.orEmpty()
    val imageUrl: String? get() = image ?: image_poster
    val subtitle: String? get() = type?.takeIf { it.isNotBlank() } ?: group?.takeIf { it.isNotBlank() }
}

data class ExploreData(
    val type: List<ExploreItem> = emptyList(),
    val genre: List<ExploreItem> = emptyList(),
    val studio: List<ExploreItem> = emptyList(),
    val year: List<ExploreItem> = emptyList(),
    val character: List<ExploreItem> = emptyList(),
) {
    val typeOrDefault: List<ExploreItem>
        get() = type.ifEmpty { DEFAULT_TYPES }

    companion object {
        val DEFAULT_TYPES =
            listOf(
                ExploreItem(id = "2", name = "MOVIE"),
                ExploreItem(id = "3", name = "ONA"),
                ExploreItem(id = "4", name = "OVA"),
                ExploreItem(id = "5", name = "LIVE ACTION"),
                ExploreItem(id = "6", name = "SERIES"),
                ExploreItem(id = "7", name = "SPECIAL"),
            )
    }
}

data class MovieArtwork(
    val id: String? = null,
    val image: String? = null,
    val point: String? = null,
    val username: String? = null,
    @SerializedName(value = "pokemon", alternate = ["user_pokemon"]) val pokemon: String? = null,
    val action: String? = null,
    val id_user: String? = null,
    val id_movie: String? = null,
    val rank: String? = null,
    val admin_choice: String? = null,
    val source: String? = null,
    val cover_type: String? = null,
) {
    val pointValue: Int get() = point?.trim()?.toIntOrNull() ?: 0
    val isAdminChoice: Boolean get() = admin_choice.equals("Y", ignoreCase = true)
    val isLiked: Boolean get() = action.equals("Y", ignoreCase = true)
    val isDisliked: Boolean get() = action.equals("N", ignoreCase = true)
    val isAniZip: Boolean get() = source.equals("anizip", ignoreCase = true)
    val isTenrai: Boolean get() = source.equals("tenrai", ignoreCase = true)
    val isExternal: Boolean get() = !source.isNullOrBlank()
}

data class MovieArtworkMine(
    val id: String? = null,
    val image: String? = null,
    val status: String? = null,
    val note: String? = null,
)

data class MovieArtworkPage(
    val items: List<MovieArtwork> = emptyList(),
    val mine: MovieArtworkMine? = null,
)

data class ContributorMedal(
    val id: String? = null,
    val name: String? = null,
    val desc: String? = null,
    val image: String? = null,
)

data class MovieContributor(
    val id: String? = null,
    val id_user: String? = null,
    val username: String? = null,
    val pokemon: String? = null,
    val views: String? = null,
    val likes: String? = null,
    val rank: String? = null,
    val point: String? = null,
    val data_medal: List<ContributorMedal>? = null,
) {
    val rankValue: Int get() = rank?.trim()?.toIntOrNull() ?: 0
}

data class MovieContributorListData(
    val contributor: List<MovieContributor>? = null,
)

data class GlobalChatMessage(
    val id: String? = null,
    @SerializedName(value = "user_id", alternate = ["id_user"])
    val id_user: String? = null,
    @SerializedName(value = "user_name", alternate = ["username"])
    val username: String? = null,
    @SerializedName(value = "user_pokemon", alternate = ["pokemon", "image"])
    val pokemon: String? = null,
    val rank: String? = null,
    val text: String? = null,
    val image_url: String? = null,
    val type: String? = null,
    val time: String? = null,
    val time_hour: String? = null,
    val time_iso: String? = null,
    val time_updated: String? = null,
    val id_chat_replay: String? = null,
    val user_name_replay: String? = null,
    val text_replay: String? = null,
    val image_url_replay: String? = null,
    val movie: Movie? = null,
)

data class AnimeinNotificationBonus(
    val id: String? = null,
    val type: String? = null,
    val value: String? = null,
)

data class AnimeinNotification(
    val id: String? = null,
    val code: String? = null,
    val date: String? = null,
    val message: String? = null,
    val flag_claim: String? = null,
    val flag_read: String? = null,
    val data_bonus: List<AnimeinNotificationBonus>? = null,
) {
    val isClaimed: Boolean
        get() = flag_claim == "1" || flag_claim.equals("true", ignoreCase = true)

    val hasClaimableBonus: Boolean
        get() = !isClaimed && (!data_bonus.isNullOrEmpty() || flag_claim == "0")
}

data class AnimeinSearchUser(
    val id: String,
    val username: String,
    val avatar: String? = null,
    val rank: String? = null,
    val isPro: Boolean = false,
)

data class AnimeinMedal(
    val id: String,
    val name: String,
    val desc: String = "",
    val image: String? = null,
    val active: Boolean = false,
    val progress: String = "",
)

data class AnimeinLoveUser(
    val id: String,
    val userId: String,
    val username: String,
    val avatar: String? = null,
    val rank: String? = null,
    val isPro: Boolean = false,
    val likes: Long = 0L,
    val views: Long = 0L,
)

data class AnimeinProfileGalleryItem(
    val id: String,
    val movieId: String,
    val image: String,
    val type: String = "poster",
    val point: Int = 0,
    val adminChoice: Boolean = false,
)
