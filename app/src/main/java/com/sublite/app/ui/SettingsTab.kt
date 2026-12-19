package com.sublite.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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

    var apiKeyDraft by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var modelDraft by remember(settings.geminiModel) { mutableStateOf(settings.geminiModel) }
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
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text(strings.geminiApiKeyLabel) },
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
                        label = { Text(strings.geminiModelLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onUpdateSettings {
                                    it.copy(
                                        geminiApiKey = apiKeyDraft.trim(),
                                        geminiModel = modelDraft.trim().ifEmpty { "gemini-3.5-flash-lite" },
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
                                    it.copy(
                                        geminiApiKey = apiKeyDraft.trim(),
                                        geminiModel = modelDraft.trim().ifEmpty { "gemini-3.5-flash-lite" },
                                        aiTargetLanguage = targetLangDraft.trim().ifEmpty { "Turkish" },
                                        aiCustomPrompt = customPromptDraft.trim()
                                    )
                                }
                                onTestAiConnection()
                            },
                            enabled = !isBusy && apiKeyDraft.isNotBlank()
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
