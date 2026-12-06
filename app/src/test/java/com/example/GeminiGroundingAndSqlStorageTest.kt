package com.example

import androidx.room.Database
import androidx.room.Entity
import com.example.data.config.BalasoreApiKeys
import com.example.data.local.AppDatabase
import com.example.data.local.GroundedAiQueryEntity
import com.example.data.remote.GeminiChatModel
import com.example.data.remote.GeminiGroundingService
import com.example.data.remote.GroundingToolMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiGroundingAndSqlStorageTest {

    @Test
    fun testSearchAndMapsGroundingToolsAndModels() {
        assertEquals("gemini-4-hydrogen", GeminiGroundingService.PRIMARY_MODEL_NAME)
        assertEquals("gemini-3.5-flash-lite", GeminiGroundingService.FALLBACK_MODEL_NAME)
        assertEquals("gemini-4-hydrogen", GeminiChatModel.FLASH.modelId)
        assertEquals("gemini-3.5-flash-lite", GeminiChatModel.LITE.modelId)

        assertEquals(1, GeminiGroundingService.toolsForMode(GroundingToolMode.SEARCH_ONLY).size)
        assertEquals(1, GeminiGroundingService.toolsForMode(GroundingToolMode.MAPS_ONLY).size)
        assertEquals(2, GeminiGroundingService.toolsForMode(GroundingToolMode.COMBINED).size)
    }

    @Test
    fun testRoomSqlGroundedAiQueryEntityAndDatabaseSchema() {
        assertTrue(
            "AppDatabase must expose groundedAiQueryDao() for GroundedAiQueryEntity",
            AppDatabase::class.java.methods.any { it.name == "groundedAiQueryDao" }
        )

        val entry = GroundedAiQueryEntity(
            id = "q_chandipur_1",
            query = "Best hotels and hospitals near Chandipur Beach Balasore",
            groundingMode = "COMBINED",
            modelUsed = "gemini-4-hydrogen",
            responseSummary = "Top nearby hotels include OTDC Panthanivas Chandipur and Arpita Beach Resort...",
            searchQueriesJoined = "Chandipur hotels | Balasore hospitals",
            citationsCount = 3,
            mapPlacesCount = 4,
            timestampMs = 1_760_000_000_000L
        )
        assertEquals("q_chandipur_1", entry.id)
        assertEquals("COMBINED", entry.groundingMode)
        assertEquals(3, entry.citationsCount)
        assertEquals(4, entry.mapPlacesCount)
    }

    @Test
    fun testKeylessFirebaseAiLogicStatusSummary() {
        val summary = BalasoreApiKeys.statusSummary()
        val aiEntry = summary.firstOrNull { it.serviceName.contains("Gemini AI", ignoreCase = true) }
        assertNotNull("Gemini AI service entry should exist in status summary", aiEntry)
        assertTrue(
            "Status summary should report Firebase AI Logic Search & Maps grounding",
            aiEntry?.activeProviderDescription?.contains("Firebase AI Logic", ignoreCase = true) == true
        )
    }
}
