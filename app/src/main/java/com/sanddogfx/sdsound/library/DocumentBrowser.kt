package com.sanddogfx.sdsound.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.sanddogfx.sdsound.core.AudioFiles
import com.sanddogfx.sdsound.core.NaturalOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DocEntry(
    val name: String,
    val uri: String,
    val documentId: String,
    val isFolder: Boolean,
)

/** Reads folders picked through the system file picker (Storage Access Framework), no storage permission needed. */
class DocumentBrowser(private val context: Context) {

    fun rootDocumentId(treeUri: Uri): String = DocumentsContract.getTreeDocumentId(treeUri)

    fun folderName(treeUri: Uri): String {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocumentId(treeUri))
        return queryName(docUri) ?: rootDocumentId(treeUri).substringAfterLast(':').substringAfterLast('/')
    }

    fun queryName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    /**
     * Lists sub-folders and audio files of a folder, folders first, natural order.
     * Returns null when the folder cannot be read (removed, or the access was lost), so the screen can say so.
     */
    suspend fun list(treeUri: Uri, documentId: String): List<DocEntry>? = withContext(Dispatchers.IO) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        )
        val result = ArrayList<DocEntry>()
        val readable = runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (name.startsWith(".")) continue
                    val isFolder = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (!isFolder && !AudioFiles.isAudio(name, mime)) continue
                    val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)
                    result += DocEntry(name, uri.toString(), id, isFolder)
                }
                true
            }
        }.getOrNull() == true
        if (!readable) return@withContext null
        result.sortedWith(compareBy<DocEntry> { !it.isFolder }.thenComparator { a, b -> NaturalOrder.compare(a.name, b.name) })
    }
}
