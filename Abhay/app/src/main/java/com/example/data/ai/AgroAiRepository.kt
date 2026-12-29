package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatTopic
import com.example.data.model.FollowUpQuestion
import com.example.data.model.LeafScan
import com.example.data.model.PreliminaryLeafAnalysis
import com.example.data.model.SeverityLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AgroAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

class AgroAiRepository {

    private val preliminaryQuestionsSchema = Schema.obj(
        properties = mapOf(
            "cropGuess" to Schema.string(
                description = "Likely crop or plant species visible in the photo, or Unknown Plant"
            ),
            "visualSummary" to Schema.string(
                description = "Short 1-2 sentence initial visual observation of the leaf"
            ),
            "questions" to Schema.array(
                description = "3 short clarifying diagnostic questions for the farmer",
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(description = "Short unique key like q1, q2, q3"),
                        "question" to Schema.string(description = "Simple farmer-friendly question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "3 or 4 concise multiple-choice answers"
                        )
                    )
                )
            )
        )
    )

    private val finalDiagnosisSchema = Schema.obj(
        properties = mapOf(
            "cropName" to Schema.string(description = "Identified crop/plant name"),
            "diseaseName" to Schema.string(description = "Detected disease name, or Healthy Leaf if healthy"),
            "isHealthy" to Schema.boolean(description = "True if the plant looks healthy with no disease"),
            "severity" to Schema.enumeration(
                values = listOf("NONE", "LOW", "MODERATE", "SEVERE"),
                description = "Severity level of the disease"
            ),
            "confidencePercent" to Schema.integer(description = "Confidence estimate from 1 to 100"),
            "symptoms" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 clear observed/confirmed symptoms"
            ),
            "causes" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 likely root causes (fungus, watering, climate, pests, nutrients)"
            ),
            "recommendedTreatment" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 practical treatment steps including safe recommended fungicide/action if needed"
            ),
            "homeRemedies" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 low-cost organic or home remedies farmers can use"
            ),
            "preventionTips" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 tips to keep leaves clean and prevent recurrence"
            )
        )
    )

    private fun buildJsonConfig(schema: Schema, level: ThinkingLevel, tokens: Int = 4096) =
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = tokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are Agro Vision, a friendly, practical agricultural scientist helping Indian farmers. " +
                        "Give clear, concise, actionable guidance on efficient irrigation, NPK soil balance, " +
                        "organic home remedies, pest control, and crop management. " +
                        "Always respond strictly in the language requested by the user prompt."
                )
            }
        )

    private val primaryQuestionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildJsonConfig(preliminaryQuestionsSchema, ThinkingLevel.LOW, 4096)
        )
    }

    private val fallbackQuestionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildJsonConfig(preliminaryQuestionsSchema, ThinkingLevel.MINIMAL, 4096)
        )
    }

    private val primaryDiagnosisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildJsonConfig(finalDiagnosisSchema, ThinkingLevel.LOW, 4096)
        )
    }

    private val fallbackDiagnosisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildJsonConfig(finalDiagnosisSchema, ThinkingLevel.MINIMAL, 4096)
        )
    }

    private val primaryVoiceModel by lazy {
        buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackVoiceModel by lazy {
        buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    suspend fun analyzeLeafForQuestions(
        bitmap: Bitmap,
        language: AppLanguage
    ): PreliminaryLeafAnalysis {
        val prompt = content {
            image(bitmap)
            text(
                """
                You are Agro Vision Crop Leaf Doctor. Carefully examine this plant leaf photo.
                Respond in ${language.englishName} (${language.nativeLabel}).
                1. Identify the likely crop/plant name.
                2. Briefly describe what you visually observe on the leaf (spots, yellowing, curling, mildew, insect marks, or healthy).
                3. Ask 3 simple, high-value follow-up questions that help pinpoint the exact disease and solution (for example: spread pattern on other leaves, watering/soil moisture & soil type, plant age or recent weather/climate).
                Keep every question short and offer 3 to 4 crisp tappable options in ${language.englishName}.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryQuestionModel, fallbackQuestionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty analysis. Please try again.")
        }

        val json = JSONObject(jsonText)
        val questionsArray = json.optJSONArray("questions") ?: JSONArray()
        val questions = (0 until questionsArray.length()).mapNotNull { idx ->
            val qObj = questionsArray.optJSONObject(idx) ?: return@mapNotNull null
            val opts = qObj.optJSONArray("options")
            val optionList = if (opts != null) {
                (0 until opts.length()).mapNotNull { i -> opts.optString(i).takeIf { it.isNotBlank() } }
            } else {
                emptyList()
            }
            FollowUpQuestion(
                id = qObj.optString("id", "q${idx + 1}"),
                question = qObj.optString("question"),
                options = optionList
            ).takeIf { it.question.isNotBlank() }
        }

        return PreliminaryLeafAnalysis(
            cropGuess = json.optString("cropGuess", "Crop"),
            visualSummary = json.optString("visualSummary", ""),
            questions = questions
        )
    }

    suspend fun finalizeDiagnosis(
        bitmap: Bitmap,
        imagePath: String,
        language: AppLanguage,
        cropGuess: String,
        answeredQuestions: List<FollowUpQuestion>,
        farmerNote: String
    ): LeafScan {
        val qaBlock = buildString {
            answeredQuestions.forEachIndexed { idx, q ->
                val answer = q.selectedOption.ifBlank { "Not specified" }
                appendLine("${idx + 1}. Q: ${q.question} -> A: $answer")
            }
            if (farmerNote.isNotBlank()) {
                appendLine("Extra farmer note: $farmerNote")
            }
        }.trim()

        val prompt = content {
            image(bitmap)
            text(
                """
                You are Agro Vision Crop Leaf Doctor. Combine the leaf image with the farmer's follow-up answers below to provide an accurate plant disease diagnosis and practical treatment plan.
                Initial crop guess: $cropGuess
                Farmer's answers:
                $qaBlock

                Respond strictly in ${language.englishName} (${language.nativeLabel}) using simple farmer-friendly wording.
                Keep each list item short, clear, and practical. If the photo does not show a diseased leaf or looks healthy, set isHealthy=true and severity="NONE".
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryDiagnosisModel, fallbackDiagnosisModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty diagnosis. Please try again.")
        }

        val json = JSONObject(jsonText)
        return LeafScan(
            timestamp = System.currentTimeMillis(),
            imagePath = imagePath,
            languageCode = language.code,
            cropName = json.optString("cropName", cropGuess),
            diseaseName = json.optString("diseaseName", "Unknown"),
            isHealthy = json.optBoolean("isHealthy", false),
            severity = SeverityLevel.fromRaw(json.optString("severity")),
            confidencePercent = json.optInt("confidencePercent", 80).coerceIn(1, 100),
            qaSummary = qaBlock,
            symptoms = parseStringArray(json.optJSONArray("symptoms")),
            causes = parseStringArray(json.optJSONArray("causes")),
            recommendedTreatment = parseStringArray(json.optJSONArray("recommendedTreatment")),
            homeRemedies = parseStringArray(json.optJSONArray("homeRemedies")),
            preventionTips = parseStringArray(json.optJSONArray("preventionTips"))
        )
    }

    fun streamVoiceAnswer(
        userMessage: String,
        history: List<ChatMessage>,
        language: AppLanguage,
        topic: ChatTopic
    ): Flow<String> = flow {
        val recentHistory = history.takeLast(8).map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
        val contextualPrompt = """
            Language requirement: Reply strictly in ${language.englishName} (${language.nativeLabel}).
            Focus area: ${topic.labelEn}.
            Format as short, easy-to-read sentences or 3-5 brief bullet points suitable for reading aloud via TextToSpeech (avoid markdown symbols like ** or ###).
            Farmer question: $userMessage
        """.trimIndent()

        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryVoiceModel.startChat(history = recentHistory)
                val acc = StringBuilder()
                chat.sendMessageStream(contextualPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        acc.append(delta)
                        emit(acc.toString())
                    }
                }
            }
            if (emittedAny) return@flow
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary voice model timed out; falling back", e)
            if (emittedAny) throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || emittedAny) throw e
            Log.w(TAG, "Primary voice model transient failure; falling back", e)
        }

        withTimeout(FALLBACK_TIMEOUT_MS) {
            val chat = fallbackVoiceModel.startChat(history = recentHistory)
            val acc = StringBuilder()
            chat.sendMessageStream(contextualPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    emit(acc.toString())
                }
            }
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun parseStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            array.optString(i).takeIf { it.isNotBlank() }
        }
    }
}
