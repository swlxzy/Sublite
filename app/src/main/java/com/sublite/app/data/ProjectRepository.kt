package com.sublite.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.sublite.app.model.AiTranslationState
import com.sublite.app.model.AppSettings
import com.sublite.app.model.ProjectFolder
import com.sublite.app.model.ProjectInfo
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.VideoTrackPrefs
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.UUID

class ProjectRepository(context: Context) {

    private val rootDir = File(context.filesDir, "sublite_projects").apply { mkdirs() }
    private val indexFile = File(rootDir, "projects_index.json")
    private val prefsFile = File(rootDir, "app_prefs.json")
    private val prefsLock = Any()

    private fun projectDir(projectId: String): File =
        File(rootDir, projectId).apply { mkdirs() }

    private fun workingFile(projectId: String): File =
        File(projectDir(projectId), "working_copy.sub")

    private fun prevBackupFile(projectId: String): File =
        File(projectDir(projectId), "backup_prev.sub")

    private fun originalFile(projectId: String): File =
        File(projectDir(projectId), "original_backup.sub")

    private fun glossaryFile(projectId: String): File =
        File(projectDir(projectId), "glossary.txt")

    private fun globalGlossaryFile(): File =
        File(rootDir, "global_glossary.txt")

    fun loadGlobalGlossary(): String {
        val f = globalGlossaryFile()
        if (!f.exists()) return ""
        return runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("")
    }

    fun saveGlobalGlossary(text: String) {
        atomicWriteText(globalGlossaryFile(), text)
    }

    private fun undoSnapshotFile(projectId: String): File =
        File(projectDir(projectId), "undo_snapshot.sub")

    private fun aiStateFile(projectId: String): File =
        File(projectDir(projectId), "ai_state.json")

    fun loadAiState(projectId: String): AiTranslationState {
        val f = aiStateFile(projectId)
        if (!f.exists() || f.length() == 0L) return AiTranslationState()
        return runCatching {
            val obj = JSONObject(f.readText(Charsets.UTF_8))
            val lastIdx = obj.optInt("lastTranslatedIndex", -1)
            val cacheObj = obj.optJSONObject("translationCache")
            val cache = LinkedHashMap<String, String>()
            if (cacheObj != null) {
                val keys = cacheObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = cacheObj.optString(k, "")
                    if (k.isNotEmpty() && v.isNotEmpty()) {
                        cache[k] = v
                    }
                }
            }
            AiTranslationState(lastTranslatedIndex = lastIdx, translationCache = cache)
        }.getOrDefault(AiTranslationState())
    }

    fun saveAiState(projectId: String, state: AiTranslationState) {
        val cacheObj = JSONObject()
        // Cap persisted cache to last 2500 entries to keep disk reads fast
        val entries = state.translationCache.entries.toList()
        val start = (entries.size - 2500).coerceAtLeast(0)
        for (i in start until entries.size) {
            cacheObj.put(entries[i].key, entries[i].value)
        }
        val obj = JSONObject().apply {
            put("lastTranslatedIndex", state.lastTranslatedIndex)
            put("translationCache", cacheObj)
        }
        atomicWriteText(aiStateFile(projectId), obj.toString())
    }

    fun clearAiState(projectId: String) {
        runCatching { aiStateFile(projectId).delete() }
    }

    fun loadGlossary(projectId: String): String {
        val f = glossaryFile(projectId)
        if (!f.exists()) return ""
        return runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("")
    }

    fun saveGlossary(projectId: String, text: String) {
        atomicWriteText(glossaryFile(projectId), text)
    }

    fun loadOriginalCues(project: ProjectInfo): List<SubtitleCue> {
        val orig = originalFile(project.id)
        if (!orig.exists() || orig.length() == 0L) return emptyList()
        return runCatching {
            orig.inputStream().use { SubtitleParser.parse(it, project.sourceFileName).second }
        }.getOrDefault(emptyList())
    }

    fun saveUndoSnapshot(
        projectId: String,
        metadata: SubtitleDocumentMetadata,
        cues: List<SubtitleCue>
    ) {
        val target = undoSnapshotFile(projectId)
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.outputStream().use { out ->
            when (metadata.format) {
                SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, cues)
                SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, cues, metadata)
            }
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun loadUndoSnapshot(project: ProjectInfo): List<SubtitleCue>? {
        val snap = undoSnapshotFile(project.id)
        if (!snap.exists() || snap.length() == 0L) return null
        return runCatching {
            snap.inputStream().use { SubtitleParser.parse(it, project.sourceFileName).second }
        }.getOrNull()
    }

    fun clearUndoSnapshot(projectId: String) {
        runCatching { undoSnapshotFile(projectId).delete() }
    }

    fun loadProjectsIndex(): List<ProjectInfo> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            val list = ArrayList<ProjectInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ProjectInfo(
                        id = obj.getString("id"),
                        name = obj.optString("name", "Proje"),
                        sourceFileName = obj.optString("sourceFileName", "altyazi.srt"),
                        format = runCatching {
                            SubtitleFormat.valueOf(obj.optString("format", "SRT"))
                        }.getOrDefault(SubtitleFormat.SRT),
                        cueCount = obj.optInt("cueCount", 0),
                        videoUri = obj.optString("videoUri", ""),
                        folderId = obj.optString("folderId", ""),
                        lastPositionMs = obj.optLong("lastPositionMs", 0L),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        lastSavedAt = obj.optLong("lastSavedAt", 0L),
                        hasUnexportedChanges = obj.optBoolean("hasUnexportedChanges", false)
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProjectsIndex(projects: List<ProjectInfo>) {
        val arr = JSONArray()
        for (p in projects) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("sourceFileName", p.sourceFileName)
                    put("format", p.format.name)
                    put("cueCount", p.cueCount)
                    put("videoUri", p.videoUri)
                    put("folderId", p.folderId)
                    put("lastPositionMs", p.lastPositionMs)
                    put("createdAt", p.createdAt)
                    put("updatedAt", p.updatedAt)
                    put("lastSavedAt", p.lastSavedAt)
                    put("hasUnexportedChanges", p.hasUnexportedChanges)
                }
            )
        }
        atomicWriteText(indexFile, arr.toString())
    }

    private fun readPrefsObject(): JSONObject {
        if (!prefsFile.exists()) return JSONObject()
        return try {
            JSONObject(prefsFile.readText(Charsets.UTF_8))
        } catch (_: Exception) {
            JSONObject()
        }
    }

    fun getLastActiveProjectId(): String? = synchronized(prefsLock) {
        readPrefsObject().optString("lastProjectId").ifBlank { null }
    }

    fun setLastActiveProjectId(projectId: String?) = synchronized(prefsLock) {
        val obj = readPrefsObject().apply {
            put("lastProjectId", projectId.orEmpty())
        }
        atomicWriteText(prefsFile, obj.toString())
    }

    fun getLastVideoUri(): String? = synchronized(prefsLock) {
        readPrefsObject().optString("lastVideoUri").ifBlank { null }
    }

    fun setLastVideoUri(uri: String?) = synchronized(prefsLock) {
        val obj = readPrefsObject().apply {
            put("lastVideoUri", uri.orEmpty())
        }
        atomicWriteText(prefsFile, obj.toString())
    }

    // Per-video persistent audio & subtitle track preferences (stored in filesDir, survives cache clear)
    fun getVideoTrackPrefs(videoUri: String): VideoTrackPrefs = synchronized(prefsLock) {
        if (videoUri.isBlank()) return VideoTrackPrefs()
        val prefsObj = readPrefsObject().optJSONObject("videoTrackPrefs") ?: return VideoTrackPrefs()
        val item = prefsObj.optJSONObject(videoUri) ?: return VideoTrackPrefs()
        val audio = if (item.has("audioTrackId")) item.optInt("audioTrackId") else null
        val spu = if (item.has("spuTrackId")) item.optInt("spuTrackId") else null
        VideoTrackPrefs(audioTrackId = audio, spuTrackId = spu)
    }

    fun saveVideoTrackPrefs(videoUri: String, audioTrackId: Int? = null, spuTrackId: Int? = null) = synchronized(prefsLock) {
        if (videoUri.isBlank()) return
        val obj = readPrefsObject()
        val map = obj.optJSONObject("videoTrackPrefs") ?: JSONObject()
        val item = map.optJSONObject(videoUri) ?: JSONObject()
        if (audioTrackId != null) item.put("audioTrackId", audioTrackId)
        if (spuTrackId != null) item.put("spuTrackId", spuTrackId)
        map.put(videoUri, item)
        obj.put("videoTrackPrefs", map)
        atomicWriteText(prefsFile, obj.toString())
    }

    // Project Folders (multi-video & multi-subtitle scoped folders)
    private val foldersFile = File(rootDir, "folders_index.json")

    fun loadFolders(): List<ProjectFolder> {
        if (!foldersFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(foldersFile.readText(Charsets.UTF_8))
            val list = ArrayList<ProjectFolder>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val vArr = o.optJSONArray("videoUris")
                val sArr = o.optJSONArray("subtitleUris")
                val vList = ArrayList<String>()
                if (vArr != null) {
                    for (j in 0 until vArr.length()) {
                        vArr.optString(j).takeIf { it.isNotBlank() }?.let { vList.add(it) }
                    }
                }
                val sList = ArrayList<String>()
                if (sArr != null) {
                    for (j in 0 until sArr.length()) {
                        sArr.optString(j).takeIf { it.isNotBlank() }?.let { sList.add(it) }
                    }
                }
                list.add(
                    ProjectFolder(
                        id = o.getString("id"),
                        name = o.optString("name", "Klasör"),
                        videoTreeUri = o.optString("videoTreeUri", ""),
                        videoTreeName = o.optString("videoTreeName", ""),
                        subtitleTreeUri = o.optString("subtitleTreeUri", ""),
                        subtitleTreeName = o.optString("subtitleTreeName", ""),
                        videoUris = vList,
                        subtitleUris = sList,
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            list.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun saveFolders(folders: List<ProjectFolder>) {
        val arr = JSONArray()
        for (f in folders) {
            arr.put(
                JSONObject().apply {
                    put("id", f.id)
                    put("name", f.name)
                    put("videoTreeUri", f.videoTreeUri)
                    put("videoTreeName", f.videoTreeName)
                    put("subtitleTreeUri", f.subtitleTreeUri)
                    put("subtitleTreeName", f.subtitleTreeName)
                    put("videoUris", JSONArray(f.videoUris))
                    put("subtitleUris", JSONArray(f.subtitleUris))
                    put("createdAt", f.createdAt)
                }
            )
        }
        atomicWriteText(foldersFile, arr.toString())
    }

    fun loadSettings(): AppSettings = synchronized(prefsLock) {
        val obj = readPrefsObject()
        return AppSettings(
            languageCode = obj.optString("languageCode", "tr").ifBlank { "tr" },
            defaultExportTreeUri = obj.optString("defaultExportTreeUri", ""),
            defaultExportFolderName = obj.optString("defaultExportFolderName", ""),
            autoExportEnabled = obj.optBoolean("autoExportEnabled", false),
            autoExportSuffix = obj.optString("autoExportSuffix", ""),
            lastVideoPickerUri = obj.optString("lastVideoPickerUri", ""),
            lastSubtitlePickerUri = obj.optString("lastSubtitlePickerUri", ""),
            cpsEnabled = obj.optBoolean("cpsEnabled", true),
            cpsWarningThreshold = obj.optDouble("cpsWarningThreshold", 17.0).toFloat().coerceIn(5f, 59f),
            cpsCriticalThreshold = obj.optDouble("cpsCriticalThreshold", 21.0).toFloat().coerceIn(6f, 60f),
            drawerHandleOpacity = obj.optDouble("drawerHandleOpacity", 0.85).toFloat().coerceIn(0.25f, 1.0f),
            themeId = obj.optString("themeId", "slate_dark").ifBlank { "slate_dark" },
            cardBorderWidthDp = obj.optDouble("cardBorderWidthDp", 1.0).toFloat().coerceIn(0f, 4f),
            cardBorderColorHex = obj.optString("cardBorderColorHex", ""),
            customThemesJson = obj.optString("customThemesJson", "[]").ifBlank { "[]" },
            aiProviderId = obj.optString("aiProviderId", "gemini").ifBlank { "gemini" },
            aiApiKeysJson = obj.optString("aiApiKeysJson", "{}").ifBlank { "{}" },
            aiModelsJson = obj.optString("aiModelsJson", "{}").ifBlank { "{}" },
            aiCustomBaseUrl = obj.optString("aiCustomBaseUrl", ""),
            aiTemperature = obj.optDouble("aiTemperature", 0.45).toFloat().coerceIn(0f, 1.5f),
            aiChunkSize = obj.optInt("aiChunkSize", 25).coerceIn(10, 60),
            aiPacingSeconds = obj.optInt("aiPacingSeconds", 4).coerceIn(2, 30),
            geminiApiKey = obj.optString("geminiApiKey", ""),
            geminiModel = obj.optString("geminiModel", "gemini-3.5-flash-lite").ifBlank { "gemini-3.5-flash-lite" },
            aiTargetLanguage = obj.optString("aiTargetLanguage", "English").ifBlank { "English" },
            aiCustomPrompt = obj.optString("aiCustomPrompt", ""),
            originalTextAbove = obj.optBoolean("originalTextAbove", true),
            subtitleListFontSizeSp = obj.optDouble("subtitleListFontSizeSp", 14.0).toFloat().coerceIn(10f, 22f),
            uiFontScale = (obj.optDouble("uiFontScale", 1.0).takeIf { it.isFinite() } ?: 1.0).toFloat().coerceIn(0.85f, 1.25f),
            accentColorHex = obj.optString("accentColorHex", ""),
            subtitleTextColorHex = obj.optString("subtitleTextColorHex", ""),
            tabOrder = obj.optString("tabOrder", "0,1,2,3,4").ifBlank { "0,1,2,3,4" },
            aiProviderOrder = obj.optString("aiProviderOrder", "gemini,deepseek,zai,openai,openrouter,groq,custom").ifBlank { "gemini,deepseek,zai,openai,openrouter,groq,custom" },
            settingsOrder = obj.optString("settingsOrder", "language,theme,cps,ai,styles,glossary,export,custom,experimental").ifBlank { "language,theme,cps,ai,styles,glossary,export,custom,experimental" },
            lightweightAssPreview = obj.optBoolean("lightweightAssPreview", true),
            maxAssPreviewLayers = obj.optInt("maxAssPreviewLayers", 24).coerceIn(8, 120),
            showExportSection = obj.optBoolean("showExportSection", false),
            defaultExtractTreeUri = obj.optString("defaultExtractTreeUri", ""),
            defaultExtractFolderName = obj.optString("defaultExtractFolderName", ""),
            preventDuplicateSubtitles = obj.optBoolean("preventDuplicateSubtitles", true),
            mediaSessionRpcEnabled = obj.optBoolean("mediaSessionRpcEnabled", false),
            videoSoftwareDecode = obj.optBoolean("videoSoftwareDecode", false),
            cardStyleId = obj.optString("cardStyleId", "soft_rounded").ifBlank { "soft_rounded" },
            reducedMotion = obj.optBoolean("reducedMotion", false),
            showTimelineInPreview = obj.optBoolean("showTimelineInPreview", true),
            tabIndicatorColorHex = obj.optString("tabIndicatorColorHex", ""),
            timelineBlockColorHex = obj.optString("timelineBlockColorHex", ""),
            timelinePlayheadColorHex = obj.optString("timelinePlayheadColorHex", ""),
            subtitleTextContrast = (obj.optDouble("subtitleTextContrast", 1.0).takeIf { it.isFinite() } ?: 1.0).toFloat().coerceIn(0.45f, 1.4f),
            glassVariant = obj.optString("glassVariant", "regular").ifBlank { "regular" },
            glassTintAlpha = (obj.optDouble("glassTintAlpha", 0.0).takeIf { it.isFinite() } ?: 0.0).toFloat().coerceIn(0f, 0.65f),
            glassInteractive = obj.optBoolean("glassInteractive", true),
            glassCustomParams = obj.optBoolean("glassCustomParams", false),
            glassBlurDp = (obj.optDouble("glassBlurDp", 2.5).takeIf { it.isFinite() } ?: 2.5).toFloat().coerceIn(0f, 40f),
            glassRefractionHeightDp = (obj.optDouble("glassRefractionHeightDp", 12.0).takeIf { it.isFinite() } ?: 12.0).toFloat().coerceIn(0f, 40f),
            glassRefractionAmountDp = (obj.optDouble("glassRefractionAmountDp", 26.0).takeIf { it.isFinite() } ?: 26.0).toFloat().coerceIn(0f, 60f),
            glassDispersion = (obj.optDouble("glassDispersion", 0.0).takeIf { it.isFinite() } ?: 0.0).toFloat().coerceIn(0f, 2.0f),
            glassDimming = (obj.optDouble("glassDimming", 0.0).takeIf { it.isFinite() } ?: 0.0).toFloat().coerceIn(0f, 1.0f),
            glassMagnification = (obj.optDouble("glassMagnification", 1.0).takeIf { it.isFinite() } ?: 1.0).toFloat().coerceIn(0.8f, 1.5f),
            glassSaturation = (obj.optDouble("glassSaturation", 1.1).takeIf { it.isFinite() } ?: 1.1).toFloat().coerceIn(0.4f, 2.0f),
            glassBrightness = (obj.optDouble("glassBrightness", 0.5).takeIf { it.isFinite() } ?: 0.5).toFloat().coerceIn(0f, 1.0f),
            glassLightAngle = (obj.optDouble("glassLightAngle", -45.0).takeIf { it.isFinite() } ?: -45.0).toFloat().coerceIn(-180f, 180f),
            glassHighlightIntensity = (obj.optDouble("glassHighlightIntensity", 1.0).takeIf { it.isFinite() } ?: 1.0).toFloat().coerceIn(0f, 2.0f),
            glassShadowRadiusDp = (obj.optDouble("glassShadowRadiusDp", 30.0).takeIf { it.isFinite() } ?: 30.0).toFloat().coerceIn(0f, 60f),
            glassShadowOffsetDp = (obj.optDouble("glassShadowOffsetDp", 8.0).takeIf { it.isFinite() } ?: 8.0).toFloat().coerceIn(0f, 24f),
            glassShadowOpacity = (obj.optDouble("glassShadowOpacity", 0.16).takeIf { it.isFinite() } ?: 0.16).toFloat().coerceIn(0f, 0.6f),
            glassEnabledTabs = obj.optString("glassEnabledTabs", "0,1,2,3,4"),
            cardBorderAlpha = obj.optDouble("cardBorderAlpha", 1.0).toFloat().coerceIn(0.05f, 1.0f),
            tabIndicatorAlpha = obj.optDouble("tabIndicatorAlpha", 0.24).toFloat().coerceIn(0.05f, 0.75f),
            wavyAmplitudeDp = obj.optDouble("wavyAmplitudeDp", 3.0).toFloat().coerceIn(1.0f, 6.0f),
            wavyFrequency = obj.optDouble("wavyFrequency", 5.0).toFloat().coerceIn(2.0f, 8.0f),
            pinnedSettingsKeys = obj.optString("pinnedSettingsKeys", ""),
            bgMode = obj.optString("bgMode", "solid"),
            bgAmbientAnimated = obj.optBoolean("bgAmbientAnimated", true),
            bgSolidColorHex = obj.optString("bgSolidColorHex", ""),
            bgPhotoUri = obj.optString("bgPhotoUri", ""),
            bgDimAlpha = obj.optDouble("bgDimAlpha", 0.28).toFloat().coerceIn(0f, 0.85f),
            bgAmbientSpeed = obj.optString("bgAmbientSpeed", "normal")
        )
    }

    fun saveSettings(settings: AppSettings) = synchronized(prefsLock) {
        val obj = readPrefsObject().apply {
            put("languageCode", settings.languageCode)
            put("defaultExportTreeUri", settings.defaultExportTreeUri)
            put("defaultExportFolderName", settings.defaultExportFolderName)
            put("autoExportEnabled", settings.autoExportEnabled)
            put("autoExportSuffix", settings.autoExportSuffix)
            put("lastVideoPickerUri", settings.lastVideoPickerUri)
            put("lastSubtitlePickerUri", settings.lastSubtitlePickerUri)
            put("cpsEnabled", settings.cpsEnabled)
            put("cpsWarningThreshold", settings.cpsWarningThreshold.toDouble())
            put("cpsCriticalThreshold", settings.cpsCriticalThreshold.toDouble())
            put("drawerHandleOpacity", settings.drawerHandleOpacity.toDouble())
            put("themeId", settings.themeId)
            put("cardBorderWidthDp", settings.cardBorderWidthDp.toDouble())
            put("cardBorderColorHex", settings.cardBorderColorHex)
            put("customThemesJson", settings.customThemesJson)
            put("aiProviderId", settings.aiProviderId)
            put("aiApiKeysJson", settings.aiApiKeysJson)
            put("aiModelsJson", settings.aiModelsJson)
            put("aiCustomBaseUrl", settings.aiCustomBaseUrl)
            put("aiTemperature", settings.aiTemperature.toDouble())
            put("aiChunkSize", settings.aiChunkSize.coerceIn(10, 60))
            put("aiPacingSeconds", settings.aiPacingSeconds.coerceIn(2, 30))
            put("geminiApiKey", settings.geminiApiKey)
            put("geminiModel", settings.geminiModel)
            put("aiTargetLanguage", settings.aiTargetLanguage)
            put("aiCustomPrompt", settings.aiCustomPrompt)
            put("originalTextAbove", settings.originalTextAbove)
            put("subtitleListFontSizeSp", settings.subtitleListFontSizeSp.toDouble())
            put("uiFontScale", settings.uiFontScale.toDouble())
            put("accentColorHex", settings.accentColorHex)
            put("subtitleTextColorHex", settings.subtitleTextColorHex)
            put("tabOrder", settings.tabOrder)
            put("aiProviderOrder", settings.aiProviderOrder)
            put("settingsOrder", settings.settingsOrder)
            put("lightweightAssPreview", settings.lightweightAssPreview)
            put("maxAssPreviewLayers", settings.maxAssPreviewLayers)
            put("showExportSection", settings.showExportSection)
            put("defaultExtractTreeUri", settings.defaultExtractTreeUri)
            put("defaultExtractFolderName", settings.defaultExtractFolderName)
            put("preventDuplicateSubtitles", settings.preventDuplicateSubtitles)
            put("mediaSessionRpcEnabled", settings.mediaSessionRpcEnabled)
            put("videoSoftwareDecode", settings.videoSoftwareDecode)
            put("cardStyleId", settings.cardStyleId)
            put("reducedMotion", settings.reducedMotion)
            put("showTimelineInPreview", settings.showTimelineInPreview)
            put("tabIndicatorColorHex", settings.tabIndicatorColorHex)
            put("timelineBlockColorHex", settings.timelineBlockColorHex)
            put("timelinePlayheadColorHex", settings.timelinePlayheadColorHex)
            put("subtitleTextContrast", settings.subtitleTextContrast.toDouble())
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
            put("cardBorderAlpha", settings.cardBorderAlpha.toDouble())
            put("tabIndicatorAlpha", settings.tabIndicatorAlpha.toDouble())
            put("wavyAmplitudeDp", settings.wavyAmplitudeDp.toDouble())
            put("wavyFrequency", settings.wavyFrequency.toDouble())
            put("pinnedSettingsKeys", settings.pinnedSettingsKeys)
            put("bgMode", settings.bgMode)
            put("bgAmbientAnimated", settings.bgAmbientAnimated)
            put("bgSolidColorHex", settings.bgSolidColorHex)
            put("bgPhotoUri", settings.bgPhotoUri)
            put("bgDimAlpha", settings.bgDimAlpha.toDouble())
            put("bgAmbientSpeed", settings.bgAmbientSpeed)
        }
        atomicWriteText(prefsFile, obj.toString())
    }

    /**
     * Writes (or overwrites) a file inside a persisted SAF document tree directory.
     */
    fun writeFileToTreeUri(
        context: Context,
        treeUri: Uri,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ): Uri {
        val resolver = context.contentResolver
        val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)

        var existingDocUri: Uri? = null
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val displayName = cursor.getString(1)
                if (displayName.equals(fileName, ignoreCase = false)) {
                    val docId = cursor.getString(0)
                    existingDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    break
                }
            }
        }

        val targetUri = existingDocUri ?: DocumentsContract.createDocument(
            resolver,
            parentDocUri,
            mimeType,
            fileName
        ) ?: throw IllegalStateException("Could not create document in selected folder")

        // Use "wt" (write+truncate) so overwriting shorter content leaves no stale bytes
        val stream = resolver.openOutputStream(targetUri, "wt")
            ?: resolver.openOutputStream(targetUri)
            ?: throw IllegalStateException("Could not open output stream")
        stream.use(writer)
        return targetUri
    }

    fun createNewProject(name: String, format: SubtitleFormat): ProjectInfo {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val ext = when (format) {
            SubtitleFormat.SRT -> "srt"
            SubtitleFormat.ASS -> "ass"
            SubtitleFormat.SSA -> "ssa"
        }
        val info = ProjectInfo(
            id = id,
            name = name.ifBlank { "Yeni Proje" },
            sourceFileName = "${name.ifBlank { "yeni" }}.$ext",
            format = format,
            cueCount = 0,
            createdAt = now,
            updatedAt = now,
            lastSavedAt = now
        )
        saveWorkingCopy(info, SubtitleDocumentMetadata(fileName = info.sourceFileName, format = format), emptyList())
        val updatedList = loadProjectsIndex().toMutableList().apply { add(0, info) }
        saveProjectsIndex(updatedList)
        setLastActiveProjectId(id)
        return info
    }

    fun saveOriginalCopy(projectId: String, rawBytes: ByteArray) {
        val orig = originalFile(projectId)
        val tmp = File(orig.parentFile, "${orig.name}.tmp")
        tmp.writeBytes(rawBytes)
        if (orig.exists()) orig.delete()
        if (!tmp.renameTo(orig)) {
            tmp.copyTo(orig, overwrite = true)
            tmp.delete()
        }
    }

    fun saveWorkingCopy(
        project: ProjectInfo,
        metadata: SubtitleDocumentMetadata,
        cues: List<SubtitleCue>
    ) {
        val target = workingFile(project.id)
        val prev = prevBackupFile(project.id)
        val tmp = File(target.parentFile, "${target.name}.tmp")

        tmp.outputStream().use { out ->
            when (metadata.format) {
                SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, cues)
                SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, cues, metadata)
            }
        }

        // Keep previous generation backup before rotating
        if (target.exists() && target.length() > 0L) {
            target.copyTo(prev, overwrite = true)
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun loadWorkingCopy(project: ProjectInfo): Pair<SubtitleDocumentMetadata, List<SubtitleCue>> {
        val target = workingFile(project.id)
        val fallback = prevBackupFile(project.id)
        val fileToRead = when {
            target.exists() && target.length() > 0L -> target
            fallback.exists() && fallback.length() > 0L -> fallback
            else -> return SubtitleDocumentMetadata(
                fileName = project.sourceFileName,
                format = project.format
            ) to emptyList()
        }
        return fileToRead.inputStream().use { stream ->
            SubtitleParser.parse(stream, project.sourceFileName)
        }
    }

    fun deleteProject(projectId: String) {
        projectDir(projectId).deleteRecursively()
        val updated = loadProjectsIndex().filterNot { it.id == projectId }
        saveProjectsIndex(updated)
        if (getLastActiveProjectId() == projectId) {
            setLastActiveProjectId(updated.firstOrNull()?.id)
        }
    }

    fun exportProjectBackupJson(
        project: ProjectInfo,
        metadata: SubtitleDocumentMetadata,
        cues: List<SubtitleCue>
    ): String {
        val subText = java.io.ByteArrayOutputStream().use { out ->
            when (metadata.format) {
                SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, cues)
                SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, cues, metadata)
            }
            out.toString(Charsets.UTF_8.name())
        }
        return JSONObject().apply {
            put("app", "Orisub")
            put("version", 2)
            put("name", project.name)
            put("sourceFileName", project.sourceFileName)
            put("format", project.format.name)
            put("videoUri", project.videoUri)
            put("lastPositionMs", project.lastPositionMs)
            put("content", subText)
        }.toString(2)
    }

    fun importProjectBackupJson(rawJson: String): Triple<ProjectInfo, SubtitleDocumentMetadata, List<SubtitleCue>> {
        val obj = JSONObject(rawJson)
        val name = obj.optString("name", "Yedek Proje")
        val sourceFileName = obj.optString("sourceFileName", "yedek.ass")
        val format = runCatching {
            SubtitleFormat.valueOf(obj.optString("format", "ASS"))
        }.getOrDefault(SubtitleFormat.ASS)
        val content = obj.getString("content")
        val (meta, cues) = SubtitleParser.parse(content.byteInputStream(Charsets.UTF_8), sourceFileName)
        val now = System.currentTimeMillis()
        val info = ProjectInfo(
            id = UUID.randomUUID().toString(),
            name = name,
            sourceFileName = sourceFileName,
            format = format,
            cueCount = cues.size,
            videoUri = obj.optString("videoUri", ""),
            lastPositionMs = obj.optLong("lastPositionMs", 0L),
            createdAt = now,
            updatedAt = now,
            lastSavedAt = now,
            hasUnexportedChanges = true
        )
        saveWorkingCopy(info, meta, cues)
        val list = loadProjectsIndex().toMutableList().apply { add(0, info) }
        saveProjectsIndex(list)
        setLastActiveProjectId(info.id)
        return Triple(info, meta, cues)
    }

    private fun atomicWriteText(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            if (tmp.exists()) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            } else {
                target.writeText(content, Charsets.UTF_8)
            }
        }
    }

    /**
     * Full app backup JSON including all AppSettings (theme, Liquid Glass, blur, ambient,
     * export folder URIs), all ProjectFolder records (IDs + linked video/subtitle tree URIs),
     * all ProjectInfo records (IDs + videoUri + folderId), and glossary.
     */
    fun exportFullAppBackupJson(activeProjectId: String? = null): String {
        val root = JSONObject()
        root.put("type", "sublite_full_backup")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val s = loadSettings()
        val prefsJson = synchronized(prefsLock) { readPrefsObject().toString() }
        root.put("settingsJson", prefsJson)
        root.put("languageCode", s.languageCode)

        val foldersArr = JSONArray()
        loadFolders().forEach { f ->
            foldersArr.put(JSONObject().apply {
                put("id", f.id)
                put("name", f.name)
                put("videoTreeUri", f.videoTreeUri)
                put("videoTreeName", f.videoTreeName)
                put("subtitleTreeUri", f.subtitleTreeUri)
                put("subtitleTreeName", f.subtitleTreeName)
                put("videoUris", JSONArray(f.videoUris))
                put("subtitleUris", JSONArray(f.subtitleUris))
                put("createdAt", f.createdAt)
            })
        }
        root.put("folders", foldersArr)

        val projectsArr = JSONArray()
        loadProjectsIndex().forEach { p ->
            projectsArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("sourceFileName", p.sourceFileName)
                put("format", p.format.name)
                put("cueCount", p.cueCount)
                put("videoUri", p.videoUri)
                put("folderId", p.folderId)
                put("lastPositionMs", p.lastPositionMs)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
                put("lastSavedAt", p.lastSavedAt)
                put("hasUnexportedChanges", p.hasUnexportedChanges)
            })
        }
        root.put("projects", projectsArr)

        if (!activeProjectId.isNullOrBlank()) {
            root.put("activeProjectId", activeProjectId)
            root.put("glossary", loadGlossary(activeProjectId))
        }
        return root.toString(2)
    }

    /**
     * Restores settings, folder IDs/URIs, project index IDs/video links, and optional glossary
     * from a full backup JSON. Returns count of restored folders + projects.
     */
    fun importFullAppBackupJson(rawJson: String): Int {
        val root = JSONObject(rawJson.trim())
        val rawSettings = root.optString("settingsJson", "")
        if (rawSettings.isNotBlank()) {
            runCatching {
                val parsed = JSONObject(rawSettings)
                synchronized(prefsLock) {
                    val current = readPrefsObject()
                    val keys = parsed.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        current.put(k, parsed.get(k))
                    }
                    atomicWriteText(prefsFile, current.toString())
                }
            }
        }
        var count = 0
        root.optJSONArray("folders")?.let { arr ->
            val restored = mutableListOf<ProjectFolder>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val vUris = mutableListOf<String>()
                o.optJSONArray("videoUris")?.let { va ->
                    for (j in 0 until va.length()) vUris.add(va.optString(j))
                }
                val sUris = mutableListOf<String>()
                o.optJSONArray("subtitleUris")?.let { sa ->
                    for (j in 0 until sa.length()) sUris.add(sa.optString(j))
                }
                restored.add(
                    ProjectFolder(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        videoTreeUri = o.optString("videoTreeUri", ""),
                        videoTreeName = o.optString("videoTreeName", ""),
                        subtitleTreeUri = o.optString("subtitleTreeUri", ""),
                        subtitleTreeName = o.optString("subtitleTreeName", ""),
                        videoUris = vUris,
                        subtitleUris = sUris,
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            if (restored.isNotEmpty()) {
                val existing = loadFolders().associateBy { it.id }.toMutableMap()
                restored.forEach { existing[it.id] = it }
                saveFolders(existing.values.toList())
                count += restored.size
            }
        }
        root.optJSONArray("projects")?.let { arr ->
            val existing = loadProjectsIndex().associateBy { it.id }.toMutableMap()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pid = o.optString("id").ifBlank { continue }
                val prev = existing[pid]
                existing[pid] = ProjectInfo(
                    id = pid,
                    name = o.optString("name", prev?.name ?: "Project"),
                    sourceFileName = o.optString("sourceFileName", prev?.sourceFileName ?: ""),
                    format = runCatching { SubtitleFormat.valueOf(o.optString("format", "SRT")) }.getOrDefault(prev?.format ?: SubtitleFormat.SRT),
                    cueCount = o.optInt("cueCount", prev?.cueCount ?: 0),
                    videoUri = o.optString("videoUri", prev?.videoUri ?: ""),
                    folderId = o.optString("folderId", prev?.folderId ?: ""),
                    lastPositionMs = o.optLong("lastPositionMs", prev?.lastPositionMs ?: 0L),
                    createdAt = o.optLong("createdAt", prev?.createdAt ?: System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    lastSavedAt = o.optLong("lastSavedAt", prev?.lastSavedAt ?: 0L),
                    hasUnexportedChanges = o.optBoolean("hasUnexportedChanges", prev?.hasUnexportedChanges ?: false)
                )
                count++
            }
            saveProjectsIndex(existing.values.toList())
        }
        val activeId = root.optString("activeProjectId", "")
        if (activeId.isNotBlank() && root.has("glossary")) {
            saveGlossary(activeId, root.optString("glossary", ""))
        }
        return count
    }
}
