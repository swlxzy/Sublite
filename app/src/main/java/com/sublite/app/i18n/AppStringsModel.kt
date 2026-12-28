package com.sublite.app.i18n

import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val nativeName: String) {
    TR("tr", "Türkçe"),
    EN("en", "English"),
    FR("fr", "Français"),
    DE("de", "Deutsch");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TR
    }
}

data class CustomizationStrings(
    val customizationSectionTitle: String,
    val customizationSectionDesc: String,
    val uiFontScaleLabel: String,
    val accentColorLabel: String,
    val subtitleTextColorLabel: String,
    val colorHexPlaceholder: String,
    val tabOrderTitle: String,
    val settingsOrderTitle: String,
    val experimentalCategoryTitle: String = "Experimental",
    val experimentalCategorySubtitle: String = "Wavy theme and performance experiments",
    val assLightweightPreviewTitle: String = "Lightweight ASS Preview",
    val assLightweightPreviewSubtitle: String = "Caps simultaneous heavy typesetting/vector cues during playback",
    val assFxBadgeLabel: String = "FX",
    val aiProviderOrderTitle: String,
    val moveUp: String,
    val moveDown: String,
    val resetOrder: String,
    val addNewStyle: String,
    val newStyleNameLabel: String,
    val newStyleNameExists: String,
    val settingsCardLanguage: String,
    val settingsCardExport: String,
    val settingsCardCps: String,
    val settingsCardAi: String,
    val settingsCardTheme: String,
    val settingsCardStyles: String,
    val settingsCardGlossary: String,
    val settingsCardCustom: String,
    val cardStyleTitle: String = "Card Style",
    val cardStyleDesc: String = "Choose the shape and surface appearance of boxes across the app.",
    val cardStyleSoftRounded: String = "Soft Rounded",
    val cardStyleSquare: String = "Full Square",
    val cardStyleWavy: String = "Wavy Box",
    val cardStyleLiquidGlass: String = "Liquid Glass",
    val reducedMotionTitle: String = "Reduced Motion",
    val reducedMotionDesc: String = "Disable tab bounce, pyramid list reveals, and transition animations.",
    val timelineZoomLabel: String = "Timeline",
    val timelineHint: String = "Load or add subtitles to see timeline blocks",
    val timelineToggleTitle: String = "Show Subtitle Timeline",
    val timelineToggleDesc: String = "Display the zoomable horizontal subtitle timeline below the video preview.",
    val tabIndicatorColorLabel: String = "Active Tab Indicator Color (Hex)",
    val timelineBlockColorLabel: String = "Timeline Block Color (Hex)",
    val timelinePlayheadColorLabel: String = "Timeline Playhead Color (Hex)",
    val themeCopiedToast: String = "Theme JSON copied",
    val editThemeTitle: String = "Edit Custom Theme",
    val timelineLongPressHint: String = "Hold & drag to move • Tap to seek",
    val subtitleTextContrastLabel: String = "Subtitle text contrast"
)

data class LocalizedStrings(
    // Navigation tabs
    val tabPreview: String,
    val tabSubtitles: String,
    val tabCompare: String,
    val tabProjects: String,
    val tabSettings: String,
    val compareHeader: String,
    val compareSyncLabel: String,
    val comparePickPrompt: String,
    val compareSelectFile: String,
    val compareUseActive: String,
    val compareEffectsEnabled: String,
    val compareCopyPlain: String,
    val compareCopyRaw: String,
    val compareInspectTags: String,
    val compareTagsTitle: String,

    // Common
    val cancel: String,
    val save: String,
    val delete: String,
    val close: String,
    val reset: String,
    val apply: String,
    val go: String,
    val ok: String,
    val retry: String,
    val off: String,
    val on: String,

    // Preview tab
    val pickVideoPrompt: String,
    val pickVideo: String,
    val videoLoading: String,
    val play: String,
    val pause: String,
    val editLine: String,
    val noSubtitle: String,
    val noActiveSubtitle: String,
    val tracksAndSync: String,
    val resetLayout: String,
    val openExternalPlayer: String,
    val approxPreviewNotice: (String) -> String,
    val cpsToggleLabel: String,
    val cpsEnabledDesc: String,
    val timingAnalyzer: String,
    val timingAnalyzerTitle: String,
    val skipSignsLabel: String,
    val timingNoIssues: String,
    val applyFixes: (Int) -> String,
    val timingSummaryOverlap: (Int) -> String,
    val timingSummaryTooLong: (Int) -> String,
    val timingSummaryHighCps: (Int) -> String,
    val timingSummaryUnresolved: (Int) -> String,
    val timingSummarySkippedSigns: (Int) -> String,
    val totalLines: (Int) -> String,
    val activeLineBadge: (Int, Int) -> String,

    // Tracks & Sync dialog
    val audioTracksTitle: String,
    val subtitleTracksTitle: String,
    val noAudioTracks: String,
    val noEmbeddedSubtitles: String,
    val audioSyncLabel: String,
    val subtitleSyncLabel: String,
    val syncNote: String,

    // Editor tab
    val searchPlaceholder: String,
    val clear: String,
    val jumpToLine: String,
    val findAndReplace: String,
    val undo: String,
    val redo: String,
    val wholeWord: String,
    val addLine: String,
    val shiftTime: String,
    val sort: String,
    val aiTranslate: String,
    val aiTranslateAll: String,
    val aiTranslateSelected: String,
    val aiTranslateLine: String,
    val filterAll: String,
    val filterModified: String,
    val filterInvalidTime: String,
    val filterOverlapping: String,
    val filterEmpty: String,
    val filterHighCps: String,
    val selectedLinesCount: (Int) -> String,
    val shiftShort: String,
    val totalLinesHint: (Int) -> String,
    val matchedLinesHint: (Int, Int) -> String,
    val activeLineShort: (Int) -> String,
    val emptyEditorHint: String,
    val jumpDialogTitle: String,
    val lineNumberLabel: (Int) -> String,
    val findLabel: String,
    val replaceLabel: String,
    val replaceAll: String,
    val shiftSelectedTitle: (Int) -> String,
    val shiftAllTitle: String,
    val shiftMsLabel: String,
    val addLineTitle: String,
    val startLabel: String,
    val endLabel: String,
    val textLabel: String,
    val add: String,
    val prev: String,
    val next: String,
    val assTextLabel: String,
    val assTagsWarning: String,
    val effectTagsLabel: String,
    val effectTagsHint: String,
    val effectTagsToggleShow: String,
    val effectTagsToggleHide: String,
    val invalidTimeError: String,
    val videoButton: String,
    val aiNoKeyWarning: String,
    val aiTranslatingTitle: String,
    val aiProgressText: (Int, Int) -> String,
    val cpsBadge: (String) -> String,

    // Projects tab
    val projectsHeader: String,
    val activeProjectLabel: String,
    val none: String,
    val sourceLabel: String,
    val formatLabel: String,
    val linesWord: String,
    val ready: String,
    val saving: String,
    val lastSavedPrefix: String,
    val unexportedChanges: String,
    val importCreateTitle: String,
    val openFromFile: String,
    val createEmptyProject: String,
    val exportBackupTitle: String,
    val quickSaveDefaultFolder: String,
    val exportSrtManual: String,
    val exportAssManual: String,
    val autoExportSuffixLabel: String,
    val autoExportSuffixPlaceholder: String,
    val backupTake: String,
    val backupRestore: String,
    val savedProjectsCount: (Int) -> String,
    val updatedPrefix: String,
    val newProjectTitle: String,
    val projectNameLabel: String,
    val create: String,
    val renameProjectTitle: String,
    val newNameLabel: String,
    val deleteProjectTitle: String,
    val deleteProjectConfirm: (String) -> String,
    val srtLossTitle: String,
    val srtLossMessage: String,
    val continueAction: String,

    // Settings tab
    val settingsHeader: String,
    val languageSectionTitle: String,
    val languageSectionDesc: String,
    val exportFolderSectionTitle: String,
    val exportFolderDesc: String,
    val selectedFolderLabel: String,
    val noFolderSelected: String,
    val chooseFolder: String,
    val clearFolder: String,
    val autoExportLabel: String,
    val autoExportDesc: String,
    val cpsSectionTitle: String,
    val cpsWarningLabel: String,
    val cpsCriticalLabel: String,
    val drawerHandleOpacityLabel: String,
    val aiSectionTitle: String,
    val aiSectionDesc: String,
    val aiProviderLabel: String,
    val aiApiKeyLabel: String,
    val aiModelLabel: String,
    val aiCustomBaseUrlLabel: String,
    val aiCustomBaseUrlHint: String,
    val aiTemperatureLabel: String,
    val aiTemperatureHint: String,
    val aiChunkSizeLabel: String,
    val aiChunkInfoTitle: String,
    val aiChunkInfoBody: String,
    val aiPacingLabel: String,
    val aiPacingHint: String,
    val showAllText: String,
    val showLessText: String,
    val geminiApiKeyLabel: String,
    val geminiModelLabel: String,
    val aiTargetLangLabel: String,
    val aiCustomPromptLabel: String,
    val aiCustomPromptHint: String,
    val saveAiSettings: String,
    val testAiConnection: String,
    val themeSectionTitle: String,
    val selectThemeLabel: String,
    val addCustomTheme: String,
    val customThemeJsonLabel: String,
    val cardBorderWidthLabel: String,
    val cardBorderColorLabel: String,
    val assStylesTitle: String,
    val assStylesDesc: String,
    val openAssStyles: String,
    val noAssStyles: String,
    val moveToLineLabel: String,
    val moveButton: String,
    val copyLines: String,
    val pasteLines: String,
    val githubRepoLabel: String,
    val checkUpdatesLabel: String,
    val aboutSectionTitle: String,
    val versionLabel: String,
    val originalTextLabel: String,
    val originalTextAboveLabel: String,
    val originalTextAboveDesc: String,
    val glossaryTitle: String,
    val glossaryDesc: String,
    val glossaryHint: String,
    val openGlossary: String,
    val visualEditorMode: String,
    val visualSizeLabel: String,
    val visualRotZLabel: String,
    val visualRotXLabel: String,
    val visualRotYLabel: String,
    val visualNoActiveCue: String,
    val mediaSessionRpcTitle: String,
    val mediaSessionRpcDesc: String,
    val videoSoftwareDecodeTitle: String,
    val videoSoftwareDecodeDesc: String,
    val subtitleListFontSizeLabel: String,
    val effectTagsReset: String,
    val effectTagsEditHint: String,
    val foldersSectionTitle: String,
    val createFolder: String,
    val folderNameLabel: String,
    val folderVideosLabel: String,
    val folderSubtitlesLabel: String,
    val addVideos: String,
    val addSubtitles: String,
    val linkVideoFolder: String,
    val linkSubtitleFolder: String,
    val allProjectsFilter: String,
    val folderEmptyHint: String,
    val deleteFolderTitle: String,
    val deleteFolderConfirm: (String) -> String,
    val openInPreview: String,
    val customization: CustomizationStrings,

    // Exit dialog
    val exitTitle: String,
    val exitMessage: String,
    val exitButton: String,
    val stayButton: String
) {
    val customizationSectionTitle: String get() = customization.customizationSectionTitle
    val customizationSectionDesc: String get() = customization.customizationSectionDesc
    val uiFontScaleLabel: String get() = customization.uiFontScaleLabel
    val accentColorLabel: String get() = customization.accentColorLabel
    val subtitleTextColorLabel: String get() = customization.subtitleTextColorLabel
    val colorHexPlaceholder: String get() = customization.colorHexPlaceholder
    val tabOrderTitle: String get() = customization.tabOrderTitle
    val settingsOrderTitle: String get() = customization.settingsOrderTitle
    val experimentalCategoryTitle: String get() = customization.experimentalCategoryTitle
    val experimentalCategorySubtitle: String get() = customization.experimentalCategorySubtitle
    val assLightweightPreviewTitle: String get() = customization.assLightweightPreviewTitle
    val assLightweightPreviewSubtitle: String get() = customization.assLightweightPreviewSubtitle
    val assFxBadgeLabel: String get() = customization.assFxBadgeLabel
    val aiProviderOrderTitle: String get() = customization.aiProviderOrderTitle
    val moveUp: String get() = customization.moveUp
    val moveDown: String get() = customization.moveDown
    val resetOrder: String get() = customization.resetOrder
    val addNewStyle: String get() = customization.addNewStyle
    val newStyleNameLabel: String get() = customization.newStyleNameLabel
    val newStyleNameExists: String get() = customization.newStyleNameExists
    val settingsCardLanguage: String get() = customization.settingsCardLanguage
    val settingsCardExport: String get() = customization.settingsCardExport
    val settingsCardCps: String get() = customization.settingsCardCps
    val settingsCardAi: String get() = customization.settingsCardAi
    val settingsCardTheme: String get() = customization.settingsCardTheme
    val settingsCardStyles: String get() = customization.settingsCardStyles
    val settingsCardGlossary: String get() = customization.settingsCardGlossary
    val settingsCardCustom: String get() = customization.settingsCardCustom
    val cardStyleTitle: String get() = customization.cardStyleTitle
    val cardStyleDesc: String get() = customization.cardStyleDesc
    val cardStyleSoftRounded: String get() = customization.cardStyleSoftRounded
    val cardStyleSquare: String get() = customization.cardStyleSquare
    val cardStyleWavy: String get() = customization.cardStyleWavy
    val cardStyleLiquidGlass: String get() = customization.cardStyleLiquidGlass
    val reducedMotionTitle: String get() = customization.reducedMotionTitle
    val reducedMotionDesc: String get() = customization.reducedMotionDesc
    val timelineZoomLabel: String get() = customization.timelineZoomLabel
    val timelineHint: String get() = customization.timelineHint
    val timelineToggleTitle: String get() = customization.timelineToggleTitle
    val timelineToggleDesc: String get() = customization.timelineToggleDesc
    val tabIndicatorColorLabel: String get() = customization.tabIndicatorColorLabel
    val timelineBlockColorLabel: String get() = customization.timelineBlockColorLabel
    val timelinePlayheadColorLabel: String get() = customization.timelinePlayheadColorLabel
    val themeCopiedToast: String get() = customization.themeCopiedToast
    val editThemeTitle: String get() = customization.editThemeTitle
    val timelineLongPressHint: String get() = customization.timelineLongPressHint
    val subtitleTextContrastLabel: String get() = customization.subtitleTextContrastLabel
}

