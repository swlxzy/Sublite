package com.sublite.app.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract
import com.sublite.app.model.SubtitleFormat

data class OpenDocumentArgs(
    val mimeTypes: Array<String>,
    val initialUri: String = ""
)

data class CreateDocumentArgs(
    val fileName: String,
    val mimeType: String,
    val initialUri: String = ""
)

class OpenDocumentWithInitialUri : ActivityResultContract<OpenDocumentArgs, Uri?>() {
    override fun createIntent(context: Context, input: OpenDocumentArgs): Intent {
        return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            if (input.mimeTypes.isNotEmpty()) {
                putExtra(Intent.EXTRA_MIME_TYPES, input.mimeTypes)
            }
            if (input.initialUri.startsWith("content://")) {
                runCatching {
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(input.initialUri))
                }
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

class CreateDocumentWithInitialUri : ActivityResultContract<CreateDocumentArgs, Uri?>() {
    override fun createIntent(context: Context, input: CreateDocumentArgs): Intent {
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = input.mimeType
            putExtra(Intent.EXTRA_TITLE, input.fileName)
            if (input.initialUri.startsWith("content://")) {
                runCatching {
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse(input.initialUri))
                }
            }
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        return if (resultCode == Activity.RESULT_OK) intent?.data else null
    }
}

/**
 * MIME type for SAF exports.
 * Using "application/octet-stream" for ASS/SSA avoids Android DocumentsUI forcing a ".txt" extension.
 */
fun subtitleExportMimeType(format: SubtitleFormat): String = when (format) {
    SubtitleFormat.SRT -> "application/x-subrip"
    SubtitleFormat.ASS, SubtitleFormat.SSA -> "application/octet-stream"
}

private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|]")

/**
 * Applies an optional suffix (e.g. "_tr") to a subtitle base filename without duplicating it.
 */
fun applyExportSuffix(baseName: String, suffix: String): String {
    val cleanBase = baseName.replace(INVALID_FILENAME_CHARS, "_").trim().ifBlank { "sublite_export" }
    val cleanSuffix = suffix.replace(INVALID_FILENAME_CHARS, "").trim()
    if (cleanSuffix.isEmpty()) return cleanBase
    return if (cleanBase.endsWith(cleanSuffix, ignoreCase = true)) {
        cleanBase
    } else {
        "$cleanBase$cleanSuffix"
    }
}
