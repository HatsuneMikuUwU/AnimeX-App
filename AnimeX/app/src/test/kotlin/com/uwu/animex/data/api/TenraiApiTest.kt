package com.uwu.animex.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TenraiApiTest {
    @Test
    fun parseRecommendations_sortsByVotesAndDeduplicates() {
        val json =
            """
            {
              "data": [
                {
                  "entry": { "mal_id": 6, "title": "Trigun" },
                  "votes": 42
                },
                {
                  "entry": { "mal_id": 205, "title": "Samurai Champloo" },
                  "votes": 122
                },
                {
                  "entry": { "mal_id": 6, "title": "Trigun" },
                  "votes": 50
                },
                {
                  "entry": { "mal_id": 0, "title": "Invalid Id" },
                  "votes": 10
                },
                {
                  "entry": { "mal_id": 99, "title": "   " },
                  "votes": 5
                }
              ]
            }
            """.trimIndent()

        val parsed = TenraiApi.parseRecommendations(json)
        assertEquals(2, parsed.size)
        assertEquals(TenraiRecommendation(malId = 205, title = "Samurai Champloo", votes = 122), parsed[0])
        assertEquals(TenraiRecommendation(malId = 6, title = "Trigun", votes = 50), parsed[1])
    }

    @Test
    fun parseRecommendations_handlesMalformedAndEmptyJson() {
        assertTrue(TenraiApi.parseRecommendations("").isEmpty())
        assertTrue(TenraiApi.parseRecommendations("not-json").isEmpty())
        assertTrue(TenraiApi.parseRecommendations("""{"data":[]}""").isEmpty())
    }

    @Test
    fun parseEpisodeNumbersPage_extractsEpisodeIdsAndPagination() {
        val json =
            """
            {
              "pagination": { "last_visible_page": 2, "has_next_page": true },
              "data": [
                { "mal_id": 26, "title": "Filler Ep 1", "filler": true },
                { "mal_id": 97, "title": "Filler Ep 2", "filler": true },
                { "mal_id": 0, "title": "Invalid", "filler": true }
              ]
            }
            """.trimIndent()

        val (ids, hasNext) = TenraiApi.parseEpisodeNumbersPage(json)
        assertEquals(setOf(26, 97), ids)
        assertTrue(hasNext)

        val (emptyIds, emptyNext) = TenraiApi.parseEpisodeNumbersPage(
            """{"pagination":{"has_next_page":false},"data":[]}""",
        )
        assertTrue(emptyIds.isEmpty())
        assertFalse(emptyNext)
    }

    @Test
    fun episodeFlags_checksFillerAndRecapCorrectly() {
        val flags = TenraiEpisodeFlags(filler = setOf(26, 97), recap = setOf(10))
        assertTrue(flags.hasAny)
        assertTrue(flags.isFiller(26))
        assertFalse(flags.isFiller(25))
        assertFalse(flags.isFiller(null))
        assertTrue(flags.isRecap(10))
        assertFalse(flags.isRecap(26))
        assertFalse(TenraiEpisodeFlags().hasAny)
    }

    @Test
    fun communityMatchPercent_scalesSensiblyAcrossVotes() {
        assertEquals(100, SimilarRepo.communityMatchPercent(votes = 122, topVotes = 122))
        assertEquals(100, SimilarRepo.communityMatchPercent(votes = 65, topVotes = 122))
        val mid = SimilarRepo.communityMatchPercent(votes = 20, topVotes = 122)
        val low = SimilarRepo.communityMatchPercent(votes = 2, topVotes = 122)
        assertTrue("Expected mid ($mid) in 75..99", mid in 75..99)
        assertTrue("Expected low ($low) in 70..85", low in 70..85)
        assertTrue("Expected mid ($mid) > low ($low)", mid > low)
        assertEquals(85, SimilarRepo.communityMatchPercent(votes = 1, topVotes = 1))
        assertEquals(85, SimilarRepo.communityMatchPercent(votes = 0, topVotes = 0))
    }
}
