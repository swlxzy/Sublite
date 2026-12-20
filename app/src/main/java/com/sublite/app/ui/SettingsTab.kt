package com.sublite.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.ui.draw.clip
import java.util.Locale
import androidx.compose.foundation.lazy.LazyColumn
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
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.ui.theme.resolveSubliteTheme

@Composable
fun SettingsTab(
    settings: AppSettings,
    isBusy: Boolean,
    assStyles: Map<String, AssStyle> = emptyMap(),
    onUpdateAssStyle: (AssStyle) -> Unit = {},
    glossary: String = "",
    onSaveGlossary: (String) -> Unit = {},
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectDefaultExportFolder: (Uri?) -> Unit,
    onTestAiConnection: () -> Unit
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

    var selectedProvider by remember(settings.aiProviderId) { mutableStateOf(settings.activeAiProvider()) }
    var providerMenuExpanded by remember { mutableStateOf(false) }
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = strings.settingsHeader,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        // Language Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (lang in AppLanguage.entries) {
                            FilterChip(
                                selected = settings.languageCode.equals(lang.code, ignoreCase = true),
                                onClick = { onUpdateSettings { it.copy(languageCode = lang.code) } },
                                label = { Text(lang.nativeName) }
                            )
                        }
                    }
                }
            }
        }

        // Default Export Folder & Auto-Export Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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

        // CPS Thresholds Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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
                            value = settings.cpsWarningThreshold,
                            onValueChange = { v ->
                                val newWarn = v.coerceIn(5f, settings.cpsCriticalThreshold - 1f)
                                onUpdateSettings { it.copy(cpsWarningThreshold = newWarn) }
                            },
                            valueRange = 5f..40f
                        )
                        Text(
                            text = "${strings.cpsCriticalLabel}: ${settings.cpsCriticalThreshold.toInt()} CPS",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Slider(
                            value = settings.cpsCriticalThreshold,
                            onValueChange = { v ->
                                val newCrit = v.coerceIn(settings.cpsWarningThreshold + 1f, 60f)
                                onUpdateSettings { it.copy(cpsCriticalThreshold = newCrit) }
                            },
                            valueRange = 6f..60f
                        )
                    }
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

        // Optional AI Translation (Gemini) Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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
                    // MIUIX-style single provider picker row
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .clickable { providerMenuExpanded = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.aiProviderLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedProvider.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.UnfoldMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = providerMenuExpanded,
                            onDismissRequest = { providerMenuExpanded = false },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            for (prov in AiProvider.entries) {
                                val isSelected = prov == selectedProvider
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = prov.displayName,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        selectedProvider = prov
                                        providerMenuExpanded = false
                                        onUpdateSettings { it.copy(aiProviderId = prov.id) }
                                    }
                                )
                            }
                        }
                    }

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
                                        imageVector = Icons.Outlined.HelpOutline,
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
                                        aiTargetLanguage = targetLangDraft.trim().ifEmpty { "Turkish" },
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
                                        aiTargetLanguage = targetLangDraft.trim().ifEmpty { "Turkish" },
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

        // Theme & Appearance Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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
                    Text(
                        text = "${strings.cardBorderWidthLabel}: ${String.format(java.util.Locale.US, "%.1f", settings.cardBorderWidthDp)} dp",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = settings.cardBorderWidthDp,
                        onValueChange = { v ->
                            onUpdateSettings { it.copy(cardBorderWidthDp = v.coerceIn(0f, 4f)) }
                        },
                        valueRange = 0f..4f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                }
            }
        }

        // ASS Styles Section (kept out of SubtitleEditorTab to keep it clean)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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

        // Project Glossary & Editor Reference Position
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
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
                }
            }
        }

        // About & GitHub Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(strings.aboutSectionTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "SubLite — ${strings.versionLabel} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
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
    if (showThemePicker) {
        ThemePickerDialog(
            selectedThemeId = settings.themeId,
            customThemesJson = settings.customThemesJson,
            onSelectTheme = { id -> onUpdateSettings { it.copy(themeId = id) } },
            onSaveCustomAndSelect = { json, id ->
                onUpdateSettings { it.copy(customThemesJson = json, themeId = id) }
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
}
