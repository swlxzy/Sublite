package com.sublite.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.platform.LocalContext
import com.sublite.app.ui.theme.colorToHex
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.AppSettings
import com.sublite.app.model.AssStyle
import com.sublite.app.ui.theme.BuiltInThemes
import com.sublite.app.ui.theme.SAMPLE_CUSTOM_THEME_JSON
import com.sublite.app.ui.theme.SubliteThemeDef
import com.sublite.app.ui.theme.loadCustomThemesFromJson
import com.sublite.app.ui.theme.parseCustomThemeJson
import com.sublite.app.ui.theme.saveCustomThemesToJson

@Composable
fun ThemePickerDialog(
    selectedThemeId: String,
    customThemesJson: String,
    currentSettings: AppSettings? = null,
    onSelectTheme: (String) -> Unit,
    onSaveCustomAndSelect: (String, String) -> Unit,
    onApplyProfileJson: ((org.json.JSONObject) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val customThemes = remember(customThemesJson) { loadCustomThemesFromJson(customThemesJson) }
    val allThemes = remember(customThemes) { (BuiltInThemes + customThemes).distinctBy { it.id } }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingTheme by remember { mutableStateOf<SubliteThemeDef?>(null) }

    fun themeToPrettyJson(t: SubliteThemeDef): String = org.json.JSONObject().apply {
        put("id", t.id)
        put("name", t.name)
        put("isDark", t.isDark)
        put("primary", colorToHex(t.primary))
        put("onPrimary", colorToHex(t.onPrimary))
        put("secondary", colorToHex(t.secondary))
        put("background", colorToHex(t.background))
        put("surface", colorToHex(t.surface))
        put("surfaceVariant", colorToHex(t.surfaceVariant))
        put("onBackground", colorToHex(t.onBackground))
        put("onSurface", colorToHex(t.onSurface))
        put("onSurfaceVariant", colorToHex(t.onSurfaceVariant))
        put("border", colorToHex(t.defaultBorderColor))
        if (currentSettings != null) {
            put("appConfig", org.json.JSONObject().apply {
                put("cardStyleId", currentSettings.cardStyleId)
                put("cardBorderWidthDp", currentSettings.cardBorderWidthDp.toDouble())
                put("cardBorderColorHex", currentSettings.cardBorderColorHex)
                put("accentColorHex", currentSettings.accentColorHex)
                put("subtitleTextColorHex", currentSettings.subtitleTextColorHex)
                put("subtitleTextContrast", currentSettings.subtitleTextContrast.toDouble())
                put("tabIndicatorColorHex", currentSettings.tabIndicatorColorHex)
                put("timelineBlockColorHex", currentSettings.timelineBlockColorHex)
                put("timelinePlayheadColorHex", currentSettings.timelinePlayheadColorHex)
                put("uiFontScale", currentSettings.uiFontScale.toDouble())
                put("reducedMotion", currentSettings.reducedMotion)
                put("showTimelineInPreview", currentSettings.showTimelineInPreview)
                put("tabOrder", currentSettings.tabOrder)
                put("settingsOrder", currentSettings.settingsOrder)
                put("aiProviderOrder", currentSettings.aiProviderOrder)
                put("cardBorderAlpha", currentSettings.cardBorderAlpha.toDouble())
                put("tabIndicatorAlpha", currentSettings.tabIndicatorAlpha.toDouble())
                put("wavyAmplitudeDp", currentSettings.wavyAmplitudeDp.toDouble())
                put("wavyFrequency", currentSettings.wavyFrequency.toDouble())
                put("pinnedSettingsKeys", currentSettings.pinnedSettingsKeys)
                put("glassVariant", currentSettings.glassVariant)
                put("glassTintAlpha", currentSettings.glassTintAlpha.toDouble())
                put("glassInteractive", currentSettings.glassInteractive)
                put("glassCustomParams", currentSettings.glassCustomParams)
                put("glassBlurDp", currentSettings.glassBlurDp.toDouble())
                put("glassRefractionHeightDp", currentSettings.glassRefractionHeightDp.toDouble())
                put("glassRefractionAmountDp", currentSettings.glassRefractionAmountDp.toDouble())
                put("glassDispersion", currentSettings.glassDispersion.toDouble())
                put("glassDimming", currentSettings.glassDimming.toDouble())
                put("glassMagnification", currentSettings.glassMagnification.toDouble())
                put("glassSaturation", currentSettings.glassSaturation.toDouble())
                put("glassBrightness", currentSettings.glassBrightness.toDouble())
                put("glassLightAngle", currentSettings.glassLightAngle.toDouble())
                put("glassHighlightIntensity", currentSettings.glassHighlightIntensity.toDouble())
                put("glassShadowRadiusDp", currentSettings.glassShadowRadiusDp.toDouble())
                put("glassShadowOffsetDp", currentSettings.glassShadowOffsetDp.toDouble())
                put("glassShadowOpacity", currentSettings.glassShadowOpacity.toDouble())
                put("glassEnabledTabs", currentSettings.glassEnabledTabs)
            })
        }
    }.toString(2)

    MiuiXModalSheet(
        title = strings.selectThemeLabel,
        onDismiss = onDismiss,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addCustomTheme)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(strings.close) }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(allThemes, key = { it.id }) { theme ->
                val isSelected = theme.id == selectedThemeId
                MiuiXPickerRow(
                    title = theme.name,
                    selected = isSelected,
                    onClick = {
                        onSelectTheme(theme.id)
                        onDismiss()
                    },
                    leading = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(theme.background)
                                    .border(1.dp, theme.defaultBorderColor, CircleShape)
                            )
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(theme.surface)
                                    .border(1.dp, theme.defaultBorderColor, CircleShape)
                            )
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(theme.primary)
                            )
                        }
                    },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val json = themeToPrettyJson(theme)
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("SubLite Theme", json))
                                    Toast.makeText(context, strings.themeCopiedToast, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = strings.copyLines,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (theme.isCustom) {
                                IconButton(
                                    onClick = { editingTheme = theme },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = strings.editLine,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val updated = customThemes.filterNot { it.id == theme.id }
                                        val nextSelected = if (selectedThemeId == theme.id) {
                                            BuiltInThemes.first().id
                                        } else {
                                            selectedThemeId
                                        }
                                        onSaveCustomAndSelect(saveCustomThemesToJson(updated), nextSelected)
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = strings.delete,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    }

    if (showAddDialog || editingTheme != null) {
        val currentEdit = editingTheme
        AddCustomThemeDialog(
            titleText = if (currentEdit != null) strings.editThemeTitle else strings.addCustomTheme,
            initialJson = if (currentEdit != null) themeToPrettyJson(currentEdit) else SAMPLE_CUSTOM_THEME_JSON,
            onSaveTheme = { newTheme, appConfig ->
                val finalTheme = if (currentEdit != null) {
                    newTheme.copy(id = currentEdit.id, isCustom = true)
                } else {
                    val existingIds = (BuiltInThemes + customThemes).map { it.id }.toSet()
                    val uniqueId = if (newTheme.id in existingIds) {
                        "${newTheme.id}_${System.currentTimeMillis() % 100000}"
                    } else {
                        newTheme.id
                    }
                    newTheme.copy(id = uniqueId, isCustom = true)
                }
                val updated = (customThemes.filterNot { it.id == finalTheme.id } + finalTheme).distinctBy { it.id }
                val json = runCatching { saveCustomThemesToJson(updated) }.getOrDefault(customThemesJson)
                onSaveCustomAndSelect(json, finalTheme.id)
                if (appConfig != null && onApplyProfileJson != null) {
                    onApplyProfileJson(appConfig)
                }
                showAddDialog = false
                editingTheme = null
                onDismiss()
            },
            onDismiss = {
                showAddDialog = false
                editingTheme = null
            }
        )
    }
}

@Composable
private fun AddCustomThemeDialog(
    titleText: String,
    initialJson: String = SAMPLE_CUSTOM_THEME_JSON,
    onSaveTheme: (SubliteThemeDef, org.json.JSONObject?) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var jsonText by remember(initialJson) { mutableStateOf(initialJson) }
    var errorMsg by remember(initialJson) { mutableStateOf<String?>(null) }
    val previewTheme = remember(jsonText) { parseCustomThemeJson(jsonText).getOrNull() }
    val hasAppConfig = remember(jsonText) {
        runCatching { org.json.JSONObject(jsonText).optJSONObject("appConfig") != null }.getOrDefault(false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (previewTheme != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(previewTheme.background)
                            .border(1.dp, previewTheme.defaultBorderColor, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(16.dp).clip(CircleShape).background(previewTheme.primary))
                        Box(Modifier.size(16.dp).clip(CircleShape).background(previewTheme.secondary))
                        Box(Modifier.size(16.dp).clip(CircleShape).background(previewTheme.surface).border(1.dp, previewTheme.defaultBorderColor, CircleShape))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = previewTheme.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = previewTheme.onBackground
                            )
                            if (hasAppConfig) {
                                Text(
                                    text = "Tam profil ayarları dahil",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewTheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = jsonText,
                    onValueChange = { jsonText = it; errorMsg = null },
                    label = { Text(strings.customThemeJsonLabel) },
                    minLines = 7,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodySmall
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    parseCustomThemeJson(jsonText).fold(
                        onSuccess = { val cfg = runCatching { org.json.JSONObject(jsonText).optJSONObject("appConfig") }.getOrNull()
                    onSaveTheme(it, cfg) },
                        onFailure = { e -> errorMsg = e.localizedMessage ?: "Invalid JSON" }
                    )
                }
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun AssStylesDialog(
    styles: Map<String, AssStyle>,
    onUpdateStyle: (AssStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val styleList = remember(styles) { styles.values.toList() }
    var editingStyle by remember { mutableStateOf<AssStyle?>(null) }
    var showCreateStyleDialog by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.assStylesTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (styleList.isEmpty()) {
                    Text(
                        text = strings.noAssStyles,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(styleList, key = { it.name }) { style ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                    .clickable { editingStyle = style }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(style.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${style.fontName} · ${style.fontSize.toInt()}pt · Out ${style.outline} · Shd ${style.shadow} · Align ${style.alignment} · MV ${style.marginV}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showCreateStyleDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addNewStyle)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )

    if (showCreateStyleDialog) {
        var newName by remember { mutableStateOf("") }
        var dupError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreateStyleDialog = false },
            title = { Text(strings.addNewStyle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = {
                            newName = it
                            dupError = false
                        },
                        label = { Text(strings.newStyleNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (dupError) {
                        Text(
                            text = strings.newStyleNameExists,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newName.trim().replace(",", "_")
                        if (clean.isEmpty()) return@Button
                        if (styles.keys.any { it.equals(clean, ignoreCase = true) }) {
                            dupError = true
                            return@Button
                        }
                        val created = AssStyle(name = clean)
                        onUpdateStyle(created)
                        showCreateStyleDialog = false
                        editingStyle = created
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateStyleDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    val active = editingStyle
    if (active != null) {
        var fontName by remember(active.name) { mutableStateOf(active.fontName) }
        var fontSize by remember(active.name) { mutableStateOf(active.fontSize.toInt().toString()) }
        var outline by remember(active.name) { mutableStateOf(active.outline.toString()) }
        var shadow by remember(active.name) { mutableStateOf(active.shadow.toString()) }
        var marginV by remember(active.name) { mutableStateOf(active.marginV.toString()) }
        var alignment by remember(active.name) { mutableStateOf(active.alignment.toString()) }
        var bold by remember(active.name) { mutableStateOf(active.bold) }
        var italic by remember(active.name) { mutableStateOf(active.italic) }

        AlertDialog(
            onDismissRequest = { editingStyle = null },
            title = { Text(active.name) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = fontName, onValueChange = { fontName = it }, label = { Text("Fontname") }, singleLine = true)
                    OutlinedTextField(value = fontSize, onValueChange = { fontSize = it }, label = { Text("Fontsize") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = outline, onValueChange = { outline = it }, label = { Text("Outline") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = shadow, onValueChange = { shadow = it }, label = { Text("Shadow") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = marginV, onValueChange = { marginV = it }, label = { Text("MarginV") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = alignment, onValueChange = { alignment = it }, label = { Text("Align (1-9)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = bold, onClick = { bold = !bold }, label = { Text("Bold") })
                        FilterChip(selected = italic, onClick = { italic = !italic }, label = { Text("Italic") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateStyle(
                            active.copy(
                                fontName = fontName.trim().ifEmpty { active.fontName },
                                fontSize = fontSize.toFloatOrNull() ?: active.fontSize,
                                outline = outline.toFloatOrNull() ?: active.outline,
                                shadow = shadow.toFloatOrNull() ?: active.shadow,
                                marginV = marginV.toIntOrNull() ?: active.marginV,
                                alignment = (alignment.toIntOrNull() ?: active.alignment).coerceIn(1, 9),
                                bold = bold,
                                italic = italic
                            )
                        )
                        editingStyle = null
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { editingStyle = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun GlossaryDialog(
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var draft by remember(initialText) { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.glossaryTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.glossaryDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(strings.glossaryHint) },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(draft.trim())
                    onDismiss()
                }
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
