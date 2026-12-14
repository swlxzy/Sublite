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
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sublite.app.model.SaveState
import com.sublite.app.ui.EditCueDialog
import com.sublite.app.ui.ImportExportTab
import com.sublite.app.ui.SubtitleEditorTab
import com.sublite.app.ui.VideoPreviewTab
import com.sublite.app.ui.theme.SubLiteTheme
import com.sublite.app.viewmodel.MainViewModel
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia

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

    val libVLC = remember {
        LibVLC(
            context,
            arrayListOf(
                "--no-drop-late-frames",
                "--no-skip-frames",
                "--avcodec-hw=any"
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
    val isBusy by viewModel.isBusy.collectAsState()
    val saveState by viewModel.saveState.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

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
    var bufferPercent by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var loadedVideoUri by remember { mutableStateOf<Uri?>(null) }

    fun loadVideoUri(uri: Uri, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        playerError = null
        isBuffering = true
        bufferPercent = 0
        try {
            mediaPlayer.stop()
            currentPfd?.close()
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Dosya tanımlayıcısı açılamadı")
            currentPfd = pfd
            loadedVideoUri = uri
            val media = Media(libVLC, pfd.fileDescriptor)
            media.setHWDecoderEnabled(true, false)
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
            if (startPositionMs > 0L) {
                mediaPlayer.time = startPositionMs
            }
            if (!autoPlay) {
                mediaPlayer.pause()
            }
        } catch (e: Exception) {
            isBuffering = false
            playerError = "Video açılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}"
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
                    isBuffering = false
                    playerError = null
                }
                MediaPlayer.Event.Vout -> {
                    val track = mediaPlayer.currentVideoTrack
                    if (track != null) {
                        videoWidth = track.width
                        videoHeight = track.height
                    }
                }
                MediaPlayer.Event.Paused,
                MediaPlayer.Event.Stopped,
                MediaPlayer.Event.EndReached -> {
                    isPlaying = false
                    isBuffering = false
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
                    playerError = "Video oynatılamadı (LibVLC codec/dosya hatası)"
                }
            }
        }
        mediaPlayer.setEventListener(listener)
        onDispose {
            mediaPlayer.setEventListener(null)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Movie, contentDescription = null) },
                    label = { Text("Önizleme") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Subtitles, contentDescription = null) },
                    label = { Text("Altyazılar") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.ImportExport, contentDescription = null) },
                    label = { Text("Projeler") }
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
                    onVideoPicked = { uri ->
                        viewModel.setVideoUri(uri)
                        loadVideoUri(uri, startPositionMs = 0L, autoPlay = true)
                    },
                    onTogglePlayPause = {
                        if (mediaPlayer.isPlaying) mediaPlayer.pause() else mediaPlayer.play()
                    },
                    onSeekTo = { ms ->
                        val safe = if (durationMs > 0L) ms.coerceIn(0L, durationMs) else ms.coerceAtLeast(0L)
                        mediaPlayer.time = safe
                        viewModel.updatePlaybackPosition(safe)
                    },
                    onRetryPlayback = {
                        videoUri?.let { loadVideoUri(it, startPositionMs = currentPositionMs, autoPlay = true) }
                    },
                    onEditCue = { idx -> editingIndex = idx }
                )

                1 -> SubtitleEditorTab(
                    cues = cues,
                    format = metadata.format,
                    searchQuery = searchQuery,
                    caseSensitive = caseSensitive,
                    wholeWord = wholeWord,
                    diagnosticFilter = diagnosticFilter,
                    filteredIndices = filteredIndices,
                    activeCueIndices = activeCueIndices,
                    canUndo = canUndo,
                    canRedo = canRedo,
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
                    onJumpToVideoTime = { ms ->
                        val safe = if (durationMs > 0L) ms.coerceIn(0L, durationMs) else ms.coerceAtLeast(0L)
                        mediaPlayer.time = safe
                        viewModel.updatePlaybackPosition(safe)
                        selectedTab = 0
                    }
                )

                2 -> ImportExportTab(
                    projects = projects,
                    currentProject = currentProject,
                    metadata = metadata,
                    cueCount = cues.size,
                    saveState = saveState,
                    isBusy = isBusy,
                    onCreateProject = viewModel::createEmptyProject,
                    onSwitchProject = viewModel::switchProject,
                    onRenameProject = viewModel::renameProject,
                    onDeleteProject = viewModel::deleteProject,
                    onImportUri = { uri -> viewModel.importSubtitleAsNewProject(context, uri) },
                    onExportUri = { uri, format -> viewModel.exportSubtitle(context, uri, format) },
                    onExportBackupUri = { uri -> viewModel.exportProjectBackup(context, uri) },
                    onImportBackupUri = { uri -> viewModel.importProjectBackup(context, uri) }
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
            onJumpToVideo = { ms ->
                val safe = if (durationMs > 0L) ms.coerceIn(0L, durationMs) else ms.coerceAtLeast(0L)
                mediaPlayer.time = safe
                viewModel.updatePlaybackPosition(safe)
                selectedTab = 0
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Uygulamadan Çık") },
            text = { Text("Çalışmanız yerel depolamaya otomatik kaydedildi, ancak henüz dışa aktarmadınız. Çıkmak istiyor musunuz?") },
            confirmButton = {
                Button(onClick = {
                    showExitConfirm = false
                    onExitApp()
                }) { Text("Çık") }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Kal") }
            }
        )
    }
}
