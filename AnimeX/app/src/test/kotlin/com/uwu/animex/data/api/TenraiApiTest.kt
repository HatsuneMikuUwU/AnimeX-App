package com.uwu.animex.data.api

import org.junit.Assert.assertEquals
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
