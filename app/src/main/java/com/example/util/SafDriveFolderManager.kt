package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException

data class SafBackupFile(
    val documentUri: Uri,
    val name: String,
    val lastModifiedMillis: Long,
    val sizeBytes: Long,
)

data class SafWriteResult(
    val fileName: String,
    val documentUri: Uri,
    val overwritten: Boolean,
    val prunedCount: Int,
)

/**
 * Storage Access Framework (SAF) persisted folder helper for Google Drive / local folder backups.
 * Uses Android's built-in DocumentsContract API:
 * - Persists READ + WRITE URI permissions across reboots.
 * - Writes "Abaya Bill Book YYYY-MM-DD.json", overwriting same-day files in place.
 * - Keeps the latest 30 daily files matching the app pattern and deletes only older app files.
 */
object SafDriveFolderManager {

    fun persistFolderPermission(context: Context, treeUri: Uri): String {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
        return getFolderDisplayName(context, treeUri)
    }

    fun getFolderDisplayName(context: Context, treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (docId != null) {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val name = runCatching {
                context.contentResolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull()
            if (!name.isNullOrBlank()) return name
        }
        return treeUri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Connected Folder" }
            ?: "Connected Folder"
    }

    fun hasPersistedPermission(context: Context, treeUriStr: String): Boolean {
        if (treeUriStr.isBlank()) return false
        val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: return false
        val persisted = context.contentResolver.persistedUriPermissions.any { perm ->
            perm.uri == treeUri && perm.isReadPermission && perm.isWritePermission
        }
        if (!persisted) return false

        // Also verify the folder still exists and is readable (catches deleted folders)
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null,
            )?.use { it.moveToFirst() } == true
        }.getOrDefault(false)
    }

    fun listChildEntries(context: Context, treeUri: Uri): List<FolderFileEntry> {
        val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val out = mutableListOf<FolderFileEntry>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val id = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: continue else continue
                val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                out.add(FolderFileEntry(id = id, name = name, lastModifiedMillis = mod, sizeBytes = size))
            }
        }
        return out
    }

    fun listBackupFiles(context: Context, treeUriStr: String): List<SafBackupFile> {
        if (!hasPersistedPermission(context, treeUriStr)) return emptyList()
        val treeUri = Uri.parse(treeUriStr)
        return listChildEntries(context, treeUri)
            .filter { BackupPolicy.isAppBackupFile(it.name) || it.name.endsWith(".json", ignoreCase = true) }
            .sortedWith(
                compareByDescending<FolderFileEntry> { BackupPolicy.isAppBackupFile(it.name) }
                    .thenByDescending { BackupPolicy.extractDateIso(it.name).orEmpty() }
                    .thenByDescending { it.lastModifiedMillis }
            )
            .map { entry ->
                SafBackupFile(
                    documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.id),
                    name = entry.name,
                    lastModifiedMillis = entry.lastModifiedMillis,
                    sizeBytes = entry.sizeBytes,
                )
            }
    }

    /**
     * Writes "Abaya Bill Book YYYY-MM-DD.json" into the persisted SAF folder, overwriting
     * an existing same-day file instead of creating copies, and keeping the latest 30 app files.
     */
    fun writeDailyBackup(
        context: Context,
        treeUriStr: String,
        dateIso: String,
        jsonText: String,
    ): SafWriteResult {
        if (!hasPersistedPermission(context, treeUriStr)) {
            throw IOException("Backup folder permission was lost or folder was removed.")
        }
        val treeUri = Uri.parse(treeUriStr)
        val cr = context.contentResolver
        val targetName = BackupPolicy.fileNameForDate(dateIso)
        val existingFiles = listChildEntries(context, treeUri)
        val existingToday = BackupPolicy.findSameDayFile(existingFiles, dateIso)

        val targetUri: Uri
        val overwritten: Boolean

        if (existingToday != null) {
            targetUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingToday.id)
            overwritten = true
        } else {
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            targetUri = DocumentsContract.createDocument(cr, parentDocUri, "application/json", targetName)
                ?: throw IOException("Could not create backup file in Drive folder.")
            overwritten = false
        }

        val bytes = jsonText.toByteArray(Charsets.UTF_8)
        val stream = runCatching { cr.openOutputStream(targetUri, "wt") }.getOrNull()
            ?: cr.openOutputStream(targetUri, "w")
            ?: throw IOException("Could not open backup file for writing.")

        stream.use { out ->
            out.write(bytes)
            out.flush()
        }

        // Enforce 30-file retention ONLY on files matching "Abaya Bill Book YYYY-MM-DD.json"
        var pruned = 0
        runCatching {
            val updatedChildren = listChildEntries(context, treeUri)
            val toDelete = BackupPolicy.filesToDeleteForRetention(updatedChildren, BackupPolicy.MAX_DAILY_FILES)
            for (oldFile in toDelete) {
                val oldUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, oldFile.id)
                if (runCatching { DocumentsContract.deleteDocument(cr, oldUri) }.getOrDefault(false)) {
                    pruned++
                }
            }
        }

        return SafWriteResult(
            fileName = targetName,
            documentUri = targetUri,
            overwritten = overwritten,
            prunedCount = pruned,
        )
    }
}
