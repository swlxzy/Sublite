package com.sublite.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import com.sublite.app.ui.theme.LocalCardBorder
import com.sublite.app.util.CreateDocumentArgs
import com.sublite.app.util.CreateDocumentWithInitialUri
import com.sublite.app.util.OpenDocumentArgs
import com.sublite.app.util.OpenDocumentWithInitialUri
import com.sublite.app.util.applyExportSuffix
import com.sublite.app.util.subtitleExportMimeType
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.AppSettings
import com.sublite.app.model.ProjectInfo
import com.sublite.app.model.SaveState
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.SubtitleFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ImportExportTab(
    projects: List<ProjectInfo>,
    currentProject: ProjectInfo?,
    metadata: SubtitleDocumentMetadata,
    cueCount: Int,
    saveState: SaveState,
    isBusy: Boolean,
    settings: AppSettings,
    onCreateProject: (String, SubtitleFormat) -> Unit,
    onSwitchProject: (ProjectInfo) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onImportUri: (android.net.Uri) -> Unit,
    onQuickExportDefaultFolder: () -> Unit,
    onExportUri: (android.net.Uri, SubtitleFormat) -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onImportBackupUri: (android.net.Uri) -> Unit,
    onAutoExportSuffixChange: (String) -> Unit = {}
) {
    val strings = LocalStrings.current
    val cardBorder = LocalCardBorder.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentWithInitialUri()
    ) { uri -> if (uri != null) onImportUri(uri) }

    val exportSrtLauncher = rememberLauncherForActivityResult(
        contract = CreateDocumentWithInitialUri()
    ) { uri -> if (uri != null) onExportUri(uri, SubtitleFormat.SRT) }

    val exportAssLauncher = rememberLauncherForActivityResult(
        contract = CreateDocumentWithInitialUri()
    ) { uri -> if (uri != null) onExportUri(uri, SubtitleFormat.ASS) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = CreateDocumentWithInitialUri()
    ) { uri -> if (uri != null) onExportBackupUri(uri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = OpenDocumentWithInitialUri()
    ) { uri -> if (uri != null) onImportBackupUri(uri) }

    var showNewProjectDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectInfo?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectInfo?>(null) }
    var showSrtLossWarning by remember { mutableStateOf(false) }
    var suffixDraft by remember(settings.autoExportSuffix) { mutableStateOf(settings.autoExportSuffix) }

    val rawBaseName = (currentProject?.name ?: metadata.fileName.substringBeforeLast("."))
        .ifBlank { "altyazi_duzenlenmis" }
    val exportBaseName = applyExportSuffix(rawBaseName, settings.autoExportSuffix)
    val initialSubUri = settings.lastSubtitlePickerUri.ifBlank { settings.defaultExportTreeUri }

    val timeFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.projectsHeader,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (isBusy) CircularProgressIndicator(modifier = Modifier.size(22.dp))
            }
        }

        // Active Project & Save Status Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = cardBorder
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${strings.activeProjectLabel}: ${currentProject?.name ?: strings.none}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("${strings.sourceLabel}: ${currentProject?.sourceFileName ?: "-"}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "${strings.formatLabel}: ${if (cueCount > 0) metadata.format.name else "-"} • $cueCount ${strings.linesWord}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    val saveLabel = when (saveState) {
                        SaveState.Idle -> strings.ready
                        SaveState.Saving -> strings.saving
                        is SaveState.Saved -> "${strings.lastSavedPrefix} ${timeFmt.format(Date(saveState.timestampMs))}"
                        is SaveState.Error -> saveState.message
                    }
                    Text(
                        text = saveLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (saveState is SaveState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                    if (currentProject?.hasUnexportedChanges == true) {
                        Text(
                            text = strings.unexportedChanges,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Import & Create Actions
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
                    Text(strings.importCreateTitle, style = MaterialTheme.typography.titleSmall)
                    Button(
                        onClick = {
                            importLauncher.launch(
                                OpenDocumentArgs(
                                    mimeTypes = arrayOf("*/*"),
                                    initialUri = initialSubUri
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.openFromFile)
                    }
                    OutlinedButton(
                        onClick = { showNewProjectDialog = true },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.createEmptyProject)
                    }
                }
            }
        }

        // Export & Backup Actions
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
                    Text(strings.exportBackupTitle, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = suffixDraft,
                        onValueChange = { value ->
                            suffixDraft = value
                            onAutoExportSuffixChange(value)
                        },
                        label = { Text(strings.autoExportSuffixLabel) },
                        placeholder = { Text(strings.autoExportSuffixPlaceholder) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (suffixDraft.isNotBlank()) {
                        val previewExt = when (metadata.format) {
                            SubtitleFormat.SRT -> "srt"
                            SubtitleFormat.SSA -> "ssa"
                            SubtitleFormat.ASS -> "ass"
                        }
                        Text(
                            text = "${rawBaseName}.$previewExt → ${applyExportSuffix(rawBaseName, suffixDraft)}.$previewExt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (settings.defaultExportTreeUri.isNotBlank()) {
                        Button(
                            onClick = onQuickExportDefaultFolder,
                            enabled = !isBusy && cueCount > 0,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("${strings.quickSaveDefaultFolder} (${settings.defaultExportFolderName})")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            if (metadata.format == SubtitleFormat.ASS || metadata.format == SubtitleFormat.SSA) {
                                showSrtLossWarning = true
                            } else {
                                exportSrtLauncher.launch(
                                    CreateDocumentArgs(
                                        fileName = "$exportBaseName.srt",
                                        mimeType = subtitleExportMimeType(SubtitleFormat.SRT),
                                        initialUri = initialSubUri
                                    )
                                )
                            }
                        },
                        enabled = !isBusy && cueCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.exportSrtManual)
                    }
                    OutlinedButton(
                        onClick = {
                            val targetFmt = if (metadata.format == SubtitleFormat.SSA) SubtitleFormat.SSA else SubtitleFormat.ASS
                            val ext = if (targetFmt == SubtitleFormat.SSA) "ssa" else "ass"
                            exportAssLauncher.launch(
                                CreateDocumentArgs(
                                    fileName = "$exportBaseName.$ext",
                                    mimeType = subtitleExportMimeType(targetFmt),
                                    initialUri = initialSubUri
                                )
                            )
                        },
                        enabled = !isBusy && cueCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.exportAssManual)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = {
                                exportBackupLauncher.launch(
                                    CreateDocumentArgs(
                                        fileName = "${rawBaseName}_yedek.json",
                                        mimeType = "application/json",
                                        initialUri = initialSubUri
                                    )
                                )
                            },
                            enabled = !isBusy && currentProject != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.backupTake)
                        }
                        FilledTonalButton(
                            onClick = {
                                importBackupLauncher.launch(
                                    OpenDocumentArgs(
                                        mimeTypes = arrayOf("application/json", "*/*"),
                                        initialUri = initialSubUri
                                    )
                                )
                            },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.backupRestore)
                        }
                    }
                }
            }
        }

        // Project List Header
        item {
            Text(
                text = strings.savedProjectsCount(projects.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(projects, key = { it.id }) { proj ->
            val isCurrent = proj.id == currentProject?.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isCurrent && !isBusy) { onSwitchProject(proj) },
                border = if (isCurrent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else cardBorder,
                colors = CardDefaults.cardColors(
                    containerColor = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.surface
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(proj.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${proj.sourceFileName} • ${proj.format.name} • ${proj.cueCount} ${strings.linesWord}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${strings.updatedPrefix} ${timeFmt.format(Date(proj.updatedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { renameTarget = proj }) {
                        Icon(Icons.Default.Edit, contentDescription = strings.renameProjectTitle)
                    }
                    IconButton(onClick = { deleteTarget = proj }) {
                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        var nameInput by remember { mutableStateOf("") }
        var selectedFmt by remember { mutableStateOf(SubtitleFormat.ASS) }
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text(strings.newProjectTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(strings.projectNameLabel) },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedFmt == SubtitleFormat.ASS,
                            onClick = { selectedFmt = SubtitleFormat.ASS },
                            label = { Text("ASS") }
                        )
                        FilterChip(
                            selected = selectedFmt == SubtitleFormat.SRT,
                            onClick = { selectedFmt = SubtitleFormat.SRT },
                            label = { Text("SRT") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateProject(nameInput.ifBlank { "Yeni Proje" }, selectedFmt)
                    showNewProjectDialog = false
                }) { Text(strings.create) }
            },
            dismissButton = { TextButton(onClick = { showNewProjectDialog = false }) { Text(strings.cancel) } }
        )
    }

    val rTarget = renameTarget
    if (rTarget != null) {
        var newName by remember(rTarget.id) { mutableStateOf(rTarget.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.renameProjectTitle) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(strings.newNameLabel) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProject(rTarget.id, newName)
                    renameTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) } }
        )
    }

    val dTarget = deleteTarget
    if (dTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(strings.deleteProjectTitle) },
            text = { Text(strings.deleteProjectConfirm(dTarget.name)) },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(dTarget.id)
                    deleteTarget = null
                }) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(strings.cancel) } }
        )
    }

    if (showSrtLossWarning) {
        AlertDialog(
            onDismissRequest = { showSrtLossWarning = false },
            title = { Text(strings.srtLossTitle) },
            text = { Text(strings.srtLossMessage) },
            confirmButton = {
                Button(onClick = {
                    showSrtLossWarning = false
                    exportSrtLauncher.launch(
                        CreateDocumentArgs(
                            fileName = "$exportBaseName.srt",
                            mimeType = subtitleExportMimeType(SubtitleFormat.SRT),
                            initialUri = initialSubUri
                        )
                    )
                }) { Text(strings.continueAction) }
            },
            dismissButton = { TextButton(onClick = { showSrtLossWarning = false }) { Text(strings.cancel) } }
        )
    }
}
