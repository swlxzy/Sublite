package com.sublite.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sublite.app.i18n.LocalStrings
import com.sublite.app.model.AppSettings
import com.sublite.app.ui.theme.subliteFilterChipBorder
import com.sublite.app.ui.theme.subliteFilterChipColors
import java.util.Locale

@Composable
fun SettingsLiquidGlassSection(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val isEn = settings.languageCode == "en"
    val enabledGlassSet = remember(settings.glassEnabledTabs) {
        settings.glassEnabledTabs.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
    }
    val glassTabEntries = remember(strings) {
        listOf(
            0 to strings.tabPreview,
            1 to strings.tabSubtitles,
            2 to strings.tabCompare,
            3 to strings.tabProjects,
            4 to strings.tabSettings
        )
    }

    var showImportGlassDialog by remember { mutableStateOf(false) }
    var importGlassJsonText by remember { mutableStateOf("") }

    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
    Text(
        text = if (isEn) "Liquid Glass" else "Liquid Glass Ayarları",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
    Text(
        text = if (isEn) "Active Tabs" else "Cam Efektinin Aktif Olduğu Sekmeler",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Medium
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        glassTabEntries.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowItems.forEach { (tabId, tabLabel) ->
                    val checked = tabId in enabledGlassSet
                    FilterChip(
                        selected = checked,
                        onClick = {
                            val updated = if (checked) enabledGlassSet - tabId else enabledGlassSet + tabId
                            val serialized = updated.sorted().joinToString(",")
                            onUpdateSettings { it.copy(glassEnabledTabs = serialized) }
                        },
                        colors = subliteFilterChipColors(),
                        border = subliteFilterChipBorder(checked),
                        label = {
                            Text(
                                tabLabel,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    )
                }
            }
        }
    }
    Text(
        text = if (isEn) {
            "Unchecked tabs use normal cards instead of Liquid Glass."
        } else {
            "İşareti kaldırılan sekmelerde Liquid Glass yerine normal kutu stili kullanılır."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    // Variant preset chips
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            "regular" to if (isEn) "Regular" else "Standart",
            "clear" to if (isEn) "Clear" else "Şeffaf",
            "clear_dimmed" to if (isEn) "Dimmed" else "Koyu Şeffaf"
        ).forEach { (variantId, variantLabel) ->
            val selected = settings.glassVariant == variantId
            FilterChip(
                selected = selected,
                onClick = { onUpdateSettings { it.copy(glassVariant = variantId) } },
                colors = subliteFilterChipColors(),
                border = subliteFilterChipBorder(selected),
                label = { Text(variantLabel, style = MaterialTheme.typography.labelSmall) }
            )
        }
    }

    // Tint alpha slider
    Column {
        Text(
            text = "${if (isEn) "Tint opacity" else "Renk tonu opaklığı"}: ${(settings.glassTintAlpha * 100).toInt()}%",
            style = MaterialTheme.typography.labelSmall
        )
        Slider(
            value = settings.glassTintAlpha,
            onValueChange = { v -> onUpdateSettings { it.copy(glassTintAlpha = v.coerceIn(0f, 0.65f)) } },
            valueRange = 0f..0.65f
        )
    }

    // Interactive touch highlight toggle
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (isEn) "Interactive glow" else "Dokunmatik parlama",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                if (isEn) "Responds to touch on the glass bar." else "Cam bara dokunulduğunda tepki verir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = settings.glassInteractive,
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(glassInteractive = enabled) } }
        )
    }

    // Custom shader params toggle
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                if (isEn) "Custom Glass Parameters" else "Özel Cam İnce Ayarları",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                if (isEn) "Unlock manual refraction, blur, color & light controls." else "Kırılma, bulanıklık, renk ve ışık ayarlarını açar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = settings.glassCustomParams,
            onCheckedChange = { enabled -> onUpdateSettings { it.copy(glassCustomParams = enabled) } }
        )
    }

    if (settings.glassCustomParams) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            GlassParamSlider(
                label = "${if (isEn) "Blur radius" else "Bulanıklık"}: ${String.format(Locale.US, "%.1f", settings.glassBlurDp)} dp",
                value = settings.glassBlurDp,
                range = 0f..40f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassBlurDp = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Refraction height" else "Kırılma yüksekliği"}: ${String.format(Locale.US, "%.1f", settings.glassRefractionHeightDp)} dp",
                value = settings.glassRefractionHeightDp,
                range = 0f..40f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassRefractionHeightDp = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Refraction amount" else "Kırılma gücü"}: ${String.format(Locale.US, "%.1f", settings.glassRefractionAmountDp)} dp",
                value = settings.glassRefractionAmountDp,
                range = 0f..60f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassRefractionAmountDp = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Dispersion" else "Renk dağılımı"}: ${String.format(Locale.US, "%.2f", settings.glassDispersion)}",
                value = settings.glassDispersion,
                range = 0f..2f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassDispersion = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Dimming" else "Karartma"}: ${(settings.glassDimming * 100).toInt()}%",
                value = settings.glassDimming,
                range = 0f..1f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassDimming = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Magnification" else "Büyütme"}: ${String.format(Locale.US, "%.2f", settings.glassMagnification)}x",
                value = settings.glassMagnification,
                range = 0.8f..1.5f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassMagnification = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Saturation" else "Doygunluk"}: ${String.format(Locale.US, "%.2f", settings.glassSaturation)}",
                value = settings.glassSaturation,
                range = 0.4f..2f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassSaturation = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Brightness" else "Parlaklık"}: ${(settings.glassBrightness * 100).toInt()}%",
                value = settings.glassBrightness,
                range = 0f..1f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassBrightness = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Light angle" else "Işık açısı"}: ${settings.glassLightAngle.toInt()}°",
                value = settings.glassLightAngle,
                range = -180f..180f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassLightAngle = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Highlight intensity" else "Yansıma şiddeti"}: ${String.format(Locale.US, "%.2f", settings.glassHighlightIntensity)}",
                value = settings.glassHighlightIntensity,
                range = 0f..2f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassHighlightIntensity = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Shadow radius" else "Gölge yarıçapı"}: ${settings.glassShadowRadiusDp.toInt()} dp",
                value = settings.glassShadowRadiusDp,
                range = 0f..60f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassShadowRadiusDp = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Shadow offset" else "Gölge mesafesi"}: ${settings.glassShadowOffsetDp.toInt()} dp",
                value = settings.glassShadowOffsetDp,
                range = 0f..24f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassShadowOffsetDp = v) } }
            )
            GlassParamSlider(
                label = "${if (isEn) "Shadow opacity" else "Gölge opaklığı"}: ${(settings.glassShadowOpacity * 100).toInt()}%",
                value = settings.glassShadowOpacity,
                range = 0f..0.6f,
                onValueChange = { v -> onUpdateSettings { it.copy(glassShadowOpacity = v) } }
            )

            // Copy / Import / Reset row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val json = glassParamsToJson(settings)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("SubLite Glass Params", json))
                        Toast.makeText(
                            context,
                            if (isEn) "Glass settings copied" else "Cam ayarları kopyalandı",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEn) "Copy" else "Kopyala", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        importGlassJsonText = clip
                        showImportGlassDialog = true
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isEn) "Import" else "İçe Aktar", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = {
                    onUpdateSettings {
                        it.copy(
                            glassBlurDp = 2.5f,
                            glassRefractionHeightDp = 12.0f,
                            glassRefractionAmountDp = 26.0f,
                            glassDispersion = 0.0f,
                            glassDimming = 0.0f,
                            glassMagnification = 1.0f,
                            glassSaturation = 1.1f,
                            glassBrightness = 0.5f,
                            glassLightAngle = -45f,
                            glassHighlightIntensity = 1.0f,
                            glassShadowRadiusDp = 30f,
                            glassShadowOffsetDp = 8f,
                            glassShadowOpacity = 0.16f
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isEn) "Reset Glass Defaults" else "Cam Ayarlarını Varsayılana Sıfırla", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    if (showImportGlassDialog) {
        AlertDialog(
            onDismissRequest = { showImportGlassDialog = false },
            shape = RoundedCornerShape(18.dp),
            title = { Text(if (isEn) "Import Glass Settings JSON" else "Cam Ayarları JSON İçe Aktar") },
            text = {
                OutlinedTextField(
                    value = importGlassJsonText,
                    onValueChange = { importGlassJsonText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 260.dp),
                    placeholder = { Text("{ \"glassBlurDp\": 2.5, ... }") },
                    singleLine = false
                )
            },
            confirmButton = {
                Button(onClick = {
                    applyGlassParamsJson(settings, importGlassJsonText)
                        .onSuccess { updated ->
                            onUpdateSettings { updated }
                            showImportGlassDialog = false
                            Toast.makeText(
                                context,
                                if (isEn) "Glass settings imported" else "Cam ayarları içe aktarıldı",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .onFailure {
                            Toast.makeText(
                                context,
                                if (isEn) "Invalid JSON" else "Geçersiz JSON",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }) { Text(strings.apply) }
            },
            dismissButton = {
                TextButton(onClick = { showImportGlassDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun GlassParamSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
