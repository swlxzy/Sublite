package com.sublite.app.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sublite.app.data.ProjectRepository
import com.sublite.app.model.DiagnosticFilter
import com.sublite.app.model.ProjectInfo
import com.sublite.app.model.SaveState
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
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

    private val _projects = MutableStateFlow<List<ProjectInfo>>(emptyList())
    val projects: StateFlow<List<ProjectInfo>> = _projects.asStateFlow()

    private val _currentProject = MutableStateFlow<ProjectInfo?>(null)
    val currentProject: StateFlow<ProjectInfo?> = _currentProject.asStateFlow()

    private val _cues = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val cues: StateFlow<List<SubtitleCue>> = _cues.asStateFlow()

    private val _metadata = MutableStateFlow(SubtitleDocumentMetadata())
    val metadata: StateFlow<SubtitleDocumentMetadata> = _metadata.asStateFlow()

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

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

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
    private val saveMutex = Mutex()
    private var initialized = false

    fun initAndRestore(context: Context) {
        if (initialized) return
        initialized = true
        val repository = ProjectRepository(context.applicationContext)
        repo = repository

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val list = withContext(Dispatchers.IO) { repository.loadProjectsIndex() }
                _projects.value = list
                val lastId = withContext(Dispatchers.IO) { repository.getLastActiveProjectId() }
                val target = list.find { it.id == lastId } ?: list.firstOrNull()
                if (target != null) {
                    openProjectInternal(repository, target)
                    if (target.cueCount > 0) {
                        _statusMessage.value = "Oturum kurtarıldı: ${target.name} (${target.cueCount} satır)"
                    }
                }
            } catch (e: Exception) {
                _saveState.value = SaveState.Error("Oturum yüklenemedi: ${e.localizedMessage}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun openProjectInternal(repository: ProjectRepository, project: ProjectInfo) {
        val (meta, parsed) = withContext(Dispatchers.IO) { repository.loadWorkingCopy(project) }
        _currentProject.value = project
        _metadata.value = meta
        _cues.value = parsed
        rebuildIntervalIndex(parsed)
        _videoUri.value = project.videoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
        updatePlaybackPosition(project.lastPositionMs)
        undoStack.clear()
        redoStack.clear()
        syncUndoRedoFlags()
        _searchQuery.value = ""
        _diagnosticFilter.value = DiagnosticFilter.ALL
        _filteredIndices.value = emptyList()
        withContext(Dispatchers.IO) { repository.setLastActiveProjectId(project.id) }
        if (project.lastSavedAt > 0L) {
            _saveState.value = SaveState.Saved(project.lastSavedAt)
        }
    }

    fun switchProject(project: ProjectInfo) {
        val repository = repo ?: return
        viewModelScope.launch {
            flushPendingSave()
            _isBusy.value = true
            try {
                openProjectInternal(repository, project)
                _statusMessage.value = "Proje açıldı: ${project.name}"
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
            _statusMessage.value = "Yeni proje oluşturuldu: ${created.name}"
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
                        _cues.value = emptyList()
                        rebuildIntervalIndex(emptyList())
                        _videoUri.value = null
                        _saveState.value = SaveState.Idle
                    }
                }
                _statusMessage.value = "Proje silindi"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun setVideoUri(uri: Uri) {
        _videoUri.value = uri
        val cur = _currentProject.value
        if (cur != null) {
            _currentProject.value = cur.copy(videoUri = uri.toString(), updatedAt = System.currentTimeMillis())
            scheduleDebouncedAutosave(immediate = true)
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
        val active = findActiveCueIndices(list, positionMs)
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
        // Walk backwards using maxEndPrefix to skip dead regions in O(1) once no earlier cue can overlap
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
    // Search, Diagnostics & Filtering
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
                    }
                    if (!passDiag) continue

                    val passQuery = if (query.isBlank()) {
                        true
                    } else if (wordRegex != null) {
                        wordRegex.containsMatchIn(c.text)
                    } else {
                        c.text.contains(query, ignoreCase = !caseSens)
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
        if (undoStack.size >= 30) undoStack.removeFirst()
        undoStack.addLast(action)
        redoStack.clear()
        syncUndoRedoFlags()
    }

    private fun syncUndoRedoFlags() {
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
    }

    fun updateCue(index: Int, newStartMs: Long, newEndMs: Long, newText: String) {
        val current = _cues.value
        if (index !in current.indices) return
        val before = current[index]
        val after = before.copy(
            startMs = newStartMs,
            endMs = newEndMs,
            text = newText,
            isModified = true
        )
        pushUndo(UndoAction.EditCue(index, before, after))
        applyListUpdate(current.toMutableList().apply { set(index, after) })
        _statusMessage.value = "Satır #${index + 1} güncellendi"
    }

    fun addCueAfter(afterIndex: Int, startMs: Long, endMs: Long, text: String) {
        val current = _cues.value
        val insertIdx = (afterIndex + 1).coerceIn(0, current.size)
        val newId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
        val newCue = SubtitleCue(
            id = newId,
            startMs = startMs,
            endMs = endMs,
            text = text,
            isModified = true
        )
        pushUndo(UndoAction.AddCue(insertIdx, newCue))
        applyListUpdate(current.toMutableList().apply { add(insertIdx, newCue) })
        _statusMessage.value = "Yeni satır #${insertIdx + 1} eklendi"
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
        _statusMessage.value = "${sortedDesc.size} satır silindi"
    }

    fun shiftTimes(indices: Set<Int>?, deltaMs: Long) {
        if (deltaMs == 0L) return
        val current = _cues.value
        if (current.isEmpty()) return
        pushUndo(UndoAction.BatchSnapshot("Zaman kaydırma", current))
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
        _statusMessage.value = "$count satır ${deltaMs} ms kaydırıldı"
    }

    fun findAndReplace(find: String, replace: String, caseSensitive: Boolean, wholeWord: Boolean) {
        if (find.isEmpty()) return
        val current = _cues.value
        var replacedCount = 0
        val regex = if (wholeWord) {
            val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex("\\b${Regex.escape(find)}\\b", opts)
        } else {
            val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(Regex.escape(find), opts)
        }

        val updated = current.map { cue ->
            if (regex.containsMatchIn(cue.text)) {
                replacedCount++
                cue.copy(text = regex.replace(cue.text, replace), isModified = true)
            } else cue
        }
        if (replacedCount == 0) {
            _statusMessage.value = "Eşleşme bulunamadı"
            return
        }
        pushUndo(UndoAction.BatchSnapshot("Bul ve değiştir", current))
        applyListUpdate(updated)
        _statusMessage.value = "$replacedCount satırda değiştirildi"
    }

    fun sortCuesByStartTime() {
        val current = _cues.value
        if (current.size < 2) return
        pushUndo(UndoAction.BatchSnapshot("Zaman sıralaması", current))
        val sorted = current.sortedBy { it.startMs }
        applyListUpdate(sorted)
        _statusMessage.value = "Satırlar başlangıç zamanına göre sıralandı"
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
            }
        }
        syncUndoRedoFlags()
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
    }

    // -------------------------------------------------------------------------
    // Debounced Atomic Autosave & Flush on Background
    // -------------------------------------------------------------------------
    private fun scheduleDebouncedAutosave(immediate: Boolean) {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            if (!immediate) delay(600L)
            performSaveInternal()
        }
    }

    fun flushPendingSave() {
        autosaveJob?.cancel()
        viewModelScope.launch {
            performSaveInternal()
        }
    }

    private suspend fun performSaveInternal() {
        val repository = repo ?: return
        val project = _currentProject.value ?: return
        val meta = _metadata.value
        val list = _cues.value
        _saveState.value = SaveState.Saving
        saveMutex.withLock {
            try {
                val now = System.currentTimeMillis()
                val updatedProject = project.copy(
                    cueCount = list.size,
                    videoUri = _videoUri.value?.toString().orEmpty(),
                    lastPositionMs = _currentPositionMs.value,
                    updatedAt = now,
                    lastSavedAt = now
                )
                withContext(Dispatchers.IO) {
                    repository.saveWorkingCopy(updatedProject, meta, list)
                    val newIndex = repository.loadProjectsIndex().map {
                        if (it.id == updatedProject.id) updatedProject else it
                    }
                    repository.saveProjectsIndex(newIndex)
                    _projects.value = newIndex.sortedByDescending { it.updatedAt }
                }
                _currentProject.value = updatedProject
                _saveState.value = SaveState.Saved(now)
            } catch (e: Exception) {
                _saveState.value = SaveState.Error("Kayıt hatası: ${e.localizedMessage ?: "Disk hatası"}")
            }
        }
    }

    // -------------------------------------------------------------------------
    // Import / Export & Backup
    // -------------------------------------------------------------------------
    fun importSubtitleAsNewProject(context: Context, uri: Uri) {
        val repository = repo ?: return
        viewModelScope.launch {
            flushPendingSave()
            _isBusy.value = true
            try {
                val fileName = queryFileName(context, uri) ?: "altyazi.srt"
                val rawBytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Dosya açılamadı")
                }
                val (meta, parsed) = withContext(Dispatchers.Default) {
                    SubtitleParser.parse(rawBytes.inputStream(), fileName)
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
                withContext(Dispatchers.IO) {
                    repository.saveOriginalCopy(project.id, rawBytes)
                    repository.saveWorkingCopy(project, meta, parsed)
                    val idxList = repository.loadProjectsIndex().toMutableList().apply { add(0, project) }
                    repository.saveProjectsIndex(idxList)
                    repository.setLastActiveProjectId(project.id)
                    _projects.value = idxList
                }
                _currentProject.value = project
                _metadata.value = meta
                _cues.value = parsed
                rebuildIntervalIndex(parsed)
                undoStack.clear()
                redoStack.clear()
                syncUndoRedoFlags()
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

    fun exportSubtitle(context: Context, uri: Uri, targetFormat: SubtitleFormat) {
        val repository = repo
        viewModelScope.launch {
            val list = _cues.value
            if (list.isEmpty()) {
                _statusMessage.value = "Dışa aktarılacak altyazı yok"
                return@launch
            }
            _isBusy.value = true
            try {
                val meta = _metadata.value
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        when (targetFormat) {
                            SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, list)
                            SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, list, meta)
                        }
                    } ?: throw IllegalStateException("Dosya yazılamadı")
                }
                val cur = _currentProject.value
                if (cur != null && repository != null) {
                    val updated = cur.copy(hasUnexportedChanges = false)
                    _currentProject.value = updated
                    withContext(Dispatchers.IO) {
                        val idxList = repository.loadProjectsIndex().map {
                            if (it.id == updated.id) updated else it
                        }
                        repository.saveProjectsIndex(idxList)
                        _projects.value = idxList
                    }
                }
                _statusMessage.value = "${list.size} satır ${targetFormat.name} olarak kaydedildi"
            } catch (e: Exception) {
                _statusMessage.value = "Dışa aktarma hatası: ${e.localizedMessage ?: "Yazma hatası"}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun exportProjectBackup(context: Context, uri: Uri) {
        val repository = repo ?: return
        val project = _currentProject.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    repository.exportProjectBackupJson(project, _metadata.value, _cues.value)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Yedek dosyası yazılamadı")
                }
                _statusMessage.value = "Proje yedeği dışa aktarıldı"
            } catch (e: Exception) {
                _statusMessage.value = "Yedekleme hatası: ${e.localizedMessage}"
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importProjectBackup(context: Context, uri: Uri) {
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
                _projects.value = withContext(Dispatchers.IO) { repository.loadProjectsIndex() }
                _currentProject.value = info
                _metadata.value = meta
                _cues.value = parsed
                rebuildIntervalIndex(parsed)
                _videoUri.value = info.videoUri.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                updatePlaybackPosition(info.lastPositionMs)
                _statusMessage.value = "Yedek geri yüklendi: ${info.name} (${parsed.size} satır)"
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
        return uri.lastPathSegment
    }
}
