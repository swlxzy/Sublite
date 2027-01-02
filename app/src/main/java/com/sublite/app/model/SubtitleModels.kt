package com.sublite.app.model

import androidx.compose.ui.graphics.Color
import org.json.JSONObject

enum class SubtitleFormat {
    SRT, ASS, SSA
}

enum class CardStyleTheme(val id: String) {
    SOFT_ROUNDED("soft_rounded"),
    SQUARE("square"),
    WAVY("wavy"),
    LIQUID_GLASS("liquid_glass");

    companion object {
        fun fromId(id: String): CardStyleTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SOFT_ROUNDED
    }
}

data class AssStyle(
    val name: String = "Default",
    val fontName: String = "Arial",
    val fontSize: Float = 54f,
    val primaryColor: Color = Color.White,
    val secondaryColor: Color = Color.Red,
    val outlineColor: Color = Color.Black,
    val backColor: Color = Color(0x64000000),
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikeOut: Boolean = false,
    val scaleX: Float = 100f,
    val scaleY: Float = 100f,
    val spacing: Float = 0f,
    val angle: Float = 0f,
    val borderStyle: Int = 1,
    val outline: Float = 2f,
    val shadow: Float = 1f,
    val alignment: Int = 2,
    val marginL: Int = 20,
    val marginR: Int = 20,
    val marginV: Int = 30
)

data class AssScriptInfo(
    val playResX: Float = 1920f,
    val playResY: Float = 1080f,
    val wrapStyle: Int = 0
)

data class SubtitleCue(
    val id: Long,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val eventType: String = "Dialogue", // Dialogue, Comment, Picture, etc.
    val layer: String = "0",
    val style: String = "Default",
    val name: String = "",
    val marginL: String = "0",
    val marginR: String = "0",
    val marginV: String = "0",
    val effect: String = "",
    val rawFields: List<String> = emptyList(), // Lossless preservation of custom/unknown columns
    val rawLine: String? = null, // Byte-for-byte preservation if untouched
    val isModified: Boolean = false
) {
    val isDialogue: Boolean
        get() = eventType.equals("Dialogue", ignoreCase = true)
}

data class ParseReport(
    val totalRead: Int = 0,
    val errorCount: Int = 0,
    val warnings: List<String> = emptyList()
)

data class SubtitleDocumentMetadata(
    val fileName: String = "",
    val format: SubtitleFormat = SubtitleFormat.SRT,
    val assHeaderLines: List<String> = emptyList(),
    val assFormatColumns: List<String> = listOf(
        "Layer", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text"
    ),
    val scriptInfo: AssScriptInfo = AssScriptInfo(),
    val styles: Map<String, AssStyle> = emptyMap(),
    val parseReport: ParseReport = ParseReport()
)

data class ProjectFolder(
    val id: String,
    val name: String,
    val videoTreeUri: String = "",
    val videoTreeName: String = "",
    val subtitleTreeUri: String = "",
    val subtitleTreeName: String = "",
    val videoUris: List<String> = emptyList(),
    val subtitleUris: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class VideoTrackPrefs(
    val audioTrackId: Int? = null,
    val spuTrackId: Int? = null
)

data class ProjectInfo(
    val id: String,
    val name: String,
    val sourceFileName: String,
    val format: SubtitleFormat,
    val cueCount: Int,
    val videoUri: String = "",
    val folderId: String = "",
    val lastPositionMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastSavedAt: Long = 0L,
    val hasUnexportedChanges: Boolean = false
)

sealed class SaveState {
    data object Idle : SaveState()
    data object Saving : SaveState()
    data class Saved(val timestampMs: Long) : SaveState()
    data class Error(val message: String) : SaveState()
}

enum class DiagnosticFilter {
    ALL, MODIFIED, INVALID_TIME, OVERLAPPING, EMPTY_TEXT, HIGH_CPS
}

data class TrackOption(
    val id: Int,
    val name: String
)

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultModel: String,
    val defaultEndpoint: String,
    val isGeminiNative: Boolean = false
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        defaultModel = "gemini-3.5-flash-lite",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta/models",
        isGeminiNative = true
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        defaultModel = "deepseek-chat",
        defaultEndpoint = "https://api.deepseek.com/chat/completions"
    ),
    ZAI(
        id = "zai",
        displayName = "Z.ai (GLM)",
        defaultModel = "glm-4.5-flash",
        defaultEndpoint = "https://api.z.ai/api/paas/v4/chat/completions"
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultModel = "gpt-4o-mini",
        defaultEndpoint = "https://api.openai.com/v1/chat/completions"
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter (Free / Paid)",
        defaultModel = "google/gemini-2.0-flash-exp:free",
        defaultEndpoint = "https://openrouter.ai/api/v1/chat/completions"
    ),
    GROQ(
        id = "groq",
        displayName = "Groq (Free / Fast)",
        defaultModel = "llama-3.3-70b-versatile",
        defaultEndpoint = "https://api.groq.com/openai/v1/chat/completions"
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom (OpenAI-Compatible)",
        defaultModel = "",
        defaultEndpoint = ""
    );

    companion object {
        fun fromId(id: String): AiProvider =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI
    }
}

data class AppSettings(
    val languageCode: String = "tr",
    val defaultExportTreeUri: String = "",
    val defaultExportFolderName: String = "",
    val autoExportEnabled: Boolean = false,
    val autoExportSuffix: String = "",
    val lastVideoPickerUri: String = "",
    val lastSubtitlePickerUri: String = "",
    val cpsEnabled: Boolean = true,
    val cpsWarningThreshold: Float = 17f,
    val cpsCriticalThreshold: Float = 21f,
    val drawerHandleOpacity: Float = 0.85f,
    val themeId: String = "slate_dark",
    val cardBorderWidthDp: Float = 1f,
    val cardBorderColorHex: String = "",
    val customThemesJson: String = "[]",
    val aiProviderId: String = "gemini",
    val aiApiKeysJson: String = "{}",
    val aiModelsJson: String = "{}",
    val aiCustomBaseUrl: String = "",
    val aiTemperature: Float = 0.45f,
    val aiChunkSize: Int = 25,
    val aiPacingSeconds: Int = 4,
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-3.5-flash-lite",
    val aiTargetLanguage: String = "English",
    val aiCustomPrompt: String = "",
    val originalTextAbove: Boolean = true,
    val subtitleListFontSizeSp: Float = 14f,
    val uiFontScale: Float = 1.0f,
    val accentColorHex: String = "",
    val subtitleTextColorHex: String = "",
    val tabOrder: String = "0,1,2,3,4",
    val aiProviderOrder: String = "gemini,deepseek,zai,openai,openrouter,groq,custom",
    val settingsOrder: String = "language,theme,cps,ai,styles,glossary,export,custom,experimental",
    val lightweightAssPreview: Boolean = true,
    val maxAssPreviewLayers: Int = 24,
    val showExportSection: Boolean = false,
    val defaultExtractTreeUri: String = "",
    val defaultExtractFolderName: String = "",
    val preventDuplicateSubtitles: Boolean = true,
    val mediaSessionRpcEnabled: Boolean = false,
    val videoSoftwareDecode: Boolean = false,
    val cardStyleId: String = "soft_rounded",
    val reducedMotion: Boolean = false,
    val showTimelineInPreview: Boolean = true,
    val tabIndicatorColorHex: String = "",
    val timelineBlockColorHex: String = "",
    val timelinePlayheadColorHex: String = "",
    val subtitleTextContrast: Float = 1.0f,
    val glassVariant: String = "regular", // "regular", "clear", "clear_dimmed"
    val glassTintAlpha: Float = 0.0f,
    val glassInteractive: Boolean = true,
    val glassCustomParams: Boolean = false,
    val glassBlurDp: Float = 2.5f,
    val glassRefractionHeightDp: Float = 12.0f,
    val glassRefractionAmountDp: Float = 26.0f,
    val glassDispersion: Float = 0.0f,
    val glassDimming: Float = 0.0f,
    val glassMagnification: Float = 1.0f,
    val glassSaturation: Float = 1.1f,
    val glassBrightness: Float = 0.5f,
    val glassLightAngle: Float = -45f,
    val glassHighlightIntensity: Float = 1.0f,
    val glassShadowRadiusDp: Float = 30f,
    val glassShadowOffsetDp: Float = 8f,
    val glassShadowOpacity: Float = 0.16f,
    val glassEnabledTabs: String = "0,1,2,3,4",
    val cardBorderAlpha: Float = 1.0f,
    val tabIndicatorAlpha: Float = 0.24f,
    val wavyAmplitudeDp: Float = 3.0f,
    val wavyFrequency: Float = 5.0f,
    val pinnedSettingsKeys: String = "",
    val bgMode: String = "solid", // "solid", "ambient", "photo"
    val bgAmbientAnimated: Boolean = true,
    val bgSolidColorHex: String = "",
    val bgPhotoUri: String = "",
    val bgDimAlpha: Float = 0.28f,
    val bgAmbientSpeed: String = "normal" // "slow", "normal", "fast"
) {
    fun activeCardStyle(): CardStyleTheme = CardStyleTheme.fromId(cardStyleId)

    fun isGlassEnabledForTab(tabId: Int): Boolean {
        if (activeCardStyle() != CardStyleTheme.LIQUID_GLASS) return false
        if (glassEnabledTabs.isBlank()) return false
        return glassEnabledTabs.split(",").any { it.trim().toIntOrNull() == tabId }
    }

    fun activeAiProvider(): AiProvider = AiProvider.fromId(aiProviderId)

    fun apiKeyFor(provider: AiProvider): String {
        val fromMap = runCatching {
            JSONObject(aiApiKeysJson.ifBlank { "{}" }).optString(provider.id, "")
        }.getOrDefault("")
        if (fromMap.isNotBlank()) return fromMap
        return if (provider == AiProvider.GEMINI) geminiApiKey else ""
    }

    fun modelFor(provider: AiProvider): String {
        val fromMap = runCatching {
            JSONObject(aiModelsJson.ifBlank { "{}" }).optString(provider.id, "")
        }.getOrDefault("")
        if (fromMap.isNotBlank()) return fromMap
        return if (provider == AiProvider.GEMINI) {
            geminiModel.ifBlank { provider.defaultModel }
        } else {
            provider.defaultModel
        }
    }

    fun withAiProviderConfig(
        provider: AiProvider,
        apiKey: String,
        model: String,
        customBaseUrl: String = aiCustomBaseUrl,
        temperature: Float = aiTemperature
    ): AppSettings {
        val cleanKey = apiKey.trim()
        val cleanModel = model.trim().ifEmpty { provider.defaultModel }
        val keysObj = runCatching { JSONObject(aiApiKeysJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        keysObj.put(provider.id, cleanKey)
        val modelsObj = runCatching { JSONObject(aiModelsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        modelsObj.put(provider.id, cleanModel)
        return copy(
            aiProviderId = provider.id,
            aiApiKeysJson = keysObj.toString(),
            aiModelsJson = modelsObj.toString(),
            aiCustomBaseUrl = customBaseUrl.trim(),
            aiTemperature = temperature.coerceIn(0f, 1.5f),
            geminiApiKey = if (provider == AiProvider.GEMINI) cleanKey else geminiApiKey,
            geminiModel = if (provider == AiProvider.GEMINI) cleanModel else geminiModel
        )
    }
}

data class AiTranslationState(
    val lastTranslatedIndex: Int = -1,
    val translationCache: Map<String, String> = emptyMap()
)

data class AiTranslationProgress(
    val completed: Int,
    val total: Int,
    val currentStatus: String = ""
)
