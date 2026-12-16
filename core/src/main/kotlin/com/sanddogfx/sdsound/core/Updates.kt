package com.sanddogfx.sdsound.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Version like "0.1.12" or "v0.1.12". */
data class AppVersion(val parts: List<Int>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        val n = maxOf(parts.size, other.parts.size)
        for (i in 0 until n) {
            val c = (parts.getOrElse(i) { 0 }).compareTo(other.parts.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    override fun toString() = parts.joinToString(".")

    companion object {
        fun parse(text: String): AppVersion? {
            val cleaned = text.trim().removePrefix("v").removePrefix("V").substringBefore('-')
            val parts = cleaned.split('.').map { it.toIntOrNull() ?: return null }
            return if (parts.isEmpty()) null else AppVersion(parts)
        }
    }
}

@Serializable
data class GithubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0,
)

@Serializable
data class GithubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GithubAsset> = emptyList(),
)

data class UpdateInfo(
    val version: AppVersion,
    val apkUrl: String,
    val apkSize: Long,
    val notes: String,
)

object UpdateLogic {
    const val REPO = "sanddogfx/SD_Sound"
    const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPO/releases/latest"
    const val AUTO_CHECK_INTERVAL_MS = 12 * 60 * 60 * 1000L

    private val json = Json { ignoreUnknownKeys = true }

    fun parseRelease(text: String): GithubRelease = json.decodeFromString(GithubRelease.serializer(), text)

    /** Returns update info if [release] is newer than [currentVersion] and has an APK. */
    fun pickUpdate(currentVersion: String, release: GithubRelease): UpdateInfo? {
        if (release.draft || release.prerelease) return null
        val remote = AppVersion.parse(release.tagName) ?: return null
        val local = AppVersion.parse(currentVersion) ?: return null
        if (remote <= local) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: return null
        return UpdateInfo(remote, apk.downloadUrl, apk.size, release.body.orEmpty())
    }

    fun shouldAutoCheck(settings: Settings, now: Long): Boolean =
        settings.autoUpdateCheck && now - settings.lastUpdateCheck >= AUTO_CHECK_INTERVAL_MS
}
