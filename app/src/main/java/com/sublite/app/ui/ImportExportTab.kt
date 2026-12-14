package com.sublite.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
    onCreateProject: (String, SubtitleFormat) -> Unit,
    onSwitchProject: (ProjectInfo) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onImportUri: (android.net.Uri) -> Unit,
    onExportUri: (android.net.Uri, SubtitleFormat) -> Unit,
    onExportBackupUri: (android.net.Uri) -> Unit,
    onImportBackupUri: (android.net.Uri) -> Unit
) {
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportUri(uri) }

    val exportSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri -> if (uri != null) onExportUri(uri, SubtitleFormat.SRT) }

    val exportAssLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) onExportUri(uri, SubtitleFormat.ASS) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackupUri(uri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackupUri(uri) }

    var showNewProjectDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectInfo?>(null) }
    var deleteTarget by remember { mutableStateOf<ProjectInfo?>(null) }
    var showSrtLossWarning by remember { mutableStateOf(false) }

    val baseName = (currentProject?.name ?: metadata.fileName.substringBeforeLast("."))
        .ifBlank { "altyazi_duzenlenmis" }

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
                    text = "Projeler & Aktarım",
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Aktif Proje: ${currentProject?.name ?: "Yok"}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Kaynak: ${currentProject?.sourceFileName ?: "-"}", style = MaterialTheme.typography.bodySmall)
                    Text("Format: ${if (cueCount > 0) metadata.format.name else "-"} • Satır: $cueCount", style = MaterialTheme.typography.bodySmall)
                    val saveLabel = when (saveState) {
                        SaveState.Idle -> "Hazır"
                        SaveState.Saving -> "Kaydediliyor..."
                        is SaveState.Saved -> "Son kayıt: ${timeFmt.format(Date(saveState.timestampMs))}"
                        is SaveState.Error -> saveState.message
                    }
                    Text(
                        text = saveLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (saveState is SaveState.Error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                    if (currentProject?.hasUnexportedChanges == true) {
                        Text(
                            text = "Dışa aktarılmamış düzenlemeler mevcut",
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("İçe Aktar / Proje Oluştur", style = MaterialTheme.typography.titleSmall)
                    Button(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SRT / ASS / SSA Dosyasından Proje Aç")
                    }
                    OutlinedButton(
                        onClick = { showNewProjectDialog = true },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Boş Proje Oluştur")
                    }
                }
            }
        }

        // Export & Backup Actions
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Dışa Aktar & Yedekleme", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = {
                            if (metadata.format == SubtitleFormat.ASS || metadata.format == SubtitleFormat.SSA) {
                                showSrtLossWarning = true
                            } else {
                                exportSrtLauncher.launch("$baseName.srt")
                            }
                        },
                        enabled = !isBusy && cueCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("SRT Olarak Dışa Aktar (.srt)")
                    }
                    OutlinedButton(
                        onClick = {
                            val ext = if (metadata.format == SubtitleFormat.SSA) "ssa" else "ass"
                            exportAssLauncher.launch("$baseName.$ext")
                        },
                        enabled = !isBusy && cueCount > 0,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("ASS/SSA Olarak Kayıpsız Dışa Aktar")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { exportBackupLauncher.launch("${baseName}_yedek.json") },
                            enabled = !isBusy && currentProject != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Yedek Al")
                        }
                        FilledTonalButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Yedek Yükle")
                        }
                    }
                }
            }
        }

        // Project List Header
        item {
            Text(
                text = "Kayıtlı Projeler (${projects.size})",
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
                border = if (isCurrent) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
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
                            text = "${proj.sourceFileName} • ${proj.format.name} • ${proj.cueCount} satır",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Güncelleme: ${timeFmt.format(Date(proj.updatedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { renameTarget = proj }) {
                        Icon(Icons.Default.Edit, contentDescription = "Yeniden Adlandır")
                    }
                    IconButton(onClick = { deleteTarget = proj }) {
                        Icon(Icons.Default.Delete, contentDescription = "Sil", tint = MaterialTheme.colorScheme.error)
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
            title = { Text("Yeni Proje") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Proje Adı") },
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
                }) { Text("Oluştur") }
            },
            dismissButton = { TextButton(onClick = { showNewProjectDialog = false }) { Text("İptal") } }
        )
    }

    val rTarget = renameTarget
    if (rTarget != null) {
        var newName by remember(rTarget.id) { mutableStateOf(rTarget.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Projeyi Yeniden Adlandır") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Yeni ad") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProject(rTarget.id, newName)
                    renameTarget = null
                }) { Text("Kaydet") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("İptal") } }
        )
    }

    val dTarget = deleteTarget
    if (dTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Projeyi Sil") },
            text = { Text("'${dTarget.name}' projesi ve çalışma kopyası kalıcı olarak silinsin mi?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(dTarget.id)
                    deleteTarget = null
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("İptal") } }
        )
    }

    if (showSrtLossWarning) {
        AlertDialog(
            onDismissRequest = { showSrtLossWarning = false },
            title = { Text("ASS -> SRT Dönüştürme Uyarısı") },
            text = { Text("SRT formatı ASS stillerini, konumlandırmalarını (\\an, \\pos), efektleri ve Comment satırlarını desteklemez. Yine de SRT olarak dışa aktarılsın mı?") },
            confirmButton = {
                Button(onClick = {
                    showSrtLossWarning = false
                    exportSrtLauncher.launch("$baseName.srt")
                }) { Text("Devam Et") }
            },
            dismissButton = { TextButton(onClick = { showSrtLossWarning = false }) { Text("İptal") } }
        )
    }
}
