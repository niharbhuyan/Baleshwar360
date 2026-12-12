package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class AiItineraryStop(
    val dayLabel: String = "",
    val timeWindow: String = "Flexible",
    val placeName: String = "Balasore Landmark",
    val highlightTip: String = "",
    val tideOrDarshanNote: String = "",
    val estimatedCostInr: String = "Free"
)

data class AiBalasoreItinerary(
    val tripTitle: String,
    val summary: String,
    val tideTimingAdvice: String,
    val stops: List<AiItineraryStop>,
    val localFoodTip: String,
    val modelUsed: String
)

private data class AiItineraryJsonPayload(
    val tripTitle: String? = null,
    val summary: String? = null,
    val tideTimingAdvice: String? = null,
    val localFoodTip: String? = null,
    val stops: List<AiItineraryStop>? = null
)

sealed interface AiItineraryUiState {
    data object Idle : AiItineraryUiState
    data object Loading : AiItineraryUiState
    data class Success(val itinerary: AiBalasoreItinerary) : AiItineraryUiState
    data class Error(val message: String) : AiItineraryUiState
}

/**
 * Keyless Firebase AI Logic service for generating live, tide-aware and temple-darshan-timed
 * Balasore trip & weekend itineraries using Gemini with structured JSON output and automatic failover.
 */
object BalasoreAiItineraryService {

    private const val TAG = "BalasoreAiItinerary"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val itinerarySchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "tripTitle" to Schema.string("Short catchy title for the Balasore itinerary"),
                "summary" to Schema.string("2-sentence practical overview tailored to Balasore weather and tides"),
                "tideTimingAdvice" to Schema.string("Specific Chandipur low-tide & sunset timing recommendation"),
                "localFoodTip" to Schema.string("Must-try Balasore food stop such as Remuna Khira or Chhena Gaja"),
                "stops" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "dayLabel" to Schema.string("Day label such as Day 1 Morning or Day 2 Afternoon"),
                            "timeWindow" to Schema.string("Time slot such as 06:30 AM - 09:00 AM"),
                            "placeName" to Schema.string("Real landmark in Balasore district"),
                            "highlightTip" to Schema.string("Concise actionable activity tip"),
                            "tideOrDarshanNote" to Schema.string("Low-tide walk note or temple darshan timing note"),
                            "estimatedCostInr" to Schema.string("Approximate cost in INR such as Free or ₹150")
                        )
                    ),
                    description = "Ordered itinerary stops across Balasore district"
                )
            )
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = itinerarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun generateStreamedJson(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
            }
        }
        return buffer.toString()
    }

    suspend fun generateBalasoreItinerary(
        duration: String,
        travelStyle: String,
        liveLowTideWindow: String,
        liveWeatherSummary: String,
        goldenHourWindow: String,
        isOdia: Boolean
    ): AiBalasoreItinerary {
        val languageDirective = if (isOdia) {
            "Respond in clear, natural Odia script with familiar English landmark names in brackets where helpful."
        } else {
            "Respond in crisp, practical English."
        }

        val prompt = """
            Build a realistic, locally accurate $duration itinerary for Balasore (Baleshwar) district, Odisha, India.
            Traveler preference: $travelStyle.
            Live Chandipur Low-Tide Safe Walk Window: $liveLowTideWindow.
            Live Weather Outlook: $liveWeatherSummary.
            Sunset Golden-Hour Photography Window: $goldenHourWindow.
            Include real Balasore landmarks such as Chandipur Beach, Panchalingeswar Shrine, Emami Jagannath Temple, Khirochora Gopinath Temple (Remuna), Kuldiha Wildlife Sanctuary, Raibania Fort, Talasari Beach, or Nilagiri as appropriate for $duration.
            Respect temple darshan hours (typically 6:00 AM - 12:30 PM & 4:00 PM - 8:30 PM) and align beach visits with the live Chandipur low-tide window.
            Include 4 to 6 well-paced stops.
            $languageDirective
        """.trimIndent()

        var modelUsed = PRIMARY_MODEL
        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                generateStreamedJson(primaryModel, prompt)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
            modelUsed = FALLBACK_MODEL
            withTimeout(FALLBACK_TIMEOUT_MS) {
                generateStreamedJson(fallbackModel, prompt)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            Log.w(TAG, "Transient failure on $PRIMARY_MODEL; failing over to $FALLBACK_MODEL", e)
            modelUsed = FALLBACK_MODEL
            withTimeout(FALLBACK_TIMEOUT_MS) {
                generateStreamedJson(fallbackModel, prompt)
            }
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty itinerary response.")
        }

        return parseItineraryJson(rawJson, modelUsed)
    }

    internal fun parseItineraryJson(rawJson: String, modelUsed: String): AiBalasoreItinerary {
        val adapter = moshi.adapter(AiItineraryJsonPayload::class.java)
        val payload = adapter.fromJson(rawJson)
            ?: throw IllegalStateException("Unable to parse structured itinerary response.")
        return AiBalasoreItinerary(
            tripTitle = payload.tripTitle?.takeIf { it.isNotBlank() } ?: "Balasore Smart Itinerary",
            summary = payload.summary.orEmpty(),
            tideTimingAdvice = payload.tideTimingAdvice.orEmpty(),
            stops = payload.stops.orEmpty(),
            localFoodTip = payload.localFoodTip?.takeIf { it.isNotBlank() }
                ?: "Try fresh Remuna Khira & Chhena Gaja",
            modelUsed = modelUsed
        )
    }
}
