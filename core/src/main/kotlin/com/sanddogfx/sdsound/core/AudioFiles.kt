package com.sanddogfx.sdsound.core

object AudioFiles {
    val extensions = setOf(
        "mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "flac", "wav", "mka", "amr", "3gp", "weba", "webm", "mp4",
    )

    fun isAudio(name: String, mimeType: String?): Boolean {
        if (mimeType != null && mimeType.startsWith("audio/")) return true
        if (mimeType == "application/ogg") return true
        return extension(name) in extensions && (mimeType == null || !mimeType.startsWith("video/") || extension(name) == "m4b")
    }

    fun extension(name: String): String = name.substringAfterLast('.', "").lowercase()

    /** "01 - Intro.mp3" -> "01 - Intro" */
    fun displayTitle(name: String): String {
        val ext = extension(name)
        return if (ext.isNotEmpty() && ext in extensions) name.dropLast(ext.length + 1) else name
    }
}
