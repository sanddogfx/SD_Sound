package com.sanddogfx.sdsound.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Finds a cover for an audio file: the picture embedded in the file, or an image
 * (cover.jpg, folder.jpg, …) lying next to it in the same folder.
 * Results are small (about [MAX_SIDE] px) and a few of them are kept in memory.
 */
class CoverLoader(private val context: Context) {
    private val cache = object : LinkedHashMap<String, Bitmap?>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap?>?) = size > 6
    }

    suspend fun load(mediaUri: String): Bitmap? {
        synchronized(cache) { if (cache.containsKey(mediaUri)) return cache[mediaUri] }
        val bitmap = withContext(Dispatchers.IO) {
            val uri = Uri.parse(mediaUri)
            runCatching { embedded(uri) }.getOrNull() ?: runCatching { folderImage(uri) }.getOrNull()
        }
        synchronized(cache) { cache[mediaUri] = bitmap }
        return bitmap
    }

    private fun embedded(uri: Uri): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            r.embeddedPicture?.let(::decode)
        } finally {
            runCatching { r.release() }
        }
    }

    private fun folderImage(uri: Uri): Bitmap? {
        if (!DocumentsContract.isDocumentUri(context, uri)) return null
        val treeId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        val docId = DocumentsContract.getDocumentId(uri)
        val parentId = when {
            docId.contains('/') -> docId.substringBeforeLast('/')
            docId.contains(':') -> docId.substringBefore(':') + ":"
            else -> return null
        }
        // Only look inside the folder the user gave us access to.
        if (parentId != treeId && !parentId.startsWith(treeId.trimEnd('/') + "/") && !(treeId.endsWith(":") && parentId.startsWith(treeId))) {
            return null
        }
        val treeUri = DocumentsContract.buildTreeDocumentUri(uri.authority, treeId)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val images = ArrayList<Pair<String, String>>()
        context.contentResolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val lower = name.lowercase()
                if (IMAGE_EXT.any { lower.endsWith(it) } && !lower.startsWith(".")) images += id to lower
            }
        }
        if (images.isEmpty()) return null
        val best = images.minByOrNull { (_, name) ->
            val base = name.substringBeforeLast('.')
            PREFERRED.indexOfFirst { base == it || base.startsWith(it) }.let { if (it < 0) PREFERRED.size else it }
        } ?: return null
        val imageUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, best.first)
        val bytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() } ?: return null
        return decode(bytes)
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private companion object {
        const val MAX_SIDE = 600
        val IMAGE_EXT = listOf(".jpg", ".jpeg", ".png", ".webp")
        val PREFERRED = listOf("cover", "folder", "front", "albumart", "album")
    }
}
