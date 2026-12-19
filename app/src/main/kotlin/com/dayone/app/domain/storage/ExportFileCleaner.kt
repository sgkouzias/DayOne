package com.dayone.app.domain.storage

/**
 * Removes locally cached spreadsheet export files from app-private storage.
 */
interface ExportFileCleaner {
    /** Deletes all locally cached export files generated during previous CSV/XLSX exports. */
    suspend fun clearExportFiles()
}
