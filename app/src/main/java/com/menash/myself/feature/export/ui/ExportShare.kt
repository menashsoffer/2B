package com.menash.myself.feature.export.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.menash.myself.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

const val EXPORT_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Writes one workbook into the cache and opens the share sheet. Older copies in that folder are deleted first. */
suspend fun shareExport(context: Context, fileName: String, bytes: ByteArray): Boolean {
    val file = withContext(Dispatchers.IO) { writeExportFile(context, fileName, bytes) } ?: return false
    return withContext(Dispatchers.Main) {
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType(EXPORT_MIME)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, context.getString(R.string.export_share_title)))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}

private fun writeExportFile(context: Context, fileName: String, bytes: ByteArray): File? = try {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    dir.listFiles()?.forEach { it.delete() }
    File(dir, fileName).apply { writeBytes(bytes) }
} catch (_: Exception) {
    null
}
