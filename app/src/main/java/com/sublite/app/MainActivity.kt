package com.sublite.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.sublite.app.ui.theme.resolveSubliteTheme
import kotlinx.coroutines.flow.MutableStateFlow
import com.sublite.app.ui.theme.SubLiteTheme
import com.sublite.app.viewmodel.MainViewModel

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
