package com.sublite.app.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sublite.app.ai.GeminiTranslator
import com.sublite.app.model.AiProvider
import com.sublite.app.data.ProjectRepository
import com.sublite.app.model.AiTranslationProgress
import com.sublite.app.model.AiTranslationState
import com.sublite.app.model.AppSettings
import com.sublite.app.model.AssStyle
import com.sublite.app.model.DiagnosticFilter
import com.sublite.app.model.ProjectFolder
import com.sublite.app.model.ProjectInfo
import com.sublite.app.model.SaveState
import com.sublite.app.model.VideoTrackPrefs
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import com.sublite.app.ui.replaceVisibleAssText
import com.sublite.app.ui.stripAssTagsForPreview
import com.sublite.app.util.CpsCalculator
import com.sublite.app.util.CpsLevel
import com.sublite.app.util.MediaSessionPublisher
import com.sublite.app.util.TimingAnalysisReport
import com.sublite.app.util.EmbeddedSubtitleTrack
import com.sublite.app.util.MkvSubtitleExtractor
import com.sublite.app.util.TimingAnalyzer
import com.sublite.app.util.TimingOptimizerConfig
import com.sublite.app.util.applyExportSuffix
import com.sublite.app.util.subtitleExportMimeType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class UndoAction {
    data class EditCue(val index: Int, val before: SubtitleCue, val after: SubtitleCue) : UndoAction()
    data class AddCue(val index: Int, val cue: SubtitleCue) : UndoAction()
    data class DeleteCues(val removed: List<Pair<Int, SubtitleCue>>) : UndoAction()
    data class BatchSnapshot(val label: String, val previousCues: List<SubtitleCue>) : UndoAction()
}

class MainViewModel : ViewModel() {

    private var repo: ProjectRepository? = null
    private var appContext: Context? = null

    private val _projects = MutableStateFlow<List<ProjectInfo>>(emptyList())
    val projects: StateFlow<List<ProjectInfo>> = _projects.asStateFlow()

    private val _folders = MutableStateFlow<List<ProjectFolder>>(emptyList())
    val folders: StateFlow<List<ProjectFolder>> = _folders.asStateFlow()

    private val _activeFolderId = MutableStateFlow<String?>(null)
    val activeFolderId: StateFlow<String?> = _activeFolderId.asStateFlow()

    fun setActiveFolderId(folderId: String?) {
        _activeFolderId.value = folderId
    }

    private val _currentProject = MutableStateFlow<ProjectInfo?>(null)
    val currentProject: StateFlow<ProjectInfo?> = _currentProject.asStateFlow()

    private val _cues = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val cues: StateFlow<List<SubtitleCue>> = _cues.asStateFlow()

    private val _originalCues = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val originalCues: StateFlow<List<SubtitleCue>> = _originalCues.asStateFlow()

    private val _glossary = MutableStateFlow("")
    val glossary: StateFlow<String> = _glossary.asStateFlow()

    private val _metadata = MutableStateFlow(SubtitleDocumentMetadata())
    val metadata: StateFlow<SubtitleDocumentMetadata> = _metadata.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _caseSensitiveSearch = MutableStateFlow(false)
    val caseSensitiveSearch: StateFlow<Boolean> = _caseSensitiveSearch.asStateFlow()

    private val _wholeWordSearch = MutableStateFlow(false)
    val wholeWordSearch: StateFlow<Boolean> = _wholeWordSearch.asStateFlow()

    private val _diagnosticFilter = MutableStateFlow(DiagnosticFilter.ALL)
    val diagnosticFilter: StateFlow<DiagnosticFilter> = _diagnosticFilter.asStateFlow()

    private val _filteredIndices = MutableStateFlow<List<Int>>(emptyList())
    val filteredIndices: StateFlow<List<Int>> = _filteredIndices.asStateFlow()

    private val _videoUri = MutableStateFlow<Uri?>(null)
    val videoUri: StateFlow<Uri?> = _videoUri.asStateFlow()

    private val _activeCueIndices = MutableStateFlow<List<Int>>(emptyList())
    val activeCueIndices: StateFlow<List<Int>> = _activeCueIndices.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _audioDelayMs = MutableStateFlow(0L)
    val audioDelayMs: StateFlow<Long> = _audioDelayMs.asStateFlow()

    private val _subtitleDelayMs = MutableStateFlow(0L)
    val subtitleDelayMs: StateFlow<Long> = _subtitleDelayMs.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _aiProgress = MutableStateFlow<AiTranslationProgress?>(null)
    val aiProgress: StateFlow<AiTranslationProgress?> = _aiProgress.asStateFlow()

    private val undoStack = ArrayDeque<UndoAction>(32)
    private val redoStack = ArrayDeque<UndoAction>(32)

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    // Interval index for O(log N) lookup of ALL simultaneous overlapping cues (even 100+ active)
    private var sortedStartOrder: IntArray = IntArray(0)
    private var maxEndPrefix: LongArray = LongArray(0)

    private var searchJob: Job? = null
    private var autosaveJob: Job? = null
    private var aiJob: Job? = null
    private val saveMutex = Mutex()
    private var initialized = false

    // Persistent per-project AI translation cache & checkpoint (reduces API requests and enables resume)
    private val aiTranslationCache = LinkedHashMap<String, String>()
    private var lastAiTranslatedIndex: Int = -1

    fun initAndRestore(context: Context) {
        if (initialized) return
        initialized = true
        val appCtx = context.applicationContext
        appContext = appCtx
        val repository = ProjectRepository(appCtx)
        repo = repository

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val loadedSettings = withContext(Dispatchers.IO) { repository.loadSettings() }
                _settings.value = loadedSettings

                val loadedFolders = withContext(Dispatchers.IO) { repository.loadFolders() }
                _folders.value = loadedFolders
                val initGlobalGlossary = withContext(Dispatchers.IO) { repository.loadGlobalGlossary() }
                if (initGlobalGlossary.isNotBlank() && _glossary.value.isBlank()) {
                    _glossary.value = initGlobalGlossary
                }
                val list = withContext(Dispatchers.IO) { repository.loadProjectsIndex() }
                _projects.value = list
                val lastId = withContext(Dispatchers.IO) { repository.getLastActiveProjectId() }
                val target = list.find { it.id == lastId } ?: list.firstOrNull()
                val savedLastVideo = withContext(Dispatchers.IO) { repository.getLastVideoUri() }
                if (target != null) {
                    openProjectInternal(repository, target)
                    if (_videoUri.value == null && !savedLastVideo.isNullOrBlank()) {
                        _videoUri.value = Uri.parse(savedLastVideo)
                    }
                    if (target.cueCount > 0) {
                        _statusMessage.value = if (loadedSettings.languageCode == "en") {
                            "Session restored: ${target.name} (${target.cueCount} lines)"
                        } else {
                            "Oturum kurtarıldı: ${target.name} (${target.cueCount} satır)"
                        }
                    }
                } else if (!savedLastVideo.isNullOrBlank()) {
                    _videoUri.value = Uri.parse(savedLastVideo)
                }
            } catch (e: Exception) {
                _saveState.value = SaveState.Error("Oturum yüklenemedi: ${e.localizedMessage}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // Settings & Sync
    // -------------------------------------------------------------------------
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val repository = repo ?: return
        val updated = transform(_settings.value)
        _settings.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveSettings(updated) }
        }
        if (_diagnosticFilter.value == DiagnosticFilter.HIGH_CPS) {
            recomputeFilter()
        }
        syncMediaSession()
    }

    private fun syncMediaSession() {
        val ctx = appContext ?: return
        val s = _settings.value
        val project = _currentProject.value
        if (!s.mediaSessionRpcEnabled || project == null) {
            MediaSessionPublisher.release()
            return
        }
        val list = _cues.value
        val modified = list.count { it.isModified }
        val status = if (s.languageCode == "en") {
            if (modified > 0) "Orisub • $modified/${list.size} edited" else "Orisub • ${list.size} lines"
        } else {
            if (modified > 0) "Orisub • $modified/${list.size} düzenlendi" else "Orisub • ${list.size} satır"
        }
        MediaSessionPublisher.update(
            context = ctx,
            projectTitle = project.name,
            subtitleStatus = status,
            formatLabel = _metadata.value.format.name,
            durationMs = list.maxOfOrNull { it.endMs } ?: 0L,
            positionMs = _currentPositionMs.value,
            isPlaying = true
        )
    }

    override fun onCleared() {
        MediaSessionPublisher.release()
        super.onCleared()
    }

    fun setDefaultExportFolder(context: Context, treeUri: Uri?) {
        if (treeUri == null) {
            updateSettings {
                it.copy(
                    defaultExportTreeUri = "",
                    defaultExportFolderName = "",
                    autoExportEnabled = false
                )
            }
            return
        }
        val displayName = resolveFolderDisplayName(context, treeUri)
        updateSettings {
            it.copy(
                defaultExportTreeUri = treeUri.toString(),
                defaultExportFolderName = displayName
            )
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Default export folder set: $displayName"
        } else {
            "Varsayılan klasör ayarlandı: $displayName"
        }
    }

    private fun resolveFolderDisplayName(context: Context, treeUri: Uri): String {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: docId.substringAfterLast(':')
        }.getOrDefault(treeUri.lastPathSegment ?: "Export Folder")
    }

    fun setAudioDelayMs(delayMs: Long) {
        _audioDelayMs.value = delayMs.coerceIn(-30_000L, 30_000L)
    }

    fun setSubtitleDelayMs(delayMs: Long) {
        _subtitleDelayMs.value = delayMs.coerceIn(-30_000L, 30_000L)
        updatePlaybackPosition(_currentPositionMs.value)
    }

    // -------------------------------------------------------------------------
    // Per-Video Track Preferences (Persistent across restarts & cache clears)
    // -------------------------------------------------------------------------
    fun getVideoTrackPrefs(videoUri: String): VideoTrackPrefs {
        return repo?.getVideoTrackPrefs(videoUri) ?: VideoTrackPrefs()
    }

    fun saveVideoTrackPrefs(videoUri: String, audioTrackId: Int? = null, spuTrackId: Int? = null) {
        val repository = repo ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveVideoTrackPrefs(videoUri, audioTrackId, spuTrackId) }
        }
    }

    // -------------------------------------------------------------------------
    fun setDefaultExtractFolder(context: Context, treeUri: Uri?) {
        if (treeUri == null) {
            updateSettings {
                it.copy(
                    defaultExtractTreeUri = "",
                    defaultExtractFolderName = ""
                )
            }
            _statusMessage.value = if (_settings.value.languageCode == "en") {
                "Extract folder reset to video's folder"
            } else {
                "Ayıklanan altyazı klasörü varsayılana (videonun klasörü) sıfırlandı"
            }
            return
        }
        val displayName = resolveFolderDisplayName(context, treeUri)
        updateSettings {
            it.copy(
                defaultExtractTreeUri = treeUri.toString(),
                defaultExtractFolderName = displayName
            )
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Extract folder set: $displayName"
        } else {
            "Ayıklanan altyazı klasörü seçildi: $displayName"
        }
    }

    // Project Folders (Multi-Video & Multi-Subtitle Scoped Projects)
    // -------------------------------------------------------------------------
    fun createFolder(name: String) {
        val repository = repo ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val folder = ProjectFolder(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            createdAt = System.currentTimeMillis()
        )
        val updated = listOf(folder) + _folders.value
        _folders.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveFolders(updated) }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Folder created: $trimmed"
        } else {
            "Klasör oluşturuldu: $trimmed"
        }
    }

    fun deleteFolder(folderId: String) {
        val repository = repo ?: return
        val updatedFolders = _folders.value.filterNot { it.id == folderId }
        _folders.value = updatedFolders
        if (_activeFolderId.value == folderId) {
            _activeFolderId.value = null
        }
        val updatedProjects = _projects.value.map {
            if (it.folderId == folderId) it.copy(folderId = "") else it
        }
        _projects.value = updatedProjects
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                repository.saveFolders(updatedFolders)
                repository.saveProjectsIndex(updatedProjects)
            }
        }
    }

    fun addVideosToFolder(folderId: String, uris: List<Uri>) {
        val repository = repo ?: return
        if (uris.isEmpty()) return
        val newStrings = uris.map { it.toString() }
        val updated = _folders.value.map { f ->
            if (f.id == folderId) f.copy(videoUris = (f.videoUris + newStrings).distinct()) else f
        }
        _folders.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveFolders(updated) }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "${uris.size} video(s) added to folder"
        } else {
            "Klasöre ${uris.size} video eklendi"
        }
    }

    fun addSubtitlesToFolder(context: Context, folderId: String, uris: List<Uri>) {
        val repository = repo ?: return
        if (uris.isEmpty()) return
        val targetFolder = _folders.value.firstOrNull { it.id == folderId } ?: return
        val existingUriSet = targetFolder.subtitleUris.toSet()
        val existingNames = targetFolder.subtitleUris.mapNotNull { uStr ->
            runCatching { queryFileName(context, Uri.parse(uStr))?.lowercase() }.getOrNull()
        }.toMutableSet()

        val preventDuplicates = _settings.value.preventDuplicateSubtitles
        val addedUris = mutableListOf<String>()
        var skippedCount = 0
        for (uri in uris) {
            val uStr = uri.toString()
            val nameKey = runCatching { queryFileName(context, uri)?.lowercase() }.getOrNull()
            val isDuplicate = uStr in existingUriSet || (nameKey != null && nameKey in existingNames)
            if (preventDuplicates && isDuplicate) {
                skippedCount++
            } else {
                addedUris.add(uStr)
                if (nameKey != null) existingNames.add(nameKey)
            }
        }

        if (addedUris.isEmpty()) {
            _statusMessage.value = if (_settings.value.languageCode == "en") {
                "Selected subtitle(s) are already in this folder"
            } else {
                "Seçilen altyazı(lar) bu klasörde zaten mevcut"
            }
            return
        }

        val updated = _folders.value.map { f ->
            if (f.id == folderId) f.copy(subtitleUris = (f.subtitleUris + addedUris).distinct()) else f
        }
        _folders.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveFolders(updated) }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            if (skippedCount > 0) "${addedUris.size} subtitle(s) added ($skippedCount duplicate skipped)"
            else "${addedUris.size} subtitle(s) added to folder"
        } else {
            if (skippedCount > 0) "${addedUris.size} altyazı eklendi ($skippedCount kopya atlandı)"
            else "Klasöre ${addedUris.size} altyazı eklendi"
        }
    }

    fun removeVideoFromFolder(folderId: String, uriStr: String) {
        val repository = repo ?: return
        val updated = _folders.value.map { f ->
            if (f.id == folderId) f.copy(videoUris = f.videoUris.filterNot { it == uriStr }) else f
        }
        _folders.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveFolders(updated) }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Video removed from folder"
        } else {
            "Video klasörden silindi"
        }
    }

    fun removeSubtitleFromFolder(folderId: String, uriStr: String) {
        val repository = repo ?: return
        val updated = _folders.value.map { f ->
            if (f.id == folderId) f.copy(subtitleUris = f.subtitleUris.filterNot { it == uriStr }) else f
        }
        _folders.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.saveFolders(updated) }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Subtitle removed from folder"
        } else {
            "Altyazı klasörden silindi"
        }
    }

    fun extractEmbeddedSubtitle(
        context: Context,
        videoUri: Uri,
        track: EmbeddedSubtitleTrack,
        onComplete: (Result<String>) -> Unit = {}
    ) {
        val repository = repo ?: run {
            onComplete(Result.failure(IllegalStateException("Repository hazır değil")))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val videoName = queryFileName(context, videoUri) ?: "video.mkv"
                    val baseName = videoName.substringBeforeLast(".").ifBlank { "video" }
                    val langPart = track.language.takeIf { it.isNotBlank() }?.let { ".$it" } ?: ""
                    val outFileName = "$baseName$langPart.${track.extension}"

                    val videoUriStr = videoUri.toString()
                    val matchedFolder = _folders.value.firstOrNull { videoUriStr in it.videoUris }
                        ?: _folders.value.firstOrNull { it.id == _activeFolderId.value }

                    val customExtractUri = _settings.value.defaultExtractTreeUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                    val treeUriCandidates = listOfNotNull(
                        customExtractUri,
                        matchedFolder?.videoTreeUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) },
                        matchedFolder?.subtitleTreeUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                    )

                    var extractedCount = 0
                    var savedUri: Uri? = null
                    var savedToTreeFolder = false

                    for (treeUri in treeUriCandidates) {
                        val writeAttempt = runCatching {
                            repository.writeFileToTreeUri(
                                context = context,
                                treeUri = treeUri,
                                fileName = outFileName,
                                mimeType = track.mimeType
                            ) { out ->
                                extractedCount = MkvSubtitleExtractor.extractTrack(context, videoUri, track, out).getOrThrow()
                            }
                        }
                        if (writeAttempt.isSuccess) {
                            savedUri = writeAttempt.getOrNull()
                            savedToTreeFolder = true
                            break
                        }
                    }

                    if (savedUri == null) {
                        val fallbackDir = java.io.File(context.filesDir, "extracted_subtitles").apply { mkdirs() }
                        val fallbackFile = java.io.File(fallbackDir, outFileName)
                        fallbackFile.outputStream().use { out ->
                            extractedCount = MkvSubtitleExtractor.extractTrack(context, videoUri, track, out).getOrThrow()
                        }
                        savedUri = Uri.fromFile(fallbackFile)
                    }

                    if (matchedFolder != null && savedUri != null) {
                        val savedUriStr = savedUri.toString()
                        val updatedFolders = _folders.value.map { f ->
                            if (f.id == matchedFolder.id) {
                                f.copy(subtitleUris = (f.subtitleUris + savedUriStr).distinct())
                            } else f
                        }
                        _folders.value = updatedFolders
                        repository.saveFolders(updatedFolders)
                    }

                    if (_settings.value.languageCode == "en") {
                        if (savedToTreeFolder) "Extracted to folder: $outFileName ($extractedCount lines)"
                        else "Extracted: $outFileName ($extractedCount lines)"
                    } else {
                        if (savedToTreeFolder) "Klasöre ayıklandı: $outFileName ($extractedCount satır)"
                        else "Ayıklandı: $outFileName ($extractedCount satır)"
                    }
                }
            }
            _isBusy.value = false
            result.onSuccess { msg ->
                _statusMessage.value = msg
            }.onFailure { err ->
                _statusMessage.value = if (_settings.value.languageCode == "en") {
                    "Extract failed: ${err.localizedMessage ?: "Error"}"
                } else {
                    "Ayıklama hatası: ${err.localizedMessage ?: "Hata"}"
                }
            }
            onComplete(result)
        }
    }


    private fun listFilesInTreeUri(
        context: Context,
        treeUri: Uri,
        allowedExtensions: Set<String>
    ): List<String> {
        val out = mutableListOf<Pair<String, String>>()
        try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val childId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: continue else continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext in allowedExtensions) {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        out.add(name to fileUri.toString())
                    }
                }
            }
        } catch (_: Exception) {
            // Tree erişim hatası
        }
        return out.sortedBy { it.first.lowercase() }.map { it.second }
    }

    fun setFolderVideoTree(context: Context, folderId: String, treeUri: Uri) {
        val repository = repo ?: return
        val name = resolveFolderDisplayName(context, treeUri)
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) {
                listFilesInTreeUri(context, treeUri, setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts"))
            }
            val updated = _folders.value.map { f ->
                if (f.id == folderId) {
                    f.copy(
                        videoTreeUri = treeUri.toString(),
                        videoTreeName = name,
                        videoUris = (f.videoUris + found).distinct()
                    )
                } else f
            }
            _folders.value = updated
            withContext(Dispatchers.IO) {
                runCatching { repository.saveFolders(updated) }
            }
            _statusMessage.value = if (_settings.value.languageCode == "en") {
                "Video folder linked: $name (${found.size} video(s) listed)"
            } else {
                "Video klasörü bağlandı: $name (${found.size} video listelendi)"
            }
        }
    }

    fun setFolderSubtitleTree(context: Context, folderId: String, treeUri: Uri) {
        val repository = repo ?: return
        val name = resolveFolderDisplayName(context, treeUri)
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) {
                listFilesInTreeUri(context, treeUri, setOf("ass", "ssa", "srt", "vtt"))
            }
            val updated = _folders.value.map { f ->
                if (f.id == folderId) {
                    f.copy(
                        subtitleTreeUri = treeUri.toString(),
                        subtitleTreeName = name,
                        subtitleUris = (f.subtitleUris + found).distinct()
                    )
                } else f
            }
            _folders.value = updated
            withContext(Dispatchers.IO) {
                runCatching { repository.saveFolders(updated) }
            }
            _statusMessage.value = if (_settings.value.languageCode == "en") {
                "Subtitle folder linked: $name (${found.size} subtitle(s) listed)"
            } else {
                "Altyazı klasörü bağlandı: $name (${found.size} altyazı listelendi)"
            }
        }
    }

    private suspend fun openProjectInternal(repository: ProjectRepository, project: ProjectInfo) {
        val (meta, parsed) = withContext(Dispatchers.IO) { repository.loadWorkingCopy(project) }
        val orig = withContext(Dispatchers.IO) { repository.loadOriginalCues(project) }
        val projGlossary = withContext(Dispatchers.IO) {
            repository.loadGlossary(project.id).ifBlank { repository.loadGlobalGlossary() }
        }
        val savedUndo = withContext(Dispatchers.IO) {
            val loaded = repository.loadUndoSnapshot(project)
            if (loaded != null && loaded != parsed) loaded else null
        }
        val savedAiState = withContext(Dispatchers.IO) { repository.loadAiState(project.id) }
        aiTranslationCache.clear()
        aiTranslationCache.putAll(savedAiState.translationCache)
        lastAiTranslatedIndex = savedAiState.lastTranslatedIndex
        _currentProject.value = project
        _metadata.value = meta
        _cues.value = parsed
        _originalCues.value = orig
        _glossary.value = projGlossary
        rebuildIntervalIndex(parsed)
        _videoUri.value = project.videoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        _audioDelayMs.value = 0L
        _subtitleDelayMs.value = 0L
        updatePlaybackPosition(project.lastPositionMs)
        undoStack.clear()
        redoStack.clear()
        if (savedUndo != null) {
            undoStack.addLast(UndoAction.BatchSnapshot("Previous session", savedUndo))
        }
        syncUndoRedoFlags()
        _searchQuery.value = ""
        _diagnosticFilter.value = DiagnosticFilter.ALL
        _filteredIndices.value = emptyList()
        withContext(Dispatchers.IO) { repository.setLastActiveProjectId(project.id) }
        if (project.lastSavedAt > 0L) {
            _saveState.value = SaveState.Saved(project.lastSavedAt)
        }
        syncMediaSession()
    }

    fun switchProject(project: ProjectInfo) {
        val repository = repo ?: return
        viewModelScope.launch {
            flushPendingSave()
            _isBusy.value = true
            try {
                openProjectInternal(repository, project)
                _statusMessage.value = if (_settings.value.languageCode == "en") {
                    "Project opened: ${project.name}"
                } else {
                    "Proje açıldı: ${project.name}"
                }
            } catch (e: Exception) {
                _statusMessage.value = "Proje açılamadı: ${e.localizedMessage}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createEmptyProject(name: String, format: SubtitleFormat) {
        val repository = repo ?: return
        viewModelScope.launch {
            flushPendingSave()
            val created = withContext(Dispatchers.IO) {
                repository.createNewProject(name, format)
            }
            _projects.value = withContext(Dispatchers.IO) { repository.loadProjectsIndex() }
            openProjectInternal(repository, created)
            _statusMessage.value = if (_settings.value.languageCode == "en") {
                "New project created: ${created.name}"
            } else {
                "Yeni proje oluşturuldu: ${created.name}"
            }
        }
    }

    fun renameProject(projectId: String, newName: String) {
        val repository = repo ?: return
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val updatedList = _projects.value.map {
                if (it.id == projectId) it.copy(name = trimmed, updatedAt = System.currentTimeMillis()) else it
            }
            _projects.value = updatedList
            if (_currentProject.value?.id == projectId) {
                _currentProject.value = _currentProject.value?.copy(name = trimmed)
            }
            withContext(Dispatchers.IO) { repository.saveProjectsIndex(updatedList) }
        }
    }

    fun deleteProject(projectId: String) {
        val repository = repo ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                withContext(Dispatchers.IO) { repository.deleteProject(projectId) }
                val remaining = withContext(Dispatchers.IO) { repository.loadProjectsIndex() }
                _projects.value = remaining
                if (_currentProject.value?.id == projectId) {
                    val next = remaining.firstOrNull()
                    if (next != null) {
                        openProjectInternal(repository, next)
                    } else {
                        _currentProject.value = null
                        _metadata.value = SubtitleDocumentMetadata()
                        _cues.value = emptyList()
                        _originalCues.value = emptyList()
                        _glossary.value = withContext(Dispatchers.IO) { repository.loadGlobalGlossary() }
                        _searchQuery.value = ""
                        _diagnosticFilter.value = DiagnosticFilter.ALL
                        _filteredIndices.value = emptyList()
                        undoStack.clear()
                        redoStack.clear()
                        syncUndoRedoFlags()
                        aiTranslationCache.clear()
                        lastAiTranslatedIndex = -1
                        rebuildIntervalIndex(emptyList())
                        _videoUri.value = null
                        _saveState.value = SaveState.Idle
                    }
                }
                _statusMessage.value = if (_settings.value.languageCode == "en") "Project deleted" else "Proje silindi"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setVideoUri(uri: Uri) {
        _videoUri.value = uri
        val uriStr = uri.toString()
        val updatedSettings = _settings.value.copy(lastVideoPickerUri = uriStr)
        _settings.value = updatedSettings
        val repository = repo
        if (repository != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    repository.saveSettings(updatedSettings)
                    repository.setLastVideoUri(uriStr)
                }
            }
        }
        val cur = _currentProject.value
        if (cur != null) {
            _currentProject.value = cur.copy(videoUri = uriStr, updatedAt = System.currentTimeMillis())
            scheduleDebouncedAutosave(immediate = true)
        }
    }

    private fun rememberSubtitlePickerUri(uri: Uri) {
        val uriStr = uri.toString()
        if (_settings.value.lastSubtitlePickerUri != uriStr) {
            updateSettings { it.copy(lastSubtitlePickerUri = uriStr) }
        }
    }

    fun setAutoExportSuffix(suffix: String) {
        if (_settings.value.autoExportSuffix != suffix) {
            updateSettings { it.copy(autoExportSuffix = suffix) }
        }
    }

    fun saveGlossary(text: String) {
        val repository = repo ?: return
        val project = _currentProject.value
        _glossary.value = text
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveGlobalGlossary(text)
            if (project != null) {
                repository.saveGlossary(project.id, text)
            }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Glossary saved"
        } else {
            "Terim sözlüğü kaydedildi"
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    // -------------------------------------------------------------------------
    // Interval Index & O(log N) Complete Simultaneous Cue Lookup
    // -------------------------------------------------------------------------
    private fun rebuildIntervalIndex(list: List<SubtitleCue>) {
        if (list.isEmpty()) {
            sortedStartOrder = IntArray(0)
            maxEndPrefix = LongArray(0)
            return
        }
        val order = (list.indices).sortedWith(compareBy<Int> { list[it].startMs }.thenBy { it }).toIntArray()
        val maxEnd = LongArray(order.size)
        var runningMax = Long.MIN_VALUE
        for (k in order.indices) {
            val endVal = list[order[k]].endMs
            if (endVal > runningMax) runningMax = endVal
            maxEnd[k] = runningMax
        }
        sortedStartOrder = order
        maxEndPrefix = maxEnd
    }

    fun updatePlaybackPosition(positionMs: Long) {
        _currentPositionMs.value = positionMs
        val list = _cues.value
        if (list.isEmpty() || sortedStartOrder.isEmpty()) {
            if (_activeCueIndices.value.isNotEmpty()) _activeCueIndices.value = emptyList()
            return
        }
        // Apply user's subtitle delay offset so positive delay shows cues later
        val effectivePosMs = positionMs - _subtitleDelayMs.value
        val active = findActiveCueIndices(list, effectivePosMs)
        if (_activeCueIndices.value != active) {
            _activeCueIndices.value = active
        }
    }

    private fun findActiveCueIndices(list: List<SubtitleCue>, posMs: Long): List<Int> {
        val order = sortedStartOrder
        var low = 0
        var high = order.lastIndex
        var upperBound = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (list[order[mid]].startMs <= posMs) {
                upperBound = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (upperBound == -1) return emptyList()

        val result = ArrayList<Int>(4)
        var k = upperBound
        while (k >= 0 && maxEndPrefix[k] >= posMs) {
            val origIdx = order[k]
            val cue = list[origIdx]
            if (cue.isDialogue && posMs in cue.startMs..cue.endMs) {
                result.add(origIdx)
            }
            k--
        }
        result.sort()
        return result
    }

    // -------------------------------------------------------------------------
    // Search, Diagnostics & Filtering (includes HIGH_CPS)
    // -------------------------------------------------------------------------
    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        recomputeFilter()
    }

    fun toggleCaseSensitive() {
        _caseSensitiveSearch.value = !_caseSensitiveSearch.value
        recomputeFilter()
    }

    fun toggleWholeWord() {
        _wholeWordSearch.value = !_wholeWordSearch.value
        recomputeFilter()
    }

    fun setDiagnosticFilter(filter: DiagnosticFilter) {
        _diagnosticFilter.value = filter
        recomputeFilter()
    }

    private fun recomputeFilter() {
        searchJob?.cancel()
        val query = _searchQuery.value
        val filter = _diagnosticFilter.value
        if (query.isBlank() && filter == DiagnosticFilter.ALL) {
            _filteredIndices.value = emptyList()
            return
        }
        val caseSens = _caseSensitiveSearch.value
        val wholeWord = _wholeWordSearch.value
        val warnThr = _settings.value.cpsWarningThreshold
        val critThr = _settings.value.cpsCriticalThreshold

        searchJob = viewModelScope.launch {
            delay(140)
            val list = _cues.value
            val matches = withContext(Dispatchers.Default) {
                val wordRegex = if (query.isNotBlank() && wholeWord) {
                    val opts = if (caseSens) emptySet() else setOf(RegexOption.IGNORE_CASE)
                    Regex("\\b${Regex.escape(query)}\\b", opts)
                } else null

                val overlapSet = if (filter == DiagnosticFilter.OVERLAPPING) {
                    computeOverlappingIndices(list)
                } else emptySet()

                val res = ArrayList<Int>(256)
                for (i in list.indices) {
                    val c = list[i]
                    val passDiag = when (filter) {
                        DiagnosticFilter.ALL -> true
                        DiagnosticFilter.MODIFIED -> c.isModified
                        DiagnosticFilter.INVALID_TIME -> c.isDialogue && (c.endMs <= c.startMs || c.startMs < 0L)
                        DiagnosticFilter.OVERLAPPING -> i in overlapSet
                        DiagnosticFilter.EMPTY_TEXT -> c.isDialogue && c.text.isBlank()
                        DiagnosticFilter.HIGH_CPS -> c.isDialogue && run {
                            val lvl = CpsCalculator.calculate(c.text, c.startMs, c.endMs, warnThr, critThr).level
                            lvl == CpsLevel.WARNING || lvl == CpsLevel.CRITICAL || lvl == CpsLevel.INVALID
                        }
                    }
                    if (!passDiag) continue

                    val passQuery = if (query.isBlank()) {
                        true
                    } else {
                        val hasAssSyntax = c.text.contains('{') || c.text.contains("\\N") || c.text.contains("\\n") || c.text.contains("\\h")
                        val visibleText = if (hasAssSyntax) stripAssTagsForPreview(c.text).cleanText else c.text
                        if (wordRegex != null) {
                            wordRegex.containsMatchIn(c.text) || (visibleText !== c.text && wordRegex.containsMatchIn(visibleText))
                        } else {
                            c.text.contains(query, ignoreCase = !caseSens) || (visibleText !== c.text && visibleText.contains(query, ignoreCase = !caseSens))
                        }
                    }
                    if (passQuery) res.add(i)
                }
                res
            }
            _filteredIndices.value = matches
        }
    }

    private fun computeOverlappingIndices(list: List<SubtitleCue>): Set<Int> {
        val result = HashSet<Int>()
        val order = sortedStartOrder
        for (k in 0 until order.lastIndex) {
            val idxA = order[k]
            val a = list[idxA]
            if (!a.isDialogue) continue
            for (m in (k + 1) until order.size) {
                val idxB = order[m]
                val b = list[idxB]
                if (!b.isDialogue) continue
                if (b.startMs >= a.endMs) break
                result.add(idxA)
                result.add(idxB)
            }
        }
        return result
    }

    // -------------------------------------------------------------------------
    // Editing, Batch Operations & Delta-based Undo/Redo
    // -------------------------------------------------------------------------
    private fun pushUndo(action: UndoAction) {
        val prevSnapshot = _cues.value
        if (undoStack.size >= 30) undoStack.removeFirst()
        undoStack.addLast(action)
        redoStack.clear()
        syncUndoRedoFlags()
        val repository = repo
        val project = _currentProject.value
        val meta = _metadata.value
        if (repository != null && project != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    repository.saveUndoSnapshot(project.id, meta, prevSnapshot)
                }
            }
        }
    }

    private fun syncUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun updateCue(index: Int, newStartMs: Long, newEndMs: Long, newText: String) {
        val current = _cues.value
        if (index !in current.indices) return
        val before = current[index]
        val normalizedText = if (_metadata.value.format != SubtitleFormat.SRT) {
            newText.replace("\r\n", "\\N").replace("\n", "\\N").replace("\r", "")
        } else {
            newText
        }
        val after = before.copy(
            startMs = newStartMs,
            endMs = newEndMs,
            text = normalizedText,
            isModified = true
        )
        pushUndo(UndoAction.EditCue(index, before, after))
        applyListUpdate(current.toMutableList().apply { set(index, after) })
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Line #${index + 1} updated"
        } else {
            "Satır #${index + 1} güncellendi"
        }
    }

    fun updateCueTiming(index: Int, newStartMs: Long, newEndMs: Long) {
        val current = _cues.value
        if (index !in current.indices) return
        val before = current[index]
        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = newEndMs.coerceAtLeast(safeStart + 100L)
        if (before.startMs == safeStart && before.endMs == safeEnd) return
        val after = before.copy(
            startMs = safeStart,
            endMs = safeEnd,
            isModified = true
        )
        pushUndo(UndoAction.EditCue(index, before, after))
        applyListUpdate(current.toMutableList().apply { set(index, after) })
    }

    fun addCueAfter(afterIndex: Int, startMs: Long, endMs: Long, text: String) {
        val current = _cues.value
        val insertIdx = (afterIndex + 1).coerceIn(0, current.size)
        val newId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
        val refCue = current.getOrNull(afterIndex)
        val defaultStyle = if (_metadata.value.styles.containsKey("Default")) {
            "Default"
        } else {
            refCue?.style ?: _metadata.value.styles.keys.firstOrNull() ?: "Default"
        }
        val newCue = SubtitleCue(
            id = newId,
            startMs = startMs,
            endMs = endMs,
            text = text,
            eventType = "Dialogue",
            layer = refCue?.layer ?: "0",
            style = defaultStyle,
            isModified = true
        )
        pushUndo(UndoAction.AddCue(insertIdx, newCue))
        applyListUpdate(current.toMutableList().apply { add(insertIdx, newCue) })
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "New line #${insertIdx + 1} added"
        } else {
            "Yeni satır #${insertIdx + 1} eklendi"
        }
    }

    fun deleteCues(indices: Set<Int>) {
        if (indices.isEmpty()) return
        val current = _cues.value
        val sortedDesc = indices.filter { it in current.indices }.sortedDescending()
        if (sortedDesc.isEmpty()) return
        val removed = sortedDesc.map { it to current[it] }.reversed()
        pushUndo(UndoAction.DeleteCues(removed))
        val mutable = current.toMutableList()
        for (idx in sortedDesc) {
            mutable.removeAt(idx)
        }
        applyListUpdate(mutable)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "${sortedDesc.size} line(s) deleted"
        } else {
            "${sortedDesc.size} satır silindi"
        }
    }

    fun shiftTimes(indices: Set<Int>?, deltaMs: Long) {
        if (deltaMs == 0L) return
        val current = _cues.value
        if (current.isEmpty()) return
        pushUndo(UndoAction.BatchSnapshot("Shift times", current))
        val updated = current.mapIndexed { idx, cue ->
            if (indices == null || idx in indices) {
                cue.copy(
                    startMs = (cue.startMs + deltaMs).coerceAtLeast(0L),
                    endMs = (cue.endMs + deltaMs).coerceAtLeast(0L),
                    isModified = true
                )
            } else cue
        }
        applyListUpdate(updated)
        val count = indices?.size ?: updated.size
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "$count lines shifted by $deltaMs ms"
        } else {
            "$count satır ${deltaMs} ms kaydırıldı"
        }
    }

    fun findAndReplace(find: String, replace: String, caseSensitive: Boolean, wholeWord: Boolean) {
        if (find.isEmpty()) return
        val current = _cues.value
        var replacedCount = 0
        val updated = current.map { cue ->
            val newText = replaceVisibleAssText(
                raw = cue.text,
                find = find,
                replace = replace,
                caseSensitive = caseSensitive,
                wholeWord = wholeWord
            )
            if (newText != null) {
                replacedCount++
                cue.copy(text = newText, isModified = true)
            } else cue
        }
        if (replacedCount == 0) {
            _statusMessage.value = if (_settings.value.languageCode == "en") "No matches found" else "Eşleşme bulunamadı"
            return
        }
        pushUndo(UndoAction.BatchSnapshot("Find & replace", current))
        applyListUpdate(updated)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Replaced in $replacedCount lines"
        } else {
            "$replacedCount satırda değiştirildi"
        }
    }

    fun analyzeTiming(skipPositionedAssLines: Boolean): TimingAnalysisReport {
        val s = _settings.value
        val cfg = TimingOptimizerConfig(
            warningCps = s.cpsWarningThreshold,
            criticalCps = s.cpsCriticalThreshold,
            targetMaxCps = (s.cpsWarningThreshold - 0.5f).coerceAtLeast(10f),
            skipPositionedAssLines = skipPositionedAssLines
        )
        return TimingAnalyzer.analyzeAndPlan(_cues.value, cfg)
    }

    fun applyTimingReport(report: TimingAnalysisReport) {
        if (report.fixableCount <= 0) return
        val current = _cues.value
        pushUndo(UndoAction.BatchSnapshot("Timing/CPS optimize", current))
        applyListUpdate(report.proposedCues)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Applied ${report.fixableCount} timing fixes (Undo available)"
        } else {
            "${report.fixableCount} zaman düzeltmesi uygulandı (Geri Al kullanılabilir)"
        }
    }

    fun sortCuesByStartTime() {
        val current = _cues.value
        if (current.size < 2) return
        pushUndo(UndoAction.BatchSnapshot("Sort by time", current))
        val sorted = current.sortedBy { it.startMs }
        applyListUpdate(sorted)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Lines sorted by start time"
        } else {
            "Satırlar başlangıç zamanına göre sıralandı"
        }
    }

    fun moveCueTo(fromIndex: Int, targetLineNumber1Based: Int) {
        val current = _cues.value
        if (fromIndex !in current.indices) return
        val toIndex = (targetLineNumber1Based - 1).coerceIn(0, current.lastIndex)
        if (toIndex == fromIndex) return
        pushUndo(UndoAction.BatchSnapshot("Move line", current))
        val mutable = current.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        applyListUpdate(mutable)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Moved #${fromIndex + 1} → #${toIndex + 1}"
        } else {
            "#${fromIndex + 1} → #${toIndex + 1} sırasına taşındı"
        }
    }

    fun formatCuesForClipboard(indices: Set<Int>): String {
        val current = _cues.value
        val selected = indices.filter { it in current.indices }.sorted().map { current[it] }
        if (selected.isEmpty()) return ""
        val isAss = _metadata.value.format != SubtitleFormat.SRT
        return if (isAss) {
            selected.joinToString("\n") { cue ->
                val start = SubtitleParser.formatAssTime(cue.startMs)
                val end = SubtitleParser.formatAssTime(cue.endMs)
                "${cue.eventType}: ${cue.layer},$start,$end,${cue.style},${cue.name},${cue.marginL},${cue.marginR},${cue.marginV},${cue.effect},${cue.text}"
            }
        } else {
            selected.mapIndexed { i, cue ->
                val start = SubtitleParser.formatSrtTime(cue.startMs)
                val end = SubtitleParser.formatSrtTime(cue.endMs)
                "${i + 1}\n$start --> $end\n${cue.text}"
            }.joinToString("\n\n")
        }
    }

    fun pasteCuesFromText(rawText: String, insertAfterIndex: Int? = null): Int {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return 0
        val looksAss = trimmed.contains("Dialogue:", ignoreCase = true) || trimmed.contains("Comment:", ignoreCase = true)
        val looksSrt = trimmed.contains("-->")
        val fakeName = if (looksAss) "paste.ass" else "paste.srt"
        val parsedCues = runCatching {
            val stream = if (looksAss && !trimmed.contains("[Events]", ignoreCase = true)) {
                "[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n$trimmed".byteInputStream(Charsets.UTF_8)
            } else {
                trimmed.byteInputStream(Charsets.UTF_8)
            }
            stream.use { SubtitleParser.parse(it, fakeName).second }
        }.getOrDefault(emptyList())

        val current = _cues.value
        val nextIdStart = (current.maxOfOrNull { it.id } ?: 0L) + 1L
        val toInsert = if (parsedCues.isNotEmpty() && (looksAss || looksSrt)) {
            parsedCues.mapIndexed { idx, cue -> cue.copy(id = nextIdStart + idx, isModified = true) }
        } else {
            listOf(
                SubtitleCue(
                    id = nextIdStart,
                    startMs = 0L,
                    endMs = 2000L,
                    text = trimmed.replace("\r", "").replace("\n", "\\N"),
                    isModified = true
                )
            )
        }
        val insertPos = (insertAfterIndex?.plus(1) ?: current.size).coerceIn(0, current.size)
        pushUndo(UndoAction.BatchSnapshot("Paste lines", current))
        val mutable = current.toMutableList()
        mutable.addAll(insertPos, toInsert)
        applyListUpdate(mutable)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Pasted ${toInsert.size} line(s)"
        } else {
            "${toInsert.size} satır yapıştırıldı"
        }
        return toInsert.size
    }

    fun updateAssStyle(updated: AssStyle) {
        val meta = _metadata.value
        val newStyles = meta.styles.toMutableMap().apply {
            put(updated.name, updated)
        }
        fun toAssColor(c: androidx.compose.ui.graphics.Color): String {
            val a = (255 - (c.alpha * 255f).toInt().coerceIn(0, 255))
            val r = (c.red * 255f).toInt().coerceIn(0, 255)
            val g = (c.green * 255f).toInt().coerceIn(0, 255)
            val b = (c.blue * 255f).toInt().coerceIn(0, 255)
            return String.format("&H%02X%02X%02X%02X", a, b, g, r)
        }
        val boolInt = { b: Boolean -> if (b) "-1" else "0" }
        val newStyleLine = "Style: ${updated.name},${updated.fontName},${updated.fontSize.toInt()},${toAssColor(updated.primaryColor)},${toAssColor(updated.secondaryColor)},${toAssColor(updated.outlineColor)},${toAssColor(updated.backColor)},${boolInt(updated.bold)},${boolInt(updated.italic)},${boolInt(updated.underline)},${boolInt(updated.strikeOut)},${updated.scaleX.toInt()},${updated.scaleY.toInt()},${updated.spacing},${updated.angle},${updated.borderStyle},${updated.outline},${updated.shadow},${updated.alignment},${updated.marginL},${updated.marginR},${updated.marginV},1"

        var replaced = false
        val newHeader = meta.assHeaderLines.map { line ->
            if (line.startsWith("Style:", ignoreCase = true)) {
                val styleName = line.substringAfter(":").substringBefore(",").trim()
                if (styleName == updated.name) {
                    replaced = true
                    newStyleLine
                } else {
                    line
                }
            } else {
                line
            }
        }.toMutableList()
        if (!replaced && newHeader.isNotEmpty()) {
            newHeader.add(newStyleLine)
        }
        _metadata.value = meta.copy(styles = newStyles, assHeaderLines = newHeader)
        scheduleDebouncedAutosave(immediate = true)
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "Style updated: ${updated.name}"
        } else {
            "Stil güncellendi: ${updated.name}"
        }
    }

    // -------------------------------------------------------------------------
    // Optional AI Translation (Gemini)
    // -------------------------------------------------------------------------
    fun testAiConnection() {
        val s = _settings.value
        val provider = s.activeAiProvider()
        val apiKey = s.apiKeyFor(provider)
        val model = s.modelFor(provider)
        if (provider != AiProvider.CUSTOM && apiKey.isBlank()) {
            _statusMessage.value = if (s.languageCode == "en") {
                "Please enter a ${provider.displayName} API key first"
            } else {
                "Önce ${provider.displayName} API anahtarı girin"
            }
            return
        }
        if (provider == AiProvider.CUSTOM && s.aiCustomBaseUrl.isBlank()) {
            _statusMessage.value = if (s.languageCode == "en") {
                "Please enter a Custom Base URL first"
            } else {
                "Önce özel API adresini (Base URL) girin"
            }
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = GeminiTranslator.testConnection(
                apiKey = apiKey,
                model = model,
                provider = provider,
                customBaseUrl = s.aiCustomBaseUrl,
                temperature = s.aiTemperature
            )
            _isBusy.value = false
            _statusMessage.value = res.fold(
                onSuccess = {
                    if (s.languageCode == "en") "${provider.displayName} connection OK ($model)"
                    else "${provider.displayName} bağlantısı başarılı ($model)"
                },
                onFailure = { e -> "${provider.displayName} error: ${e.localizedMessage ?: "Connection failed"}" }
            )
        }
    }

    fun translateSingleTextWithAi(
        text: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit = { msg -> _statusMessage.value = msg }
    ) {
        val s = _settings.value
        val provider = s.activeAiProvider()
        val apiKey = s.apiKeyFor(provider)
        val model = s.modelFor(provider)
        if (provider != AiProvider.CUSTOM && apiKey.isBlank()) {
            onError(
                if (s.languageCode == "en") {
                    "Enter a ${provider.displayName} API key in Settings first"
                } else {
                    "AI çeviri için Ayarlar'dan ${provider.displayName} API anahtarı girin"
                }
            )
            return
        }
        if (provider == AiProvider.CUSTOM && s.aiCustomBaseUrl.isBlank()) {
            onError(
                if (s.languageCode == "en") {
                    "Enter a Custom Base URL in Settings first"
                } else {
                    "Ayarlar'dan özel API adresini (Base URL) girin"
                }
            )
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = GeminiTranslator.translateSingle(
                text = text,
                apiKey = apiKey,
                model = model,
                targetLanguage = s.aiTargetLanguage,
                customPrompt = s.aiCustomPrompt,
                glossary = _glossary.value,
                provider = provider,
                customBaseUrl = s.aiCustomBaseUrl,
                temperature = s.aiTemperature
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { translated -> onResult(translated) },
                onFailure = { e ->
                    onError(e.localizedMessage ?: "Translation failed")
                }
            )
        }
    }

    private fun normalizeAiCacheKey(text: String): String =
        text.trim().replace(Regex("\\s+"), " ")

    fun resetAiTranslationProgress() {
        lastAiTranslatedIndex = -1
        aiTranslationCache.clear()
        val repository = repo
        val projectId = _currentProject.value?.id
        if (repository != null && projectId != null) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.clearAiState(projectId)
            }
        }
        _statusMessage.value = if (_settings.value.languageCode == "en") {
            "AI translation cache and checkpoint cleared"
        } else {
            "AI çeviri önbelleği ve kaldığı yer sıfırlandı"
        }
    }

    fun translateBatchWithAi(targetIndices: Set<Int>?) {
        val s = _settings.value
        val provider = s.activeAiProvider()
        val apiKey = s.apiKeyFor(provider)
        val model = s.modelFor(provider)
        if (provider != AiProvider.CUSTOM && apiKey.isBlank()) {
            _statusMessage.value = if (s.languageCode == "en") {
                "Enter a ${provider.displayName} API key in Settings first"
            } else {
                "AI çeviri için Ayarlar'dan ${provider.displayName} API anahtarı girin"
            }
            return
        }
        if (provider == AiProvider.CUSTOM && s.aiCustomBaseUrl.isBlank()) {
            _statusMessage.value = if (s.languageCode == "en") {
                "Enter a Custom Base URL in Settings first"
            } else {
                "Ayarlar'dan özel API adresini (Base URL) girin"
            }
            return
        }
        val current = _cues.value
        val allDialogueIndices = current.indices.filter { idx ->
            val cue = current[idx]
            cue.isDialogue && cue.text.isNotBlank() && (targetIndices == null || idx in targetIndices)
        }
        if (allDialogueIndices.isEmpty()) return

        // Resume support for full-file translation: never restart from line 1 if we already saved progress
        val isFullPass = targetIndices == null
        var resumeAnchorIdx = -1
        val indicesToTranslate = if (isFullPass && lastAiTranslatedIndex >= 0) {
            val remaining = allDialogueIndices.filter { it > lastAiTranslatedIndex }
            if (remaining.isNotEmpty()) {
                resumeAnchorIdx = lastAiTranslatedIndex
                remaining
            } else {
                // Already finished the file previously; start a fresh pass
                lastAiTranslatedIndex = -1
                allDialogueIndices
            }
        } else {
            allDialogueIndices
        }

        val repository = repo
        val projectId = _currentProject.value?.id

        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            val total = indicesToTranslate.size
            val chunkSize = s.aiChunkSize.coerceIn(10, 60)
            val chunks = indicesToTranslate.chunked(chunkSize)
            val working = current.toMutableList()
            val projGlossary = _glossary.value
            pushUndo(UndoAction.BatchSnapshot("AI Translate", current))
            var completed = 0
            var cacheHits = 0
            var apiChunksSent = 0
            val isResuming = resumeAnchorIdx >= 0

            _aiProgress.value = AiTranslationProgress(
                0,
                total,
                if (isResuming) {
                    if (s.languageCode == "en") "Resuming with last 50 translated dialogues as context..."
                    else "Kaldığı yerden devam ediliyor (son 50 diyalog bağlam)..."
                } else {
                    ""
                }
            )

            try {
                for ((chunkIdx, chunk) in chunks.withIndex()) {
                    // Fill any repeated lines straight from in-memory/disk cache (saves API requests)
                    val uncachedLocalIndices = ArrayList<Int>(chunk.size)
                    val uncachedSourceTexts = ArrayList<String>(chunk.size)
                    var chunkCacheHits = 0
                    for (localIdx in chunk.indices) {
                        val origIdx = chunk[localIdx]
                        val origText = working[origIdx].text
                        val key = normalizeAiCacheKey(origText)
                        val cached = aiTranslationCache[key]
                        if (cached != null && isFullPass) {
                            working[origIdx] = working[origIdx].copy(text = cached, isModified = true)
                            cacheHits++
                            chunkCacheHits++
                        } else {
                            uncachedLocalIndices.add(localIdx)
                            uncachedSourceTexts.add(origText)
                        }
                    }

                    if (uncachedSourceTexts.isNotEmpty()) {
                        if (apiChunksSent > 0) {
                            val waitSec = s.aiPacingSeconds.coerceIn(2, 30)
                            for (sec in waitSec downTo 1) {
                                _aiProgress.value = AiTranslationProgress(
                                    completed,
                                    total,
                                    if (s.languageCode == "en") "Pacing (${sec}s)..."
                                    else "Hız sınırı koruması (${sec}sn)..."
                                )
                                delay(1_000L)
                            }
                        }

                        val firstIdx = chunk.first()
                        val lastIdx = chunk.last()
                        // Boosted background context: 50 dialogues on resume, 25 on regular chunks.
                        // Pair original source -> translated text so addressee ("you" -> sen/siz) & tone stay consistent.
                        val origSnapshot = _originalCues.value
                        val prevContextCount = if (isResuming && chunkIdx == 0) 50 else 25
                        val prevContext = ArrayList<String>(prevContextCount)
                        var pIdx = firstIdx - 1
                        while (pIdx >= 0 && prevContext.size < prevContextCount) {
                            val item = working[pIdx]
                            if (item.isDialogue && item.text.isNotBlank()) {
                                val srcText = com.sublite.app.OriginalTextMatcher.findOriginalText(
                                    cues = working,
                                    targetIndex = pIdx,
                                    originalCues = origSnapshot
                                )?.trim()
                                val entry = if (!srcText.isNullOrBlank() && srcText != item.text.trim()) {
                                    "$srcText => ${item.text.trim()}"
                                } else {
                                    item.text.trim()
                                }
                                prevContext.add(entry)
                            }
                            pIdx--
                        }
                        prevContext.reverse()

                        val nextContextCount = 10
                        val nextContext = ArrayList<String>(nextContextCount)
                        var nIdx = lastIdx + 1
                        while (nIdx < working.size && nextContext.size < nextContextCount) {
                            val item = working[nIdx]
                            if (item.isDialogue && item.text.isNotBlank()) {
                                nextContext.add(item.text.trim())
                            }
                            nIdx++
                        }

                        val res = GeminiTranslator.translateBatch(
                            texts = uncachedSourceTexts,
                            apiKey = apiKey,
                            model = model,
                            targetLanguage = s.aiTargetLanguage,
                            customPrompt = s.aiCustomPrompt,
                            glossary = projGlossary,
                            prevContext = prevContext,
                            nextContext = nextContext,
                            provider = provider,
                            customBaseUrl = s.aiCustomBaseUrl,
                            temperature = s.aiTemperature,
                            onRetryWait = { sec ->
                                _aiProgress.value = AiTranslationProgress(
                                    completed,
                                    total,
                                    if (s.languageCode == "en") "Rate limit, retrying in ${sec}s..."
                                    else "Hız sınırı, ${sec}sn sonra tekrar denenecek..."
                                )
                            }
                        )
                        val translated = res.getOrElse { err ->
                            throw err
                        }
                        apiChunksSent++

                        uncachedLocalIndices.forEachIndexed { pos, localIdx ->
                            val origIdx = chunk[localIdx]
                            val origText = working[origIdx].text
                            val newText = translated.getOrNull(pos) ?: origText
                            val key = normalizeAiCacheKey(origText)
                            if (key.isNotEmpty() && newText.isNotBlank()) {
                                aiTranslationCache[key] = newText
                            }
                            working[origIdx] = working[origIdx].copy(text = newText, isModified = true)
                        }
                    }

                    if (isFullPass) {
                        lastAiTranslatedIndex = maxOf(lastAiTranslatedIndex, chunk.last())
                    }
                    completed += chunk.size
                    applyListUpdate(working.toList())

                    // Persist checkpoint & cache immediately after every chunk
                    if (repository != null && projectId != null) {
                        val snapshotState = AiTranslationState(
                            lastTranslatedIndex = lastAiTranslatedIndex,
                            translationCache = HashMap(aiTranslationCache)
                        )
                        withContext(Dispatchers.IO) {
                            runCatching { repository.saveAiState(projectId, snapshotState) }
                        }
                    }

                    val statusHint = when {
                        chunkCacheHits > 0 && uncachedSourceTexts.isEmpty() ->
                            if (s.languageCode == "en") "Loaded $chunkCacheHits lines from memory"
                            else "$chunkCacheHits satır önbellekten alındı"
                        cacheHits > 0 ->
                            if (s.languageCode == "en") "$cacheHits lines reused from memory"
                            else "$cacheHits satır önbellekten kullanıldı"
                        else -> ""
                    }
                    _aiProgress.value = AiTranslationProgress(completed, total, statusHint)
                }

                _statusMessage.value = if (s.languageCode == "en") {
                    if (cacheHits > 0) "AI translated $completed lines ($cacheHits from memory)"
                    else "AI translated $completed lines"
                } else {
                    if (cacheHits > 0) "AI ile $completed satır çevrildi ($cacheHits önbellekten)"
                    else "AI ile $completed satır çevrildi"
                }
            } catch (_: CancellationException) {
                if (completed > 0) applyListUpdate(working)
                _statusMessage.value = if (s.languageCode == "en") {
                    "AI paused ($completed/$total saved, will resume)"
                } else {
                    "AI duraklatıldı ($completed/$total kaydedildi, kaldığı yerden devam eder)"
                }
            } catch (e: Exception) {
                if (completed > 0) applyListUpdate(working)
                _statusMessage.value = "AI: ${e.localizedMessage ?: "Error"}"
            } finally {
                _aiProgress.value = null
            }
        }
    }

    fun cancelAiTranslation() {
        aiJob?.cancel()
    }

    fun undo() {
        val action = undoStack.removeLastOrNull() ?: return
        val current = _cues.value
        when (action) {
            is UndoAction.EditCue -> {
                redoStack.addLast(action)
                val mut = current.toMutableList()
                if (action.index in mut.indices) mut[action.index] = action.before
                applyListUpdate(mut)
            }
            is UndoAction.AddCue -> {
                redoStack.addLast(action)
                val mut = current.toMutableList()
                if (action.index in mut.indices) mut.removeAt(action.index)
                applyListUpdate(mut)
            }
            is UndoAction.DeleteCues -> {
                redoStack.addLast(action)
                val mut = current.toMutableList()
                for ((idx, cue) in action.removed) {
                    mut.add(idx.coerceIn(0, mut.size), cue)
                }
                applyListUpdate(mut)
            }
            is UndoAction.BatchSnapshot -> {
                redoStack.addLast(UndoAction.BatchSnapshot(action.label, current))
                applyListUpdate(action.previousCues)
                if (action.label == "AI Translate") {
                    val prev = action.previousCues
                    var firstChanged = -1
                    val limit = minOf(current.size, prev.size)
                    for (i in 0 until limit) {
                        if (current[i].text != prev[i].text) {
                            if (firstChanged < 0) firstChanged = i
                            // Evict undone source text from cache so re-translating produces a fresh result
                            aiTranslationCache.remove(normalizeAiCacheKey(prev[i].text))
                        }
                    }
                    if (firstChanged >= 0) {
                        lastAiTranslatedIndex = (firstChanged - 1).coerceAtLeast(-1)
                    } else {
                        lastAiTranslatedIndex = -1
                    }
                    val repository = repo
                    val projectId = _currentProject.value?.id
                    if (repository != null && projectId != null) {
                        val rolledBackState = AiTranslationState(
                            lastTranslatedIndex = lastAiTranslatedIndex,
                            translationCache = HashMap(aiTranslationCache)
                        )
                        viewModelScope.launch(Dispatchers.IO) {
                            runCatching { repository.saveAiState(projectId, rolledBackState) }
                        }
                    }
                }
            }
        }
        syncUndoRedoFlags()
        if (undoStack.isEmpty()) {
            val repository = repo
            val project = _currentProject.value
            if (repository != null && project != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.clearUndoSnapshot(project.id)
                }
            }
        }
    }

    fun redo() {
        val action = redoStack.removeLastOrNull() ?: return
        val current = _cues.value
        when (action) {
            is UndoAction.EditCue -> {
                undoStack.addLast(action)
                val mut = current.toMutableList()
                if (action.index in mut.indices) mut[action.index] = action.after
                applyListUpdate(mut)
            }
            is UndoAction.AddCue -> {
                undoStack.addLast(action)
                val mut = current.toMutableList()
                mut.add(action.index.coerceIn(0, mut.size), action.cue)
                applyListUpdate(mut)
            }
            is UndoAction.DeleteCues -> {
                undoStack.addLast(action)
                val mut = current.toMutableList()
                for ((idx, _) in action.removed.sortedByDescending { it.first }) {
                    if (idx in mut.indices) mut.removeAt(idx)
                }
                applyListUpdate(mut)
            }
            is UndoAction.BatchSnapshot -> {
                undoStack.addLast(UndoAction.BatchSnapshot(action.label, current))
                applyListUpdate(action.previousCues)
            }
        }
        syncUndoRedoFlags()
    }

    private fun applyListUpdate(newList: List<SubtitleCue>) {
        _cues.value = newList
        rebuildIntervalIndex(newList)
        updatePlaybackPosition(_currentPositionMs.value)
        recomputeFilter()
        val cur = _currentProject.value
        if (cur != null) {
            _currentProject.value = cur.copy(
                cueCount = newList.size,
                updatedAt = System.currentTimeMillis(),
                hasUnexportedChanges = true
            )
            scheduleDebouncedAutosave(immediate = false)
        }
        syncMediaSession()
    }

    // -------------------------------------------------------------------------
    // Debounced Atomic Autosave & Optional Auto-Export to Default Folder
    // -------------------------------------------------------------------------
    private fun scheduleDebouncedAutosave(immediate: Boolean) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            if (!immediate) delay(600L)
            performSaveInternal(allowAutoExport = !immediate)
        }
    }

    fun flushPendingSave() {
        autosaveJob?.cancel()
        viewModelScope.launch {
            performSaveInternal(allowAutoExport = false)
        }
    }

    private suspend fun performSaveInternal(allowAutoExport: Boolean) {
        val repository = repo ?: return
        val project = _currentProject.value ?: return
        val meta = _metadata.value
        val list = _cues.value
        _saveState.value = SaveState.Saving
        saveMutex.withLock {
            try {
                val latestProject = _currentProject.value?.takeIf { it.id == project.id } ?: project
                val now = System.currentTimeMillis()
                var unexported = latestProject.hasUnexportedChanges

                val currentSettings = _settings.value
                val ctx = appContext
                if (allowAutoExport &&
                    currentSettings.autoExportEnabled &&
                    currentSettings.defaultExportTreeUri.isNotBlank() &&
                    ctx != null &&
                    list.isNotEmpty()
                ) {
                    val exportRes = runCatching {
                        val treeUri = Uri.parse(currentSettings.defaultExportTreeUri)
                        val fileName = buildExportFileName(latestProject, meta, currentSettings.autoExportSuffix)
                        val mime = subtitleExportMimeType(meta.format)
                        withContext(Dispatchers.IO) {
                            repository.writeFileToTreeUri(ctx, treeUri, fileName, mime) { out ->
                                when (meta.format) {
                                    SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, list)
                                    SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, list, meta)
                                }
                            }
                        }
                    }
                    if (exportRes.isSuccess) {
                        unexported = false
                    }
                }

                val updatedProject = latestProject.copy(
                    cueCount = list.size,
                    videoUri = _videoUri.value?.toString().orEmpty(),
                    lastPositionMs = _currentPositionMs.value,
                    updatedAt = now,
                    lastSavedAt = now,
                    hasUnexportedChanges = unexported
                )
                val sortedIndex = withContext(Dispatchers.IO) {
                    repository.saveWorkingCopy(updatedProject, meta, list)
                    val newIndex = repository.loadProjectsIndex().map {
                        if (it.id == updatedProject.id) updatedProject else it
                    }.sortedByDescending { it.updatedAt }
                    repository.saveProjectsIndex(newIndex)
                    newIndex
                }
                _projects.value = sortedIndex
                _currentProject.value = updatedProject
                _saveState.value = SaveState.Saved(now)
            } catch (e: Exception) {
                _saveState.value = SaveState.Error("Kayıt hatası: ${e.localizedMessage ?: "Disk hatası"}")
            }
        }
    }

    private fun buildExportFileName(project: ProjectInfo, meta: SubtitleDocumentMetadata, suffix: String = ""): String {
        val rawBase = project.name.ifBlank { meta.fileName.substringBeforeLast(".") }.ifBlank { "sublite_export" }
        val base = applyExportSuffix(rawBase, suffix)
        val ext = when (meta.format) {
            SubtitleFormat.SRT -> "srt"
            SubtitleFormat.ASS -> "ass"
            SubtitleFormat.SSA -> "ssa"
        }
        return "$base.$ext"
    }

    // -------------------------------------------------------------------------
    // Import / Export & Backup
    // -------------------------------------------------------------------------
    fun importSubtitleAsNewProject(context: Context, uri: Uri) {
        val repository = repo ?: return
        rememberSubtitlePickerUri(uri)
        viewModelScope.launch {
            flushPendingSave()
            _isBusy.value = true
            try {
                val fileName = queryFileName(context, uri) ?: "altyazi.srt"
                val rawBytes = withContext(Dispatchers.IO) {
                    val maxBytes = 25 * 1024 * 1024
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val r = input.read(buf)
                            if (r == -1) break
                            total += r
                            if (total > maxBytes) {
                                throw IllegalStateException("Dosya çok büyük (>25 MB)")
                            }
                            out.write(buf, 0, r)
                        }
                        out.toByteArray()
                    } ?: throw IllegalStateException("Dosya açılamadı")
                }
                val (meta, parsed) = withContext(Dispatchers.Default) {
                    SubtitleParser.parse(rawBytes.inputStream(), fileName)
                }
                val baseName = fileName.substringBeforeLast(".").ifBlank { "Yeni Proje" }
                val existing = _projects.value.firstOrNull {
                    it.sourceFileName.equals(fileName, ignoreCase = true) ||
                        (it.name.equals(baseName, ignoreCase = true) && it.format == meta.format && it.cueCount == parsed.size)
                }
                if (_settings.value.preventDuplicateSubtitles && existing != null) {
                    openProjectInternal(repository, existing)
                    _statusMessage.value = if (_settings.value.languageCode == "en") {
                        "Already added: ${existing.name} (opened existing project)"
                    } else {
                        "Bu altyazı zaten ekli: ${existing.name} (mevcut proje açıldı)"
                    }
                    return@launch
                }
                val now = System.currentTimeMillis()
                val project = ProjectInfo(
                    id = UUID.randomUUID().toString(),
                    name = fileName.substringBeforeLast(".").ifBlank { "Yeni Proje" },
                    sourceFileName = fileName,
                    format = meta.format,
                    cueCount = parsed.size,
                    videoUri = _videoUri.value?.toString().orEmpty(),
                    createdAt = now,
                    updatedAt = now,
                    lastSavedAt = now,
                    hasUnexportedChanges = false
                )
                val idxList = withContext(Dispatchers.IO) {
                    repository.saveOriginalCopy(project.id, rawBytes)
                    repository.saveWorkingCopy(project, meta, parsed)
                    val updatedList = repository.loadProjectsIndex().toMutableList().apply { add(0, project) }
                    repository.saveProjectsIndex(updatedList)
                    repository.setLastActiveProjectId(project.id)
                    updatedList
                }
                _projects.value = idxList
                _currentProject.value = project
                _metadata.value = meta
                _cues.value = parsed
                _originalCues.value = parsed
                val preservedGlossary = withContext(Dispatchers.IO) {
                    repository.loadGlobalGlossary().ifBlank { _glossary.value }
                }
                _glossary.value = preservedGlossary
                if (preservedGlossary.isNotBlank()) {
                    withContext(Dispatchers.IO) { repository.saveGlossary(project.id, preservedGlossary) }
                }
                aiTranslationCache.clear()
                lastAiTranslatedIndex = -1
                rebuildIntervalIndex(parsed)
                undoStack.clear()
                redoStack.clear()
                syncUndoRedoFlags()
                viewModelScope.launch(Dispatchers.IO) {
                    repository.clearUndoSnapshot(project.id)
                }
                _searchQuery.value = ""
                _diagnosticFilter.value = DiagnosticFilter.ALL
                _filteredIndices.value = emptyList()
                updatePlaybackPosition(_currentPositionMs.value)
                _saveState.value = SaveState.Saved(now)

                val report = meta.parseReport
                _statusMessage.value = if (report.errorCount > 0) {
                    "${report.totalRead} satır okundu, ${report.errorCount} hatalı blok atlandı"
                } else {
                    "${report.totalRead} satır içe aktarıldı (${meta.format.name})"
                }
            } catch (e: Exception) {
                _statusMessage.value = "İçe aktarma hatası: ${e.localizedMessage ?: "İzin/okuma hatası"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportSubtitleToDefaultFolder(context: Context, fallbackPlayResX: Int = 1920, fallbackPlayResY: Int = 1080) {
        val repository = repo ?: return
        val project = _currentProject.value ?: return
        val s = _settings.value
        val treeUriStr = s.defaultExportTreeUri
        if (treeUriStr.isBlank()) {
            _statusMessage.value = if (s.languageCode == "en") {
                "No default export folder set in Settings"
            } else {
                "Ayarlar'da varsayılan dışa aktarma klasörü seçilmedi"
            }
            return
        }
        val list = _cues.value
        if (list.isEmpty()) {
            _statusMessage.value = if (s.languageCode == "en") "No subtitles to export" else "Dışa aktarılacak altyazı yok"
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val meta = _metadata.value
                val fileName = buildExportFileName(project, meta, s.autoExportSuffix)
                val mime = subtitleExportMimeType(meta.format)
                withContext(Dispatchers.IO) {
                    repository.writeFileToTreeUri(context, Uri.parse(treeUriStr), fileName, mime) { out ->
                        when (meta.format) {
                            SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, list)
                            SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, list, meta, fallbackPlayResX, fallbackPlayResY)
                        }
                    }
                }
                val updated = project.copy(hasUnexportedChanges = false)
                _currentProject.value = updated
                val idxList = withContext(Dispatchers.IO) {
                    val updatedList = repository.loadProjectsIndex().map {
                        if (it.id == updated.id) updated else it
                    }
                    repository.saveProjectsIndex(updatedList)
                    updatedList
                }
                _projects.value = idxList
                _statusMessage.value = if (s.languageCode == "en") {
                    "Saved $fileName to default folder"
                } else {
                    "$fileName varsayılan klasöre kaydedildi"
                }
            } catch (e: Exception) {
                _statusMessage.value = "Export error: ${e.localizedMessage ?: "Write failed"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportSubtitle(context: Context, uri: Uri, targetFormat: SubtitleFormat, fallbackPlayResX: Int = 1920, fallbackPlayResY: Int = 1080) {
        rememberSubtitlePickerUri(uri)
        val repository = repo
        viewModelScope.launch {
            val list = _cues.value
            if (list.isEmpty()) {
                _statusMessage.value = if (_settings.value.languageCode == "en") "No subtitles to export" else "Dışa aktarılacak altyazı yok"
                return@launch
            }
            _isBusy.value = true
            try {
                val meta = _metadata.value
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Dosya yazılamadı")
                    stream.use { out ->
                        when (targetFormat) {
                            SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, list)
                            SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, list, meta, fallbackPlayResX, fallbackPlayResY)
                        }
                    }
                }
                val cur = _currentProject.value
                if (cur != null && repository != null) {
                    val updated = cur.copy(hasUnexportedChanges = false)
                    _currentProject.value = updated
                    val idxList = withContext(Dispatchers.IO) {
                        val updatedList = repository.loadProjectsIndex().map {
                            if (it.id == updated.id) updated else it
                        }
                        repository.saveProjectsIndex(updatedList)
                        updatedList
                    }
                    _projects.value = idxList
                }
                _statusMessage.value = if (_settings.value.languageCode == "en") {
                    "${list.size} lines saved as ${targetFormat.name}"
                } else {
                    "${list.size} satır ${targetFormat.name} olarak kaydedildi"
                }
            } catch (e: Exception) {
                _statusMessage.value = "Dışa aktarma hatası: ${e.localizedMessage ?: "Yazma hatası"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportProjectBackup(context: Context, uri: Uri) {
        rememberSubtitlePickerUri(uri)
        val repository = repo ?: return
        val project = _currentProject.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    repository.exportProjectBackupJson(project, _metadata.value, _cues.value)
                }
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Yedek dosyası yazılamadı")
                    stream.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
                _statusMessage.value = if (_settings.value.languageCode == "en") "Project backup exported" else "Proje yedeği dışa aktarıldı"
            } catch (e: Exception) {
                _statusMessage.value = "Yedekleme hatası: ${e.localizedMessage}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importProjectBackup(context: Context, uri: Uri) {
        rememberSubtitlePickerUri(uri)
        val repository = repo ?: return
        viewModelScope.launch {
            flushPendingSave()
            _isBusy.value = true
            try {
                val raw = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText()
                        ?: throw IllegalStateException("Yedek okunamadı")
                }
                val (info, meta, parsed) = withContext(Dispatchers.IO) {
                    repository.importProjectBackupJson(raw)
                }
                val updatedList = withContext(Dispatchers.IO) { repository.loadProjectsIndex() }
                _projects.value = updatedList
                _currentProject.value = info
                _metadata.value = meta
                _cues.value = parsed
                _originalCues.value = parsed
                val restoredGlossary = withContext(Dispatchers.IO) {
                    repository.loadGlossary(info.id).ifBlank { repository.loadGlobalGlossary() }.ifBlank { _glossary.value }
                }
                _glossary.value = restoredGlossary
                aiTranslationCache.clear()
                lastAiTranslatedIndex = -1
                undoStack.clear()
                redoStack.clear()
                syncUndoRedoFlags()
                _searchQuery.value = ""
                _diagnosticFilter.value = DiagnosticFilter.ALL
                _filteredIndices.value = emptyList()
                rebuildIntervalIndex(parsed)
                _videoUri.value = info.videoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                updatePlaybackPosition(info.lastPositionMs)
                _statusMessage.value = if (_settings.value.languageCode == "en") {
                    "Backup restored: ${info.name} (${parsed.size} lines)"
                } else {
                    "Yedek geri yüklendi: ${info.name} (${parsed.size} satır)"
                }
            } catch (e: Exception) {
                _statusMessage.value = "Yedekten yükleme hatası: ${e.localizedMessage}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(nameIdx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    fun exportFullBackupJson(): String {
        return repo?.exportFullAppBackupJson(_currentProject.value?.id).orEmpty()
    }

    fun importFullBackupJson(rawJson: String): Result<Int> = runCatching {
        val r = repo ?: return@runCatching 0
        val count = r.importFullAppBackupJson(rawJson)
        _settings.value = r.loadSettings()
        _folders.value = r.loadFolders()
        _projects.value = r.loadProjectsIndex()
        _currentProject.value?.id?.let { id ->
            _glossary.value = r.loadGlossary(id)
        }
        count
    }
}
