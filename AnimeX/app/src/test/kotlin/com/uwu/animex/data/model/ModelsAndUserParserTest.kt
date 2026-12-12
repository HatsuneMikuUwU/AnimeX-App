package com.uwu.animex.data.model

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.uwu.animex.data.user.UserApi.Discussion
import com.uwu.animex.data.user.UserProfile
import com.uwu.animex.data.user.parseAuthTokens
import com.uwu.animex.data.user.parseUserApiList
import com.uwu.animex.data.user.unmaskAccountSecret
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelsAndUserParserTest {
    private val gson = Gson()

    @Test
    fun trailerYoutubeUrlNormalizesIdsAndSchemelessLinks() {
        assertNull(Trailer(url_youtube = null).youtubeUrl)
        assertNull(Trailer(url_youtube = "   ").youtubeUrl)
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            Trailer(url_youtube = "dQw4w9WgXcQ").youtubeUrl,
        )
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            Trailer(url_youtube = "http://youtu.be/dQw4w9WgXcQ").youtubeUrl,
        )
        assertEquals(
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            Trailer(url_youtube = "//www.youtube.com/watch?v=dQw4w9WgXcQ").youtubeUrl,
        )
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ",
            Trailer(url_youtube = "youtu.be/dQw4w9WgXcQ").youtubeUrl,
        )
        assertEquals(
            "https://youtube.com/watch?v=dQw4w9WgXcQ",
            Trailer(url_youtube = "youtube.com/watch?v=dQw4w9WgXcQ").youtubeUrl,
        )
    }

    @Test
    fun movieGenreParsesBothLegacyStringAndV527ObjectArray() {
        val v527Json =
            """
            {
              "id": "426",
              "title": "Judul Anime",
              "year": 2024,
              "views": 125430,
              "genre": [
                { "id": "14", "name": "Action" },
                { "id": "7", "name": "Adventure" }
              ]
            }
            """.trimIndent()
        val v527Movie = gson.fromJson(v527Json, Movie::class.java)
        assertEquals("Action, Adventure", v527Movie.genre)
        assertEquals("2024", v527Movie.year)
        assertEquals("125430", v527Movie.views)

        val legacyMovie = gson.fromJson("""{"id":"1","genre":"Fantasy, Drama"}""", Movie::class.java)
        assertEquals("Fantasy, Drama", legacyMovie.genre)

        val stringArrayMovie = gson.fromJson("""{"id":"2","genre":["Action","Sci-Fi"]}""", Movie::class.java)
        assertEquals("Action, Sci-Fi", stringArrayMovie.genre)

        val nullGenreMovie = gson.fromJson("""{"id":"3","genre":null}""", Movie::class.java)
        assertNull(nullGenreMovie.genre)
    }

    @Test
    fun serverIsDirectRecognizesHlsMp4AndDirectTypes() {
        assertTrue(Server(link = "https://cdn.example.com/stream/1", type = "hls").isDirect)
        assertTrue(Server(link = "https://cdn.example.com/stream/2", type = "mp4").isDirect)
        assertTrue(Server(link = "https://cdn.example.com/stream/3", type = "direct").isDirect)
        assertTrue(Server(link = "https://cdn.example.com/video.m3u8", type = "embed").isDirect)
        assertFalse(Server(link = "https://cdn.example.com/embed/123", type = "embed").isDirect)
    }

    @Test
    fun parseAuthTokensExtractsV527TokenEnvelope() {
        val json =
            """
            {
              "status": 200,
              "error": false,
              "data": {
                "tokens": {
                  "guest_token": "guest.jwt.token",
                  "access_token": "access.jwt.token",
                  "refresh_token": "refresh.jwt.token",
                  "expires_in": 600,
                  "refresh_after": 540
                }
              }
            }
            """.trimIndent()
        val now = 1_000_000L
        val parsed = parseAuthTokens(JsonParser.parseString(json).asJsonObject, nowMs = now)
        assertEquals("guest.jwt.token", parsed.guestToken)
        assertEquals("access.jwt.token", parsed.accessToken)
        assertEquals("refresh.jwt.token", parsed.refreshToken)
        assertEquals(now + 600_000L, parsed.expiresAtMs)
        assertEquals(now + 540_000L, parsed.refreshAtMs)

        assertTrue(UserProfile(accessToken = "access.jwt.token").isAuthenticated)
        assertFalse(UserProfile(id = "123", keyClient = "legacy_key").isAuthenticated)
        assertFalse(UserProfile(id = "123").isAuthenticated)
    }

    @Test
    fun episodeIndexExtractsNumericIndexCleanly() {
        assertNull((null as String?).toEpisodeIndex())
        assertNull("   ".toEpisodeIndex())
        assertEquals("12", "Episode 12".toEpisodeIndex())
        assertEquals("12.5", "Season 2 - Ep 12.5".toEpisodeIndex())
        assertEquals("OVA", "OVA".toEpisodeIndex())
    }

    @Test
    fun unmaskAccountSecretRoundTripsAndRejectsMalformedHex() {
        val salt = "com.uwu.animex:v1"
        val key = salt.toByteArray(Charsets.UTF_8)
        val plain = "animex_shared_user"
        val masked =
            plain
                .toByteArray(Charsets.UTF_8)
                .mapIndexed { i, b -> "%02x".format((b.toInt() xor key[i % key.size].toInt()) and 0xff) }
                .joinToString("")

        assertEquals(plain, unmaskAccountSecret(masked, salt))
        assertEquals("", unmaskAccountSecret("", salt))
        assertEquals("", unmaskAccountSecret("abc", salt))
        assertEquals("", unmaskAccountSecret("zzzz", salt))
    }

    @Test
    fun parseUserApiListHandlesJsonNullFieldsWithoutThrowing() {
        val jsonWithNulls =
            """
            {
              "status": 200,
              "data": {
                "list": null,
                "comment": null,
                "items": [
                  { "id": "c1", "text": "Seru banget!" }
                ]
              },
              "list": null
            }
            """.trimIndent()
        val root = JsonParser.parseString(jsonWithNulls).asJsonObject
        val items = parseUserApiList(gson, root, Discussion::class.java)
        assertEquals(1, items.size)
        assertEquals("c1", items.first().id)

        val allNullJson = """{"data":{"list":null,"comment":null},"list":null}"""
        val emptyItems =
            parseUserApiList(gson, JsonParser.parseString(allNullJson).asJsonObject, Discussion::class.java)
        assertTrue(emptyItems.isEmpty())
    }
}
