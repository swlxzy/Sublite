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
import androidx.compose.material.icons.outlined.HelpOutline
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
internal fun OrderEditorSection(
    title: String,
    items: List<Pair<String, String>>,
    moveUpLabel: String,
    moveDownLabel: String,
    resetLabel: String,
    onReorder: (List<String>) -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = onReset,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.height(26.dp)
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(resetLabel, style = MaterialTheme.typography.labelSmall)
            }
        }
        items.forEachIndexed { idx, (_, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${idx + 1}. $label",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(
                        enabled = idx > 0,
                        onClick = {
                            val next = items.map { it.first }.toMutableList()
                            val tmp = next[idx - 1]
                            next[idx - 1] = next[idx]
                            next[idx] = tmp
                            onReorder(next)
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = moveUpLabel, modifier = Modifier.size(16.dp))
                    }
                    IconButton(
                        enabled = idx < items.lastIndex,
                        onClick = {
                            val next = items.map { it.first }.toMutableList()
                            val tmp = next[idx + 1]
                            next[idx + 1] = next[idx]
                            next[idx] = tmp
                            onReorder(next)
                        },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = moveDownLabel, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
