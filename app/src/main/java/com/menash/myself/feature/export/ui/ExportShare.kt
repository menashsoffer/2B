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
    if (!writeExportWorkbook(context, fileName, bytes)) return false
    return openExportShare(context, fileName)
}

/** Writes [bytes] to a temp file, then renames it to [fileName]. A failed write leaves no partial workbook. */
suspend fun writeExportWorkbook(context: Context, fileName: String, bytes: ByteArray): Boolean =
    withContext(Dispatchers.IO) { writeExportFile(context, fileName, bytes) != null }

fun openExportShare(context: Context, fileName: String): Boolean {
    val file = File(File(context.cacheDir, "exports"), fileName)
    if (!file.isFile) return false
    return try {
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

internal fun writeExportFile(context: Context, fileName: String, bytes: ByteArray): File? {
    val dir = File(context.cacheDir, "exports")
    val temp = File(dir, "$fileName.part")
    val dest = File(dir, fileName)
    return try {
        if (!dir.isDirectory && !dir.mkdirs()) return null
        dir.listFiles()?.forEach { leftover -> leftover.delete() }
        temp.writeBytes(bytes)
        if (!temp.renameTo(dest)) {
            temp.delete()
            dest.delete()
            null
        } else {
            dest
        }
    } catch (_: Exception) {
        temp.delete()
        if (dest.exists() && dest.length() != bytes.size.toLong()) dest.delete()
        null
    }
}
