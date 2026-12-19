package com.sublite.app.model

import androidx.compose.ui.graphics.Color

enum class SubtitleFormat {
    SRT, ASS, SSA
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

data class ProjectInfo(
    val id: String,
    val name: String,
    val sourceFileName: String,
    val format: SubtitleFormat,
    val cueCount: Int,
    val videoUri: String = "",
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
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-3.5-flash-lite",
    val aiTargetLanguage: String = "Turkish",
    val aiCustomPrompt: String = "",
    val originalTextAbove: Boolean = true,
    val mediaSessionRpcEnabled: Boolean = false,
    val videoSoftwareDecode: Boolean = false
)

data class AiTranslationState(
    val lastTranslatedIndex: Int = -1,
    val translationCache: Map<String, String> = emptyMap()
)

data class AiTranslationProgress(
    val completed: Int,
    val total: Int,
    val currentStatus: String = ""
)
