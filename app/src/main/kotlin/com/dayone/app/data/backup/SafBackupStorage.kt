package com.dayone.app.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.dayone.app.domain.backup.BackupReminderPolicy
import com.dayone.app.domain.backup.BackupRotationEntry
import com.dayone.app.domain.backup.MAX_AUTO_BACKUP_FILES
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Manages persisted Android Storage Access Framework (SAF) directory permissions, writing
 * `meraproti_backup_*.zip` archives, and rotating older backups to keep the latest
 * [MAX_AUTO_BACKUP_FILES] files.
 */
class SafBackupStorage(
    context: Context,
) {
    private val appContext = context.applicationContext

    /**
     * Takes persistable read/write permission for [treeUri] and returns a human-readable folder name.
     */
    fun takePersistableTreePermission(treeUri: Uri): Result<String> = runCatching {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        resolveFolderDisplayName(treeUri)
    }

    /** Returns `true` when [treeUri] still holds persisted read and write permissions. */
    fun hasPersistedReadWritePermission(treeUri: Uri): Boolean =
        appContext.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == treeUri && permission.isReadPermission && permission.isWritePermission
        }

    /**
     * Writes [zipBytes] into [treeUriString] under [fileName] (overwriting if same-minute file
     * already exists) and deletes older `meraproti_backup_*.zip` files beyond [maxKeep].
     */
    suspend fun writeZipWithRotation(
        treeUriString: String,
        fileName: String,
        zipBytes: ByteArray,
        maxKeep: Int = MAX_AUTO_BACKUP_FILES,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val treeUri = Uri.parse(treeUriString)
            if (!hasPersistedReadWritePermission(treeUri)) {
                error("Ανακλήθηκε η άδεια πρόσβασης στον φάκελο backup. Επιλέξτε ξανά φάκελο.")
            }

            val treeDir = DocumentFile.fromTreeUri(appContext, treeUri)
                ?: error("Ο επιλεγμένος φάκελος backup δεν είναι διαθέσιμος.")
            if (!treeDir.exists() || !treeDir.isDirectory || !treeDir.canWrite()) {
                error("Ο επιλεγμένος φάκελος backup διαγράφηκε ή δεν επιτρέπει εγγραφή.")
            }

            val existing = treeDir.listFiles().firstOrNull { it.isFile && it.name == fileName }
            val targetDoc = if (existing != null) {
                existing
            } else {
                treeDir.createFile(MIME_ZIP, fileName)
                    ?: error("Δεν ήταν δυνατή η δημιουργία του αρχείου $fileName στον φάκελο.")
            }

            val outputStream = if (existing != null) {
                appContext.contentResolver.openOutputStream(targetDoc.uri, "wt")
            } else {
                appContext.contentResolver.openOutputStream(targetDoc.uri)
            } ?: error("Αδυναμία εγγραφής στο αρχείο $fileName.")

            outputStream.use { out ->
                out.write(zipBytes)
                out.flush()
            }

            rotateOldBackups(treeDir, maxKeep)
            fileName
        }
    }

    private fun rotateOldBackups(treeDir: DocumentFile, maxKeep: Int) {
        runCatching {
            val currentFiles = treeDir.listFiles().filter { it.isFile }
            val entries = currentFiles.mapNotNull { doc ->
                val name = doc.name ?: return@mapNotNull null
                BackupRotationEntry(
                    id = doc.uri.toString(),
                    name = name,
                    lastModifiedEpochMs = doc.lastModified(),
                )
            }
            val toDeleteIds = BackupReminderPolicy.selectBackupsToDelete(entries, maxKeep)
                .map { it.id }
                .toSet()
            if (toDeleteIds.isEmpty()) return@runCatching
            currentFiles.forEach { doc ->
                if (doc.uri.toString() in toDeleteIds) {
                    runCatching { doc.delete() }
                }
            }
        }
    }

    private fun resolveFolderDisplayName(treeUri: Uri): String {
        val docName = runCatching {
            DocumentFile.fromTreeUri(appContext, treeUri)?.name
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (docName != null) return docName

        val lastSegment = treeUri.lastPathSegment?.let(Uri::decode)?.takeIf { it.isNotBlank() }
        return lastSegment?.substringAfterLast(':')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Επιλεγμένος φάκελος"
    }

    companion object {
        private const val MIME_ZIP = "application/zip"
    }
}
