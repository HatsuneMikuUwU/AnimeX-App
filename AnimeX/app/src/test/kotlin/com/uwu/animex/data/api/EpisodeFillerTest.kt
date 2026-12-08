package com.uwu.animex.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeFillerTest {
    @Test
    fun parseJikanEpisodesPageExtractsFillerRecapAndPagination() {
        val json =
            """
            {
              "pagination": {
                "last_visible_page": 2,
                "has_next_page": true
              },
              "data": [
                { "mal_id": 1, "title": "Romance Dawn", "filler": false, "recap": false },
                { "mal_id": 54, "title": "Apis", "filler": true, "recap": false },
                { "mal_id": 55, "title": "Miraculous Creature", "filler": true, "recap": true },
                { "mal_id": 279, "title": "Jump Towards the Falls", "filler": false, "recap": true }
              ]
            }
            """.trimIndent()

        val parsed = parseJikanEpisodesPage(json)
        assertTrue(parsed != null)
        assertEquals(setOf(54, 55), parsed!!.fillerEpisodes)
        assertEquals(setOf(55, 279), parsed.recapEpisodes)
        assertTrue(parsed.hasNextPage)

        val info = FillerInfo(parsed.fillerEpisodes, parsed.recapEpisodes)
        assertTrue(info.hasMarkers)
        assertEquals(2, info.fillerCount)
        assertNull(info.typeOf(1))
        assertEquals(EpisodeCanonType.FILLER, info.typeOf(54))
        assertEquals(EpisodeCanonType.FILLER, info.typeOf(55))
        assertEquals(EpisodeCanonType.RECAP, info.typeOf(279))
        assertTrue(info.isFiller(54))
        assertFalse(info.isFiller(1))
        assertFalse(info.isFiller(null))
    }

    @Test
    fun parseJikanEpisodesPageHandlesInvalidOrEmptyPayloadGracefully() {
        assertNull(parseJikanEpisodesPage("not json"))
        assertNull(parseJikanEpisodesPage("{}"))

        val empty = parseJikanEpisodesPage("""{"pagination":{"has_next_page":false},"data":[]}""")
        assertTrue(empty != null)
        assertFalse(empty!!.hasNextPage)
        assertTrue(empty.fillerEpisodes.isEmpty())
        assertTrue(empty.recapEpisodes.isEmpty())
    }
}
