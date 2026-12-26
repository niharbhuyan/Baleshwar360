package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

data class CivicGrievanceDraftResult(
    val category: String,
    val severity: String,
    val suggestedWard: String,
    val issueTitle: String,
    val formalEnglishPetition: String,
    val formalOdiaPetition: String,
    val recommendedDepartment: String
)

data class OdiaSignboardTranslationResult(
    val sourceType: String,
    val detectedScriptText: String,
    val englishTranslation: String,
    val odiaSummary: String,
    val phoneticPronunciation: String,
    val localContextTip: String
)

/**
 * Multimodal Firebase AI Logic (Gemini) service for:
 * 1. AI Civic Photo & Odia Voice Grievance Drafter (structured JSON output via Schema.obj)
 * 2. AI Odia Signboard, Menu & Temple Inscription Vision Translator
 *
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with automatic failover to
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) under split timeouts.
 */
class BalasoreVisionAiService {

    companion object {
        private const val TAG = "BalasoreVisionAi"
        private const val PRIMARY_MODEL_ID = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        @Volatile
        private var instance: BalasoreVisionAiService? = null

        fun getInstance(): BalasoreVisionAiService {
            return instance ?: synchronized(this) {
                instance ?: BalasoreVisionAiService().also { instance = it }
            }
        }
    }

    private val grievanceSchema = Schema.obj(
        properties = mapOf(
            "category" to Schema.string("Issue category such as Road & Pothole, Drainage & Waterlogging, Streetlight & TPNODL Power, Sanitation & Garbage, Drinking Water (WATCO), or Coastal Erosion"),
            "severity" to Schema.string("One of: LOW, MEDIUM, HIGH, EMERGENCY"),
            "suggestedWard" to Schema.string("Likely Balasore Municipality ward or block name"),
            "issueTitle" to Schema.string("Concise formal issue headline under 90 characters"),
            "formalEnglishPetition" to Schema.string("Formal bilingual civic petition in English addressed to Balasore Municipality / Collectorate Janashunani"),
            "formalOdiaPetition" to Schema.string("Formal civic petition in Odia script (ଓଡ଼ିଆ) addressed to ବାଲେଶ୍ୱର ଜିଲ୍ଲାପାଳ / ପୌରପାଳିକା ଜନଶୁଣାଣି"),
            "recommendedDepartment" to Schema.string("Assigned local department such as BMC Engineering, TPNODL, WATCO, or PWD Balasore")
        )
    )

    private val signboardSchema = Schema.obj(
        properties = mapOf(
            "sourceType" to Schema.string("Detected item type such as OSRTC Bus Board, Temple Inscription, Street Sign, Rural Market Rate List, or Shop Menu"),
            "detectedScriptText" to Schema.string("Exact Odia or bilingual text transcribed from the image or input"),
            "englishTranslation" to Schema.string("Clear, natural English translation"),
            "odiaSummary" to Schema.string("Helpful explanation in simple Odia script (ଓଡ଼ିଆ)"),
            "phoneticPronunciation" to Schema.string("Easy-to-read Romanized pronunciation guide for visitors"),
            "localContextTip" to Schema.string("Practical Balasore local tip (e.g., bus route direction, temple darshan etiquette, or local dish/price note)")
        )
    )

    private fun buildStructuredModel(
        modelId: String,
        thinkingLevel: ThinkingLevel,
        schema: Schema
    ) = Firebase.ai.generativeModel(
        modelName = modelId,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        }
    )

    private val primaryGrievanceModel by lazy {
        buildStructuredModel(PRIMARY_MODEL_ID, ThinkingLevel.LOW, grievanceSchema)
    }
    private val fallbackGrievanceModel by lazy {
        buildStructuredModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL, grievanceSchema)
    }

    private val primarySignboardModel by lazy {
        buildStructuredModel(PRIMARY_MODEL_ID, ThinkingLevel.LOW, signboardSchema)
    }
    private val fallbackSignboardModel by lazy {
        buildStructuredModel(FALLBACK_MODEL_ID, ThinkingLevel.MINIMAL, signboardSchema)
    }

    private suspend fun generateStructuredJsonWithFailover(
        primaryModel: com.google.firebase.ai.GenerativeModel,
        fallbackModel: com.google.firebase.ai.GenerativeModel,
        bitmap: Bitmap?,
        promptText: String
    ): String {
        val inputContent = content {
            if (bitmap != null) {
                image(bitmap)
            }
            text(promptText)
        }
        try {
            val primaryResponse = withTimeout(PRIMARY_TIMEOUT_MS) {
                primaryModel.generateContent(inputContent)
            }
            val primaryText = primaryResponse.text?.trim().orEmpty()
            if (primaryText.isNotBlank()) return primaryText
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Primary vision model timed out; failing over to $FALLBACK_MODEL_ID")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary vision model failed (${e.message}); failing over to $FALLBACK_MODEL_ID")
        }

        val fallbackResponse = withTimeout(FALLBACK_TIMEOUT_MS) {
            fallbackModel.generateContent(inputContent)
        }
        return fallbackResponse.text?.trim().orEmpty()
    }

    suspend fun draftCivicGrievance(
        bitmap: Bitmap?,
        voiceOrTextNotes: String,
        wardHint: String
    ): Result<CivicGrievanceDraftResult> = withContext(Dispatchers.IO) {
        try {
            if (bitmap == null && voiceOrTextNotes.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please attach a civic issue photo or describe the issue via voice/text.")
                )
            }

            val scaledBitmap = bitmap?.let { scaleBitmapForAi(it, maxDimension = 1024) }
            val promptText = buildString {
                appendLine("You are an AI Civic Grievance Drafter for Balasore (Baleshwar), Odisha.")
                appendLine("Analyze the attached photo (if present) and the citizen's voice/text notes.")
                appendLine("Ward / Location hint: ${wardHint.ifBlank { "Balasore Town" }}")
                appendLine("Citizen notes: ${voiceOrTextNotes.ifBlank { "Analyze the defect visible in the photo." }}")
                appendLine("Return strict JSON matching the schema with a clear English petition AND an authentic Odia (ଓଡ଼ିଆ) petition suitable for Balasore Municipality Civic Eye and Collectorate Janashunani.")
            }

            val rawJson = generateStructuredJsonWithFailover(
                primaryModel = primaryGrievanceModel,
                fallbackModel = fallbackGrievanceModel,
                bitmap = scaledBitmap,
                promptText = promptText
            )

            if (rawJson.isBlank()) {
                return@withContext Result.failure(Exception("AI returned an empty grievance draft. Please try again."))
            }

            val json = JSONObject(rawJson)
            val result = CivicGrievanceDraftResult(
                category = json.optString("category", "Road & Civic Infrastructure").ifBlank { "Road & Civic Infrastructure" },
                severity = json.optString("severity", "HIGH").uppercase().let {
                    if (it in listOf("LOW", "MEDIUM", "HIGH", "EMERGENCY")) it else "MEDIUM"
                },
                suggestedWard = json.optString("suggestedWard", wardHint.ifBlank { "Ward 14 - Balasore" }),
                issueTitle = json.optString("issueTitle", "Civic Infrastructure Repair Request"),
                formalEnglishPetition = json.optString("formalEnglishPetition", ""),
                formalOdiaPetition = json.optString("formalOdiaPetition", ""),
                recommendedDepartment = json.optString("recommendedDepartment", "Balasore Municipality Grievance Cell")
            )
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "draftCivicGrievance failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun translateOdiaSignboard(
        bitmap: Bitmap?,
        manualText: String
    ): Result<OdiaSignboardTranslationResult> = withContext(Dispatchers.IO) {
        try {
            if (bitmap == null && manualText.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please pick a signboard/menu photo or enter Odia text to translate.")
                )
            }

            val scaledBitmap = bitmap?.let { scaleBitmapForAi(it, maxDimension = 1024) }
            val promptText = buildString {
                appendLine("You are an expert Odia-English Vision Translator specializing in Balasore, Odisha.")
                appendLine("Read the attached photo of an Odia signboard, OSRTC bus destination board, temple inscription, or market rate list (and/or user text).")
                if (manualText.isNotBlank()) {
                    appendLine("Additional text or context from user: $manualText")
                }
                appendLine("Return strict JSON matching the schema with accurate transcription, English translation, simple Odia summary, Romanized phonetic pronunciation, and a practical Balasore local tip.")
            }

            val rawJson = generateStructuredJsonWithFailover(
                primaryModel = primarySignboardModel,
                fallbackModel = fallbackSignboardModel,
                bitmap = scaledBitmap,
                promptText = promptText
            )

            if (rawJson.isBlank()) {
                return@withContext Result.failure(Exception("AI returned an empty translation. Please try a clearer photo."))
            }

            val json = JSONObject(rawJson)
            val result = OdiaSignboardTranslationResult(
                sourceType = json.optString("sourceType", "Odia Signboard"),
                detectedScriptText = json.optString("detectedScriptText", manualText.ifBlank { "—" }),
                englishTranslation = json.optString("englishTranslation", ""),
                odiaSummary = json.optString("odiaSummary", ""),
                phoneticPronunciation = json.optString("phoneticPronunciation", ""),
                localContextTip = json.optString("localContextTip", "")
            )
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "translateOdiaSignboard failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val scale = maxDimension.toFloat() / max(width, height).toFloat()
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }
}
