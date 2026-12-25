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

