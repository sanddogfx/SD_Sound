package com.sanddogfx.sdsound.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.sanddogfx.sdsound.core.PodcastParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Finds a cover for an audio file: the picture embedded in the file, or an image
 * (cover.jpg, folder.jpg, …) lying next to it in the same folder.
 * Results are small (about [MAX_SIDE] px) and a few of them are kept in memory.
 * Podcast covers come from the web ([loadUrl]); a small JPEG copy is kept in the app's cache folder,
 * so each picture is downloaded once and the system may clear it when it needs space.
 */
class CoverLoader private constructor(private val context: Context) {
    private val cache = object : LinkedHashMap<String, Bitmap?>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap?>?) = size > 6
    }

    private val webCache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?) = size > 24
    }

    /** A podcast cover from the web, cached on disk. Null when it cannot be loaded (offline, bad address). */
    suspend fun loadUrl(url: String): Bitmap? {
        if (!url.startsWith("http", ignoreCase = true)) return null
        val sized = PodcastParsers.artworkSize(url, WEB_SIDE)
        synchronized(webCache) { webCache[sized]?.let { return it } }
        val bitmap = withContext(Dispatchers.IO) {
            val file = File(File(context.cacheDir, "covers").apply { mkdirs() }, sha1(sized) + ".jpg")
            runCatching { if (file.length() > 0) BitmapFactory.decodeFile(file.path) else null }.getOrNull()
                ?: runCatching { download(sized) }.getOrNull()?.also { b ->
                    runCatching { file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) } }.onFailure { file.delete() }
                }
        }
        if (bitmap != null) synchronized(webCache) { webCache[sized] = bitmap }
        return bitmap
    }

    private fun download(address: String): Bitmap? {
        var url = URL(address)
        repeat(4) {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Vodhuk-Android")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    url = URL(url, conn.getHeaderField("Location") ?: return null)
                    return@repeat
                }
                if (code !in 200..299) return null
                val out = ByteArrayOutputStream()
                conn.inputStream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (out.size() < MAX_DOWNLOAD) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                    }
                }
                if (out.size() >= MAX_DOWNLOAD) return null
                return decode(out.toByteArray())
            } finally {
                conn.disconnect()
            }
        }
        return null
    }

    private fun sha1(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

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

    companion object {
        @Volatile private var shared: CoverLoader? = null

        /** One loader for the whole app, so the lists and the player share the same cache. */
        fun get(context: Context): CoverLoader =
            shared ?: synchronized(this) { shared ?: CoverLoader(context.applicationContext).also { shared = it } }

        private const val MAX_SIDE = 600
        private const val WEB_SIDE = 300
        private const val MAX_DOWNLOAD = 3 * 1024 * 1024
        private val IMAGE_EXT = listOf(".jpg", ".jpeg", ".png", ".webp")
        private val PREFERRED = listOf("cover", "folder", "front", "albumart", "album")
    }
}
