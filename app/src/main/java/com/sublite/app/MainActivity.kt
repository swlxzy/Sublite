package com.sublite.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.i18n.resolveStrings
import com.sublite.app.model.SaveState
import com.sublite.app.model.TrackOption
import io.github.itshedimisawi.vitro.LocalGlassDarkTheme
import io.github.itshedimisawi.vitro.glassBackdrop
import io.github.itshedimisawi.vitro.rememberGlassBackdrop
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.ui.AnimatedSubLiteBottomBar
import com.sublite.app.ui.BottomTabItem
import com.sublite.app.ui.EditCueDialog
import com.sublite.app.ui.ImportExportTab
import com.sublite.app.ui.SettingsTab
import com.sublite.app.ui.SubLiteAmbientBackground
import com.sublite.app.ui.SubtitleCompareTab
import com.sublite.app.ui.SubtitleEditorTab
import com.sublite.app.ui.VideoPreviewTab
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.LocalGlassBrightness
import com.sublite.app.ui.theme.LocalGlassCardBackdrop
import com.sublite.app.ui.theme.LocalGlassConfig
import com.sublite.app.ui.theme.LocalGlassDimming
import com.sublite.app.ui.theme.LocalGlassHighlight
import com.sublite.app.ui.theme.LocalGlassTintAlpha
import com.sublite.app.ui.theme.LocalGlassVariant
import com.sublite.app.ui.theme.SubliteGlassConfig
import com.sublite.app.ui.theme.SubLiteTheme
import com.sublite.app.ui.theme.resolveSubliteTheme
import com.sublite.app.ui.theme.shapeForCardStyle
import com.sublite.app.viewmodel.MainViewModel
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val pendingExternalUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val settings by viewModel.settings.collectAsState()
            val themeDef = remember(settings.themeId, settings.customThemesJson) {
                resolveSubliteTheme(settings.themeId, settings.customThemesJson)
            }
            SubLiteTheme(
                themeDef = themeDef,
                borderWidthDp = settings.cardBorderWidthDp,
                borderColorHex = settings.cardBorderColorHex,
                accentColorHex = settings.accentColorHex,
                cardStyle = settings.activeCardStyle(),
                reducedMotion = settings.reducedMotion,
                tabIndicatorColorHex = settings.tabIndicatorColorHex,
                cardBorderAlpha = settings.cardBorderAlpha,
                tabIndicatorAlpha = settings.tabIndicatorAlpha,
                wavyAmplitudeDp = settings.wavyAmplitudeDp,
                wavyFrequency = settings.wavyFrequency
            ) {
                SubLiteApp(
                    viewModel = viewModel,
                    pendingExternalUri = pendingExternalUri,
                    onConsumeExternalUri = { pendingExternalUri.value = null },
                    onExitApp = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            pendingExternalUri.value = uri
            intent.data = null
        }
    }
}

@Composable
private fun SubLiteApp(
    viewModel: MainViewModel,
    pendingExternalUri: StateFlow<Uri?>,
    onConsumeExternalUri: () -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        viewModel.initAndRestore(context)
    }

    val settings by viewModel.settings.collectAsState()
    val strings = remember(settings.languageCode) { resolveStrings(settings.languageCode) }

    // Smooth, stutter-free & 10-bit resilient LibVLC flags:
    // Generous buffering without aggressive --skip-frames / --avcodec-fast prevents frame drops and pauses.
    val libVLC = remember {
        LibVLC(
            context,
            arrayListOf(
                "--avcodec-hw=any",
                "--avcodec-threads=0",
                "--file-caching=1500",
                "--network-caching=1500",
                "--live-caching=1000",
                "--drop-late-frames"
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
    val editorListState = rememberLazyListState()
    var pendingScrollToCueIndex by remember { mutableStateOf<Int?>(null) }

    val projects by viewModel.projects.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val currentProject by viewModel.currentProject.collectAsState()
    val cues by viewModel.cues.collectAsState()
    val originalCues by viewModel.originalCues.collectAsState()
    val glossary by viewModel.glossary.collectAsState()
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
    val incomingUri by pendingExternalUri.collectAsState()

    var activeToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage ?: return@LaunchedEffect
        activeToast = msg
        viewModel.clearStatus()
    }

    LaunchedEffect(activeToast) {
        val msg = activeToast ?: return@LaunchedEffect
        delay(2200L)
        if (activeToast == msg) activeToast = null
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
    var hasFirstFrame by remember { mutableStateOf(false) }
    var hasEnded by remember { mutableStateOf(false) }
    var bufferPercent by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var videoWidth by remember { mutableIntStateOf(0) }
    var videoHeight by remember { mutableIntStateOf(0) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var loadedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingSeekTargetMs by remember { mutableStateOf<Long?>(null) }
    var pendingSeekDeadlineMs by remember { mutableLongStateOf(0L) }
    var pendingInitialSeekMs by remember { mutableLongStateOf(0L) }
    var pauseAfterInitialPlay by remember { mutableStateOf(false) }
    var wasPlayingBeforeTabSwitch by remember { mutableStateOf(false) }
    var lastSoftwareDecodeFlag by remember { mutableStateOf(settings.videoSoftwareDecode) }

    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var selectedAudioTrackId by remember { mutableIntStateOf(-1) }
    var spuTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var selectedSpuTrackId by remember { mutableIntStateOf(-1) }
    var appliedTrackPrefsForUri by remember { mutableStateOf<String?>(null) }

    val videoDisplayName = remember(videoUri) {
        val uri = videoUri ?: return@remember ""
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull().orEmpty().ifBlank { uri.lastPathSegment.orEmpty().substringAfterLast('/') }
    }

    fun refreshTracks() {
        val aList = runCatching {
            mediaPlayer.audioTracks?.map { t ->
                TrackOption(id = t.id, name = t.name.ifBlank { "Track ${t.id}" })
            } ?: emptyList()
        }.getOrDefault(emptyList())
        audioTracks = aList

        val sList = runCatching {
            mediaPlayer.spuTracks?.map { t ->
                TrackOption(id = t.id, name = t.name.ifBlank { "Subtitle ${t.id}" })
            } ?: emptyList()
        }.getOrDefault(emptyList())
        spuTracks = sList

        // Apply saved per-video track preferences once tracks are available (including -1 = Off/Kapalı)
        val uriStr = loadedVideoUri?.toString().orEmpty()
        if (uriStr.isNotBlank() && appliedTrackPrefsForUri != uriStr && (aList.isNotEmpty() || sList.isNotEmpty())) {
            val prefs = viewModel.getVideoTrackPrefs(uriStr)
            if (prefs.audioTrackId != null && aList.any { it.id == prefs.audioTrackId }) {
                runCatching { mediaPlayer.audioTrack = prefs.audioTrackId }
            }
            if (prefs.spuTrackId != null && (prefs.spuTrackId == -1 || sList.any { it.id == prefs.spuTrackId })) {
                runCatching { mediaPlayer.spuTrack = prefs.spuTrackId }
            }
            appliedTrackPrefsForUri = uriStr
        }

        selectedAudioTrackId = runCatching { mediaPlayer.audioTrack }.getOrDefault(-1)
        selectedSpuTrackId = runCatching { mediaPlayer.spuTrack }.getOrDefault(-1)
    }

    fun applySeek(targetMs: Long) {
        val safe = if (durationMs > 0L) targetMs.coerceIn(0L, durationMs) else targetMs.coerceAtLeast(0L)
        hasEnded = false
        pendingSeekTargetMs = safe
        pendingSeekDeadlineMs = System.currentTimeMillis() + 1_200L
        runCatching {
            // Fast seek keeps UI & video responsive without multi-second frame decode stalls.
            mediaPlayer.setTime(safe, true)
        }.onFailure {
            runCatching { mediaPlayer.time = safe }
        }
        viewModel.updatePlaybackPosition(safe)
    }

    fun loadVideoUri(uri: Uri, startPositionMs: Long = 0L, autoPlay: Boolean = true) {
        playerError = null
        isBuffering = true
        hasFirstFrame = false
        hasEnded = false
        bufferPercent = 0
        pendingSeekTargetMs = null
        pendingInitialSeekMs = startPositionMs.coerceAtLeast(0L)
        pauseAfterInitialPlay = !autoPlay
        try {
            mediaPlayer.stop()
            currentPfd?.close()
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("File descriptor could not be opened")
            currentPfd = pfd
            loadedVideoUri = uri
            appliedTrackPrefsForUri = null
            val media = Media(libVLC, pfd.fileDescriptor)
            if (settings.videoSoftwareDecode) {
                // Force clean FFmpeg software decoding for 10-bit x265/HEVC videos on devices with incompatible HW codecs
                media.setHWDecoderEnabled(false, false)
                media.addOption(":codec=avcodec,all")
                media.addOption(":avcodec-threads=0")
                media.addOption(":no-avcodec-hurry-up")
                media.addOption(":file-caching=700")
            } else {
                media.setHWDecoderEnabled(true, false)
                media.addOption(":file-caching=450")
            }
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
            if (audioDelayMs != 0L) {
                runCatching { mediaPlayer.audioDelay = audioDelayMs * 1000L }
            }
            if (subtitleDelayMs != 0L) {
                runCatching { mediaPlayer.spuDelay = subtitleDelayMs * 1000L }
            }
        } catch (e: Exception) {
            isBuffering = false
            pauseAfterInitialPlay = false
            pendingInitialSeekMs = 0L
            playerError = "Video: ${e.localizedMessage ?: "Unknown error"}"
        }
    }

    LaunchedEffect(incomingUri) {
        val extUri = incomingUri ?: return@LaunchedEffect
        viewModel.importSubtitleAsNewProject(context, extUri)
        selectedTab = 1
        onConsumeExternalUri()
    }

    LaunchedEffect(videoUri) {
        val uri = videoUri ?: return@LaunchedEffect
        if (loadedVideoUri != uri) {
            loadVideoUri(uri, startPositionMs = currentPositionMs, autoPlay = false)
        }
    }

    LaunchedEffect(settings.videoSoftwareDecode) {
        if (lastSoftwareDecodeFlag != settings.videoSoftwareDecode) {
            lastSoftwareDecodeFlag = settings.videoSoftwareDecode
            val uri = videoUri ?: return@LaunchedEffect
            val keepPlaying = mediaPlayer.isPlaying
            loadVideoUri(uri, startPositionMs = currentPositionMs, autoPlay = keepPlaying)
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab != 0) {
            if (mediaPlayer.isPlaying) {
                wasPlayingBeforeTabSwitch = true
                mediaPlayer.pause()
            }
        } else {
            if (wasPlayingBeforeTabSwitch && videoUri != null && !hasEnded) {
                wasPlayingBeforeTabSwitch = false
                mediaPlayer.play()
            }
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
                    val initSeek = pendingInitialSeekMs
                    if (initSeek > 0L) {
                        pendingInitialSeekMs = 0L
                        pendingSeekTargetMs = initSeek
                        pendingSeekDeadlineMs = System.currentTimeMillis() + 1_800L
                        runCatching { mediaPlayer.setTime(initSeek, false) }
                        viewModel.updatePlaybackPosition(initSeek)
                    }
                    if (pauseAfterInitialPlay) {
                        pauseAfterInitialPlay = false
                        isPlaying = false
                        isBuffering = false
                        playerError = null
                        runCatching { mediaPlayer.pause() }
                    } else {
                        isPlaying = true
                        hasEnded = false
                        isBuffering = false
                        playerError = null
                        runCatching {
                            if (mediaPlayer.volume < 100) mediaPlayer.volume = 100
                            if (audioDelayMs != 0L) mediaPlayer.audioDelay = audioDelayMs * 1000L
                        }
                    }
                    refreshTracks()
                }
                MediaPlayer.Event.Vout -> {
                    val track = mediaPlayer.currentVideoTrack
                    if (track != null) {
                        videoWidth = track.width
                        videoHeight = track.height
                        if (track.width > 0 && track.height > 0) {
                            hasFirstFrame = true
                        }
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
                    val reported = event.timeChanged.coerceAtLeast(0L)
                    if (!hasFirstFrame && reported > 80L) {
                        hasFirstFrame = true
                    }
                    val target = pendingSeekTargetMs
                    if (target != null) {
                        val expired = System.currentTimeMillis() > pendingSeekDeadlineMs
                        if (abs(reported - target) <= 800L || expired) {
                            pendingSeekTargetMs = null
                            viewModel.updatePlaybackPosition(reported)
                        }
                        // Otherwise ignore stale pre-seek TimeChanged to stop jump-back flicker
                    } else {
                        viewModel.updatePlaybackPosition(reported)
                    }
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

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, settings.uiFontScale) {
        Density(
            density = baseDensity.density,
            fontScale = (baseDensity.fontScale.takeIf { it.isFinite() && it > 0f } ?: 1f) * (settings.uiFontScale.takeIf { it.isFinite() } ?: 1f).coerceIn(0.85f, 1.25f)
        )
    }
    val orderedTabIds = remember(settings.tabOrder) {
        val parsed = settings.tabOrder.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..4 }.distinct()
        (parsed + listOf(0, 1, 2, 3, 4)).distinct()
    }

    val glassBackdrop = rememberGlassBackdrop()
    val contentGlassBackdrop = rememberGlassBackdrop()
    val useLiquidGlassBlur = settings.isGlassEnabledForTab(selectedTab)
    val glassConfig = remember(
        settings.glassVariant,
        settings.glassTintAlpha,
        settings.glassInteractive,
        settings.glassCustomParams,
        settings.glassBlurDp,
        settings.glassRefractionHeightDp,
        settings.glassRefractionAmountDp,
        settings.glassDispersion,
        settings.glassDimming,
        settings.glassMagnification,
        settings.glassSaturation,
        settings.glassBrightness,
        settings.glassLightAngle,
        settings.glassHighlightIntensity,
        settings.glassShadowRadiusDp,
        settings.glassShadowOffsetDp,
        settings.glassShadowOpacity
    ) {
        SubliteGlassConfig(
            variant = settings.glassVariant,
            tintAlpha = settings.glassTintAlpha,
            interactive = settings.glassInteractive,
            customParams = settings.glassCustomParams,
            blurDp = settings.glassBlurDp,
            refractionHeightDp = settings.glassRefractionHeightDp,
            refractionAmountDp = settings.glassRefractionAmountDp,
            dispersion = settings.glassDispersion,
            dimming = settings.glassDimming,
            magnification = settings.glassMagnification,
            saturation = settings.glassSaturation,
            brightness = settings.glassBrightness,
            lightAngle = settings.glassLightAngle,
            highlightIntensity = settings.glassHighlightIntensity,
            shadowRadiusDp = settings.glassShadowRadiusDp,
            shadowOffsetDp = settings.glassShadowOffsetDp,
            shadowOpacity = settings.glassShadowOpacity
        )
    }
    val effectiveCardStyle = if (settings.activeCardStyle() == CardStyleTheme.LIQUID_GLASS && !useLiquidGlassBlur) {
        CardStyleTheme.SOFT_ROUNDED
    } else {
        settings.activeCardStyle()
    }
    var expandedSettingsKey by remember { mutableStateOf<String?>(null) }
    val settingsListState = rememberLazyListState()
    val originalTextById = remember(originalCues) {
        originalCues.associate { it.id to it.text }
    }

    CompositionLocalProvider(
        LocalStrings provides strings,
        LocalDensity provides scaledDensity,
        LocalGlassDarkTheme provides com.sublite.app.ui.theme.LocalSubliteTheme.current.isDark,
        LocalCardStyle provides effectiveCardStyle,
        LocalGlassTintAlpha provides settings.glassTintAlpha,
        LocalGlassDimming provides settings.glassDimming,
        LocalGlassHighlight provides settings.glassHighlightIntensity,
        LocalGlassBrightness provides settings.glassBrightness,
        LocalGlassVariant provides settings.glassVariant,
        LocalGlassConfig provides glassConfig,
        LocalGlassCardBackdrop provides (if (useLiquidGlassBlur) contentGlassBackdrop else null),
        LocalCardShape provides shapeForCardStyle(
            effectiveCardStyle,
            wavyAmplitudeDp = settings.wavyAmplitudeDp,
            wavyFrequency = settings.wavyFrequency
        )
    ) {
        val navItems = remember(orderedTabIds, strings) {
            orderedTabIds.map { tabId ->
                when (tabId) {
                    0 -> BottomTabItem(0, strings.tabPreview, Icons.Default.Movie)
                    1 -> BottomTabItem(1, strings.tabSubtitles, Icons.Default.Subtitles)
                    2 -> BottomTabItem(2, strings.tabCompare, Icons.Default.CompareArrows)
                    3 -> BottomTabItem(3, strings.tabProjects, Icons.Default.ImportExport)
                    else -> BottomTabItem(4, strings.tabSettings, Icons.Default.Settings)
                }
            }
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                if (!useLiquidGlassBlur) {
                    AnimatedSubLiteBottomBar(
                        tabs = navItems,
                        selectedTabId = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = if (useLiquidGlassBlur) 0.dp else innerPadding.calculateBottomPadding()
                    )
                    .then(if (useLiquidGlassBlur) Modifier.glassBackdrop(glassBackdrop) else Modifier)
            ) {
                // Keep VideoPreviewTab permanently mounted so VLCVideoLayout/TextureView
                // is never detached or recreated when switching between Subtitle and Video tabs.
                val previewAlpha by animateFloatAsState(
                    targetValue = if (selectedTab == 0) 1f else 0f,
                    animationSpec = if (settings.reducedMotion) tween(0) else tween(200),
                    label = "previewAlpha"
                )
                val previewScale by animateFloatAsState(
                    targetValue = if (selectedTab == 0) 1f else 0.96f,
                    animationSpec = if (settings.reducedMotion) tween(0) else spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "previewScale"
                )
                val previewSettledVisible = selectedTab == 0 && (settings.reducedMotion || (previewAlpha >= 0.999f && previewScale >= 0.999f))
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (previewSettledVisible) {
                                Modifier
                            } else {
                                Modifier.graphicsLayer {
                                    alpha = if (settings.reducedMotion) {
                                        if (selectedTab == 0) 1f else 0f
                                    } else {
                                        previewAlpha
                                    }
                                    val s = if (settings.reducedMotion) 1f else previewScale
                                    scaleX = s
                                    scaleY = s
                                }
                            }
                        )
                ) {
                    VideoPreviewTab(
                        mediaPlayer = mediaPlayer,
                        videoUri = videoUri,
                        videoTitle = videoDisplayName,
                        videoWidth = videoWidth,
                        videoHeight = videoHeight,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        hasFirstFrame = hasFirstFrame,
                        onFirstFrameRendered = { hasFirstFrame = true },
                        bufferPercent = bufferPercent,
                        durationMs = durationMs,
                        playerError = playerError,
                        cues = cues,
                        metadata = metadata,
                        activeCueIndices = activeCueIndices,
                        currentPositionMs = pendingSeekTargetMs ?: currentPositionMs,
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
                            videoUri?.toString()?.let { uriStr ->
                                viewModel.saveVideoTrackPrefs(uriStr, audioTrackId = id)
                            }
                        },
                        onSelectSpuTrack = { id ->
                            runCatching {
                                mediaPlayer.spuTrack = id
                                selectedSpuTrackId = id
                            }
                            videoUri?.toString()?.let { uriStr ->
                                viewModel.saveVideoTrackPrefs(uriStr, spuTrackId = id)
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
                                runCatching {
                                    if (mediaPlayer.volume < 100) mediaPlayer.volume = 100
                                    if (audioDelayMs != 0L) mediaPlayer.audioDelay = audioDelayMs * 1000L
                                }
                                mediaPlayer.play()
                            }
                        },
                        onSeekTo = { ms -> applySeek(ms) },
                        onSeekBy = { deltaMs -> applySeek((pendingSeekTargetMs ?: currentPositionMs) + deltaMs) },
                        onJumpToSubtitleLine = { idx ->
                            pendingScrollToCueIndex = idx
                            selectedTab = 1
                        },
                        onRetryPlayback = {
                            videoUri?.let { loadVideoUri(it, startPositionMs = currentPositionMs, autoPlay = true) }
                        },
                        onEditCue = { idx -> editingIndex = idx },
                        onSaveCueText = { idx, newText ->
                            val c = cues.getOrNull(idx)
                            if (c != null) {
                                viewModel.updateCue(idx, c.startMs, c.endMs, newText)
                            }
                        },
                        onUpdateCueTiming = { idx, newStartMs, newEndMs ->
                            viewModel.updateCueTiming(idx, newStartMs, newEndMs)
                        },
                        floatingBottomBar = useLiquidGlassBlur
                    )
                }

                if (selectedTab != 0) {
                    SubLiteAmbientBackground(
                        settings = settings,
                        modifier = if (useLiquidGlassBlur) Modifier.glassBackdrop(contentGlassBackdrop) else Modifier
                    )
                }

                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (settings.reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false)
                        } else {
                            val forward = orderedTabIds.indexOf(targetState) >= orderedTabIds.indexOf(initialState)
                            val dir = if (forward) 1 else -1
                            (slideInHorizontally(
                                animationSpec = spring(
                                    dampingRatio = 0.76f,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                initialOffsetX = { fullWidth -> dir * (fullWidth / 5) }
                            ) + fadeIn(tween(220)) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
                            )) togetherWith (slideOutHorizontally(
                                animationSpec = tween(180),
                                targetOffsetX = { fullWidth -> -dir * (fullWidth / 7) }
                            ) + fadeOut(tween(150)) + scaleOut(
                                targetScale = 0.97f,
                                animationSpec = tween(150)
                            )) using SizeTransform(clip = false)
                        }
                    },
                    label = "tabContentTransition"
                ) { tab ->
                if (tab != 0) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when (tab) {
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
                        onCopyLines = { indices ->
                            val text = viewModel.formatCuesForClipboard(indices)
                            if (text.isNotEmpty()) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("SubLite Subtitles", text))
                                activeToast = if (settings.languageCode == "en") {
                                    "Copied ${indices.size} line(s)"
                                } else {
                                    "${indices.size} satır panoya kopyalandı"
                                }
                            }
                        },
                        onPasteLines = { afterIdx ->
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isNotBlank()) {
                                viewModel.pasteCuesFromText(clipText, afterIdx)
                            }
                        },
                        onToggleCpsEnabled = {
                            viewModel.updateSettings { it.copy(cpsEnabled = !it.cpsEnabled) }
                        },
                        onAnalyzeTiming = { skipSigns -> viewModel.analyzeTiming(skipSigns) },
                        onApplyTimingReport = viewModel::applyTimingReport,
                        onAiTranslateBatch = viewModel::translateBatchWithAi,
                        onCancelAiTranslation = viewModel::cancelAiTranslation,
                        listState = editorListState,
                        pendingScrollToIndex = pendingScrollToCueIndex,
                        onConsumePendingScroll = { pendingScrollToCueIndex = null },
                        onJumpToVideoTime = { ms ->
                            applySeek(ms)
                            selectedTab = 0
                        }
                    )

                    2 -> SubtitleCompareTab(
                        activeProjectName = currentProject?.name,
                        activeFormat = metadata.format,
                        activeCues = cues,
                        listFontSizeSp = settings.subtitleListFontSizeSp,
                        subtitleTextColorHex = settings.subtitleTextColorHex
                    )

                    3 -> ImportExportTab(
                        videoUri = videoUri,
                        projects = projects,
                        folders = folders,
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
                        onCreateFolder = viewModel::createFolder,
                        onDeleteFolder = viewModel::deleteFolder,
                        onAddVideosToFolder = viewModel::addVideosToFolder,
                        onAddSubtitlesToFolder = viewModel::addSubtitlesToFolder,
                        onLinkFolderVideoTree = { folderId, treeUri -> viewModel.setFolderVideoTree(context, folderId, treeUri) },
                        onLinkFolderSubtitleTree = { folderId, treeUri -> viewModel.setFolderSubtitleTree(context, folderId, treeUri) },
                        onOpenVideoFromFolder = { uri ->
                            viewModel.setVideoUri(uri)
                            loadVideoUri(uri, startPositionMs = 0L, autoPlay = true)
                            selectedTab = 0
                        },
                        onImportUri = { uri -> viewModel.importSubtitleAsNewProject(context, uri) },
                        onQuickExportDefaultFolder = { viewModel.exportSubtitleToDefaultFolder(context, videoWidth, videoHeight) },
                        onExportUri = { uri, format -> viewModel.exportSubtitle(context, uri, format, videoWidth, videoHeight) },
                        onExportBackupUri = { uri -> viewModel.exportProjectBackup(context, uri) },
                        onImportBackupUri = { uri -> viewModel.importProjectBackup(context, uri) },
                        onAutoExportSuffixChange = viewModel::setAutoExportSuffix
                    )

                    4 -> SettingsTab(
                        settings = settings,
                        isBusy = isBusy,
                        expandedSettingsKey = expandedSettingsKey,
                        onExpandedSettingsKeyChange = { expandedSettingsKey = it },
                        listState = settingsListState,
                        assStyles = metadata.styles,
                        onUpdateAssStyle = viewModel::updateAssStyle,
                        glossary = glossary,
                        onSaveGlossary = viewModel::saveGlossary,
                        onUpdateSettings = viewModel::updateSettings,
                        onSelectDefaultExportFolder = { treeUri ->
                            viewModel.setDefaultExportFolder(context, treeUri)
                        },
                        onTestAiConnection = viewModel::testAiConnection,
                        onExportFullBackup = viewModel::exportFullBackupJson,
                        onImportFullBackup = viewModel::importFullBackupJson
                    )
                        }
                    }
                }
                }
            }
            if (useLiquidGlassBlur) {
                AnimatedSubLiteBottomBar(
                    tabs = navItems,
                    selectedTabId = selectedTab,
                    onSelectTab = { selectedTab = it },
                    glassBackdrop = glassBackdrop,
                    glassVariant = settings.glassVariant,
                    glassTintAlpha = settings.glassTintAlpha,
                    glassInteractive = settings.glassInteractive,
                    glassCustomParams = settings.glassCustomParams,
                    glassBlurDp = settings.glassBlurDp,
                    glassRefractionHeightDp = settings.glassRefractionHeightDp,
                    glassRefractionAmountDp = settings.glassRefractionAmountDp,
                    glassDispersion = settings.glassDispersion,
                    glassDimming = settings.glassDimming,
                    glassMagnification = settings.glassMagnification,
                    glassSaturation = settings.glassSaturation,
                    glassBrightness = settings.glassBrightness,
                    glassLightAngle = settings.glassLightAngle,
                    glassHighlightIntensity = settings.glassHighlightIntensity,
                    glassShadowRadiusDp = settings.glassShadowRadiusDp,
                    glassShadowOffsetDp = settings.glassShadowOffsetDp,
                    glassShadowOpacity = settings.glassShadowOpacity,
                    modifier = Modifier.align(Alignment.BottomCenter)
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
                originalText = remember(cues[editIdx].id, cues[editIdx].startMs, cues[editIdx].endMs, originalCues) {
                    val target = cues[editIdx]
                    val exact = originalCues.filter { it.startMs == target.startMs && it.endMs == target.endMs }
                    when {
                        exact.size == 1 -> exact[0].text
                        exact.size > 1 -> exact.firstOrNull { it.style == target.style }?.text ?: exact.firstOrNull { it.id == target.id }?.text ?: exact[0].text
                        else -> {
                            val near = originalCues
                                .filter { abs(it.startMs - target.startMs) <= 250L && abs(it.endMs - target.endMs) <= 250L }
                                .minByOrNull { abs(it.startMs - target.startMs) + abs(it.endMs - target.endMs) }
                            when {
                                near != null -> near.text
                                cues.size == originalCues.size -> originalTextById[target.id]
                                else -> null
                            }
                        }
                    }
                },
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
                onCopyLine = {
                    val text = viewModel.formatCuesForClipboard(setOf(editIdx))
                    if (text.isNotEmpty()) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("SubLite Subtitle", text))
                        activeToast = if (settings.languageCode == "en") "Line copied" else "Satır panoya kopyalandı"
                    }
                },
                onMoveToLine = { targetLine1Based ->
                    viewModel.moveCueTo(editIdx, targetLine1Based)
                    editingIndex = null
                },
                onJumpToVideo = { ms ->
                    applySeek(ms)
                    selectedTab = 0
                }
            )
        }

        // Sleek, non-blocking top floating notification capsule (swipe up to dismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 8.dp, start = 16.dp, end = 16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedVisibility(
                visible = activeToast != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                val msg = activeToast.orEmpty()
                val border = LocalCardBorder.current
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    border = border,
                    modifier = Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures { _, dragAmount ->
                            if (dragAmount < -6f) activeToast = null
                        }
                    }
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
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
