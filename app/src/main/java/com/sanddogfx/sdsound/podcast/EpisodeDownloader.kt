package com.sanddogfx.sdsound.podcast

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.sanddogfx.sdsound.core.AudioFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Downloads episodes with Android's DownloadManager: the system does the work (survives the app being closed,
 * resumes after network loss, shows its own notification). Files go to the app's private storage.
 */
class EpisodeDownloader(private val context: Context) {
    private val dm get() = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    data class Progress(val status: Int, val percent: Int, val localUri: String?)

    fun enqueue(audioUrl: String, title: String): Long {
        val ext = AudioFiles.extension(Uri.parse(audioUrl).lastPathSegment.orEmpty()).takeIf { it in AudioFiles.extensions } ?: "mp3"
        val name = "ep-" + audioUrl.hashCode().toUInt().toString(16) + "." + ext
        val request = DownloadManager.Request(Uri.parse(audioUrl))
            .setTitle(title)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_PODCASTS, name)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .addRequestHeader("User-Agent", "SD_Sound-Android")
        return dm.enqueue(request)
    }

    /** Null when the system no longer knows this download. */
    suspend fun query(id: Long): Progress? = withContext(Dispatchers.IO) {
        dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (!c.moveToFirst()) return@use null
            val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val local = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
            Progress(status, if (total > 0) (done * 100 / total).toInt().coerceIn(0, 99) else 0, local)
        }
    }

    fun cancel(id: Long) {
        runCatching { dm.remove(id) }
    }

    fun exists(localUri: String): Boolean = File(Uri.parse(localUri).path.orEmpty()).exists()

    fun delete(localUri: String) {
        runCatching { File(Uri.parse(localUri).path.orEmpty()).delete() }
    }
}
