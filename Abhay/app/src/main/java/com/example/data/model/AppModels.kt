package com.example.data.model

import java.util.Locale

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val englishName: String,
    val localeTag: String
) {
    ENGLISH("en", "English", "English", "en-IN"),
    HINDI("hi", "हिंदी", "Hindi", "hi-IN"),
    MARATHI("mr", "मराठी", "Marathi", "mr-IN");

    fun toLocale(): Locale = Locale.forLanguageTag(localeTag)

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class SeverityLevel(val labelEn: String, val labelHi: String, val labelMr: String) {
    NONE("Healthy", "स्वस्थ", "निरोगी"),
    LOW("Mild", "हल्का", "सौम्य"),
    MODERATE("Moderate", "मध्यम", "मध्यम"),
    SEVERE("Severe", "गंभीर", "तीव्र");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.HINDI -> labelHi
        AppLanguage.MARATHI -> labelMr
    }

    companion object {
        fun fromRaw(raw: String?): SeverityLevel = when (raw?.trim()?.uppercase()) {
            "NONE", "HEALTHY" -> NONE
            "LOW", "MILD" -> LOW
            "MODERATE", "MEDIUM" -> MODERATE
            "SEVERE", "HIGH" -> SEVERE
            else -> LOW
        }
    }
}

enum class GuideCategory(val labelEn: String, val labelHi: String, val labelMr: String) {
    ALL("All", "सभी", "सर्व"),
    DISEASE("Diseases", "रोग", "रोग"),
    IRRIGATION("Irrigation", "सिंचाई", "सिंचन"),
    NPK("NPK & Soil", "NPK व मिट्टी", "NPK व माती"),
    PESTS("Pests", "कीट", "किडी"),
    TIPS("Daily Tips", "दैनिक टिप्स", "दैनिक टिप्स");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.HINDI -> labelHi
        AppLanguage.MARATHI -> labelMr
    }
}

data class GuideArticle(
    val id: String,
    val category: GuideCategory,
    val titleEn: String,
    val titleHi: String,
    val titleMr: String,
    val summaryEn: String,
    val summaryHi: String,
    val summaryMr: String,
    val pointsEn: List<String>,
    val pointsHi: List<String>,
    val pointsMr: List<String>
) {
    fun title(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.HINDI -> titleHi
        AppLanguage.MARATHI -> titleMr
    }

    fun summary(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> summaryEn
        AppLanguage.HINDI -> summaryHi
        AppLanguage.MARATHI -> summaryMr
    }

    fun points(lang: AppLanguage): List<String> = when (lang) {
        AppLanguage.ENGLISH -> pointsEn
        AppLanguage.HINDI -> pointsHi
        AppLanguage.MARATHI -> pointsMr
    }
}

data class FollowUpQuestion(
    val id: String,
    val question: String,
    val options: List<String>,
    val selectedOption: String = ""
)

data class PreliminaryLeafAnalysis(
    val cropGuess: String,
    val visualSummary: String,
    val questions: List<FollowUpQuestion>
)

data class LeafScan(
    val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val imagePath: String = "",
    val languageCode: String = AppLanguage.ENGLISH.code,
    val cropName: String = "",
    val diseaseName: String = "",
    val isHealthy: Boolean = false,
    val severity: SeverityLevel = SeverityLevel.LOW,
    val confidencePercent: Int = 80,
    val qaSummary: String = "",
    val symptoms: List<String> = emptyList(),
    val causes: List<String> = emptyList(),
    val recommendedTreatment: List<String> = emptyList(),
    val homeRemedies: List<String> = emptyList(),
    val preventionTips: List<String> = emptyList()
)

sealed interface DiagnosisStepState {
    data object SelectPhoto : DiagnosisStepState
    data class AnalyzingQuestions(val imagePath: String) : DiagnosisStepState
    data class AnswerQuestions(
        val imagePath: String,
        val cropGuess: String,
        val visualSummary: String,
        val questions: List<FollowUpQuestion>,
        val farmerNote: String = ""
    ) : DiagnosisStepState
    data class GeneratingDiagnosis(val imagePath: String) : DiagnosisStepState
    data class DiagnosisReady(val report: LeafScan) : DiagnosisStepState
    data class Error(val message: String, val imagePath: String? = null) : DiagnosisStepState
}

enum class ChatTopic(val labelEn: String, val labelHi: String, val labelMr: String) {
    GENERAL("All Topics", "सभी विषय", "सर्व विषय"),
    IRRIGATION("Irrigation", "सिंचाई", "सिंचन"),
    NPK("NPK & Soil", "NPK व मिट्टी", "NPK व माती"),
    PESTS("Pest Control", "कीट नियंत्रण", "कीड नियंत्रण"),
    CROPS("Crop Care", "फसल देखभाल", "पीक काळजी");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> labelEn
        AppLanguage.HINDI -> labelHi
        AppLanguage.MARATHI -> labelMr
    }
}

data class ChatMessage(
    val id: Long = 0L,
    val timestamp: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val languageCode: String = AppLanguage.ENGLISH.code,
    val topic: String = ChatTopic.GENERAL.name,
    val text: String
)
