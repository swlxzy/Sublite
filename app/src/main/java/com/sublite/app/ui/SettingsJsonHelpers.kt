package com.sublite.app.ui

import com.sublite.app.model.AppSettings
import org.json.JSONObject

fun glassParamsToJson(settings: AppSettings): String = JSONObject().apply {
    put("type", "sublite_glass_params")
    put("version", 1)
    put("glassVariant", settings.glassVariant)
    put("glassTintAlpha", settings.glassTintAlpha.toDouble())
    put("glassInteractive", settings.glassInteractive)
    put("glassCustomParams", settings.glassCustomParams)
    put("glassBlurDp", settings.glassBlurDp.toDouble())
    put("glassRefractionHeightDp", settings.glassRefractionHeightDp.toDouble())
    put("glassRefractionAmountDp", settings.glassRefractionAmountDp.toDouble())
    put("glassDispersion", settings.glassDispersion.toDouble())
    put("glassDimming", settings.glassDimming.toDouble())
    put("glassMagnification", settings.glassMagnification.toDouble())
    put("glassSaturation", settings.glassSaturation.toDouble())
    put("glassBrightness", settings.glassBrightness.toDouble())
    put("glassLightAngle", settings.glassLightAngle.toDouble())
    put("glassHighlightIntensity", settings.glassHighlightIntensity.toDouble())
    put("glassShadowRadiusDp", settings.glassShadowRadiusDp.toDouble())
    put("glassShadowOffsetDp", settings.glassShadowOffsetDp.toDouble())
    put("glassShadowOpacity", settings.glassShadowOpacity.toDouble())
    put("glassEnabledTabs", settings.glassEnabledTabs)
}.toString(2)

fun applyGlassParamsJson(settings: AppSettings, rawJson: String): Result<AppSettings> = runCatching {
    val obj = JSONObject(rawJson.trim())
    settings.copy(
        glassVariant = obj.optString("glassVariant", settings.glassVariant),
        glassTintAlpha = obj.optDouble("glassTintAlpha", settings.glassTintAlpha.toDouble()).toFloat().coerceIn(0f, 0.65f),
        glassInteractive = obj.optBoolean("glassInteractive", settings.glassInteractive),
        glassCustomParams = obj.optBoolean("glassCustomParams", true),
        glassBlurDp = obj.optDouble("glassBlurDp", settings.glassBlurDp.toDouble()).toFloat().coerceIn(0f, 40f),
        glassRefractionHeightDp = obj.optDouble("glassRefractionHeightDp", settings.glassRefractionHeightDp.toDouble()).toFloat().coerceIn(0f, 40f),
        glassRefractionAmountDp = obj.optDouble("glassRefractionAmountDp", settings.glassRefractionAmountDp.toDouble()).toFloat().coerceIn(0f, 60f),
        glassDispersion = obj.optDouble("glassDispersion", settings.glassDispersion.toDouble()).toFloat().coerceIn(0f, 2f),
        glassDimming = obj.optDouble("glassDimming", settings.glassDimming.toDouble()).toFloat().coerceIn(0f, 1f),
        glassMagnification = obj.optDouble("glassMagnification", settings.glassMagnification.toDouble()).toFloat().coerceIn(0.8f, 1.5f),
        glassSaturation = obj.optDouble("glassSaturation", settings.glassSaturation.toDouble()).toFloat().coerceIn(0.4f, 2f),
        glassBrightness = obj.optDouble("glassBrightness", settings.glassBrightness.toDouble()).toFloat().coerceIn(0f, 1f),
        glassLightAngle = obj.optDouble("glassLightAngle", settings.glassLightAngle.toDouble()).toFloat().coerceIn(-180f, 180f),
        glassHighlightIntensity = obj.optDouble("glassHighlightIntensity", settings.glassHighlightIntensity.toDouble()).toFloat().coerceIn(0f, 2f),
        glassShadowRadiusDp = obj.optDouble("glassShadowRadiusDp", settings.glassShadowRadiusDp.toDouble()).toFloat().coerceIn(0f, 60f),
        glassShadowOffsetDp = obj.optDouble("glassShadowOffsetDp", settings.glassShadowOffsetDp.toDouble()).toFloat().coerceIn(0f, 24f),
        glassShadowOpacity = obj.optDouble("glassShadowOpacity", settings.glassShadowOpacity.toDouble()).toFloat().coerceIn(0f, 0.6f),
        glassEnabledTabs = obj.optString("glassEnabledTabs", settings.glassEnabledTabs)
    )
}

/**
 * Exports general SubLite preferences to JSON.
 * Intentionally excludes default export folder URI, ASS styles, and glossary.
 */
fun generalSettingsToJson(settings: AppSettings): String = JSONObject().apply {
    put("type", "sublite_general_settings")
    put("version", 1)
    put("languageCode", settings.languageCode)
    put("cpsEnabled", settings.cpsEnabled)
    put("cpsWarningThreshold", settings.cpsWarningThreshold.toDouble())
    put("cpsCriticalThreshold", settings.cpsCriticalThreshold.toDouble())
    put("originalTextAbove", settings.originalTextAbove)
    put("subtitleListFontSizeSp", settings.subtitleListFontSizeSp.toDouble())
    put("uiFontScale", settings.uiFontScale.toDouble())
    put("mediaSessionRpcEnabled", settings.mediaSessionRpcEnabled)
    put("videoSoftwareDecode", settings.videoSoftwareDecode)
    put("reducedMotion", settings.reducedMotion)
    put("showTimelineInPreview", settings.showTimelineInPreview)
    put("drawerHandleOpacity", settings.drawerHandleOpacity.toDouble())
    put("tabOrder", settings.tabOrder)
    put("settingsOrder", settings.settingsOrder)
    put("lightweightAssPreview", settings.lightweightAssPreview)
    put("maxAssPreviewLayers", settings.maxAssPreviewLayers)
    put("showExportSection", settings.showExportSection)
    put("pinnedSettingsKeys", settings.pinnedSettingsKeys)
    put("bgMode", settings.bgMode)
    put("bgAmbientAnimated", settings.bgAmbientAnimated)
    put("bgSolidColorHex", settings.bgSolidColorHex)
    put("bgDimAlpha", settings.bgDimAlpha.toDouble())
    put("bgAmbientSpeed", settings.bgAmbientSpeed)
    // AI Translation config
    put("aiProviderId", settings.aiProviderId)
    put("aiCustomBaseUrl", settings.aiCustomBaseUrl)
    put("aiTemperature", settings.aiTemperature.toDouble())
    put("aiChunkSize", settings.aiChunkSize)
    put("aiPacingSeconds", settings.aiPacingSeconds)
    put("aiTargetLanguage", settings.aiTargetLanguage)
    put("aiCustomPrompt", settings.aiCustomPrompt)
    put("aiProviderOrder", settings.aiProviderOrder)
    // Theme & Appearance
    put("themeId", settings.themeId)
    put("customThemesJson", settings.customThemesJson)
    put("cardStyleId", settings.cardStyleId)
    put("cardBorderWidthDp", settings.cardBorderWidthDp.toDouble())
    put("cardBorderAlpha", settings.cardBorderAlpha.toDouble())
    put("cardBorderColorHex", settings.cardBorderColorHex)
    put("accentColorHex", settings.accentColorHex)
    put("subtitleTextColorHex", settings.subtitleTextColorHex)
    put("subtitleTextContrast", settings.subtitleTextContrast.toDouble())
    put("tabIndicatorColorHex", settings.tabIndicatorColorHex)
    put("tabIndicatorAlpha", settings.tabIndicatorAlpha.toDouble())
    put("timelineBlockColorHex", settings.timelineBlockColorHex)
    put("timelinePlayheadColorHex", settings.timelinePlayheadColorHex)
    put("wavyAmplitudeDp", settings.wavyAmplitudeDp.toDouble())
    put("wavyFrequency", settings.wavyFrequency.toDouble())
    // Liquid Glass
    put("glassVariant", settings.glassVariant)
    put("glassTintAlpha", settings.glassTintAlpha.toDouble())
    put("glassInteractive", settings.glassInteractive)
    put("glassCustomParams", settings.glassCustomParams)
    put("glassBlurDp", settings.glassBlurDp.toDouble())
    put("glassRefractionHeightDp", settings.glassRefractionHeightDp.toDouble())
    put("glassRefractionAmountDp", settings.glassRefractionAmountDp.toDouble())
    put("glassDispersion", settings.glassDispersion.toDouble())
    put("glassDimming", settings.glassDimming.toDouble())
    put("glassMagnification", settings.glassMagnification.toDouble())
    put("glassSaturation", settings.glassSaturation.toDouble())
    put("glassBrightness", settings.glassBrightness.toDouble())
    put("glassLightAngle", settings.glassLightAngle.toDouble())
    put("glassHighlightIntensity", settings.glassHighlightIntensity.toDouble())
    put("glassShadowRadiusDp", settings.glassShadowRadiusDp.toDouble())
    put("glassShadowOffsetDp", settings.glassShadowOffsetDp.toDouble())
    put("glassShadowOpacity", settings.glassShadowOpacity.toDouble())
    put("glassEnabledTabs", settings.glassEnabledTabs)
}.toString(2)

fun applyGeneralSettingsJson(settings: AppSettings, rawJson: String): Result<AppSettings> = runCatching {
    val root = JSONObject(rawJson.trim())
    val obj = root.optJSONObject("appConfig") ?: root
    settings.copy(
        languageCode = obj.optString("languageCode", settings.languageCode),
        cpsEnabled = obj.optBoolean("cpsEnabled", settings.cpsEnabled),
        cpsWarningThreshold = obj.optDouble("cpsWarningThreshold", settings.cpsWarningThreshold.toDouble()).toFloat().coerceIn(5f, 40f),
        cpsCriticalThreshold = obj.optDouble("cpsCriticalThreshold", settings.cpsCriticalThreshold.toDouble()).toFloat().coerceIn(5f, 50f),
        originalTextAbove = obj.optBoolean("originalTextAbove", settings.originalTextAbove),
        subtitleListFontSizeSp = obj.optDouble("subtitleListFontSizeSp", settings.subtitleListFontSizeSp.toDouble()).toFloat().coerceIn(10f, 26f),
        uiFontScale = obj.optDouble("uiFontScale", settings.uiFontScale.toDouble()).toFloat().coerceIn(0.8f, 1.4f),
        mediaSessionRpcEnabled = obj.optBoolean("mediaSessionRpcEnabled", settings.mediaSessionRpcEnabled),
        videoSoftwareDecode = obj.optBoolean("videoSoftwareDecode", settings.videoSoftwareDecode),
        reducedMotion = obj.optBoolean("reducedMotion", settings.reducedMotion),
        showTimelineInPreview = obj.optBoolean("showTimelineInPreview", settings.showTimelineInPreview),
        drawerHandleOpacity = obj.optDouble("drawerHandleOpacity", settings.drawerHandleOpacity.toDouble()).toFloat().coerceIn(0.15f, 1f),
        tabOrder = obj.optString("tabOrder", settings.tabOrder),
        settingsOrder = obj.optString("settingsOrder", settings.settingsOrder),
        lightweightAssPreview = obj.optBoolean("lightweightAssPreview", settings.lightweightAssPreview),
        maxAssPreviewLayers = obj.optInt("maxAssPreviewLayers", settings.maxAssPreviewLayers).coerceIn(8, 120),
        showExportSection = obj.optBoolean("showExportSection", settings.showExportSection),
        pinnedSettingsKeys = obj.optString("pinnedSettingsKeys", settings.pinnedSettingsKeys),
        bgMode = obj.optString("bgMode", settings.bgMode),
        bgAmbientAnimated = obj.optBoolean("bgAmbientAnimated", settings.bgAmbientAnimated),
        bgSolidColorHex = obj.optString("bgSolidColorHex", settings.bgSolidColorHex),
        bgDimAlpha = obj.optDouble("bgDimAlpha", settings.bgDimAlpha.toDouble()).toFloat().coerceIn(0f, 0.85f),
        bgAmbientSpeed = obj.optString("bgAmbientSpeed", settings.bgAmbientSpeed),
        aiProviderId = obj.optString("aiProviderId", settings.aiProviderId),
        aiCustomBaseUrl = obj.optString("aiCustomBaseUrl", settings.aiCustomBaseUrl),
        aiTemperature = obj.optDouble("aiTemperature", settings.aiTemperature.toDouble()).toFloat().coerceIn(0f, 1.5f),
        aiChunkSize = obj.optInt("aiChunkSize", settings.aiChunkSize).coerceIn(5, 100),
        aiPacingSeconds = obj.optInt("aiPacingSeconds", settings.aiPacingSeconds).coerceIn(0, 30),
        aiTargetLanguage = obj.optString("aiTargetLanguage", settings.aiTargetLanguage),
        aiCustomPrompt = obj.optString("aiCustomPrompt", settings.aiCustomPrompt),
        aiProviderOrder = obj.optString("aiProviderOrder", settings.aiProviderOrder),
        themeId = obj.optString("themeId", settings.themeId),
        customThemesJson = obj.optString("customThemesJson", settings.customThemesJson),
        cardStyleId = obj.optString("cardStyleId", settings.cardStyleId),
        cardBorderWidthDp = obj.optDouble("cardBorderWidthDp", settings.cardBorderWidthDp.toDouble()).toFloat().coerceIn(0f, 4f),
        cardBorderAlpha = obj.optDouble("cardBorderAlpha", settings.cardBorderAlpha.toDouble()).toFloat().coerceIn(0.05f, 1f),
        cardBorderColorHex = obj.optString("cardBorderColorHex", settings.cardBorderColorHex),
        accentColorHex = obj.optString("accentColorHex", settings.accentColorHex),
        subtitleTextColorHex = obj.optString("subtitleTextColorHex", settings.subtitleTextColorHex),
        subtitleTextContrast = obj.optDouble("subtitleTextContrast", settings.subtitleTextContrast.toDouble()).toFloat().coerceIn(0.5f, 1.5f),
        tabIndicatorColorHex = obj.optString("tabIndicatorColorHex", settings.tabIndicatorColorHex),
        tabIndicatorAlpha = obj.optDouble("tabIndicatorAlpha", settings.tabIndicatorAlpha.toDouble()).toFloat().coerceIn(0.05f, 0.75f),
        timelineBlockColorHex = obj.optString("timelineBlockColorHex", settings.timelineBlockColorHex),
        timelinePlayheadColorHex = obj.optString("timelinePlayheadColorHex", settings.timelinePlayheadColorHex),
        wavyAmplitudeDp = obj.optDouble("wavyAmplitudeDp", settings.wavyAmplitudeDp.toDouble()).toFloat().coerceIn(1f, 6f),
        wavyFrequency = obj.optDouble("wavyFrequency", settings.wavyFrequency.toDouble()).toFloat().coerceIn(2f, 8f),
        glassVariant = obj.optString("glassVariant", settings.glassVariant),
        glassTintAlpha = obj.optDouble("glassTintAlpha", settings.glassTintAlpha.toDouble()).toFloat().coerceIn(0f, 0.65f),
        glassInteractive = obj.optBoolean("glassInteractive", settings.glassInteractive),
        glassCustomParams = obj.optBoolean("glassCustomParams", settings.glassCustomParams),
        glassBlurDp = obj.optDouble("glassBlurDp", settings.glassBlurDp.toDouble()).toFloat().coerceIn(0f, 40f),
        glassRefractionHeightDp = obj.optDouble("glassRefractionHeightDp", settings.glassRefractionHeightDp.toDouble()).toFloat().coerceIn(0f, 40f),
        glassRefractionAmountDp = obj.optDouble("glassRefractionAmountDp", settings.glassRefractionAmountDp.toDouble()).toFloat().coerceIn(0f, 60f),
        glassDispersion = obj.optDouble("glassDispersion", settings.glassDispersion.toDouble()).toFloat().coerceIn(0f, 2f),
        glassDimming = obj.optDouble("glassDimming", settings.glassDimming.toDouble()).toFloat().coerceIn(0f, 1f),
        glassMagnification = obj.optDouble("glassMagnification", settings.glassMagnification.toDouble()).toFloat().coerceIn(0.8f, 1.5f),
        glassSaturation = obj.optDouble("glassSaturation", settings.glassSaturation.toDouble()).toFloat().coerceIn(0.4f, 2f),
        glassBrightness = obj.optDouble("glassBrightness", settings.glassBrightness.toDouble()).toFloat().coerceIn(0f, 1f),
        glassLightAngle = obj.optDouble("glassLightAngle", settings.glassLightAngle.toDouble()).toFloat().coerceIn(-180f, 180f),
        glassHighlightIntensity = obj.optDouble("glassHighlightIntensity", settings.glassHighlightIntensity.toDouble()).toFloat().coerceIn(0f, 2f),
        glassShadowRadiusDp = obj.optDouble("glassShadowRadiusDp", settings.glassShadowRadiusDp.toDouble()).toFloat().coerceIn(0f, 60f),
        glassShadowOffsetDp = obj.optDouble("glassShadowOffsetDp", settings.glassShadowOffsetDp.toDouble()).toFloat().coerceIn(0f, 24f),
        glassShadowOpacity = obj.optDouble("glassShadowOpacity", settings.glassShadowOpacity.toDouble()).toFloat().coerceIn(0f, 0.6f),
        glassEnabledTabs = obj.optString("glassEnabledTabs", settings.glassEnabledTabs)
    )
}
