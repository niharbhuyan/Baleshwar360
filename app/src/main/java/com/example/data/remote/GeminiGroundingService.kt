package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

enum class GroundingToolMode {
    SEARCH_ONLY,
    MAPS_ONLY,
    COMBINED
}

data class WebCitation(
    val title: String,
    val uri: String
)

data class MapPlaceInfo(
    val name: String,
    val address: String? = null,
    val uri: String? = null
)

data class GroundingResponse(
    val text: String,
    val searchQueries: List<String> = emptyList(),
    val citations: List<WebCitation> = emptyList(),
    val mapPlaces: List<MapPlaceInfo> = emptyList(),
    val toolModeUsed: GroundingToolMode = GroundingToolMode.SEARCH_ONLY,
    val model: String = "gemini-4-hydrogen",
    val isSuccess: Boolean = true,
    val errorMessage: String? = null
)

/**
 * Keyless Firebase AI Logic (`Firebase.ai`) grounding service supporting:
 * - Google Search Grounding (`Tool.googleSearch()`)
 * - Google Maps Grounding (`Tool.googleMaps()`)
 * - Combined Search & Maps Grounding
 *
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) as primary with automatic failover
 * to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) under split coroutine timeouts.
 */
class GeminiGroundingService {

    companion object {
        private const val TAG = "GeminiGroundingService"
        const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        @Volatile
        private var instance: GeminiGroundingService? = null

        fun getInstance(): GeminiGroundingService {
            return instance ?: synchronized(this) {
                instance ?: GeminiGroundingService().also { instance = it }
            }
        }

        internal fun toolsForMode(mode: GroundingToolMode): List<Tool> = when (mode) {
            GroundingToolMode.SEARCH_ONLY -> listOf(Tool.googleSearch())
            GroundingToolMode.MAPS_ONLY -> listOf(Tool.googleMaps())
            GroundingToolMode.COMBINED -> listOf(Tool.googleSearch(), Tool.googleMaps())
        }

        internal fun extractGroundingMetadata(
            response: GenerateContentResponse
        ): Triple<List<String>, List<WebCitation>, List<MapPlaceInfo>> {
            val metadata = response.candidates.firstOrNull()?.groundingMetadata
                ?: return Triple(emptyList(), emptyList(), emptyList())

            val searchQueries = metadata.webSearchQueries
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            val citations = mutableListOf<WebCitation>()
            val mapPlaces = mutableListOf<MapPlaceInfo>()

            metadata.groundingChunks.forEach { chunk ->
                chunk.web?.let { web ->
                    val uri = web.uri?.trim().orEmpty()
                    if (uri.isNotBlank()) {
                        val title = web.title?.trim()?.takeIf { it.isNotBlank() }
                            ?: web.domain?.trim()?.takeIf { it.isNotBlank() }
                            ?: uri
                        citations.add(WebCitation(title = title, uri = uri))
                    }
                }
                chunk.maps?.let { maps ->
                    val name = maps.title?.trim().orEmpty()
                    val uri = maps.uri?.trim()?.takeIf { it.isNotBlank() }
                    val placeId = maps.placeId?.trim()?.takeIf { it.isNotBlank() }
                    if (name.isNotBlank()) {
                        mapPlaces.add(
                            MapPlaceInfo(
                                name = name,
                                address = placeId?.let { "Google Maps Place • $it" },
                                uri = uri
                            )
                        )
                    }
                }
            }

            return Triple(
                searchQueries,
                citations.distinctBy { it.uri },
                mapPlaces.distinctBy { it.name }
            )
        }
    }

    private fun buildModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        tools: List<Tool>,
        systemInstruction: String
    ) = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        tools = tools,
        systemInstruction = systemInstruction.takeIf { it.isNotBlank() }?.let {
            content { text(it) }
        }
    )

    /**
     * Query Gemini via Firebase AI Logic with live Google Search Grounding,
     * Google Maps Grounding, or both.
     */
    suspend fun queryWithGrounding(
        prompt: String,
        toolMode: GroundingToolMode = GroundingToolMode.COMBINED,
        systemInstruction: String = "You are the authoritative Baleshwar 360 Local & Tourism AI Assistant. Provide accurate, up-to-date information regarding Balasore (Baleshwar) district, Chandipur, Kuldiha, Panchalingeswar, Remuna, Nilagiri, local hospitals, schools, colleges, hotels, restaurants, weather, and civic services in Odisha. Ground your answers using the provided Google Search and Google Maps tools."
    ): GroundingResponse = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext GroundingResponse(
                text = "Please enter a question about Balasore places, news, weather, or civic services.",
                toolModeUsed = toolMode,
                model = PRIMARY_MODEL_NAME,
                isSuccess = false,
                errorMessage = "Empty query"
            )
        }

        val tools = toolsForMode(toolMode)

        suspend fun runWithModel(
            modelName: String,
            thinkingLevel: ThinkingLevel,
            timeoutMs: Long
        ): GroundingResponse {
            val model = buildModel(
                modelName = modelName,
                thinkingLevel = thinkingLevel,
                tools = tools,
                systemInstruction = systemInstruction
            )
            val response = withTimeout(timeoutMs) {
                model.generateContent(cleanPrompt)
            }
            val mainText = response.text?.trim().orEmpty()
                .ifBlank { "Grounded response received from Gemini." }
            val (queries, citations, mapPlaces) = extractGroundingMetadata(response)
            return GroundingResponse(
                text = mainText,
                searchQueries = queries,
                citations = citations,
                mapPlaces = mapPlaces,
                toolModeUsed = toolMode,
                model = modelName,
                isSuccess = true
            )
        }

        try {
            return@withContext runWithModel(
                modelName = PRIMARY_MODEL_NAME,
                thinkingLevel = ThinkingLevel.LOW,
                timeoutMs = PRIMARY_TIMEOUT_MS
            )
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME timed out; failing over to $FALLBACK_MODEL_NAME", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary model $PRIMARY_MODEL_NAME failed (${e.message}); failing over to $FALLBACK_MODEL_NAME")
        }

        try {
            return@withContext runWithModel(
                modelName = FALLBACK_MODEL_NAME,
                thinkingLevel = ThinkingLevel.MINIMAL,
                timeoutMs = FALLBACK_TIMEOUT_MS
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Fallback model $FALLBACK_MODEL_NAME timed out", e)
            GroundingResponse(
                text = "Live grounded search timed out. Please check your connection and try again.",
                toolModeUsed = toolMode,
                model = FALLBACK_MODEL_NAME,
                isSuccess = false,
                errorMessage = "Request timed out"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error executing grounded Gemini query: ${e.message}", e)
            GroundingResponse(
                text = "Could not complete live grounded search: ${e.localizedMessage ?: e.message}. Please check network connection.",
                toolModeUsed = toolMode,
                model = FALLBACK_MODEL_NAME,
                isSuccess = false,
                errorMessage = e.localizedMessage ?: e.message
            )
        }
    }
}
