package com.sanddogfx.sdsound.core

/** An episode of a subscribed podcast that the user has not seen yet. */
data class NewEpisode(val podcast: Podcast, val episode: Episode)

object PodcastUpdates {
    /** Episodes published after [seenUpTo], newest first. Episodes without a date are never "new". */
    fun newer(episodes: List<Episode>, seenUpTo: Long): List<Episode> =
        episodes.filter { it.publishedAt > seenUpTo }.sortedByDescending { it.publishedAt }

    /** Newest publication time among [episodes], 0 when none has a date. */
    fun newest(episodes: List<Episode>): Long = episodes.maxOfOrNull { it.publishedAt } ?: 0L

    /** Merged list for the "New episodes" section, newest first, at most [limit] entries. */
    fun merge(perPodcast: List<Pair<Podcast, List<Episode>>>, limit: Int = 100): List<NewEpisode> =
        perPodcast.flatMap { (p, eps) -> eps.map { NewEpisode(p, it) } }
            .sortedByDescending { it.episode.publishedAt }
            .take(limit)

    /** Number of new episodes per feed URL. */
    fun counts(items: List<NewEpisode>): Map<String, Int> =
        items.mapNotNull { it.podcast.feedUrl }.groupingBy { it }.eachCount()
}
