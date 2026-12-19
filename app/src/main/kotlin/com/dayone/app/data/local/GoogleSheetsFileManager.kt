package com.dayone.app.data.local

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.dayone.app.domain.sheets.SheetsFileFormat
import com.dayone.app.domain.storage.ExportFileCleaner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

data class ExportedSheetsFile(
    val file: File,
    val contentUri: Uri,
    val mimeType: String,
    val displayName: String,
)

/**
 * Manages app-private spreadsheet export files, `FileProvider` sharing intents, and bounded import
 * reads for `.xlsx` and `.csv` backups.
 */
class GoogleSheetsFileManager(
    context: Context,
) : ExportFileCleaner {

    private val appContext = context.applicationContext
    private val exportsDir: File by lazy {
        File(appContext.filesDir, EXPORTS_DIR_NAME).apply { mkdirs() }
    }

    suspend fun writeExportFile(
        bytes: ByteArray,
        format: SheetsFileFormat,
        date: LocalDate = LocalDate.now(),
    ): Result<ExportedSheetsFile> = withContext(Dispatchers.IO) {
        runCatching {
            exportsDir.mkdirs()
            val extension = when (format) {
                SheetsFileFormat.XLSX -> "xlsx"
                SheetsFileFormat.CSV -> "csv"
            }
            val mimeType = when (format) {
                SheetsFileFormat.XLSX -> MIME_XLSX
                SheetsFileFormat.CSV -> MIME_CSV
            }
            val fileName = "MeraProti_Export_${date}.$extension"
            val outFile = File(exportsDir, fileName)
            FileOutputStream(outFile).use { output ->
                output.write(bytes)
                output.flush()
            }
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                outFile,
            )
            ExportedSheetsFile(
                file = outFile,
                contentUri = uri,
                mimeType = mimeType,
                displayName = fileName,
            )
        }
    }

    suspend fun writeBackupZipFile(
        bytes: ByteArray,
        fileName: String,
    ): Result<ExportedSheetsFile> = withContext(Dispatchers.IO) {
        runCatching {
            exportsDir.mkdirs()
            val outFile = File(exportsDir, fileName)
            FileOutputStream(outFile).use { output ->
                output.write(bytes)
                output.flush()
            }
            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                outFile,
            )
            ExportedSheetsFile(
                file = outFile,
                contentUri = uri,
                mimeType = MIME_ZIP,
                displayName = fileName,
            )
        }
    }

    fun buildShareIntent(exported: ExportedSheetsFile): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = exported.mimeType
            putExtra(Intent.EXTRA_STREAM, exported.contentUri)
            putExtra(Intent.EXTRA_SUBJECT, exported.displayName)
            putExtra(Intent.EXTRA_TEXT, "Δεδομένα ιστορικού Μέρα Πρώτη")
            clipData = ClipData.newRawUri(exported.displayName, exported.contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Κοινοποίηση αρχείου ιστορικού").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun readImportBytes(uri: Uri): Result<Pair<String, ByteArray>> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Αρχείο ιστορικού"
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0L
                var read = input.read(buffer)
                while (read > 0) {
                    total += read
                    if (total > MAX_IMPORT_BYTES) {
                        error("Το επιλεγμένο αρχείο υπερβαίνει το επιτρεπτό όριο μεγέθους (25 MB).")
                    }
                    out.write(buffer, 0, read)
                    read = input.read(buffer)
                }
                out.toByteArray()
            } ?: error("Δεν ήταν δυνατή η ανάγνωση του επιλεγμένου αρχείου.")

            displayName to bytes
        }
    }

    override suspend fun clearExportFiles() {
        withContext(Dispatchers.IO) {
            runCatching {
                val baseDir = exportsDir.canonicalFile
                if (!baseDir.exists()) return@runCatching
                baseDir.listFiles()?.forEach { file ->
                    val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return@forEach
                    if (canonical.isFile && canonical.parentFile == baseDir) {
                        canonical.delete()
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    companion object {
        private const val EXPORTS_DIR_NAME = "exports"
        private const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        private const val MIME_CSV = "text/csv"
        private const val MIME_ZIP = "application/zip"
        private const val MAX_IMPORT_BYTES = 25L * 1024L * 1024L
    }
}
