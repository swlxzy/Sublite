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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sublite.app.i18n.LocalStrings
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
    onSelectTheme: (String) -> Unit,
    onSaveCustomAndSelect: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val customThemes = remember(customThemesJson) { loadCustomThemesFromJson(customThemesJson) }
    val allThemes = remember(customThemes) { (BuiltInThemes + customThemes).distinctBy { it.id } }
    var showAddDialog by remember { mutableStateOf(false) }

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
                    trailing = if (theme.isCustom) {
                        {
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
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    } else null
                )
            }
        }
    }

    if (showAddDialog) {
        AddCustomThemeDialog(
            onSaveTheme = { newTheme ->
                val updated = (customThemes.filterNot { it.id == newTheme.id } + newTheme).distinctBy { it.id }
                val json = runCatching { saveCustomThemesToJson(updated) }.getOrDefault(customThemesJson)
                onSaveCustomAndSelect(json, newTheme.id)
                showAddDialog = false
                onDismiss()
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun AddCustomThemeDialog(
    onSaveTheme: (SubliteThemeDef) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    var jsonText by remember { mutableStateOf(SAMPLE_CUSTOM_THEME_JSON) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addCustomTheme) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        onSuccess = { onSaveTheme(it) },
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
