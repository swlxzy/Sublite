package com.sublite.app

import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.i18n.resolveStrings
import com.sublite.app.model.SaveState
import com.sublite.app.model.TrackOption
import com.sublite.app.ui.EditCueDialog
import com.sublite.app.ui.ImportExportTab
import com.sublite.app.ui.SettingsTab
import com.sublite.app.ui.SubtitleCompareTab
import com.sublite.app.ui.SubtitleEditorTab
import com.sublite.app.ui.VideoPreviewTab
import com.sublite.app.ui.theme.SubLiteTheme
import com.sublite.app.viewmodel.MainViewModel
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SubLiteTheme {
                SubLiteApp(
                    viewModel = viewModel,
                    onExitApp = { finish() }
                )
            }
        }
    }
}

@Composable
private fun SubLiteApp(
    viewModel: MainViewModel,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.initAndRestore(context)
    }

    val settings by viewModel.settings.collectAsState()
    val strings = remember(settings.languageCode) { resolveStrings(settings.languageCode) }

    // Seek-friendly LibVLC flags:
    // Removed --no-drop-late-frames and --no-skip-frames which caused 2-3s audio dropouts after seeking.
    val libVLC = remember {
        LibVLC(
            context,
            arrayListOf(
                "--avcodec-hw=any",
                "--file-caching=300",
                "--network-caching=300",
                "--live-caching=300",
                "--clock-jitter=0",
                "--audio-time-stretch"
            )
        )
    }
    val mediaPlayer = remember { MediaPlayer(libVLC) }
    var currentPfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                if (mediaPlayer.isPlaying) {
                    mediaPlayer.pause()
                }
                viewModel.flushPendingSave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer.stop()
            mediaPlayer.detachViews()
            mediaPlayer.release()
            libVLC.release()
            try {
                currentPfd?.close()
            } catch (_: Exception) {
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var showExitConfirm by remember { mutableStateOf(false) }

    val projects by viewModel.projects.collectAsState()
    val currentProject by viewModel.currentProject.collectAsState()
    val cues by viewModel.cues.collectAsState()
    val metadata by viewModel.metadata.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val caseSensitive by viewModel.caseSensitiveSearch.collectAsState()
    val wholeWord by viewModel.wholeWordSearch.collectAsState()
    val diagnosticFilter by viewModel.diagnosticFilter.collectAsState()
    val filteredIndices by viewModel.filteredIndices.collectAsState()
    val videoUri by viewModel.videoUri.collectAsState()
    val activeCueIndices by viewModel.activeCueIndices.collectAsState()
    val currentPositionMs by viewModel.currentPositionMs.collectAsState()
    val audioDelayMs by viewModel.audioDelayMs.collectAsState()
    val subtitleDelayMs by viewModel.subtitleDelayMs.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()
    val saveState by viewModel.saveState.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val aiProgress by viewModel.aiProgress.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatus()
    }

    // Prevent accidental exit during pending save or unexported edits
    BackHandler(enabled = selectedTab != 0 || saveState == SaveState.Saving || currentProject?.hasUnexportedChanges == true) {
        if (selectedTab != 0) {
            selectedTab = 0
        } else {
            viewModel.flushPendingSave()
            showExitConfirm = true
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var hasEnded by remember { mutableStateOf(false) }
    var bufferPercent by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var loadedVideoUri by remember { mutableStateOf<Uri?>(null) }

    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var selectedAudioTrackId by remember { mutableIntStateOf(-1) }
    var spuTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var selectedSpuTrackId by remember { mutableIntStateOf(-1) }

    fun refreshTracks() {
        val aList = runCatching {
            mediaPlayer.audioTracks?.map { t ->
                TrackOption(id = t.id, name = t.name.ifBlank { "Track ${t.id}" })
            } ?: emptyList()
        }.getOrDefault(emptyList())
        audioTracks = aList
        selectedAudioTrackId = runCatching { mediaPlayer.audioTrack }.getOrDefault(-1)

        val sList = runCatching {
            mediaPlayer.spuTracks?.map { t ->
                TrackOption(id = t.id, name = t.name.ifBlank { "Subtitle ${t.id}" })
            } ?: emptyList()
        }.getOrDefault(emptyList())
        spuTracks = sList
        selectedSpuTrackId = runCatching { mediaPlayer.spuTrack }.getOrDefault(-1)
    }

    fun applySeek(targetMs: Long) {
        val safe = if (durationMs > 0L) targetMs.coerceIn(0L, durationMs) else targetMs.coerceAtLeast(0L)
        hasEnded = false
        runCatching {
            mediaPlayer.setTime(safe, true)
        }.onFailure {
            mediaPlayer.time = safe
        }
        viewModel.updatePlaybackPosition(safe)
    }

    fun loadVideoUri(uri: Uri, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        playerError = null
        isBuffering = true
        hasEnded = false
        bufferPercent = 0
        try {
            mediaPlayer.stop()
            currentPfd?.close()
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("File descriptor could not be opened")
            currentPfd = pfd
            loadedVideoUri = uri
            val media = Media(libVLC, pfd.fileDescriptor)
            media.setHWDecoderEnabled(true, false)
            media.addOption(":file-caching=300")
            media.addOption(":clock-jitter=0")
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
            if (audioDelayMs != 0L) {
                runCatching { mediaPlayer.audioDelay = audioDelayMs * 1000L }
            }
            if (subtitleDelayMs != 0L) {
                runCatching { mediaPlayer.spuDelay = subtitleDelayMs * 1000L }
            }
            if (startPositionMs > 0L) {
                runCatching { mediaPlayer.setTime(startPositionMs, true) }
            }
            if (!autoPlay) {
                mediaPlayer.pause()
            }
        } catch (e: Exception) {
            isBuffering = false
            playerError = "Video: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    LaunchedEffect(videoUri) {
        val uri = videoUri ?: return@LaunchedEffect
        if (loadedVideoUri != uri) {
            loadVideoUri(uri, startPositionMs = currentPositionMs, autoPlay = false)
        }
    }

    DisposableEffect(mediaPlayer) {
        val listener = MediaPlayer.EventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Buffering -> {
                    val pct = event.buffering.toInt().coerceIn(0, 100)
                    bufferPercent = pct
                    isBuffering = pct < 100
                }
                MediaPlayer.Event.Playing -> {
                    isPlaying = true
                    hasEnded = false
                    isBuffering = false
                    playerError = null
                    refreshTracks()
                }
                MediaPlayer.Event.Vout -> {
                    val track = mediaPlayer.currentVideoTrack
                    if (track != null) {
                        videoWidth = track.width
                        videoHeight = track.height
                    }
                    refreshTracks()
                }
                MediaPlayer.Event.ESAdded,
                MediaPlayer.Event.ESSelected -> {
                    refreshTracks()
                }
                MediaPlayer.Event.Paused,
                MediaPlayer.Event.Stopped -> {
                    isPlaying = false
                    isBuffering = false
                }
                MediaPlayer.Event.EndReached -> {
                    isPlaying = false
                    isBuffering = false
                    hasEnded = true
                }
                MediaPlayer.Event.LengthChanged -> {
                    durationMs = event.lengthChanged.coerceAtLeast(0L)
                }
                MediaPlayer.Event.TimeChanged -> {
                    viewModel.updatePlaybackPosition(event.timeChanged.coerceAtLeast(0L))
                }
                MediaPlayer.Event.EncounteredError -> {
                    isPlaying = false
                    isBuffering = false
                    playerError = "Video playback error (LibVLC codec/file)"
                }
            }
        }
        mediaPlayer.setEventListener(listener)
        onDispose {
            mediaPlayer.setEventListener(null)
        }
    }

    CompositionLocalProvider(LocalStrings provides strings) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                        label = { Text(strings.tabPreview) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.Subtitles, contentDescription = null) },
                        label = { Text(strings.tabSubtitles) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.CompareArrows, contentDescription = null) },
                        label = { Text(strings.tabCompare) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.ImportExport, contentDescription = null) },
                        label = { Text(strings.tabProjects) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text(strings.tabSettings) }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> VideoPreviewTab(
                        mediaPlayer = mediaPlayer,
                        videoUri = videoUri,
                        videoWidth = videoWidth,
                        videoHeight = videoHeight,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        bufferPercent = bufferPercent,
                        durationMs = durationMs,
                        playerError = playerError,
                        cues = cues,
                        metadata = metadata,
                        activeCueIndices = activeCueIndices,
                        currentPositionMs = currentPositionMs,
                        settings = settings,
                        audioTracks = audioTracks,
                        selectedAudioTrackId = selectedAudioTrackId,
                        spuTracks = spuTracks,
                        selectedSpuTrackId = selectedSpuTrackId,
                        audioDelayMs = audioDelayMs,
                        subtitleDelayMs = subtitleDelayMs,
                        onSelectAudioTrack = { id ->
                            runCatching {
                                mediaPlayer.audioTrack = id
                                selectedAudioTrackId = id
                            }
                        },
                        onSelectSpuTrack = { id ->
                            runCatching {
                                mediaPlayer.spuTrack = id
                                selectedSpuTrackId = id
                            }
                        },
                        onChangeAudioDelay = { ms ->
                            val clamped = ms.coerceIn(-30_000L, 30_000L)
                            viewModel.setAudioDelayMs(clamped)
                            runCatching { mediaPlayer.audioDelay = clamped * 1000L }
                        },
                        onChangeSubtitleDelay = { ms ->
                            val clamped = ms.coerceIn(-30_000L, 30_000L)
                            viewModel.setSubtitleDelayMs(clamped)
                            runCatching { mediaPlayer.spuDelay = clamped * 1000L }
                        },
                        onRefreshTracks = { refreshTracks() },
                        onVideoPicked = { uri ->
                            viewModel.setVideoUri(uri)
                            loadVideoUri(uri, startPositionMs = 0L, autoPlay = true)
                        },
                        onTogglePlayPause = {
                            if (mediaPlayer.isPlaying) {
                                mediaPlayer.pause()
                            } else if (hasEnded || (durationMs > 0L && currentPositionMs >= durationMs - 300L)) {
                                videoUri?.let { loadVideoUri(it, startPositionMs = 0L, autoPlay = true) }
                            } else {
                                mediaPlayer.play()
                            }
                        },
                        onSeekTo = { ms -> applySeek(ms) },
                        onRetryPlayback = {
                            videoUri?.let { loadVideoUri(it, startPositionMs = currentPositionMs, autoPlay = true) }
                        },
                        onEditCue = { idx -> editingIndex = idx }
                    )

                    1 -> SubtitleEditorTab(
                        cues = cues,
                        format = metadata.format,
                        settings = settings,
                        searchQuery = searchQuery,
                        caseSensitive = caseSensitive,
                        wholeWord = wholeWord,
                        diagnosticFilter = diagnosticFilter,
                        filteredIndices = filteredIndices,
                        activeCueIndices = activeCueIndices,
                        canUndo = canUndo,
                        canRedo = canRedo,
                        aiProgress = aiProgress,
                        onSearchQueryChange = viewModel::onSearchQueryChanged,
                        onToggleCaseSensitive = viewModel::toggleCaseSensitive,
                        onToggleWholeWord = viewModel::toggleWholeWord,
                        onSetDiagnosticFilter = viewModel::setDiagnosticFilter,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onEditCue = { idx -> editingIndex = idx },
                        onAddCueAfter = viewModel::addCueAfter,
                        onDeleteCues = viewModel::deleteCues,
                        onShiftTimes = viewModel::shiftTimes,
                        onFindAndReplace = viewModel::findAndReplace,
                        onSortByTime = viewModel::sortCuesByStartTime,
                        onToggleCpsEnabled = {
                            viewModel.updateSettings { it.copy(cpsEnabled = !it.cpsEnabled) }
                        },
                        onAnalyzeTiming = { skipSigns -> viewModel.analyzeTiming(skipSigns) },
                        onApplyTimingReport = viewModel::applyTimingReport,
                        onAiTranslateBatch = viewModel::translateBatchWithAi,
                        onCancelAiTranslation = viewModel::cancelAiTranslation,
                        onJumpToVideoTime = { ms ->
                            applySeek(ms)
                            selectedTab = 0
                        }
                    )

                    2 -> SubtitleCompareTab(
                        activeProjectName = currentProject?.name,
                        activeFormat = metadata.format,
                        activeCues = cues
                    )

                    3 -> ImportExportTab(
                        projects = projects,
                        currentProject = currentProject,
                        metadata = metadata,
                        cueCount = cues.size,
                        saveState = saveState,
                        isBusy = isBusy,
                        settings = settings,
                        onCreateProject = viewModel::createEmptyProject,
                        onSwitchProject = viewModel::switchProject,
                        onRenameProject = viewModel::renameProject,
                        onDeleteProject = viewModel::deleteProject,
                        onImportUri = { uri -> viewModel.importSubtitleAsNewProject(context, uri) },
                        onQuickExportDefaultFolder = { viewModel.exportSubtitleToDefaultFolder(context, videoWidth, videoHeight) },
                        onExportUri = { uri, format -> viewModel.exportSubtitle(context, uri, format, videoWidth, videoHeight) },
                        onExportBackupUri = { uri -> viewModel.exportProjectBackup(context, uri) },
                        onImportBackupUri = { uri -> viewModel.importProjectBackup(context, uri) }
                    )

                    4 -> SettingsTab(
                        settings = settings,
                        isBusy = isBusy,
                        onUpdateSettings = viewModel::updateSettings,
                        onSelectDefaultExportFolder = { treeUri ->
                            viewModel.setDefaultExportFolder(context, treeUri)
                        },
                        onTestAiConnection = viewModel::testAiConnection
                    )
                }
            }
        }

        val editIdx = editingIndex
        if (editIdx != null && editIdx in cues.indices) {
            EditCueDialog(
                lineNumber = editIdx + 1,
                totalCount = cues.size,
                cue = cues[editIdx],
                format = metadata.format,
                settings = settings,
                onDismiss = { editingIndex = null },
                onSave = { s, e, txt ->
                    viewModel.updateCue(editIdx, s, e, txt)
                    editingIndex = null
                },
                onDelete = {
                    viewModel.deleteCues(setOf(editIdx))
                    editingIndex = null
                },
                onNavigateNeighbor = { delta ->
                    val next = (editIdx + delta).coerceIn(0, cues.lastIndex)
                    editingIndex = next
                },
                onAiTranslateSingle = { text, onResult, onError ->
                    viewModel.translateSingleTextWithAi(text, onResult, onError)
                },
                onJumpToVideo = { ms ->
                    applySeek(ms)
                    selectedTab = 0
                }
            )
        }

        if (showExitConfirm) {
            AlertDialog(
                onDismissRequest = { showExitConfirm = false },
                title = { Text(strings.exitTitle) },
                text = { Text(strings.exitMessage) },
                confirmButton = {
                    Button(onClick = {
                        showExitConfirm = false
                        onExitApp()
                    }) { Text(strings.exitButton) }
                },
                dismissButton = {
                    TextButton(onClick = { showExitConfirm = false }) { Text(strings.stayButton) }
                }
            )
        }
    }
}
