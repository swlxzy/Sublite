package com.sublite.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.ui.draw.clip
import java.util.Locale
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.sublite.app.BuildConfig
import com.sublite.app.i18n.AppLanguage
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.AiProvider
import com.sublite.app.model.AppSettings
import com.sublite.app.model.AssStyle
import com.sublite.app.model.CardStyleTheme
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalCardStyle
import com.sublite.app.ui.theme.subliteFilterChipBorder
import com.sublite.app.ui.theme.subliteCardBorder
import com.sublite.app.ui.theme.subliteCardContainerColor
import com.sublite.app.ui.theme.subliteFilterChipColors
import com.sublite.app.ui.theme.LocalCardShape
import com.sublite.app.ui.theme.LocalReducedMotion
import com.sublite.app.ui.theme.shapeForCardStyle
import com.sublite.app.ui.theme.staggeredPyramidAppear
import com.sublite.app.ui.theme.parseHexColorOrNull
import com.sublite.app.ui.theme.resolveSubliteTheme

@Composable
fun SettingsTab(
    settings: AppSettings,
    isBusy: Boolean,
    expandedSettingsKey: String? = null,
    onExpandedSettingsKeyChange: (String?) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    assStyles: Map<String, AssStyle> = emptyMap(),
    onUpdateAssStyle: (AssStyle) -> Unit = {},
    glossary: String = "",
    onSaveGlossary: (String) -> Unit = {},
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectDefaultExportFolder: (Uri?) -> Unit,
    onSelectDefaultExtractFolder: (Uri?) -> Unit = {},
    onTestAiConnection: () -> Unit,
    onExportFullBackup: () -> String = { "{}" },
    onImportFullBackup: (String) -> Result<Int> = { Result.success(0) }
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val cardBorder = LocalCardBorder.current
    val activeTheme = remember(settings.themeId, settings.customThemesJson) {
        resolveSubliteTheme(settings.themeId, settings.customThemesJson)
    }
    var showThemePicker by remember { mutableStateOf(false) }
    var showAssStyles by remember { mutableStateOf(false) }
    var showGlossary by remember { mutableStateOf(false) }
    var borderHexDraft by remember(settings.cardBorderColorHex) { mutableStateOf(settings.cardBorderColorHex) }
    var accentHexDraft by remember(settings.accentColorHex) { mutableStateOf(settings.accentColorHex) }
    var subtitleColorHexDraft by remember(settings.subtitleTextColorHex) { mutableStateOf(settings.subtitleTextColorHex) }
    var tabIndicatorHexDraft by remember(settings.tabIndicatorColorHex) { mutableStateOf(settings.tabIndicatorColorHex) }
    var timelineBlockHexDraft by remember(settings.timelineBlockColorHex) { mutableStateOf(settings.timelineBlockColorHex) }
    var timelinePlayheadHexDraft by remember(settings.timelinePlayheadColorHex) { mutableStateOf(settings.timelinePlayheadColorHex) }

    val defaultTabOrder = remember { listOf("0", "1", "2", "3", "4") }
    val defaultSettingsOrder = remember { listOf("language", "theme", "cps", "ai", "styles", "glossary", "export", "custom", "experimental") }
    val defaultProviderOrder = remember { AiProvider.entries.map { it.id } }

    val orderedTabIds = remember(settings.tabOrder) {
        val parsed = settings.tabOrder.split(",").map { it.trim() }.filter { it in defaultTabOrder }.distinct()
        (parsed + defaultTabOrder).distinct()
    }
    val orderedSettingsKeys = remember(settings.settingsOrder) {
        val parsed = settings.settingsOrder.split(",").map { it.trim() }.filter { it in defaultSettingsOrder }.distinct()
        (parsed + defaultSettingsOrder).distinct()
    }
    val orderedProviderIds = remember(settings.aiProviderOrder) {
        val parsed = settings.aiProviderOrder.split(",").map { it.trim() }.filter { it in defaultProviderOrder }.distinct()
        (parsed + defaultProviderOrder).distinct()
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            } catch (_: Exception) {
            }
            onSelectDefaultExportFolder(treeUri)
        }
    }

    val extractFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onSelectDefaultExtractFolder(treeUri)
        }
    }

    var selectedProvider by remember(settings.aiProviderId) { mutableStateOf(settings.activeAiProvider()) }
    var showProviderSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var apiKeyDraft by remember(selectedProvider, settings.aiApiKeysJson, settings.geminiApiKey) {
        mutableStateOf(settings.apiKeyFor(selectedProvider))
    }
    var modelDraft by remember(selectedProvider, settings.aiModelsJson, settings.geminiModel) {
        mutableStateOf(settings.modelFor(selectedProvider))
    }
    var customBaseUrlDraft by remember(settings.aiCustomBaseUrl) { mutableStateOf(settings.aiCustomBaseUrl) }
    var temperatureDraft by remember(settings.aiTemperature) { mutableStateOf(settings.aiTemperature) }
    var chunkSizeDraft by remember(settings.aiChunkSize) { mutableStateOf(settings.aiChunkSize) }
    var pacingDraft by remember(settings.aiPacingSeconds) { mutableStateOf(settings.aiPacingSeconds) }
    var showChunkInfo by remember { mutableStateOf(false) }
    var targetLangDraft by remember(settings.aiTargetLanguage) { mutableStateOf(settings.aiTargetLanguage) }
    var customPromptDraft by remember(settings.aiCustomPrompt) { mutableStateOf(settings.aiCustomPrompt) }
    var showApiKey by remember { mutableStateOf(false) }
    var showImportGeneralDialog by remember { mutableStateOf(false) }
    var activeColorPicker by remember { mutableStateOf<Triple<String, String, (String) -> Unit>?>(null) }
    val pickBgPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdateSettings { it.copy(bgMode = "photo", bgPhotoUri = uri.toString()) }
        }
    }
    var importGeneralJsonText by remember { mutableStateOf("") }
    val pinnedSet = remember(settings.pinnedSettingsKeys) {
        settings.pinnedSettingsKeys.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
    val displaySettingsKeys = remember(orderedSettingsKeys, pinnedSet) {
        orderedSettingsKeys.filter { it in pinnedSet } + orderedSettingsKeys.filter { it !in pinnedSet }
    }
    val cardShape = LocalCardShape.current
    val cardStyle = LocalCardStyle.current
    val cardContainerColor = subliteCardContainerColor(forceFrostedFallback = true)
    val isEnUi = settings.languageCode == "en"
    val exportSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(generalSettingsToJson(settings).toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(
                    context,
                    if (isEnUi) "Settings saved to file" else "Ayarlar dosyaya kaydedildi",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    if (isEnUi) "Failed to save file" else "Dosya kaydedilemedi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val importSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Empty file")
                applyGeneralSettingsJson(settings, raw).getOrThrow()
            }.onSuccess { updated ->
                onUpdateSettings { updated }
                Toast.makeText(
                    context,
                    if (isEnUi) "Settings imported from file" else "Ayarlar dosyadan içe aktarıldı",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    if (isEnUi) "Invalid settings JSON file" else "Geçersiz ayar JSON dosyası",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val exportFullBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportFullBackup().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(
                    context,
                    if (isEnUi) "Full backup saved" else "Tam yedek dosyaya kaydedildi",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    if (isEnUi) "Failed to save backup" else "Yedek kaydedilemedi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    val importFullBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Empty file")
                onImportFullBackup(raw).getOrThrow()
            }.onSuccess { count ->
                Toast.makeText(
                    context,
                    if (isEnUi) "Full backup restored ($count items)" else "Tam yedek geri yüklendi ($count öğe)",
                    Toast.LENGTH_SHORT
                ).show()
            }.onFailure {
                Toast.makeText(
                    context,
                    if (isEnUi) "Invalid backup JSON file" else "Geçersiz tam yedek dosyası",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    fun togglePin(key: String) {
        val next = if (key in pinnedSet) pinnedSet - key else pinnedSet + key
        onUpdateSettings { it.copy(pinnedSettingsKeys = next.joinToString(",")) }
        Toast.makeText(
            context,
            if (key in pinnedSet) {
                if (isEnUi) "Unpinned category" else "Sabitleme kaldırıldı"
            } else {
                if (isEnUi) "Pinned to top" else "En üste sabitlendi"
            },
            Toast.LENGTH_SHORT
        ).show()
    }
    fun categoryTitle(key: String): String = when (key) {
        "language" -> strings.languageSectionTitle
        "export" -> strings.exportFolderSectionTitle
        "cps" -> strings.cpsSectionTitle
        "ai" -> strings.aiSectionTitle
        "theme" -> strings.themeSectionTitle
        "styles" -> strings.settingsCardStyles
        "glossary" -> strings.settingsCardGlossary
        "experimental" -> strings.experimentalCategoryTitle
        else -> strings.customizationSectionTitle
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.settingsHeader,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isEnUi) "Tap a category to open • Hold to pin to top" else "Açmak için dokun • Sabitlemek için basılı tut",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            exportSettingsLauncher.launch("sublite-settings.json")
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEnUi) "Export (.json)" else "Dışa Aktar (.json)", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            importSettingsLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isEnUi) "Import (.json)" else "İçe Aktar (.json)", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { exportFullBackupLauncher.launch("sublite-full-backup.json") },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (isEnUi) "Full Backup (.json)" else "Tam Yedek Al (.json)", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importFullBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (isEnUi) "Restore Backup" else "Yedeği Yükle", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        // Dynamic reorderable settings sections (About remains pinned at the bottom)
        displaySettingsKeys.forEachIndexed { cardIndex, cardKey ->
            item(key = "settings_card_$cardKey") {
                Box(
                    modifier = Modifier.staggeredPyramidAppear(
                        index = cardIndex,
                        reducedMotion = settings.reducedMotion,
                        stepDelayMs = 42
                    )
                ) {
                SettingsCategoryCard(
                    title = categoryTitle(cardKey),
                    expanded = expandedSettingsKey == cardKey,
                    pinned = cardKey in pinnedSet,
                    onToggleExpand = {
                        onExpandedSettingsKeyChange(if (expandedSettingsKey == cardKey) null else cardKey)
                    },
                    onTogglePin = { togglePin(cardKey) }
                ) {
                when (cardKey) {
                    "language" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.languageSectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.languageSectionDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MiuiXSelectorField(
                        label = strings.languageSectionTitle,
                        value = AppLanguage.fromCode(settings.languageCode).nativeName,
                        onClick = { showLanguageSheet = true }
                    )
                }
            }
                    }
                    "export" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.exportFolderSectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.exportFolderDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (settings.defaultExportFolderName.isNotBlank()) {
                            "${strings.selectedFolderLabel} ${settings.defaultExportFolderName}"
                        } else {
                            strings.noFolderSelected
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (settings.defaultExportTreeUri.isNotBlank()) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { folderPicker.launch(null) }) {
                            Text(strings.chooseFolder)
                        }
                        if (settings.defaultExportTreeUri.isNotBlank()) {
                            OutlinedButton(onClick = { onSelectDefaultExportFolder(null) }) {
                                Text(strings.clearFolder)
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.autoExportLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.autoExportDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoExportEnabled && settings.defaultExportTreeUri.isNotBlank(),
                            enabled = settings.defaultExportTreeUri.isNotBlank(),
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(autoExportEnabled = enabled) }
                            }
                        )
                    }
                }
            }
                    }
                    "cps" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.cpsSectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.cpsToggleLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.cpsEnabledDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.cpsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(cpsEnabled = enabled) }
                            }
                        )
                    }
                    if (settings.cpsEnabled) {
                        Text(
                            text = "${strings.cpsWarningLabel}: ${settings.cpsWarningThreshold.toInt()} CPS",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = settings.cpsWarningThreshold.coerceIn(5f, 59f),
                            onValueChange = { v ->
                                val newWarn = v.coerceIn(5f, (settings.cpsCriticalThreshold - 1f).coerceAtLeast(5f))
                                onUpdateSettings { it.copy(cpsWarningThreshold = newWarn) }
                            },
                            valueRange = 5f..60f
                        )
                        Text(
                            text = "${strings.cpsCriticalLabel}: ${settings.cpsCriticalThreshold.toInt()} CPS",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = settings.cpsCriticalThreshold.coerceIn(6f, 60f),
                            onValueChange = { v ->
                                val newCrit = v.coerceIn((settings.cpsWarningThreshold + 1f).coerceAtMost(60f), 60f)
                                onUpdateSettings { it.copy(cpsCriticalThreshold = newCrit) }
                            },
                            valueRange = 5f..60f
                        )
                        // Proportional CPS color-zone ruler bar (shared 5..60 CPS scale)
                        val warnFrac = ((settings.cpsWarningThreshold - 5f) / 55f).coerceIn(0.01f, 0.98f)
                        val critFrac = ((settings.cpsCriticalThreshold - 5f) / 55f).coerceIn(warnFrac + 0.01f, 0.99f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            Box(Modifier.weight(warnFrac).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0xFF4CAF50)))
                            Box(Modifier.weight((critFrac - warnFrac).coerceAtLeast(0.01f)).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0xFFFFB300)))
                            Box(Modifier.weight((1f - critFrac).coerceAtLeast(0.01f)).fillMaxHeight().background(androidx.compose.ui.graphics.Color(0xFFEF5350)))
                        }
                    }
                    Text(
                        text = "${strings.subtitleListFontSizeLabel}: ${settings.subtitleListFontSizeSp.toInt()} sp",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = settings.subtitleListFontSizeSp.coerceIn(10f, 22f),
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(subtitleListFontSizeSp = v.coerceIn(10f, 22f)) }
                        },
                        valueRange = 10f..22f
                    )

                    Text(
                        text = "${strings.drawerHandleOpacityLabel}: ${(settings.drawerHandleOpacity * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = settings.drawerHandleOpacity,
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(drawerHandleOpacity = v.coerceIn(0.25f, 1.0f)) }
                        },
                        valueRange = 0.25f..1.0f
                    )
                }
            }
                    }
                    "ai" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.aiSectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.aiSectionDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MiuiXSelectorField(
                        label = strings.aiProviderLabel,
                        value = selectedProvider.displayName,
                        onClick = { showProviderSheet = true }
                    )

                    if (selectedProvider == AiProvider.CUSTOM) {
                        OutlinedTextField(
                            value = customBaseUrlDraft,
                            onValueChange = { customBaseUrlDraft = it },
                            label = { Text(strings.aiCustomBaseUrlLabel) },
                            placeholder = { Text(strings.aiCustomBaseUrlHint) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("${selectedProvider.displayName} ${strings.aiApiKeyLabel}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = null
                                )
                            }
                        }
                    )
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text(strings.aiModelLabel) },
                        placeholder = { Text(selectedProvider.defaultModel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Temperature / Naturalness Slider
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.aiTemperatureLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f", temperatureDraft),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = temperatureDraft,
                            onValueChange = { v ->
                                val stepped = ((v * 20f).toInt() / 20f).coerceIn(0f, 1.5f)
                                temperatureDraft = stepped
                            },
                            valueRange = 0f..1.5f
                        )
                        Text(
                            text = strings.aiTemperatureHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Chunk size slider with compact circular '?' info button
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.aiChunkSizeLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                IconButton(
                                    onClick = { showChunkInfo = true },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                        contentDescription = strings.aiChunkInfoTitle,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "$chunkSizeDraft",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = chunkSizeDraft.toFloat(),
                            onValueChange = { v ->
                                chunkSizeDraft = (((v / 5f).toInt()) * 5).coerceIn(10, 60)
                            },
                            valueRange = 10f..60f
                        )
                    }
                    // Pacing delay slider (minimum 2s enforced)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.aiPacingLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${pacingDraft}s",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = pacingDraft.toFloat(),
                            onValueChange = { v ->
                                pacingDraft = v.toInt().coerceIn(2, 30)
                            },
                            valueRange = 2f..30f
                        )
                        Text(
                            text = strings.aiPacingHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = targetLangDraft,
                        onValueChange = { targetLangDraft = it },
                        label = { Text(strings.aiTargetLangLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customPromptDraft,
                        onValueChange = { customPromptDraft = it },
                        label = { Text(strings.aiCustomPromptLabel) },
                        placeholder = { Text(strings.aiCustomPromptHint) },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val canTest = !isBusy && (
                        if (selectedProvider == AiProvider.CUSTOM) customBaseUrlDraft.isNotBlank() && modelDraft.isNotBlank()
                        else apiKeyDraft.isNotBlank()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onUpdateSettings {
                                    it.withAiProviderConfig(
                                        provider = selectedProvider,
                                        apiKey = apiKeyDraft,
                                        model = modelDraft,
                                        customBaseUrl = customBaseUrlDraft,
                                        temperature = temperatureDraft
                                    ).copy(
                                        aiChunkSize = chunkSizeDraft.coerceIn(10, 60),
                                        aiPacingSeconds = pacingDraft.coerceIn(2, 30),
                                        aiTargetLanguage = targetLangDraft.trim().ifEmpty { "English" },
                                        aiCustomPrompt = customPromptDraft.trim()
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.saveAiSettings)
                        }
                        OutlinedButton(
                            onClick = {
                                onUpdateSettings {
                                    it.withAiProviderConfig(
                                        provider = selectedProvider,
                                        apiKey = apiKeyDraft,
                                        model = modelDraft,
                                        customBaseUrl = customBaseUrlDraft,
                                        temperature = temperatureDraft
                                    ).copy(
                                        aiChunkSize = chunkSizeDraft.coerceIn(10, 60),
                                        aiPacingSeconds = pacingDraft.coerceIn(2, 30),
                                        aiTargetLanguage = targetLangDraft.trim().ifEmpty { "English" },
                                        aiCustomPrompt = customPromptDraft.trim()
                                    )
                                }
                                onTestAiConnection()
                            },
                            enabled = canTest
                        ) {
                            Text(strings.testAiConnection)
                        }
                    }
                }
            }
                    }
                    "theme" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.themeSectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(activeTheme.name, style = MaterialTheme.typography.bodyMedium)
                        FilledTonalButton(onClick = { showThemePicker = true }) {
                            Text(strings.selectThemeLabel)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = if (isEnUi) "Background" else "Arka Plan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "solid" to if (isEnUi) "Solid" else "Düz Renk",
                            "ambient" to "Ambient",
                            "photo" to if (isEnUi) "Photo" else "Fotoğraf"
                        ).forEach { (modeId, modeLabel) ->
                            val selected = settings.bgMode == modeId
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(bgMode = modeId) } },
                                colors = subliteFilterChipColors(),
                                border = subliteFilterChipBorder(selected),
                                label = { Text(modeLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    if (settings.bgMode == "solid") {
                        val solidPreview = parseHexColorOrNull(settings.bgSolidColorHex) ?: activeTheme.background
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(solidPreview)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .clickable {
                                        activeColorPicker = Triple(
                                            if (isEnUi) "Background Color" else "Arka Plan Rengi",
                                            settings.bgSolidColorHex.ifBlank { "" }
                                        ) { hex -> onUpdateSettings { it.copy(bgSolidColorHex = hex) } }
                                    }
                            )
                            Text(
                                text = if (isEnUi) "Tap circle to pick color" else "Renk seçmek için daireye dokun",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            if (settings.bgSolidColorHex.isNotBlank()) {
                                TextButton(onClick = { onUpdateSettings { it.copy(bgSolidColorHex = "") } }) {
                                    Text(if (isEnUi) "Reset" else "Sıfırla")
                                }
                            }
                        }
                    }
                    if (settings.bgMode == "ambient") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isEnUi) "Slow drifting animation" else "Yavaş akan ambient animasyon",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Switch(
                                checked = settings.bgAmbientAnimated,
                                onCheckedChange = { enabled -> onUpdateSettings { it.copy(bgAmbientAnimated = enabled) } }
                            )
                        }
                        if (settings.bgAmbientAnimated) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isEnUi) "Speed" else "Hız",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf(
                                    "slow" to if (isEnUi) "Slow" else "Yavaş",
                                    "normal" to if (isEnUi) "Normal" else "Orta",
                                    "fast" to if (isEnUi) "Fast" else "Hızlı"
                                ).forEach { (speedId, speedLabel) ->
                                    val selected = settings.bgAmbientSpeed == speedId
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onUpdateSettings { it.copy(bgAmbientSpeed = speedId) } },
                                        colors = subliteFilterChipColors(),
                                        border = subliteFilterChipBorder(selected),
                                        label = { Text(speedLabel, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                    if (settings.bgMode == "photo") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { pickBgPhotoLauncher.launch(arrayOf("image/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isEnUi) "Choose Photo" else "Fotoğraf Seç", style = MaterialTheme.typography.labelSmall)
                            }
                            if (settings.bgPhotoUri.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onUpdateSettings { it.copy(bgPhotoUri = "", bgMode = "solid") } }
                                ) {
                                    Text(if (isEnUi) "Clear" else "Kaldır", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (settings.bgMode != "solid") {
                        Text(
                            text = "${if (isEnUi) "Background dim" else "Arka plan karartma"}: ${(settings.bgDimAlpha * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Slider(
                            value = settings.bgDimAlpha,
                            onValueChange = { v -> onUpdateSettings { it.copy(bgDimAlpha = v.coerceIn(0f, 0.85f)) } },
                            valueRange = 0f..0.85f
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.cardBorderWidthLabel}: ${String.format(java.util.Locale.US, "%.1f", settings.cardBorderWidthDp)} dp",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "${(settings.cardBorderAlpha * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Slider(
                            value = settings.cardBorderWidthDp,
                            onValueChange = { v ->
                                onUpdateSettings { it.copy(cardBorderWidthDp = v.coerceIn(0f, 4f)) }
                            },
                            valueRange = 0f..4f,
                            modifier = Modifier.weight(1f)
                        )
                        Slider(
                            value = settings.cardBorderAlpha,
                            onValueChange = { v ->
                                onUpdateSettings { it.copy(cardBorderAlpha = v.coerceIn(0.05f, 1f)) }
                            },
                            valueRange = 0.05f..1f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val borderPreview = parseHexColorOrNull(borderHexDraft) ?: MaterialTheme.colorScheme.outline
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(borderPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    activeColorPicker = Triple(
                                        strings.cardBorderColorLabel,
                                        borderHexDraft
                                    ) { hex ->
                                        borderHexDraft = hex
                                        onUpdateSettings { it.copy(cardBorderColorHex = hex) }
                                    }
                                }
                        )
                        OutlinedTextField(
                            value = borderHexDraft,
                            onValueChange = { borderHexDraft = it },
                            label = { Text(strings.cardBorderColorLabel) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onUpdateSettings { it.copy(cardBorderColorHex = borderHexDraft.trim()) }
                            }
                        ) { Text(strings.apply) }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = strings.cardStyleTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = strings.cardStyleDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val styleOptions = listOf(
                        CardStyleTheme.SOFT_ROUNDED to strings.cardStyleSoftRounded,
                        CardStyleTheme.SQUARE to strings.cardStyleSquare,
                        CardStyleTheme.WAVY to strings.cardStyleWavy,
                        CardStyleTheme.LIQUID_GLASS to strings.cardStyleLiquidGlass
                    )
                    val activeStyle = settings.activeCardStyle()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        styleOptions.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { (styleOption, label) ->
                                    val isSelected = activeStyle == styleOption
                                    val previewShape = shapeForCardStyle(styleOption, compact = true)
                                    val bg = when {
                                        styleOption == CardStyleTheme.LIQUID_GLASS && isSelected ->
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                                        styleOption == CardStyleTheme.LIQUID_GLASS ->
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                                        isSelected ->
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                        else ->
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(previewShape)
                                            .background(bg)
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                                shape = previewShape
                                            )
                                            .clickable {
                                                onUpdateSettings { it.copy(cardStyleId = styleOption.id) }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (settings.activeCardStyle() == CardStyleTheme.LIQUID_GLASS) {
                        SettingsLiquidGlassSection(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.reducedMotionTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.reducedMotionDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.reducedMotion,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(reducedMotion = enabled) }
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.timelineToggleTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.timelineToggleDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.showTimelineInPreview,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(showTimelineInPreview = enabled) }
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    // Custom colors for Active Tab Indicator, Timeline Blocks, and Playhead
                    val tabIndPreview = parseHexColorOrNull(tabIndicatorHexDraft)
                        ?: com.sublite.app.ui.theme.computeTabIndicatorColor(activeTheme.primary, activeTheme.secondary, activeTheme.isDark)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(tabIndPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable {
                                    activeColorPicker = Triple(
                                        strings.tabIndicatorColorLabel,
                                        tabIndicatorHexDraft
                                    ) { hex ->
                                        tabIndicatorHexDraft = hex
                                        onUpdateSettings { it.copy(tabIndicatorColorHex = hex) }
                                    }
                                }
                        )
                        OutlinedTextField(
                            value = tabIndicatorHexDraft,
                            onValueChange = { tabIndicatorHexDraft = it },
                            label = { Text(strings.tabIndicatorColorLabel) },
                            placeholder = { Text(strings.colorHexPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onUpdateSettings { it.copy(tabIndicatorColorHex = tabIndicatorHexDraft.trim()) } }
                        ) { Text(strings.apply) }
                    }
                    Text(
                        text = "${if (isEnUi) "Tab indicator brightness" else "Sekme kutusu parlaklığı"}: ${(settings.tabIndicatorAlpha * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = settings.tabIndicatorAlpha,
                        onValueChange = { v -> onUpdateSettings { it.copy(tabIndicatorAlpha = v.coerceIn(0.05f, 0.75f)) } },
                        valueRange = 0.05f..0.75f
                    )
                    val tlBlockPreview = parseHexColorOrNull(timelineBlockHexDraft) ?: activeTheme.primary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(tlBlockPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        OutlinedTextField(
                            value = timelineBlockHexDraft,
                            onValueChange = { timelineBlockHexDraft = it },
                            label = { Text(strings.timelineBlockColorLabel) },
                            placeholder = { Text(strings.colorHexPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onUpdateSettings { it.copy(timelineBlockColorHex = timelineBlockHexDraft.trim()) } }
                        ) { Text(strings.apply) }
                    }
                    val tlHeadPreview = parseHexColorOrNull(timelinePlayheadHexDraft) ?: tabIndPreview
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(tlHeadPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        OutlinedTextField(
                            value = timelinePlayheadHexDraft,
                            onValueChange = { timelinePlayheadHexDraft = it },
                            label = { Text(strings.timelinePlayheadColorLabel) },
                            placeholder = { Text(strings.colorHexPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { onUpdateSettings { it.copy(timelinePlayheadColorHex = timelinePlayheadHexDraft.trim()) } }
                        ) { Text(strings.apply) }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    // Global UI Font Scale
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.uiFontScaleLabel}: ${(settings.uiFontScale * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        if (kotlin.math.abs(settings.uiFontScale - 1.0f) > 0.01f) {
                            TextButton(
                                onClick = { onUpdateSettings { it.copy(uiFontScale = 1.0f) } },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(24.dp)
                            ) { Text(strings.reset, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                    Slider(
                        value = settings.uiFontScale.coerceIn(0.85f, 1.25f),
                        onValueChange = { v ->
                            val snapped = ((v * 20f).toInt() / 20f).coerceIn(0.85f, 1.25f)
                            onUpdateSettings { it.copy(uiFontScale = snapped) }
                        },
                        valueRange = 0.85f..1.25f
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    // Accent / Primary Color Override
                    val accentPreview = parseHexColorOrNull(accentHexDraft) ?: activeTheme.primary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accentPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        OutlinedTextField(
                            value = accentHexDraft,
                            onValueChange = { accentHexDraft = it },
                            label = { Text(strings.accentColorLabel) },
                            placeholder = { Text(strings.colorHexPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onUpdateSettings { it.copy(accentColorHex = accentHexDraft.trim()) }
                            }
                        ) { Text(strings.apply) }
                    }

                    // Subtitle List Text Color Override
                    val subPreview = parseHexColorOrNull(subtitleColorHexDraft) ?: MaterialTheme.colorScheme.onSurface
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(subPreview)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        OutlinedTextField(
                            value = subtitleColorHexDraft,
                            onValueChange = { subtitleColorHexDraft = it },
                            label = { Text(strings.subtitleTextColorLabel) },
                            placeholder = { Text(strings.colorHexPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                onUpdateSettings { it.copy(subtitleTextColorHex = subtitleColorHexDraft.trim()) }
                            }
                        ) { Text(strings.apply) }
                    }

                    Text(
                        text = "${strings.subtitleTextContrastLabel}: ${(settings.subtitleTextContrast * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = settings.subtitleTextContrast.coerceIn(0.45f, 1.4f),
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(subtitleTextContrast = v.coerceIn(0.45f, 1.4f)) }
                        },
                        valueRange = 0.45f..1.4f
                    )

                }
            }
                    }
                    "styles" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Style, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.assStylesTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.assStylesDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showAssStyles = true }) {
                        Text("${strings.openAssStyles} (${assStyles.size})")
                    }
                }
            }
                    }
                    "glossary" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Book, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.glossaryTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.glossaryDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { showGlossary = true }) {
                        Text(strings.openGlossary)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.originalTextAboveLabel, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.originalTextAboveDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.originalTextAbove,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(originalTextAbove = enabled) }
                            }
                        )
                    }
                }
            }
                    }
                    "custom" -> {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.customizationSectionTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = strings.customizationSectionDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )



                    // Bottom Tab Order
                    OrderEditorSection(
                        title = strings.tabOrderTitle,
                        items = orderedTabIds.map { id ->
                            val label = when (id) {
                                "0" -> strings.tabPreview
                                "1" -> strings.tabSubtitles
                                "2" -> strings.tabCompare
                                "3" -> strings.tabProjects
                                else -> strings.tabSettings
                            }
                            id to label
                        },
                        moveUpLabel = strings.moveUp,
                        moveDownLabel = strings.moveDown,
                        resetLabel = strings.resetOrder,
                        onReorder = { newList -> onUpdateSettings { it.copy(tabOrder = newList.joinToString(",")) } },
                        onReset = { onUpdateSettings { it.copy(tabOrder = defaultTabOrder.joinToString(",")) } }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    // Settings Card Order (About pinned at bottom)
                    OrderEditorSection(
                        title = strings.settingsOrderTitle,
                        items = orderedSettingsKeys.map { key ->
                            val label = when (key) {
                                "language" -> strings.settingsCardLanguage
                                "export" -> strings.settingsCardExport
                                "cps" -> strings.settingsCardCps
                                "ai" -> strings.settingsCardAi
                                "theme" -> strings.settingsCardTheme
                                "styles" -> strings.settingsCardStyles
                                "glossary" -> strings.settingsCardGlossary
                                "experimental" -> strings.experimentalCategoryTitle
                                else -> strings.settingsCardCustom
                            }
                            key to label
                        },
                        moveUpLabel = strings.moveUp,
                        moveDownLabel = strings.moveDown,
                        resetLabel = strings.resetOrder,
                        onReorder = { newList -> onUpdateSettings { it.copy(settingsOrder = newList.joinToString(",")) } },
                        onReset = { onUpdateSettings { it.copy(settingsOrder = defaultSettingsOrder.joinToString(",")) } }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    // AI Provider Order
                    OrderEditorSection(
                        title = strings.aiProviderOrderTitle,
                        items = orderedProviderIds.map { id ->
                            id to AiProvider.fromId(id).displayName
                        },
                        moveUpLabel = strings.moveUp,
                        moveDownLabel = strings.moveDown,
                        resetLabel = strings.resetOrder,
                        onReorder = { newList -> onUpdateSettings { it.copy(aiProviderOrder = newList.joinToString(",")) } },
                        onReset = { onUpdateSettings { it.copy(aiProviderOrder = defaultProviderOrder.joinToString(",")) } }
                    )
                    }
                    }
                    }

                    "experimental" -> {
                        Text(
                            text = strings.experimentalCategorySubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.assLightweightPreviewTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = strings.assLightweightPreviewSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.lightweightAssPreview,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(lightweightAssPreview = checked) }
                                }
                            )
                        }
                        val isEnExpCfg = settings.languageCode == "en"
                        if (settings.lightweightAssPreview) {
                            Text(
                                text = "${if (isEnExpCfg) "Max simultaneous ASS layers" else "Maks. eşzamanlı ASS katmanı"}: ${settings.maxAssPreviewLayers}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = settings.maxAssPreviewLayers.toFloat(),
                                onValueChange = { v ->
                                    onUpdateSettings { it.copy(maxAssPreviewLayers = v.toInt().coerceIn(8, 120)) }
                                },
                                valueRange = 8f..120f
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEnExpCfg) "Show Export Tool in Projects" else "Export Aracını Göster (Projeler)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isEnExpCfg) "Shows or hides the FFmpeg script generator in Projects tab" else "Projeler sekmesindeki FFmpeg export aracını açar/kapatır",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.showExportSection,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(showExportSection = checked) }
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEnExpCfg) "Prevent Duplicate Subtitles" else "Kopya Altyazıları Engelle",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isEnExpCfg) "Avoids adding the same subtitle repeatedly to projects or folders" else "Aynı altyazının projelere veya klasörlere art arda eklenmesini engeller",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.preventDuplicateSubtitles,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(preventDuplicateSubtitles = checked) }
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isEnExpCfg) "Extracted Subtitle Folder" else "Ayıklanan Altyazı Klasörü",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (settings.defaultExtractFolderName.isNotBlank()) {
                                    "${if (isEnExpCfg) "Selected" else "Seçili"}: ${settings.defaultExtractFolderName}"
                                } else {
                                    if (isEnExpCfg) "Default: Same folder as the video" else "Varsayılan: Videonun bulunduğu klasör"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (settings.defaultExtractTreeUri.isNotBlank()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { extractFolderLauncher.launch(null) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isEnExpCfg) "Choose Folder" else "Klasör Seç")
                                }
                                if (settings.defaultExtractTreeUri.isNotBlank()) {
                                    OutlinedButton(onClick = { onSelectDefaultExtractFolder(null) }) {
                                        Text(if (isEnExpCfg) "Reset" else "Sıfırla")
                                    }
                                }
                            }
                        }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.mediaSessionRpcTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.mediaSessionRpcDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.mediaSessionRpcEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(mediaSessionRpcEnabled = enabled) }
                            }
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.videoSoftwareDecodeTitle, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = strings.videoSoftwareDecodeDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.videoSoftwareDecode,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(videoSoftwareDecode = enabled) }
                            }
                        )
                    }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        val isEnExp = settings.languageCode == "en"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.cardStyleWavy,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isEnExp) "Experimental wavy box border style & tuning" else "Deneysel dalgalı kutu stili ve ince ayarları",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.activeCardStyle() == CardStyleTheme.WAVY,
                                onCheckedChange = { enabled ->
                                    onUpdateSettings {
                                        it.copy(
                                            cardStyleId = if (enabled) CardStyleTheme.WAVY.id else CardStyleTheme.SOFT_ROUNDED.id
                                        )
                                    }
                                }
                            )
                        }
                        if (settings.activeCardStyle() == CardStyleTheme.WAVY) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${if (isEnExp) "Wave height" else "Dalga yüksekliği"}: ${String.format(java.util.Locale.US, "%.1f", settings.wavyAmplitudeDp)} dp",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = settings.wavyAmplitudeDp,
                                onValueChange = { v -> onUpdateSettings { it.copy(wavyAmplitudeDp = v.coerceIn(1f, 6f)) } },
                                valueRange = 1f..6f
                            )
                            Text(
                                text = "${if (isEnExp) "Wave spacing" else "Dalga sıklığı"}: ${String.format(java.util.Locale.US, "%.1f", settings.wavyFrequency)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Slider(
                                value = settings.wavyFrequency,
                                onValueChange = { v -> onUpdateSettings { it.copy(wavyFrequency = v.coerceIn(2f, 8f)) } },
                                valueRange = 2f..8f
                            )
                        }
                    }
                }
                }
            }
        }

        }

        // About & GitHub Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(strings.aboutSectionTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Orisub — ${strings.versionLabel} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/swlxzy/Sublite"))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.githubRepoLabel, style = MaterialTheme.typography.labelSmall)
                        }
                        FilledTonalButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/swlxzy/Sublite/releases"))
                                context.startActivity(intent)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.checkUpdatesLabel, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Open-Source Libraries & Credits Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                border = subliteCardBorder()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (settings.languageCode == "en") "Open-Source Libraries" else "Kullanılan Kaynaklar & Paketler",
                        style = MaterialTheme.typography.titleMedium
                    )
                    val libs = listOf(
                        Triple("LibVLC (3.6.0)", "LGPL-2.1+ • Video & ses motoru", "https://github.com/videolan/vlc-android"),
                        Triple("Vitro (0.1.0)", "Apache-2.0 • iOS 26 AGSL Liquid Glass", "https://github.com/itshedimisawi/vitro"),
                        Triple("Jetpack Compose & Material 3 (BOM 2026.08.00)", "Apache-2.0 • Arayüz bileşenleri", "https://developer.android.com/compose"),
                        Triple("AndroidX Core / Lifecycle / Activity", "Apache-2.0 • Temel Android araçları", "https://github.com/androidx/androidx"),
                        Triple("Kotlin (2.3.0)", "Apache-2.0 • Dil ve derleyici", "https://github.com/JetBrains/kotlin")
                    )
                    libs.forEach { (name, desc, url) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.OpenInNew,
                                contentDescription = name,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showChunkInfo) {
        AlertDialog(
            onDismissRequest = { showChunkInfo = false },
            title = { Text(strings.aiChunkInfoTitle, style = MaterialTheme.typography.titleMedium) },
            text = { Text(strings.aiChunkInfoBody, style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { showChunkInfo = false }) {
                    Text(strings.ok)
                }
            }
        )
    }
    if (showImportGeneralDialog) {
        AlertDialog(
            onDismissRequest = { showImportGeneralDialog = false },
            shape = RoundedCornerShape(18.dp),
            title = { Text(if (isEnUi) "Import General Settings JSON" else "Genel Ayarları İçe Aktar") },
            text = {
                OutlinedTextField(
                    value = importGeneralJsonText,
                    onValueChange = { importGeneralJsonText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 260.dp),
                    placeholder = { Text("{ \"type\": \"sublite_general_settings\", ... }") },
                    singleLine = false
                )
            },
            confirmButton = {
                Button(onClick = {
                    applyGeneralSettingsJson(settings, importGeneralJsonText)
                        .onSuccess { updated ->
                            onUpdateSettings { updated }
                            showImportGeneralDialog = false
                            Toast.makeText(
                                context,
                                if (isEnUi) "Settings imported" else "Ayarlar içe aktarıldı",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .onFailure {
                            Toast.makeText(
                                context,
                                if (isEnUi) "Invalid JSON" else "Geçersiz JSON",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }) { Text(strings.apply) }
            },
            dismissButton = {
                TextButton(onClick = { showImportGeneralDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    activeColorPicker?.let { (pickerTitle, initialHex, onPicked) ->
        ColorPickerDialog(
            title = pickerTitle,
            initialHex = initialHex,
            fallbackColor = activeTheme.primary,
            onConfirm = { hex ->
                onPicked(hex)
                activeColorPicker = null
            },
            onDismiss = { activeColorPicker = null }
        )
    }

    if (showThemePicker) {
        ThemePickerDialog(
            selectedThemeId = settings.themeId,
            customThemesJson = settings.customThemesJson,
            currentSettings = settings,
            onSelectTheme = { id -> onUpdateSettings { it.copy(themeId = id) } },
            onSaveCustomAndSelect = { json, id ->
                onUpdateSettings { it.copy(customThemesJson = json, themeId = id) }
            },
            onApplyProfileJson = { cfg ->
                onUpdateSettings { s ->
                    s.copy(
                        cardStyleId = cfg.optString("cardStyleId", s.cardStyleId),
                        cardBorderWidthDp = cfg.optDouble("cardBorderWidthDp", s.cardBorderWidthDp.toDouble()).toFloat().coerceIn(0f, 4f),
                        cardBorderColorHex = cfg.optString("cardBorderColorHex", s.cardBorderColorHex),
                        accentColorHex = cfg.optString("accentColorHex", s.accentColorHex),
                        subtitleTextColorHex = cfg.optString("subtitleTextColorHex", s.subtitleTextColorHex),
                        subtitleTextContrast = cfg.optDouble("subtitleTextContrast", s.subtitleTextContrast.toDouble()).toFloat().coerceIn(0.45f, 1.4f),
                        tabIndicatorColorHex = cfg.optString("tabIndicatorColorHex", s.tabIndicatorColorHex),
                        cardBorderAlpha = cfg.optDouble("cardBorderAlpha", s.cardBorderAlpha.toDouble()).toFloat().coerceIn(0.05f, 1f),
                        tabIndicatorAlpha = cfg.optDouble("tabIndicatorAlpha", s.tabIndicatorAlpha.toDouble()).toFloat().coerceIn(0.05f, 0.75f),
                        wavyAmplitudeDp = cfg.optDouble("wavyAmplitudeDp", s.wavyAmplitudeDp.toDouble()).toFloat().coerceIn(1f, 6f),
                        wavyFrequency = cfg.optDouble("wavyFrequency", s.wavyFrequency.toDouble()).toFloat().coerceIn(2f, 8f),
                        pinnedSettingsKeys = cfg.optString("pinnedSettingsKeys", s.pinnedSettingsKeys),
                        glassEnabledTabs = cfg.optString("glassEnabledTabs", s.glassEnabledTabs),
                        timelineBlockColorHex = cfg.optString("timelineBlockColorHex", s.timelineBlockColorHex),
                        timelinePlayheadColorHex = cfg.optString("timelinePlayheadColorHex", s.timelinePlayheadColorHex),
                        uiFontScale = cfg.optDouble("uiFontScale", s.uiFontScale.toDouble()).toFloat().coerceIn(0.85f, 1.25f),
                        reducedMotion = cfg.optBoolean("reducedMotion", s.reducedMotion),
                        showTimelineInPreview = cfg.optBoolean("showTimelineInPreview", s.showTimelineInPreview),
                        tabOrder = cfg.optString("tabOrder", s.tabOrder),
                        settingsOrder = cfg.optString("settingsOrder", s.settingsOrder),
                        aiProviderOrder = cfg.optString("aiProviderOrder", s.aiProviderOrder)
                    )
                }
            },
            onDismiss = { showThemePicker = false }
        )
    }

    if (showGlossary) {
        GlossaryDialog(
            initialText = glossary,
            onSave = onSaveGlossary,
            onDismiss = { showGlossary = false }
        )
    }

    if (showAssStyles) {
        AssStylesDialog(
            styles = assStyles,
            onUpdateStyle = onUpdateAssStyle,
            onDismiss = { showAssStyles = false }
        )
    }

    if (showLanguageSheet) {
        MiuiXOptionSheet(
            title = strings.languageSectionTitle,
            options = AppLanguage.entries.map { MiuiXOption(it.code, it.nativeName) },
            selectedValue = AppLanguage.fromCode(settings.languageCode).code,
            onSelect = { code -> onUpdateSettings { it.copy(languageCode = code) } },
            onDismiss = { showLanguageSheet = false },
            closeLabel = strings.close
        )
    }

    if (showProviderSheet) {
        MiuiXOptionSheet(
            title = strings.aiProviderLabel,
            options = orderedProviderIds.map { AiProvider.fromId(it) }.map { MiuiXOption(it, it.displayName, it.defaultModel.ifBlank { null }) },
            selectedValue = selectedProvider,
            onSelect = { prov ->
                selectedProvider = prov
                onUpdateSettings { it.copy(aiProviderId = prov.id) }
            },
            onDismiss = { showProviderSheet = false },
            closeLabel = strings.close
        )
    }
}

