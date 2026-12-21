package com.streamtube.app.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** What SponsorBlock does with one category of segment. */
enum class SegmentAction(val label: String) {
    Skip("Skip automatically"),
    Ask("Show a skip button"),
    Show("Show in seek bar"),
    Off("Disable"),
}

enum class SbCategory(val key: String, val label: String, val description: String, val color: Long, val default: SegmentAction) {
    Sponsor("sponsor", "Sponsor", "Paid promotion, paid referrals and direct advertisements", 0xFF00D400, SegmentAction.Skip),
    SelfPromo("selfpromo", "Unpaid / self promotion", "Merchandise, donations, or information about who they collaborated with", 0xFFFFFF00, SegmentAction.Skip),
    Interaction("interaction", "Interaction reminder", "Reminders to like, subscribe or follow them in the middle of content", 0xFFCC00FF, SegmentAction.Skip),
    Intro("intro", "Intermission / intro animation", "An interval without actual content: a pause, a static frame, a repeating animation", 0xFF00FFFF, SegmentAction.Ask),
    Outro("outro", "Endcards / credits", "Credits or when the YouTube endcards appear", 0xFF0202ED, SegmentAction.Ask),
    Preview("preview", "Preview / recap", "A quick recap of previous episodes, or a preview of what's coming up", 0xFF008FD6, SegmentAction.Show),
    Filler("filler", "Filler tangent / jokes", "Tangential scenes added only for filler or humor", 0xFF7300FF, SegmentAction.Show),
    MusicOfftopic("music_offtopic", "Music: non-music section", "Only for use in music videos: parts not covered by another category", 0xFFFF9900, SegmentAction.Skip),
    Highlight("poi_highlight", "Highlight", "The part of the video most people are looking for", 0xFFFF1684, SegmentAction.Ask);

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key }
    }
}

val ACCENTS = listOf(
    0xFFFF0033 to "Red",
    0xFF3EA6FF to "Blue",
    0xFF2BA640 to "Green",
    0xFFFFA000 to "Amber",
    0xFFAB47BC to "Purple",
    0xFF00BFA5 to "Teal",
    0xFFF0307E to "Pink",
)

@Immutable
data class AppSettings(
    // Appearance
    val theme: String = "system",
    val amoled: Boolean = false,
    val dynamicColor: Boolean = false,
    val accent: Long = 0xFFFF0033,
    val roundedThumbnails: Boolean = true,
    val startPage: String = "home",
    val gridColumns: Int = 0,
    val showNavLabels: Boolean = true,
    val region: String = "",
    val contentLanguage: String = "",
    // Feed & layout
    val homeFeed: String = "foryou",
    val hideShorts: Boolean = false,
    val hideLive: Boolean = false,
    val hideUpcoming: Boolean = false,
    val hideWatched: Boolean = false,
    val hideChannelAvatars: Boolean = false,
    val hideViewCounts: Boolean = false,
    val hideSubscriberCounts: Boolean = false,
    val hideExplore: Boolean = false,
    val hideShortsNavButton: Boolean = false,
    val hideComments: Boolean = false,
    val hideRelated: Boolean = false,
    val hideDescription: Boolean = false,
    val hideChapters: Boolean = false,
    val blockedKeywords: Set<String> = emptySet(),
    /** Videos the user disliked (kept on the device; sent to YouTube too when signed in). */
    val dislikedVideos: Set<String> = emptySet(),
    /** Videos marked "Not interested": kept out of every feed. */
    val notInterested: Set<String> = emptySet(),
    // Player
    val qualityWifi: Int = 0,
    val qualityMobile: Int = 480,
    val rememberQuality: Boolean = false,
    val lastQuality: Int = 0,
    val preferredCodec: String = "auto",
    val audioOnly: Boolean = false,
    val defaultSpeed: Float = 1f,
    val rememberSpeedPerChannel: Boolean = false,
    val autoplayNext: Boolean = true,
    val showEndScreens: Boolean = true,
    val loop: Boolean = false,
    val resumePlayback: Boolean = true,
    val backgroundPlay: Boolean = true,
    val autoPip: Boolean = true,
    val doubleTapSeekSec: Int = 10,
    val holdForSpeed: Boolean = true,
    val holdSpeed: Float = 2f,
    val forceOriginalAudio: Boolean = true,
    val captionsByDefault: Boolean = false,
    val captionLanguage: String = "",
    val captionScale: Float = 1f,
    val captionBackground: Boolean = true,
    /** caption timing offset in ms (positive delays captions); Flow's subtitle timing */
    val captionDelayMs: Int = 0,
    /** raise quiet videos toward the reference too (Flow's Stable Volume) */
    val stableVolume: Boolean = false,
    /** seconds of silence trimmed from the audio edges, 0 = off (Flow's Skip silence) */
    val trimSilenceSec: Int = 0,
    /** percent of a video that must play for it to count as watched (Flow's watched_threshold) */
    val watchedThresholdPct: Int = 90,
    /** imported (account) history entries count as watched (Flow) */
    val countImportedAsWatched: Boolean = true,
    /** finished videos leave Watch later (Flow) */
    val removeWatchedFromWatchLater: Boolean = false,
    /** subtitle/caption text weight (Flow's subtitle_bold) */
    val captionBold: Boolean = true,
    /** preferred audio language code, "" = original (Flow) */
    val preferredAudioLanguage: String = "",
    /** cap offered frame rates at 30 (Flow's limit_frame_rate_30) */
    val limitFrameRate30: Boolean = false,
    /** start videos paused (Flow's start_videos_paused) */
    val startVideosPaused: Boolean = false,
    /** opening a video enters fullscreen (Flow's open_videos_fullscreen) */
    val openVideosFullscreen: Boolean = false,
    /** muting pauses playback (Flow's pause_video_when_muted) */
    val pauseWhenMuted: Boolean = false,
    /** seconds rewound when resuming (Flow's resume_rewind_seconds) */
    val resumeRewindSec: Int = 0,
    /** minimum pause before a resume rewinds, seconds (Flow) */
    val resumeRewindMinPauseSec: Int = 0,
    /** Up next countdown before autoplay, seconds, 0 = default (Flow) */
    val autoplayCountdownSec: Int = 0,
    /** a queue/playlist advances automatically (Flow's queue_autoplay_enabled) */
    val queueAutoplayEnabled: Boolean = true,
    /** custom speed presets replace the built-in chips (Flow) */
    val customSpeedsEnabled: Boolean = false,
    /** comma-separated custom speed presets (Flow's custom_speed_presets) */
    val customSpeedPresets: String = "",
    /** continuous speed slider in the speed sheet (Flow's speed_slider_enabled) */
    val speedSliderEnabled: Boolean = true,
    /** hide watched Shorts in the Shorts feed (Flow's hide_watched_shorts) */
    val hideWatchedShorts: Boolean = false,
    /** muted previews in feeds (Flow's feed_autoplay) */
    val feedAutoplay: Boolean = true,
    /** focused search box on results (Flow's search_auto_keyboard) */
    val searchAutoKeyboard: Boolean = false,
    /** related videos column (Flow's show_related_videos; inverse of hideRelated) */
    val showRelatedVideos: Boolean = true,
    /** remember player brightness per video (Flow) */
    val rememberBrightnessEnabled: Boolean = false,
    /** premiere reminders (Flow's upcoming_video_reminders) */
    val upcomingVideoReminders: Boolean = false,
    /** notes ordering: "created" or "video" (Flow's notes_sort) */
    val notesSort: String = "created",
    /** private notes shown (Flow's notes) */
    val notesEnabled: Boolean = false,
    /** label paid promotions (Flow's paid_promotion_label) */
    val paidPromotionLabel: Boolean = false,
    /** ask about subtitle files per download (Flow) */
    val downloadAskEveryTime: Boolean = false,
    /** save a subtitle file with downloads (Flow's download_subtitle_file) */
    val downloadSubtitleFile: Boolean = false,
    /** fragment connections per download, 0 = 8 (Flow's download_threads) */
    val downloadThreads: Int = 0,
    /** downloads running at once, 0 = 3 (Flow's concurrent_downloads) */
    val concurrentDownloads: Int = 0,
    /** confirm before deleting a download (Flow's downloads_confirm_delete) */
    val downloadsConfirmDelete: Boolean = false,
    /** download a video when it is opened (Flow's auto_download_opened_videos) */
    val autoDownloadOpenedVideos: Boolean = false,
    /** download new subscription uploads automatically (Flow) */
    val channelAutoDownloadEnabled: Boolean = false,
    /** drop to a lower quality while the player is small (Flow) */
    val lowerQualityWhenSmall: Boolean = false,
    /** DeArrow badge on replaced thumbnails (Flow's dearrow_badge_enabled) */
    val dearrowBadgeEnabled: Boolean = false,
    /** DeArrow random frame fallback (Flow's dearrow_random_frame) */
    val dearrowRandomFrame: Boolean = true,
    /** start videos with SponsorBlock off (Flow's sb_start_off) */
    val sbStartOff: Boolean = false,
    /** show a submit-segment action (Flow's sb_submit_enabled) */
    val sbSubmitEnabled: Boolean = false,
    /** live chat panel (Flow's live_chat_enabled) */
    val liveChatEnabled: Boolean = true,
    /** update page at launch (Flow's update_page_on_launch) */
    val updatePageOnLaunch: Boolean = false,
    /** channel page opens on Videos (Flow's channel_opens_on_videos) */
    val channelOpensOnVideos: Boolean = true,
    /** watch-progress bars on cards (Flow's show_watch_progress) */
    val showWatchProgress: Boolean = true,
    /** channels whose feed never loads (Flow's hide_unplayable_subscriptions backing set) */
    val unplayableChannels: Set<String> = emptySet(),
    /** subscription feed-type filters for the All view (Flow's subscription_show_*) */
    val subscriptionShowVideos: Boolean = true,
    val subscriptionShowShorts: Boolean = true,
    val subscriptionShowLive: Boolean = true,
    val subscriptionShowUpcoming: Boolean = true,
    /** hide channels whose feed never loads (Flow's hide_unplayable_subscriptions) */
    val hideUnplayableSubscriptions: Boolean = false,
    /** minutes between background subscription checks, 0 = on open (Flow) */
    val subscriptionCheckIntervalMinutes: Int = 0,
    // Voice-over (internal TTS)
    val voiceOverLanguage: String = "ru",
    val voiceOverRate: Float = 1f,
    val voiceOverOriginalVolume: Float = 0.3f,
    val voiceOverAdaptiveRate: Boolean = true,
    val seekbarThumbnails: Boolean = true,
    val seekbarChapters: Boolean = true,
    val rotateToFullscreen: Boolean = true,
    val controlsTimeoutSec: Int = 3,
    val showTitleInPlayer: Boolean = true,
    val miniPlayerStyle: String = "classic",
    // Swipe controls
    val swipeBrightness: Boolean = true,
    val swipeVolume: Boolean = true,
    val swipeToDismissFullscreen: Boolean = true,
    // Shorts
    val shortsAutoAdvance: Boolean = false,
    val shortsFullscreen: Boolean = false,
    val shortsInRegularPlayer: Boolean = false,
    // SponsorBlock
    val sbEnabled: Boolean = true,
    val sbActions: Map<String, SegmentAction> = SbCategory.entries.associate { it.key to it.default },
    val sbShowToast: Boolean = true,
    val sbMinDuration: Float = 0f,
    val sbServer: String = "https://sponsor.ajay.app",
    val sbUserId: String = "",
    // Return YouTube Dislike
    val rydEnabled: Boolean = true,
    val rydPercentage: Boolean = false,
    val rydShorts: Boolean = true,
    // DeArrow
    val daTitles: Boolean = false,
    val daThumbnails: Boolean = false,
    val daServer: String = "https://sponsor.ajay.app",
    val daThumbServer: String = "https://dearrow-thumb.ajay.app",
    // Downloads
    val dlQuality: Int = 720,
    val dlAudioOnly: Boolean = false,
    val dlWifiOnly: Boolean = false,
    val dlPublicFolder: Boolean = true,
    // History & privacy
    val saveWatchHistory: Boolean = true,
    val saveSearchHistory: Boolean = true,
    // Network
    val ipv4Only: Boolean = false,
    val proxyType: String = "none",
    val proxyHost: String = "",
    val proxyPort: Int = 0,
    // Updates
    val checkUpdates: Boolean = true,
    val deleteApkAfterInstall: Boolean = true,
) {
    fun sbAction(c: SbCategory): SegmentAction = sbActions[c.key] ?: c.default
}

object K {
    val theme = stringPreferencesKey("theme")
    val amoled = booleanPreferencesKey("amoled")
    val dynamicColor = booleanPreferencesKey("dynamic_color")
    val accent = longPreferencesKey("accent")
    val roundedThumbnails = booleanPreferencesKey("rounded_thumbnails")
    val startPage = stringPreferencesKey("start_page")
    val gridColumns = intPreferencesKey("grid_columns")
    val showNavLabels = booleanPreferencesKey("show_nav_labels")
    val region = stringPreferencesKey("region")
    val contentLanguage = stringPreferencesKey("content_language")
    val homeFeed = stringPreferencesKey("home_feed")
    val hideShorts = booleanPreferencesKey("hide_shorts")
    val hideLive = booleanPreferencesKey("hide_live")
    val hideUpcoming = booleanPreferencesKey("hide_upcoming")
    val hideWatched = booleanPreferencesKey("hide_watched")
    val hideChannelAvatars = booleanPreferencesKey("hide_channel_avatars")
    val hideViewCounts = booleanPreferencesKey("hide_view_counts")
    val hideSubscriberCounts = booleanPreferencesKey("hide_subscriber_counts")
    val hideExplore = booleanPreferencesKey("hide_explore")
    val hideShortsNavButton = booleanPreferencesKey("hide_shorts_nav")
    val hideComments = booleanPreferencesKey("hide_comments")
    val hideRelated = booleanPreferencesKey("hide_related")
    val hideDescription = booleanPreferencesKey("hide_description")
    val hideChapters = booleanPreferencesKey("hide_chapters")
    val blockedKeywords = stringSetPreferencesKey("blocked_keywords")
    val dislikedVideos = stringSetPreferencesKey("disliked_videos")
    val notInterested = stringSetPreferencesKey("not_interested")
    val qualityWifi = intPreferencesKey("quality_wifi")
    val qualityMobile = intPreferencesKey("quality_mobile")
    val rememberQuality = booleanPreferencesKey("remember_quality")
    val lastQuality = intPreferencesKey("last_quality")
    val preferredCodec = stringPreferencesKey("preferred_codec")
    val audioOnly = booleanPreferencesKey("audio_only")
    val defaultSpeed = floatPreferencesKey("default_speed")
    val rememberSpeedPerChannel = booleanPreferencesKey("remember_speed_channel")
    val autoplayNext = booleanPreferencesKey("autoplay_next")
    val showEndScreens = booleanPreferencesKey("show_end_screens")
    val loop = booleanPreferencesKey("loop")
    val resumePlayback = booleanPreferencesKey("resume_playback")
    val backgroundPlay = booleanPreferencesKey("background_play")
    val autoPip = booleanPreferencesKey("auto_pip")
    val doubleTapSeekSec = intPreferencesKey("double_tap_seek")
    val holdForSpeed = booleanPreferencesKey("hold_for_speed")
    val holdSpeed = floatPreferencesKey("hold_speed")
    val forceOriginalAudio = booleanPreferencesKey("force_original_audio")
    val captionsByDefault = booleanPreferencesKey("captions_default")
    val captionLanguage = stringPreferencesKey("caption_language")
    val captionScale = floatPreferencesKey("caption_scale")
    val captionBackground = booleanPreferencesKey("caption_background")
    val captionDelayMs = intPreferencesKey("caption_delay_ms")
    val stableVolume = booleanPreferencesKey("stable_volume")
    val trimSilenceSec = intPreferencesKey("trim_silence_sec")
    val watchedThresholdPct = intPreferencesKey("watched_threshold_pct")
    val countImportedAsWatched = booleanPreferencesKey("count_imported_as_watched")
    val removeWatchedFromWatchLater = booleanPreferencesKey("remove_watched_from_watch_later")
    val captionBold = booleanPreferencesKey("caption_bold")
    val preferredAudioLanguage = stringPreferencesKey("preferred_audio_language")
    val limitFrameRate30 = booleanPreferencesKey("limit_frame_rate_30")
    val startVideosPaused = booleanPreferencesKey("start_videos_paused")
    val openVideosFullscreen = booleanPreferencesKey("open_videos_fullscreen")
    val pauseWhenMuted = booleanPreferencesKey("pause_video_when_muted")
    val resumeRewindSec = intPreferencesKey("resume_rewind_seconds")
    val resumeRewindMinPauseSec = intPreferencesKey("resume_rewind_min_pause_seconds")
    val autoplayCountdownSec = intPreferencesKey("autoplay_countdown_seconds")
    val queueAutoplayEnabled = booleanPreferencesKey("queue_autoplay_enabled")
    val customSpeedsEnabled = booleanPreferencesKey("custom_speeds_enabled")
    val customSpeedPresets = stringPreferencesKey("custom_speed_presets")
    val speedSliderEnabled = booleanPreferencesKey("speed_slider_enabled")
    val hideWatchedShorts = booleanPreferencesKey("hide_watched_shorts")
    val feedAutoplay = booleanPreferencesKey("feed_autoplay")
    val searchAutoKeyboard = booleanPreferencesKey("search_auto_keyboard")
    val showRelatedVideos = booleanPreferencesKey("show_related_videos")
    val rememberBrightnessEnabled = booleanPreferencesKey("remember_brightness_enabled")
    val upcomingVideoReminders = booleanPreferencesKey("upcoming_video_reminders")
    val notesSort = stringPreferencesKey("notes_sort")
    val notesEnabled = booleanPreferencesKey("notes_enabled")
    val paidPromotionLabel = booleanPreferencesKey("paid_promotion_label")
    val downloadAskEveryTime = booleanPreferencesKey("download_ask_every_time")
    val downloadSubtitleFile = booleanPreferencesKey("download_subtitle_file")
    val downloadThreads = intPreferencesKey("download_threads")
    val concurrentDownloads = intPreferencesKey("concurrent_downloads")
    val downloadsConfirmDelete = booleanPreferencesKey("downloads_confirm_delete")
    val autoDownloadOpenedVideos = booleanPreferencesKey("auto_download_opened_videos")
    val channelAutoDownloadEnabled = booleanPreferencesKey("channel_auto_download_enabled")
    val lowerQualityWhenSmall = booleanPreferencesKey("lower_quality_when_small")
    val dearrowBadgeEnabled = booleanPreferencesKey("dearrow_badge_enabled")
    val dearrowRandomFrame = booleanPreferencesKey("dearrow_random_frame")
    val sbStartOff = booleanPreferencesKey("sb_start_off")
    val sbSubmitEnabled = booleanPreferencesKey("sb_submit_enabled")
    val liveChatEnabled = booleanPreferencesKey("live_chat_enabled")
    val updatePageOnLaunch = booleanPreferencesKey("update_page_on_launch")
    val channelOpensOnVideos = booleanPreferencesKey("channel_opens_on_videos")
    val subscriptionShowVideos = booleanPreferencesKey("subscription_show_videos")
    val subscriptionShowShorts = booleanPreferencesKey("subscription_show_shorts")
    val subscriptionShowLive = booleanPreferencesKey("subscription_show_live")
    val subscriptionShowUpcoming = booleanPreferencesKey("subscription_show_upcoming")
    val hideUnplayableSubscriptions = booleanPreferencesKey("hide_unplayable_subscriptions")
    val subscriptionCheckIntervalMinutes = intPreferencesKey("subscription_check_interval_minutes")
    val showWatchProgress = booleanPreferencesKey("show_watch_progress")
    val unplayableChannels = stringSetPreferencesKey("unplayable_channels")
    val voiceOverLanguage = stringPreferencesKey("voiceover_language")
    val voiceOverRate = floatPreferencesKey("voiceover_rate")
    val voiceOverOriginalVolume = floatPreferencesKey("voiceover_original_volume")
    val voiceOverAdaptiveRate = booleanPreferencesKey("voiceover_adaptive_rate")
    val seekbarThumbnails = booleanPreferencesKey("seekbar_thumbnails")
    val seekbarChapters = booleanPreferencesKey("seekbar_chapters")
    val rotateToFullscreen = booleanPreferencesKey("rotate_fullscreen")
    val controlsTimeoutSec = intPreferencesKey("controls_timeout")
    val showTitleInPlayer = booleanPreferencesKey("show_title_player")
    val miniPlayerStyle = stringPreferencesKey("mini_player_style")
    val swipeBrightness = booleanPreferencesKey("swipe_brightness")
    val swipeVolume = booleanPreferencesKey("swipe_volume")
    val swipeToDismissFullscreen = booleanPreferencesKey("swipe_dismiss_fullscreen")
    val shortsAutoAdvance = booleanPreferencesKey("shorts_auto_advance")
    val shortsFullscreen = booleanPreferencesKey("shorts_fullscreen")
    val shortsInRegularPlayer = booleanPreferencesKey("shorts_regular_player")
    val sbEnabled = booleanPreferencesKey("sb_enabled")
    val sbActions = stringPreferencesKey("sb_actions")
    val sbShowToast = booleanPreferencesKey("sb_toast")
    val sbMinDuration = floatPreferencesKey("sb_min_duration")
    val sbServer = stringPreferencesKey("sb_server")
    val sbUserId = stringPreferencesKey("sb_user_id")
    val rydEnabled = booleanPreferencesKey("ryd_enabled")
    val rydPercentage = booleanPreferencesKey("ryd_percentage")
    val rydShorts = booleanPreferencesKey("ryd_shorts")
    val daTitles = booleanPreferencesKey("da_titles")
    val daThumbnails = booleanPreferencesKey("da_thumbnails")
    val daServer = stringPreferencesKey("da_server")
    val daThumbServer = stringPreferencesKey("da_thumb_server")
    val dlQuality = intPreferencesKey("dl_quality")
    val dlAudioOnly = booleanPreferencesKey("dl_audio_only")
    val dlWifiOnly = booleanPreferencesKey("dl_wifi_only")
    val dlPublicFolder = booleanPreferencesKey("dl_public_folder")
    val saveWatchHistory = booleanPreferencesKey("save_watch_history")
    val saveSearchHistory = booleanPreferencesKey("save_search_history")
    val ipv4Only = booleanPreferencesKey("ipv4_only")
    val proxyType = stringPreferencesKey("proxy_type")
    val proxyHost = stringPreferencesKey("proxy_host")
    val proxyPort = intPreferencesKey("proxy_port")
    val checkUpdates = booleanPreferencesKey("check_updates")
    val deleteApkAfterInstall = booleanPreferencesKey("delete_apk_after_install")
    fun speedFor(channelUrl: String) = floatPreferencesKey("speed:" + channelUrl.substringAfterLast('/'))
}

fun encodeSbActions(m: Map<String, SegmentAction>) = m.entries.joinToString(",") { "${it.key}:${it.value.name}" }

fun decodeSbActions(s: String?): Map<String, SegmentAction> {
    val base = SbCategory.entries.associate { it.key to it.default }.toMutableMap()
    s?.split(',')?.forEach { pair ->
        val k = pair.substringBefore(':')
        val v = runCatching { SegmentAction.valueOf(pair.substringAfter(':')) }.getOrNull()
        if (v != null && k.isNotBlank()) base[k] = v
    }
    return base
}

fun Preferences.toSettings(): AppSettings {
    val d = AppSettings()
    return AppSettings(
        theme = this[K.theme] ?: d.theme,
        amoled = this[K.amoled] ?: d.amoled,
        dynamicColor = this[K.dynamicColor] ?: d.dynamicColor,
        accent = this[K.accent] ?: d.accent,
        roundedThumbnails = this[K.roundedThumbnails] ?: d.roundedThumbnails,
        startPage = this[K.startPage] ?: d.startPage,
        gridColumns = this[K.gridColumns] ?: d.gridColumns,
        showNavLabels = this[K.showNavLabels] ?: d.showNavLabels,
        region = this[K.region] ?: d.region,
        contentLanguage = this[K.contentLanguage] ?: d.contentLanguage,
        homeFeed = this[K.homeFeed] ?: d.homeFeed,
        hideShorts = this[K.hideShorts] ?: d.hideShorts,
        hideLive = this[K.hideLive] ?: d.hideLive,
        hideUpcoming = this[K.hideUpcoming] ?: d.hideUpcoming,
        hideWatched = this[K.hideWatched] ?: d.hideWatched,
        hideChannelAvatars = this[K.hideChannelAvatars] ?: d.hideChannelAvatars,
        hideViewCounts = this[K.hideViewCounts] ?: d.hideViewCounts,
        hideSubscriberCounts = this[K.hideSubscriberCounts] ?: d.hideSubscriberCounts,
        hideExplore = this[K.hideExplore] ?: d.hideExplore,
        hideShortsNavButton = this[K.hideShortsNavButton] ?: d.hideShortsNavButton,
        hideComments = this[K.hideComments] ?: d.hideComments,
        hideRelated = this[K.hideRelated] ?: d.hideRelated,
        hideDescription = this[K.hideDescription] ?: d.hideDescription,
        hideChapters = this[K.hideChapters] ?: d.hideChapters,
        blockedKeywords = this[K.blockedKeywords] ?: d.blockedKeywords,
        dislikedVideos = this[K.dislikedVideos] ?: d.dislikedVideos,
        notInterested = this[K.notInterested] ?: d.notInterested,
        qualityWifi = this[K.qualityWifi] ?: d.qualityWifi,
        qualityMobile = this[K.qualityMobile] ?: d.qualityMobile,
        rememberQuality = this[K.rememberQuality] ?: d.rememberQuality,
        lastQuality = this[K.lastQuality] ?: d.lastQuality,
        preferredCodec = this[K.preferredCodec] ?: d.preferredCodec,
        audioOnly = this[K.audioOnly] ?: d.audioOnly,
        defaultSpeed = this[K.defaultSpeed] ?: d.defaultSpeed,
        rememberSpeedPerChannel = this[K.rememberSpeedPerChannel] ?: d.rememberSpeedPerChannel,
        autoplayNext = this[K.autoplayNext] ?: d.autoplayNext,
        showEndScreens = this[K.showEndScreens] ?: d.showEndScreens,
        loop = this[K.loop] ?: d.loop,
        resumePlayback = this[K.resumePlayback] ?: d.resumePlayback,
        backgroundPlay = this[K.backgroundPlay] ?: d.backgroundPlay,
        autoPip = this[K.autoPip] ?: d.autoPip,
        doubleTapSeekSec = this[K.doubleTapSeekSec] ?: d.doubleTapSeekSec,
        holdForSpeed = this[K.holdForSpeed] ?: d.holdForSpeed,
        holdSpeed = this[K.holdSpeed] ?: d.holdSpeed,
        forceOriginalAudio = this[K.forceOriginalAudio] ?: d.forceOriginalAudio,
        captionsByDefault = this[K.captionsByDefault] ?: d.captionsByDefault,
        captionLanguage = this[K.captionLanguage] ?: d.captionLanguage,
        captionScale = this[K.captionScale] ?: d.captionScale,
        captionBackground = this[K.captionBackground] ?: d.captionBackground,
        captionDelayMs = this[K.captionDelayMs] ?: d.captionDelayMs,
        stableVolume = this[K.stableVolume] ?: d.stableVolume,
        trimSilenceSec = this[K.trimSilenceSec] ?: d.trimSilenceSec,
        watchedThresholdPct = (this[K.watchedThresholdPct] ?: d.watchedThresholdPct).coerceIn(1, 100),
        countImportedAsWatched = this[K.countImportedAsWatched] ?: d.countImportedAsWatched,
        removeWatchedFromWatchLater = this[K.removeWatchedFromWatchLater] ?: d.removeWatchedFromWatchLater,
        captionBold = this[K.captionBold] ?: d.captionBold,
        preferredAudioLanguage = this[K.preferredAudioLanguage] ?: d.preferredAudioLanguage,
        limitFrameRate30 = this[K.limitFrameRate30] ?: d.limitFrameRate30,
        startVideosPaused = this[K.startVideosPaused] ?: d.startVideosPaused,
        openVideosFullscreen = this[K.openVideosFullscreen] ?: d.openVideosFullscreen,
        pauseWhenMuted = this[K.pauseWhenMuted] ?: d.pauseWhenMuted,
        resumeRewindSec = (this[K.resumeRewindSec] ?: d.resumeRewindSec).coerceIn(0, 60),
        resumeRewindMinPauseSec = (this[K.resumeRewindMinPauseSec] ?: d.resumeRewindMinPauseSec).coerceIn(0, 600),
        autoplayCountdownSec = (this[K.autoplayCountdownSec] ?: d.autoplayCountdownSec).coerceIn(0, 30),
        queueAutoplayEnabled = this[K.queueAutoplayEnabled] ?: d.queueAutoplayEnabled,
        customSpeedsEnabled = this[K.customSpeedsEnabled] ?: d.customSpeedsEnabled,
        customSpeedPresets = this[K.customSpeedPresets] ?: d.customSpeedPresets,
        speedSliderEnabled = this[K.speedSliderEnabled] ?: d.speedSliderEnabled,
        hideWatchedShorts = this[K.hideWatchedShorts] ?: d.hideWatchedShorts,
        feedAutoplay = this[K.feedAutoplay] ?: d.feedAutoplay,
        searchAutoKeyboard = this[K.searchAutoKeyboard] ?: d.searchAutoKeyboard,
        showRelatedVideos = this[K.showRelatedVideos] ?: d.showRelatedVideos,
        rememberBrightnessEnabled = this[K.rememberBrightnessEnabled] ?: d.rememberBrightnessEnabled,
        upcomingVideoReminders = this[K.upcomingVideoReminders] ?: d.upcomingVideoReminders,
        notesSort = this[K.notesSort] ?: d.notesSort,
        notesEnabled = this[K.notesEnabled] ?: d.notesEnabled,
        paidPromotionLabel = this[K.paidPromotionLabel] ?: d.paidPromotionLabel,
        downloadAskEveryTime = this[K.downloadAskEveryTime] ?: d.downloadAskEveryTime,
        downloadSubtitleFile = this[K.downloadSubtitleFile] ?: d.downloadSubtitleFile,
        downloadThreads = (this[K.downloadThreads] ?: d.downloadThreads).coerceIn(0, 16),
        concurrentDownloads = (this[K.concurrentDownloads] ?: d.concurrentDownloads).coerceIn(0, 8),
        downloadsConfirmDelete = this[K.downloadsConfirmDelete] ?: d.downloadsConfirmDelete,
        autoDownloadOpenedVideos = this[K.autoDownloadOpenedVideos] ?: d.autoDownloadOpenedVideos,
        channelAutoDownloadEnabled = this[K.channelAutoDownloadEnabled] ?: d.channelAutoDownloadEnabled,
        lowerQualityWhenSmall = this[K.lowerQualityWhenSmall] ?: d.lowerQualityWhenSmall,
        dearrowBadgeEnabled = this[K.dearrowBadgeEnabled] ?: d.dearrowBadgeEnabled,
        dearrowRandomFrame = this[K.dearrowRandomFrame] ?: d.dearrowRandomFrame,
        sbStartOff = this[K.sbStartOff] ?: d.sbStartOff,
        sbSubmitEnabled = this[K.sbSubmitEnabled] ?: d.sbSubmitEnabled,
        liveChatEnabled = this[K.liveChatEnabled] ?: d.liveChatEnabled,
        updatePageOnLaunch = this[K.updatePageOnLaunch] ?: d.updatePageOnLaunch,
        channelOpensOnVideos = this[K.channelOpensOnVideos] ?: d.channelOpensOnVideos,
        subscriptionShowVideos = this[K.subscriptionShowVideos] ?: d.subscriptionShowVideos,
        subscriptionShowShorts = this[K.subscriptionShowShorts] ?: d.subscriptionShowShorts,
        subscriptionShowLive = this[K.subscriptionShowLive] ?: d.subscriptionShowLive,
        subscriptionShowUpcoming = this[K.subscriptionShowUpcoming] ?: d.subscriptionShowUpcoming,
        hideUnplayableSubscriptions = this[K.hideUnplayableSubscriptions] ?: d.hideUnplayableSubscriptions,
        subscriptionCheckIntervalMinutes = (this[K.subscriptionCheckIntervalMinutes] ?: d.subscriptionCheckIntervalMinutes).coerceIn(0, 1440),
        showWatchProgress = this[K.showWatchProgress] ?: d.showWatchProgress,
        unplayableChannels = this[K.unplayableChannels] ?: d.unplayableChannels,
        voiceOverLanguage = this[K.voiceOverLanguage] ?: d.voiceOverLanguage,
        voiceOverRate = this[K.voiceOverRate] ?: d.voiceOverRate,
        voiceOverOriginalVolume = this[K.voiceOverOriginalVolume] ?: d.voiceOverOriginalVolume,
        voiceOverAdaptiveRate = this[K.voiceOverAdaptiveRate] ?: d.voiceOverAdaptiveRate,
        seekbarThumbnails = this[K.seekbarThumbnails] ?: d.seekbarThumbnails,
        seekbarChapters = this[K.seekbarChapters] ?: d.seekbarChapters,
        rotateToFullscreen = this[K.rotateToFullscreen] ?: d.rotateToFullscreen,
        controlsTimeoutSec = this[K.controlsTimeoutSec] ?: d.controlsTimeoutSec,
        showTitleInPlayer = this[K.showTitleInPlayer] ?: d.showTitleInPlayer,
        miniPlayerStyle = this[K.miniPlayerStyle] ?: d.miniPlayerStyle,
        swipeBrightness = this[K.swipeBrightness] ?: d.swipeBrightness,
        swipeVolume = this[K.swipeVolume] ?: d.swipeVolume,
        swipeToDismissFullscreen = this[K.swipeToDismissFullscreen] ?: d.swipeToDismissFullscreen,
        shortsAutoAdvance = this[K.shortsAutoAdvance] ?: d.shortsAutoAdvance,
        shortsFullscreen = this[K.shortsFullscreen] ?: d.shortsFullscreen,
        shortsInRegularPlayer = this[K.shortsInRegularPlayer] ?: d.shortsInRegularPlayer,
        sbEnabled = this[K.sbEnabled] ?: d.sbEnabled,
        sbActions = decodeSbActions(this[K.sbActions]),
        sbShowToast = this[K.sbShowToast] ?: d.sbShowToast,
        sbMinDuration = this[K.sbMinDuration] ?: d.sbMinDuration,
        sbServer = this[K.sbServer] ?: d.sbServer,
        sbUserId = this[K.sbUserId] ?: d.sbUserId,
        rydEnabled = this[K.rydEnabled] ?: d.rydEnabled,
        rydPercentage = this[K.rydPercentage] ?: d.rydPercentage,
        rydShorts = this[K.rydShorts] ?: d.rydShorts,
        daTitles = this[K.daTitles] ?: d.daTitles,
        daThumbnails = this[K.daThumbnails] ?: d.daThumbnails,
        daServer = this[K.daServer] ?: d.daServer,
        daThumbServer = this[K.daThumbServer] ?: d.daThumbServer,
        dlQuality = this[K.dlQuality] ?: d.dlQuality,
        dlAudioOnly = this[K.dlAudioOnly] ?: d.dlAudioOnly,
        dlWifiOnly = this[K.dlWifiOnly] ?: d.dlWifiOnly,
        dlPublicFolder = this[K.dlPublicFolder] ?: d.dlPublicFolder,
        saveWatchHistory = this[K.saveWatchHistory] ?: d.saveWatchHistory,
        saveSearchHistory = this[K.saveSearchHistory] ?: d.saveSearchHistory,
        ipv4Only = this[K.ipv4Only] ?: d.ipv4Only,
        proxyType = this[K.proxyType] ?: d.proxyType,
        proxyHost = this[K.proxyHost] ?: d.proxyHost,
        proxyPort = this[K.proxyPort] ?: d.proxyPort,
        checkUpdates = this[K.checkUpdates] ?: d.checkUpdates,
        deleteApkAfterInstall = this[K.deleteApkAfterInstall] ?: d.deleteApkAfterInstall,
    )
}

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private val store get() = context.dataStore

    /** Read once at start so the first frame already has the right theme. */
    private val initial: AppSettings = runBlocking { store.data.first().toSettings() }

    val settings: StateFlow<AppSettings> =
        store.data.map { it.toSettings() }.stateIn(scope, SharingStarted.Eagerly, initial)

    val current: AppSettings get() = settings.value

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    suspend fun setSbAction(category: SbCategory, action: SegmentAction) {
        val m = current.sbActions.toMutableMap().apply { put(category.key, action) }
        set(K.sbActions, encodeSbActions(m))
    }

    suspend fun channelSpeed(channelUrl: String): Float? = store.data.first()[K.speedFor(channelUrl)]

    suspend fun setChannelSpeed(channelUrl: String, speed: Float) = set(K.speedFor(channelUrl), speed)

    suspend fun resetAll() {
        store.edit { it.clear() }
    }

    /** All stored preferences, for a full backup. */
    suspend fun snapshot(): Map<String, Any> = store.data.first().asMap().mapKeys { it.key.name }

    suspend fun restore(values: Map<String, Any?>) {
        store.edit { prefs ->
            for ((name, v) in values) {
                when (v) {
                    is Boolean -> prefs[booleanPreferencesKey(name)] = v
                    is Int -> prefs[intPreferencesKey(name)] = v
                    is Long -> prefs[longPreferencesKey(name)] = v
                    is Float -> prefs[floatPreferencesKey(name)] = v
                    is String -> prefs[stringPreferencesKey(name)] = v
                    is Set<*> -> prefs[stringSetPreferencesKey(name)] = v.filterIsInstance<String>().toSet()
                }
            }
        }
    }
}
