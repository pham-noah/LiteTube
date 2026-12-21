package com.streamtube.app.data

import com.streamtube.app.data.model.ContentItem
import com.streamtube.app.data.model.VideoItem
import com.streamtube.app.data.prefs.AppSettings

/**
 * Applies the content filters from Settings (hidden Shorts/live/upcoming/watched videos,
 * blocked channels, blocked keywords and videos marked Not interested) to any list shown in a feed.
 */
class ContentFilter(
    private val settings: AppSettings,
    private val blockedChannels: Set<String>,
    private val watched: Set<String>,
    /** watched progress by video id (fraction 0..1); when given, `watched` ids are only "watched" at/above `watchedThresholdPct` */
    private val watchedProgress: Map<String, Float> = emptyMap(),
    /** Flow's channel_watch_filter: when set, overrides `hideWatched` (channel pages). */
    private val hideWatchedOverride: Boolean? = null,
) {
    private val keywords = settings.blockedKeywords.map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    fun allows(item: ContentItem, allowShorts: Boolean = false): Boolean = when (item) {
        is VideoItem -> allowsVideo(item, allowShorts)
        is com.streamtube.app.data.model.ChannelItem -> item.url !in blockedChannels
        is com.streamtube.app.data.model.PlaylistItem -> keywords.none { item.name.lowercase().contains(it) }
    }

    fun allowsVideo(v: VideoItem, allowShorts: Boolean = false): Boolean {
        if (v.channelUrl.isNotEmpty() && v.channelUrl in blockedChannels) return false
        // Flow's ai_list_block_enabled: hide channels on the AI list.
        if (settings.aiListBlockEnabled && settings.aiListAllowed.any { it == v.channelUrl || it == v.channelName }) return false
        if (v.id in settings.notInterested) return false
        if (!allowShorts && settings.hideShorts && v.isShort) return false
        if (settings.hideLive && v.isLive) return false
        if (settings.hideUpcoming && v.isUpcoming) return false
        // Flow's `watched_threshold`: with a progress map, an id only hides at
        // or above the threshold percent; callers with no map keep the old
        // "any history entry hides" behaviour for the ids they pass.
        val isWatched = if (watchedProgress.isNotEmpty()) {
            (watchedProgress[v.id] ?: 0f) >= settings.watchedThresholdPct.coerceIn(1, 100) / 100f
        } else {
            v.id in watched
        }
        if ((hideWatchedOverride ?: settings.hideWatched) && isWatched) return false
        if (settings.hideWatchedShorts && v.isShort && isWatched) return false
        if (keywords.isNotEmpty()) {
            val t = v.title.lowercase()
            val c = v.channelName.lowercase()
            if (keywords.any { t.contains(it) || c.contains(it) }) return false
        }
        return true
    }

    fun <T : ContentItem> apply(items: List<T>, allowShorts: Boolean = false): List<T> = items.filter { allows(it, allowShorts) }
}
