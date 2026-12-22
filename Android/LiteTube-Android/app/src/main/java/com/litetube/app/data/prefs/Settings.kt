package com.litetube.app.data.prefs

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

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
    /** raise quiet videos toward the reference too (Flow's Stable Volume) */
    /** seconds of silence trimmed from the audio edges, 0 = off (Flow's Skip silence) */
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
    /** focused search box on results (Flow's search_auto_keyboard) */
    val searchAutoKeyboard: Boolean = false,
    /** related videos column (Flow's show_related_videos; inverse of hideRelated) */
    val showRelatedVideos: Boolean = true,
    /** remember player brightness per video (Flow) */
    /** premiere reminders (Flow's upcoming_video_reminders) */
    /** notes ordering: "created" or "video" (Flow's notes_sort) */
    /** private notes shown (Flow's notes) */
    /** label paid promotions (Flow's paid_promotion_label) */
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
    // Tier 2 (Flow port): remaining preferences
    val appLockEnabled: Boolean = false,
    val autoBackupFrequency: String = "",
    val aiListBlockEnabled: Boolean = false,
    val aiListWarnEnabled: Boolean = false,
    val aiListAllowed: Set<String> = emptySet(),
    val deepFlowActive: Boolean = false,
    val deepFlowOnSearch: Boolean = false,
    val deepFlowSaveHistory: Boolean = false,
    val deepFlowScrobble: Boolean = false,
    val commentsPreviewEnabled: Boolean = false,
    val commentGifsEnabled: Boolean = false,
    val commentGifsWifiOnly: Boolean = false,
    val timedCommentsFollow: Boolean = false,
    val videoCardMarkWatchedEnabled: Boolean = false,
    val videoCardActionsEnabled: Boolean = true,
    val videoCardStyle: String = "standard",
    val videoTitleMaxLines: Int = 0,
    val videoHashtagsAboveTitle: Boolean = false,
    val playlistSortOrder: String = "",
    val playlistListOrder: String = "",
    val relatedCardStyle: String = "",
    val showRelatedCollections: Boolean = true,
    val subsGroupsEnabled: Boolean = false,
    val subsPinnedChannels: Set<String> = emptySet(),
    /** "channelUrl|group" pairs (Flow's subs groups). */
    val channelGroups: Set<String> = emptySet(),
    val subsSortMode: String = "",
    val subsRefreshOnStartup: Boolean = false,
    val subsRefreshWhenOpened: Boolean = false,
    val subsUngroupedEnabled: Boolean = false,
    val subsFullWidthView: Boolean = false,
    val subsPostsChip: Boolean = false,
    val subsShowCheckedVideoCount: Boolean = false,
    val showChannelGroupBadges: Boolean = false,
    val homeChipsEnabled: Boolean = true,
    val homeNewVideosButtonEnabled: Boolean = false,
    val homeViewMode: String = "",
    val searchIsGridMode: Boolean = false,
    val channelWatchFilter: Boolean = false,
    val dateDisplayMode: String = "",
    val dateFormatStyle: String = "",
    val refreshHomeOnReselect: Boolean = false,
    val adaptivePlayerSizeEnabled: Boolean = false,
    val playerScrollAwayEnabled: Boolean = false,
    val groupedQualitySelectorEnabled: Boolean = false,
    val qualitySizesEnabled: Boolean = false,
    val fullscreenZoomToFill: Boolean = false,
    val controlsShowDelayMs: Int = 0,
    val seekBarDrag: Boolean = false,
    val seekIndicatorStyle: String = "",
    val doubleTapSeekZone: String = "",
    val waitForDoubleTap: Boolean = false,
    val scrubPreviewStyle: String = "",
    val shortsPlaybackSpeed: Float = 0.0f,
    val shortsCaptions: Boolean = false,
    val shortsPlaybackMode: String = "",
    val shortsBackgroundPlay: Boolean = false,
    val shortsPipEnabled: Boolean = false,
    val shortsQualityWifi: String = "",
    val shortsQualityCellular: String = "",
    val thumbnailQualityWifi: String = "",
    val thumbnailQualityCellular: String = "",
    val meteredWifiAsMobile: Boolean = false,
    val fallbackVideoCodec: String = "",
    val defaultDownloadCodec: String = "",
    val autoDownloadPlaylistAdditions: Boolean = false,
    val downloadDialogStyle: String = "",
    val downloadsStorageCard: Boolean = false,
    val keepPlayingAfterSwipe: Boolean = false,
    val resumeFromHeadphones: Boolean = false,
    val playDuringCalls: Boolean = false,
    val sleepTimerCloseAppOnExpiry: Boolean = false,
    val lockScreenPlayer: Boolean = false,
    val pinchZoomMode: String = "",
    val seekSwipeGesturesEnabled: Boolean = false,
    val chapterSkipGestureEnabled: Boolean = false,
    val gestureOverlayStyle: String = "",
    val sliderStyle: String = "",
    val playerHapticsEnabled: Boolean = false,
    val animationsIgnoreSystem: Boolean = false,
    val swipeGesturesEnabled: Boolean = false,
    val musicSideSwipes: Boolean = false,
    val musicSpeedSwipe: Boolean = false,
    val musicVolumeSwipe: Boolean = false,
    val speedSwipeSide: String = "",
    val speedSwipeStep: Float = 0.0f,
    val speedTwoFingerSwipe: Boolean = false,
    val holdSpeedSlide: Boolean = false,
    val moreVideosSwipeEnabled: Boolean = false,
    val overlayNextPrevEnabled: Boolean = true,
    val overlayLockModeEnabled: Boolean = true,
    val overlaySponsorblockEnabled: Boolean = true,
    val overlayCcEnabled: Boolean = true,
    val overlayPipEnabled: Boolean = true,
    val overlayCommentsEnabled: Boolean = true,
    val overlayFullscreenActionsEnabled: Boolean = true,
    val overlayAutoplayEnabled: Boolean = true,
    val overlaySleeptimerEnabled: Boolean = true,
    val overlaySpeedIndicatorEnabled: Boolean = true,
    val miniPlayerScale: Float = 0.0f,
    val miniPlayerShowNextPrevControls: Boolean = false,
    val miniPlayerShowSkipControls: Boolean = false,
    val miniCoverShape: String = "",
    val miniCoverShapes: String = "",
    val miniCoverPausedShape: String = "",
    // Voice-over (internal TTS)
    // Swipe controls
    // Shorts
    // SponsorBlock
    // Return YouTube Dislike
    // DeArrow
    // Downloads
    // History & privacy
    // Network
    // Updates
    val deepFlowExpireHours: Int = 0,
    var extras: AppSettingsExtras = AppSettingsExtras(),
) {
    // Accessors for the fields kept in [extras]; a JVM constructor stops at 255 arguments.
    var deepFlowStartedAtMs: Long
        get() = extras.deepFlowStartedAtMs
        set(value) { extras = extras.copy(deepFlowStartedAtMs = value) }

    var channelSpeeds: Map<String, Float>
        get() = extras.channelSpeeds
        set(value) { extras = extras.copy(channelSpeeds = value) }
    var channelCaptions: Map<String, Set<String>>
        get() = extras.channelCaptions
        set(value) { extras = extras.copy(channelCaptions = value) }
    var overlayVoiceOverEnabled: Boolean
        get() = extras.overlayVoiceOverEnabled
        set(value) { extras = extras.copy(overlayVoiceOverEnabled = value) }
    var swipeRightOpensComments: Boolean
        get() = extras.swipeRightOpensComments
        set(value) { extras = extras.copy(swipeRightOpensComments = value) }
    var incognito: Boolean
        get() = extras.incognito
        set(value) { extras = extras.copy(incognito = value) }
    var sleepFadeOut: Boolean
        get() = extras.sleepFadeOut
        set(value) { extras = extras.copy(sleepFadeOut = value) }
    var rememberCaptionsPerChannel: Boolean
        get() = extras.rememberCaptionsPerChannel
        set(value) { extras = extras.copy(rememberCaptionsPerChannel = value) }
    var miniBarProgress: Boolean
        get() = extras.miniBarProgress
        set(value) { extras = extras.copy(miniBarProgress = value) }
    var miniBarBackground: String
        get() = extras.miniBarBackground
        set(value) { extras = extras.copy(miniBarBackground = value) }
    var miniBarButtons: String
        get() = extras.miniBarButtons
        set(value) { extras = extras.copy(miniBarButtons = value) }
    var miniBarSwipeLeftAction: String
        get() = extras.miniBarSwipeLeftAction
        set(value) { extras = extras.copy(miniBarSwipeLeftAction = value) }
    var miniBarSwipeRightAction: String
        get() = extras.miniBarSwipeRightAction
        set(value) { extras = extras.copy(miniBarSwipeRightAction = value) }
    var queueSwipeLeftAction: String
        get() = extras.queueSwipeLeftAction
        set(value) { extras = extras.copy(queueSwipeLeftAction = value) }
    var queueSwipeRightAction: String
        get() = extras.queueSwipeRightAction
        set(value) { extras = extras.copy(queueSwipeRightAction = value) }
    var playlistSwipeLeftAction: String
        get() = extras.playlistSwipeLeftAction
        set(value) { extras = extras.copy(playlistSwipeLeftAction = value) }
    var playlistSwipeRightAction: String
        get() = extras.playlistSwipeRightAction
        set(value) { extras = extras.copy(playlistSwipeRightAction = value) }
    var notificationsEnabled: Boolean
        get() = extras.notificationsEnabled
        set(value) { extras = extras.copy(notificationsEnabled = value) }
    var notifDownloadsEnabled: Boolean
        get() = extras.notifDownloadsEnabled
        set(value) { extras = extras.copy(notifDownloadsEnabled = value) }
    var artworkCacheSizeMb: Int
        get() = extras.artworkCacheSizeMb
        set(value) { extras = extras.copy(artworkCacheSizeMb = value) }
    var playerSheetSpeed: Float
        get() = extras.playerSheetSpeed
        set(value) { extras = extras.copy(playerSheetSpeed = value) }
    var proxyUsername: String
        get() = extras.proxyUsername
        set(value) { extras = extras.copy(proxyUsername = value) }
    var proxyPassword: String
        get() = extras.proxyPassword
        set(value) { extras = extras.copy(proxyPassword = value) }
    var sbColorSponsor: String
        get() = extras.sbColorSponsor
        set(value) { extras = extras.copy(sbColorSponsor = value) }
    var dearrowThumbnailsOnly: Boolean
        get() = extras.dearrowThumbnailsOnly
        set(value) { extras = extras.copy(dearrowThumbnailsOnly = value) }
    var dearrowTitlesOnly: Boolean
        get() = extras.dearrowTitlesOnly
        set(value) { extras = extras.copy(dearrowTitlesOnly = value) }
    var voiceOverRate: Float
        get() = extras.voiceOverRate
        set(value) { extras = extras.copy(voiceOverRate = value) }
    var voiceOverOriginalVolume: Float
        get() = extras.voiceOverOriginalVolume
        set(value) { extras = extras.copy(voiceOverOriginalVolume = value) }
    var voiceOverAdaptiveRate: Boolean
        get() = extras.voiceOverAdaptiveRate
        set(value) { extras = extras.copy(voiceOverAdaptiveRate = value) }
    var seekbarThumbnails: Boolean
        get() = extras.seekbarThumbnails
        set(value) { extras = extras.copy(seekbarThumbnails = value) }
    var seekbarChapters: Boolean
        get() = extras.seekbarChapters
        set(value) { extras = extras.copy(seekbarChapters = value) }
    var rotateToFullscreen: Boolean
        get() = extras.rotateToFullscreen
        set(value) { extras = extras.copy(rotateToFullscreen = value) }
    var controlsTimeoutSec: Int
        get() = extras.controlsTimeoutSec
        set(value) { extras = extras.copy(controlsTimeoutSec = value) }
    var showTitleInPlayer: Boolean
        get() = extras.showTitleInPlayer
        set(value) { extras = extras.copy(showTitleInPlayer = value) }
    var miniPlayerStyle: String
        get() = extras.miniPlayerStyle
        set(value) { extras = extras.copy(miniPlayerStyle = value) }
    var swipeBrightness: Boolean
        get() = extras.swipeBrightness
        set(value) { extras = extras.copy(swipeBrightness = value) }
    var swipeVolume: Boolean
        get() = extras.swipeVolume
        set(value) { extras = extras.copy(swipeVolume = value) }
    var swipeToDismissFullscreen: Boolean
        get() = extras.swipeToDismissFullscreen
        set(value) { extras = extras.copy(swipeToDismissFullscreen = value) }
    var shortsAutoAdvance: Boolean
        get() = extras.shortsAutoAdvance
        set(value) { extras = extras.copy(shortsAutoAdvance = value) }
    var shortsFullscreen: Boolean
        get() = extras.shortsFullscreen
        set(value) { extras = extras.copy(shortsFullscreen = value) }
    var shortsInRegularPlayer: Boolean
        get() = extras.shortsInRegularPlayer
        set(value) { extras = extras.copy(shortsInRegularPlayer = value) }
    var sbEnabled: Boolean
        get() = extras.sbEnabled
        set(value) { extras = extras.copy(sbEnabled = value) }
    var sbActions: Map<String, SegmentAction>
        get() = extras.sbActions
        set(value) { extras = extras.copy(sbActions = value) }
    var sbShowToast: Boolean
        get() = extras.sbShowToast
        set(value) { extras = extras.copy(sbShowToast = value) }
    var sbMinDuration: Float
        get() = extras.sbMinDuration
        set(value) { extras = extras.copy(sbMinDuration = value) }
    var sbServer: String
        get() = extras.sbServer
        set(value) { extras = extras.copy(sbServer = value) }
    var sbUserId: String
        get() = extras.sbUserId
        set(value) { extras = extras.copy(sbUserId = value) }
    var rydEnabled: Boolean
        get() = extras.rydEnabled
        set(value) { extras = extras.copy(rydEnabled = value) }
    var rydPercentage: Boolean
        get() = extras.rydPercentage
        set(value) { extras = extras.copy(rydPercentage = value) }
    var rydShorts: Boolean
        get() = extras.rydShorts
        set(value) { extras = extras.copy(rydShorts = value) }
    var daTitles: Boolean
        get() = extras.daTitles
        set(value) { extras = extras.copy(daTitles = value) }
    var daThumbnails: Boolean
        get() = extras.daThumbnails
        set(value) { extras = extras.copy(daThumbnails = value) }
    var daServer: String
        get() = extras.daServer
        set(value) { extras = extras.copy(daServer = value) }
    var daThumbServer: String
        get() = extras.daThumbServer
        set(value) { extras = extras.copy(daThumbServer = value) }
    var dlQuality: Int
        get() = extras.dlQuality
        set(value) { extras = extras.copy(dlQuality = value) }
    var dlAudioOnly: Boolean
        get() = extras.dlAudioOnly
        set(value) { extras = extras.copy(dlAudioOnly = value) }
    var dlWifiOnly: Boolean
        get() = extras.dlWifiOnly
        set(value) { extras = extras.copy(dlWifiOnly = value) }
    var dlPublicFolder: Boolean
        get() = extras.dlPublicFolder
        set(value) { extras = extras.copy(dlPublicFolder = value) }
    var saveWatchHistory: Boolean
        get() = extras.saveWatchHistory
        set(value) { extras = extras.copy(saveWatchHistory = value) }
    var saveSearchHistory: Boolean
        get() = extras.saveSearchHistory
        set(value) { extras = extras.copy(saveSearchHistory = value) }
    var ipv4Only: Boolean
        get() = extras.ipv4Only
        set(value) { extras = extras.copy(ipv4Only = value) }
    var proxyType: String
        get() = extras.proxyType
        set(value) { extras = extras.copy(proxyType = value) }
    var proxyHost: String
        get() = extras.proxyHost
        set(value) { extras = extras.copy(proxyHost = value) }
    var proxyPort: Int
        get() = extras.proxyPort
        set(value) { extras = extras.copy(proxyPort = value) }
    var checkUpdates: Boolean
        get() = extras.checkUpdates
        set(value) { extras = extras.copy(checkUpdates = value) }
    var deleteApkAfterInstall: Boolean
        get() = extras.deleteApkAfterInstall
        set(value) { extras = extras.copy(deleteApkAfterInstall = value) }

    fun sbAction(c: SbCategory): SegmentAction = sbActions[c.key] ?: c.default

    /** Flow's Deep Flow, honoring deep_flow_expire_hours once a start stamp exists. */
    /** Group name for a channel URL, or null (Flow's subs groups). */
fun channelGroupOf(url: String): String? = channelGroups.firstOrNull { it.substringBefore('|') == url }?.substringAfter('|')?.ifBlank { null }

/** Distinct group names in use. */
val channelGroupNames: List<String> get() = channelGroups.mapNotNull { it.substringAfter('|', "").ifBlank { null } }.distinct().sorted()

fun isDeepFlowActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!deepFlowActive) return false
        if (deepFlowExpireHours > 0 && deepFlowStartedAtMs > 0) {
            return nowMs - deepFlowStartedAtMs < deepFlowExpireHours * 3_600_000L
        }
        return true
    }
}


/**
 * The settings that used to be body properties of [AppSettings]: they are kept in a data class
 * of their own because a JVM constructor stops at 255 arguments, and this way equality,
 * [AppSettings.copy] and hashCode see them.
 */
data class AppSettingsExtras(
    var deepFlowStartedAtMs: Long = 0L,
    var channelSpeeds: Map<String, Float> = emptyMap(),
    var channelCaptions: Map<String, Set<String>> = emptyMap(),
    var overlayVoiceOverEnabled: Boolean = false,
    var swipeRightOpensComments: Boolean = false,
    var incognito: Boolean = false,
    var sleepFadeOut: Boolean = false,
    var rememberCaptionsPerChannel: Boolean = false,
    var miniBarProgress: Boolean = true,
    var miniBarBackground: String = "",
    var miniBarButtons: String = "",
    var miniBarSwipeLeftAction: String = "",
    var miniBarSwipeRightAction: String = "",
    var queueSwipeLeftAction: String = "",
    var queueSwipeRightAction: String = "",
    var playlistSwipeLeftAction: String = "",
    var playlistSwipeRightAction: String = "",
    var notificationsEnabled: Boolean = false,
    var notifDownloadsEnabled: Boolean = false,
    var artworkCacheSizeMb: Int = 0,
    var playerSheetSpeed: Float = 0.0f,
    var proxyUsername: String = "",
    var proxyPassword: String = "",
    var sbColorSponsor: String = "",
    var dearrowThumbnailsOnly: Boolean = false,
    var dearrowTitlesOnly: Boolean = false,
    var voiceOverRate: Float = 1f,
    var voiceOverOriginalVolume: Float = 0.3f,
    var voiceOverAdaptiveRate: Boolean = true,
    var seekbarThumbnails: Boolean = true,
    var seekbarChapters: Boolean = true,
    var rotateToFullscreen: Boolean = true,
    var controlsTimeoutSec: Int = 3,
    var showTitleInPlayer: Boolean = true,
    var miniPlayerStyle: String = "classic",
    var swipeBrightness: Boolean = true,
    var swipeVolume: Boolean = true,
    var swipeToDismissFullscreen: Boolean = true,
    var shortsAutoAdvance: Boolean = false,
    var shortsFullscreen: Boolean = false,
    var shortsInRegularPlayer: Boolean = false,
    var sbEnabled: Boolean = true,
    var sbActions: Map<String, SegmentAction> = SbCategory.entries.associate { it.key to it.default },
    var sbShowToast: Boolean = true,
    var sbMinDuration: Float = 0f,
    var sbServer: String = "https://sponsor.ajay.app",
    var sbUserId: String = "",
    var rydEnabled: Boolean = true,
    var rydPercentage: Boolean = false,
    var rydShorts: Boolean = true,
    var daTitles: Boolean = false,
    var daThumbnails: Boolean = false,
    var daServer: String = "https://sponsor.ajay.app",
    var daThumbServer: String = "https://dearrow-thumb.ajay.app",
    var dlQuality: Int = 720,
    var dlAudioOnly: Boolean = false,
    var dlWifiOnly: Boolean = false,
    var dlPublicFolder: Boolean = true,
    var saveWatchHistory: Boolean = true,
    var saveSearchHistory: Boolean = true,
    var ipv4Only: Boolean = false,
    var proxyType: String = "none",
    var proxyHost: String = "",
    var proxyPort: Int = 0,
    var checkUpdates: Boolean = true,
    var deleteApkAfterInstall: Boolean = true,
)

object K {
    val deepFlowExpireHours = intPreferencesKey("deep_flow_expire_hours")
    val deepFlowStartedAtMs = longPreferencesKey("deep_flow_started_at_ms")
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
    val rememberCaptionsPerChannel = booleanPreferencesKey("remember_captions_channel")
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
    val searchAutoKeyboard = booleanPreferencesKey("search_auto_keyboard")
    val showRelatedVideos = booleanPreferencesKey("show_related_videos")
    val downloadAskEveryTime = booleanPreferencesKey("download_ask_every_time")
    val downloadSubtitleFile = booleanPreferencesKey("download_subtitle_file")
    val downloadThreads = intPreferencesKey("download_threads")
    val concurrentDownloads = intPreferencesKey("concurrent_downloads")
    val downloadsConfirmDelete = booleanPreferencesKey("downloads_confirm_delete")
    val autoDownloadOpenedVideos = booleanPreferencesKey("auto_download_opened_videos")
    val channelAutoDownloadEnabled = booleanPreferencesKey("channel_auto_download_enabled")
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
    val appLockEnabled = booleanPreferencesKey("app_lock_enabled")
    val autoBackupFrequency = stringPreferencesKey("auto_backup_frequency")
    val aiListBlockEnabled = booleanPreferencesKey("ai_list_block_enabled")
    val aiListWarnEnabled = booleanPreferencesKey("ai_list_warn_enabled")
    val aiListAllowed = stringSetPreferencesKey("ai_list_allowed")
    val deepFlowActive = booleanPreferencesKey("deep_flow_active")
    val deepFlowOnSearch = booleanPreferencesKey("deep_flow_on_search")
    val deepFlowSaveHistory = booleanPreferencesKey("deep_flow_save_history")
    val deepFlowScrobble = booleanPreferencesKey("deep_flow_scrobble")
    val commentsPreviewEnabled = booleanPreferencesKey("comments_preview_enabled")
    val commentGifsEnabled = booleanPreferencesKey("comment_gifs_enabled")
    val commentGifsWifiOnly = booleanPreferencesKey("comment_gifs_wifi_only")
    val timedCommentsFollow = booleanPreferencesKey("timed_comments_follow")
    val videoCardMarkWatchedEnabled = booleanPreferencesKey("video_card_mark_watched_enabled")
    val videoCardActionsEnabled = booleanPreferencesKey("video_card_actions_enabled")
    val videoCardStyle = stringPreferencesKey("video_card_style")
    val videoTitleMaxLines = intPreferencesKey("video_title_max_lines")
    val videoHashtagsAboveTitle = booleanPreferencesKey("video_hashtags_above_title")
    val playlistSortOrder = stringPreferencesKey("playlist_sort_order")
    val playlistListOrder = stringPreferencesKey("playlist_list_order")
    val relatedCardStyle = stringPreferencesKey("related_card_style")
    val showRelatedCollections = booleanPreferencesKey("show_related_collections")
    val subsGroupsEnabled = booleanPreferencesKey("subs_groups_enabled")
    val subsPinnedChannels = stringSetPreferencesKey("subs_pinned_channels")
val channelGroups = stringSetPreferencesKey("channel_groups")
    val subsSortMode = stringPreferencesKey("subs_sort_mode")
    val subsRefreshOnStartup = booleanPreferencesKey("subs_refresh_on_startup")
    val subsRefreshWhenOpened = booleanPreferencesKey("subs_refresh_when_opened")
    val subsUngroupedEnabled = booleanPreferencesKey("subs_ungrouped_enabled")
    val subsFullWidthView = booleanPreferencesKey("subs_full_width_view")
    val subsPostsChip = booleanPreferencesKey("subs_posts_chip")
    val subsShowCheckedVideoCount = booleanPreferencesKey("subs_show_checked_video_count")
    val showChannelGroupBadges = booleanPreferencesKey("show_channel_group_badges")
    val homeChipsEnabled = booleanPreferencesKey("home_chips_enabled")
    val homeNewVideosButtonEnabled = booleanPreferencesKey("home_new_videos_button_enabled")
    val homeViewMode = stringPreferencesKey("home_view_mode")
    val searchIsGridMode = booleanPreferencesKey("search_is_grid_mode")
    val channelWatchFilter = booleanPreferencesKey("channel_watch_filter")
    val dateDisplayMode = stringPreferencesKey("date_display_mode")
    val dateFormatStyle = stringPreferencesKey("date_format_style")
    val refreshHomeOnReselect = booleanPreferencesKey("refresh_home_on_reselect")
    val adaptivePlayerSizeEnabled = booleanPreferencesKey("adaptive_player_size_enabled")
    val playerScrollAwayEnabled = booleanPreferencesKey("player_scroll_away_enabled")
    val groupedQualitySelectorEnabled = booleanPreferencesKey("grouped_quality_selector_enabled")
    val qualitySizesEnabled = booleanPreferencesKey("quality_sizes_enabled")
    val fullscreenZoomToFill = booleanPreferencesKey("fullscreen_zoom_to_fill")
    val controlsShowDelayMs = intPreferencesKey("controls_show_delay_ms")
    val seekBarDrag = booleanPreferencesKey("seek_bar_drag")
    val seekIndicatorStyle = stringPreferencesKey("seek_indicator_style")
    val doubleTapSeekZone = stringPreferencesKey("double_tap_seek_zone")
    val waitForDoubleTap = booleanPreferencesKey("wait_for_double_tap")
    val scrubPreviewStyle = stringPreferencesKey("scrub_preview_style")
    val shortsPlaybackSpeed = floatPreferencesKey("shorts_playback_speed")
    val shortsCaptions = booleanPreferencesKey("shorts_captions")
    val shortsPlaybackMode = stringPreferencesKey("shorts_playback_mode")
    val shortsBackgroundPlay = booleanPreferencesKey("shorts_background_play")
    val shortsPipEnabled = booleanPreferencesKey("shorts_pip_enabled")
    val shortsQualityWifi = stringPreferencesKey("shorts_quality_wifi")
    val shortsQualityCellular = stringPreferencesKey("shorts_quality_cellular")
    val thumbnailQualityWifi = stringPreferencesKey("thumbnail_quality_wifi")
    val thumbnailQualityCellular = stringPreferencesKey("thumbnail_quality_cellular")
    val meteredWifiAsMobile = booleanPreferencesKey("metered_wifi_as_mobile")
    val fallbackVideoCodec = stringPreferencesKey("fallback_video_codec")
    val defaultDownloadCodec = stringPreferencesKey("default_download_codec")
    val autoDownloadPlaylistAdditions = booleanPreferencesKey("auto_download_playlist_additions")
    val downloadDialogStyle = stringPreferencesKey("download_dialog_style")
    val downloadsStorageCard = booleanPreferencesKey("downloads_storage_card")
    val keepPlayingAfterSwipe = booleanPreferencesKey("keep_playing_after_swipe")
    val resumeFromHeadphones = booleanPreferencesKey("resume_from_headphones")
    val playDuringCalls = booleanPreferencesKey("play_during_calls")
    val sleepTimerCloseAppOnExpiry = booleanPreferencesKey("sleep_timer_close_app_on_expiry")
    val lockScreenPlayer = booleanPreferencesKey("lock_screen_player")
    val pinchZoomMode = stringPreferencesKey("pinch_zoom_mode")
    val seekSwipeGesturesEnabled = booleanPreferencesKey("seek_swipe_gestures_enabled")
    val swipeRightOpensComments = booleanPreferencesKey("swipe_right_opens_comments")
    val incognito = booleanPreferencesKey("incognito")
    val sleepFadeOut = booleanPreferencesKey("sleep_fade_out")
    val chapterSkipGestureEnabled = booleanPreferencesKey("chapter_skip_gesture_enabled")
    val gestureOverlayStyle = stringPreferencesKey("gesture_overlay_style")
    val sliderStyle = stringPreferencesKey("slider_style")
    val playerHapticsEnabled = booleanPreferencesKey("player_haptics_enabled")
    val animationsIgnoreSystem = booleanPreferencesKey("animations_ignore_system")
    val swipeGesturesEnabled = booleanPreferencesKey("swipe_gestures_enabled")
val musicSideSwipes = booleanPreferencesKey("music_side_swipes")
val musicSpeedSwipe = booleanPreferencesKey("music_speed_swipe")
val musicVolumeSwipe = booleanPreferencesKey("music_volume_swipe")
    val speedSwipeSide = stringPreferencesKey("speed_swipe_side")
    val speedSwipeStep = floatPreferencesKey("speed_swipe_step")
    val speedTwoFingerSwipe = booleanPreferencesKey("speed_two_finger_swipe")
    val holdSpeedSlide = booleanPreferencesKey("hold_speed_slide")
    val moreVideosSwipeEnabled = booleanPreferencesKey("more_videos_swipe_enabled")
    val overlayNextPrevEnabled = booleanPreferencesKey("overlay_next_prev_enabled")
    val overlayLockModeEnabled = booleanPreferencesKey("overlay_lock_mode_enabled")
    val overlaySponsorblockEnabled = booleanPreferencesKey("overlay_sponsorblock_enabled")
    val overlayCcEnabled = booleanPreferencesKey("overlay_cc_enabled")
    val overlayPipEnabled = booleanPreferencesKey("overlay_pip_enabled")
    val overlayCommentsEnabled = booleanPreferencesKey("overlay_comments_enabled")
    val overlayFullscreenActionsEnabled = booleanPreferencesKey("overlay_fullscreen_actions_enabled")
    val overlayAutoplayEnabled = booleanPreferencesKey("overlay_autoplay_enabled")
    val overlaySleeptimerEnabled = booleanPreferencesKey("overlay_sleeptimer_enabled")
    val overlaySpeedIndicatorEnabled = booleanPreferencesKey("overlay_speed_indicator_enabled")
    val overlayVoiceOverEnabled = booleanPreferencesKey("overlay_voiceover_enabled")
    val miniPlayerScale = floatPreferencesKey("mini_player_scale")
    val miniPlayerShowNextPrevControls = booleanPreferencesKey("mini_player_show_next_prev_controls")
    val miniPlayerShowSkipControls = booleanPreferencesKey("mini_player_show_skip_controls")
    val miniCoverShape = stringPreferencesKey("mini_cover_shape")
    val miniCoverShapes = stringPreferencesKey("mini_cover_shapes")
    val miniCoverPausedShape = stringPreferencesKey("mini_cover_paused_shape")
    val miniBarProgress = booleanPreferencesKey("mini_bar_progress")
    val miniBarBackground = stringPreferencesKey("mini_bar_background")
    val miniBarButtons = stringPreferencesKey("mini_bar_buttons")
    val miniBarSwipeLeftAction = stringPreferencesKey("mini_bar_swipe_left_action")
    val miniBarSwipeRightAction = stringPreferencesKey("mini_bar_swipe_right_action")
    val queueSwipeLeftAction = stringPreferencesKey("queue_swipe_left_action")
    val queueSwipeRightAction = stringPreferencesKey("queue_swipe_right_action")
    val playlistSwipeLeftAction = stringPreferencesKey("playlist_swipe_left_action")
    val playlistSwipeRightAction = stringPreferencesKey("playlist_swipe_right_action")
    val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
    val notifDownloadsEnabled = booleanPreferencesKey("notif_downloads_enabled")
    val artworkCacheSizeMb = intPreferencesKey("artwork_cache_size_mb")
    val playerSheetSpeed = floatPreferencesKey("player_sheet_speed")
    val proxyUsername = stringPreferencesKey("proxy_username")
    val proxyPassword = stringPreferencesKey("proxy_password")
    val sbColorSponsor = stringPreferencesKey("sb_color_sponsor")
    val dearrowThumbnailsOnly = booleanPreferencesKey("dearrow_thumbnails_only")
    val dearrowTitlesOnly = booleanPreferencesKey("dearrow_titles_only")
    val showWatchProgress = booleanPreferencesKey("show_watch_progress")
    val unplayableChannels = stringSetPreferencesKey("unplayable_channels")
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
    fun captionFor(channelUrl: String) = stringSetPreferencesKey("caption:" + channelUrl.substringAfterLast('/'))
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
    val prefs = this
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
        searchAutoKeyboard = this[K.searchAutoKeyboard] ?: d.searchAutoKeyboard,
        showRelatedVideos = this[K.showRelatedVideos] ?: d.showRelatedVideos,
        downloadAskEveryTime = this[K.downloadAskEveryTime] ?: d.downloadAskEveryTime,
        downloadSubtitleFile = this[K.downloadSubtitleFile] ?: d.downloadSubtitleFile,
        downloadThreads = (this[K.downloadThreads] ?: d.downloadThreads).coerceIn(0, 16),
        concurrentDownloads = (this[K.concurrentDownloads] ?: d.concurrentDownloads).coerceIn(0, 8),
        downloadsConfirmDelete = this[K.downloadsConfirmDelete] ?: d.downloadsConfirmDelete,
        autoDownloadOpenedVideos = this[K.autoDownloadOpenedVideos] ?: d.autoDownloadOpenedVideos,
        channelAutoDownloadEnabled = this[K.channelAutoDownloadEnabled] ?: d.channelAutoDownloadEnabled,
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
        appLockEnabled = this[K.appLockEnabled] ?: d.appLockEnabled,
        autoBackupFrequency = this[K.autoBackupFrequency] ?: d.autoBackupFrequency,
        aiListBlockEnabled = this[K.aiListBlockEnabled] ?: d.aiListBlockEnabled,
        aiListWarnEnabled = this[K.aiListWarnEnabled] ?: d.aiListWarnEnabled,
        aiListAllowed = this[K.aiListAllowed] ?: d.aiListAllowed,
        deepFlowActive = this[K.deepFlowActive] ?: d.deepFlowActive,
        deepFlowExpireHours = this[K.deepFlowExpireHours] ?: d.deepFlowExpireHours,
        deepFlowOnSearch = this[K.deepFlowOnSearch] ?: d.deepFlowOnSearch,
        deepFlowSaveHistory = this[K.deepFlowSaveHistory] ?: d.deepFlowSaveHistory,
        deepFlowScrobble = this[K.deepFlowScrobble] ?: d.deepFlowScrobble,
        commentsPreviewEnabled = this[K.commentsPreviewEnabled] ?: d.commentsPreviewEnabled,
        commentGifsEnabled = this[K.commentGifsEnabled] ?: d.commentGifsEnabled,
        commentGifsWifiOnly = this[K.commentGifsWifiOnly] ?: d.commentGifsWifiOnly,
        timedCommentsFollow = this[K.timedCommentsFollow] ?: d.timedCommentsFollow,
        videoCardMarkWatchedEnabled = this[K.videoCardMarkWatchedEnabled] ?: d.videoCardMarkWatchedEnabled,
        videoCardActionsEnabled = this[K.videoCardActionsEnabled] ?: d.videoCardActionsEnabled,
        videoCardStyle = this[K.videoCardStyle] ?: d.videoCardStyle,
        videoTitleMaxLines = this[K.videoTitleMaxLines] ?: d.videoTitleMaxLines,
        videoHashtagsAboveTitle = this[K.videoHashtagsAboveTitle] ?: d.videoHashtagsAboveTitle,
        playlistSortOrder = this[K.playlistSortOrder] ?: d.playlistSortOrder,
        playlistListOrder = this[K.playlistListOrder] ?: d.playlistListOrder,
        relatedCardStyle = this[K.relatedCardStyle] ?: d.relatedCardStyle,
        showRelatedCollections = this[K.showRelatedCollections] ?: d.showRelatedCollections,
        subsGroupsEnabled = this[K.subsGroupsEnabled] ?: d.subsGroupsEnabled,
        subsPinnedChannels = this[K.subsPinnedChannels] ?: d.subsPinnedChannels,
channelGroups = this[K.channelGroups] ?: d.channelGroups,
        subsSortMode = this[K.subsSortMode] ?: d.subsSortMode,
        subsRefreshOnStartup = this[K.subsRefreshOnStartup] ?: d.subsRefreshOnStartup,
        subsRefreshWhenOpened = this[K.subsRefreshWhenOpened] ?: d.subsRefreshWhenOpened,
        subsUngroupedEnabled = this[K.subsUngroupedEnabled] ?: d.subsUngroupedEnabled,
        subsFullWidthView = this[K.subsFullWidthView] ?: d.subsFullWidthView,
        subsPostsChip = this[K.subsPostsChip] ?: d.subsPostsChip,
        subsShowCheckedVideoCount = this[K.subsShowCheckedVideoCount] ?: d.subsShowCheckedVideoCount,
        showChannelGroupBadges = this[K.showChannelGroupBadges] ?: d.showChannelGroupBadges,
        homeChipsEnabled = this[K.homeChipsEnabled] ?: d.homeChipsEnabled,
        homeNewVideosButtonEnabled = this[K.homeNewVideosButtonEnabled] ?: d.homeNewVideosButtonEnabled,
        homeViewMode = this[K.homeViewMode] ?: d.homeViewMode,
        searchIsGridMode = this[K.searchIsGridMode] ?: d.searchIsGridMode,
        channelWatchFilter = this[K.channelWatchFilter] ?: d.channelWatchFilter,
        dateDisplayMode = this[K.dateDisplayMode] ?: d.dateDisplayMode,
        dateFormatStyle = this[K.dateFormatStyle] ?: d.dateFormatStyle,
        refreshHomeOnReselect = this[K.refreshHomeOnReselect] ?: d.refreshHomeOnReselect,
        adaptivePlayerSizeEnabled = this[K.adaptivePlayerSizeEnabled] ?: d.adaptivePlayerSizeEnabled,
        playerScrollAwayEnabled = this[K.playerScrollAwayEnabled] ?: d.playerScrollAwayEnabled,
        groupedQualitySelectorEnabled = this[K.groupedQualitySelectorEnabled] ?: d.groupedQualitySelectorEnabled,
        qualitySizesEnabled = this[K.qualitySizesEnabled] ?: d.qualitySizesEnabled,
        fullscreenZoomToFill = this[K.fullscreenZoomToFill] ?: d.fullscreenZoomToFill,
        controlsShowDelayMs = this[K.controlsShowDelayMs] ?: d.controlsShowDelayMs,
        seekBarDrag = this[K.seekBarDrag] ?: d.seekBarDrag,
        seekIndicatorStyle = this[K.seekIndicatorStyle] ?: d.seekIndicatorStyle,
        doubleTapSeekZone = this[K.doubleTapSeekZone] ?: d.doubleTapSeekZone,
        waitForDoubleTap = this[K.waitForDoubleTap] ?: d.waitForDoubleTap,
        scrubPreviewStyle = this[K.scrubPreviewStyle] ?: d.scrubPreviewStyle,
        shortsPlaybackSpeed = this[K.shortsPlaybackSpeed] ?: d.shortsPlaybackSpeed,
        shortsCaptions = this[K.shortsCaptions] ?: d.shortsCaptions,
        shortsPlaybackMode = this[K.shortsPlaybackMode] ?: d.shortsPlaybackMode,
        shortsBackgroundPlay = this[K.shortsBackgroundPlay] ?: d.shortsBackgroundPlay,
        shortsPipEnabled = this[K.shortsPipEnabled] ?: d.shortsPipEnabled,
        shortsQualityWifi = this[K.shortsQualityWifi] ?: d.shortsQualityWifi,
        shortsQualityCellular = this[K.shortsQualityCellular] ?: d.shortsQualityCellular,
        thumbnailQualityWifi = this[K.thumbnailQualityWifi] ?: d.thumbnailQualityWifi,
        thumbnailQualityCellular = this[K.thumbnailQualityCellular] ?: d.thumbnailQualityCellular,
        meteredWifiAsMobile = this[K.meteredWifiAsMobile] ?: d.meteredWifiAsMobile,
        fallbackVideoCodec = this[K.fallbackVideoCodec] ?: d.fallbackVideoCodec,
        defaultDownloadCodec = this[K.defaultDownloadCodec] ?: d.defaultDownloadCodec,
        autoDownloadPlaylistAdditions = this[K.autoDownloadPlaylistAdditions] ?: d.autoDownloadPlaylistAdditions,
        downloadDialogStyle = this[K.downloadDialogStyle] ?: d.downloadDialogStyle,
        downloadsStorageCard = this[K.downloadsStorageCard] ?: d.downloadsStorageCard,
        keepPlayingAfterSwipe = this[K.keepPlayingAfterSwipe] ?: d.keepPlayingAfterSwipe,
        resumeFromHeadphones = this[K.resumeFromHeadphones] ?: d.resumeFromHeadphones,
        playDuringCalls = this[K.playDuringCalls] ?: d.playDuringCalls,
        sleepTimerCloseAppOnExpiry = this[K.sleepTimerCloseAppOnExpiry] ?: d.sleepTimerCloseAppOnExpiry,
        lockScreenPlayer = this[K.lockScreenPlayer] ?: d.lockScreenPlayer,
        pinchZoomMode = this[K.pinchZoomMode] ?: d.pinchZoomMode,
        seekSwipeGesturesEnabled = this[K.seekSwipeGesturesEnabled] ?: d.seekSwipeGesturesEnabled,
        chapterSkipGestureEnabled = this[K.chapterSkipGestureEnabled] ?: d.chapterSkipGestureEnabled,
        gestureOverlayStyle = this[K.gestureOverlayStyle] ?: d.gestureOverlayStyle,
        sliderStyle = this[K.sliderStyle] ?: d.sliderStyle,
        playerHapticsEnabled = this[K.playerHapticsEnabled] ?: d.playerHapticsEnabled,
        animationsIgnoreSystem = this[K.animationsIgnoreSystem] ?: d.animationsIgnoreSystem,
        swipeGesturesEnabled = this[K.swipeGesturesEnabled] ?: d.swipeGesturesEnabled,
musicSideSwipes = this[K.musicSideSwipes] ?: d.musicSideSwipes,
musicSpeedSwipe = this[K.musicSpeedSwipe] ?: d.musicSpeedSwipe,
musicVolumeSwipe = this[K.musicVolumeSwipe] ?: d.musicVolumeSwipe,
        speedSwipeSide = this[K.speedSwipeSide] ?: d.speedSwipeSide,
        speedSwipeStep = this[K.speedSwipeStep] ?: d.speedSwipeStep,
        speedTwoFingerSwipe = this[K.speedTwoFingerSwipe] ?: d.speedTwoFingerSwipe,
        holdSpeedSlide = this[K.holdSpeedSlide] ?: d.holdSpeedSlide,
        moreVideosSwipeEnabled = this[K.moreVideosSwipeEnabled] ?: d.moreVideosSwipeEnabled,
        overlayNextPrevEnabled = this[K.overlayNextPrevEnabled] ?: d.overlayNextPrevEnabled,
        overlayLockModeEnabled = this[K.overlayLockModeEnabled] ?: d.overlayLockModeEnabled,
        overlaySponsorblockEnabled = this[K.overlaySponsorblockEnabled] ?: d.overlaySponsorblockEnabled,
        overlayCcEnabled = this[K.overlayCcEnabled] ?: d.overlayCcEnabled,
        overlayPipEnabled = this[K.overlayPipEnabled] ?: d.overlayPipEnabled,
        overlayCommentsEnabled = this[K.overlayCommentsEnabled] ?: d.overlayCommentsEnabled,
        overlayFullscreenActionsEnabled = this[K.overlayFullscreenActionsEnabled] ?: d.overlayFullscreenActionsEnabled,
        overlayAutoplayEnabled = this[K.overlayAutoplayEnabled] ?: d.overlayAutoplayEnabled,
        overlaySleeptimerEnabled = this[K.overlaySleeptimerEnabled] ?: d.overlaySleeptimerEnabled,
        overlaySpeedIndicatorEnabled = this[K.overlaySpeedIndicatorEnabled] ?: d.overlaySpeedIndicatorEnabled,
        miniPlayerScale = this[K.miniPlayerScale] ?: d.miniPlayerScale,
        miniPlayerShowNextPrevControls = this[K.miniPlayerShowNextPrevControls] ?: d.miniPlayerShowNextPrevControls,
        miniPlayerShowSkipControls = this[K.miniPlayerShowSkipControls] ?: d.miniPlayerShowSkipControls,
        miniCoverShape = this[K.miniCoverShape] ?: d.miniCoverShape,
        miniCoverShapes = this[K.miniCoverShapes] ?: d.miniCoverShapes,
        miniCoverPausedShape = this[K.miniCoverPausedShape] ?: d.miniCoverPausedShape,
        showWatchProgress = this[K.showWatchProgress] ?: d.showWatchProgress,
        unplayableChannels = this[K.unplayableChannels] ?: d.unplayableChannels,
    ).apply {
        miniBarProgress = prefs[K.miniBarProgress] ?: d.miniBarProgress
        miniBarBackground = prefs[K.miniBarBackground] ?: d.miniBarBackground
        miniBarButtons = prefs[K.miniBarButtons] ?: d.miniBarButtons
        miniBarSwipeLeftAction = prefs[K.miniBarSwipeLeftAction] ?: d.miniBarSwipeLeftAction
        miniBarSwipeRightAction = prefs[K.miniBarSwipeRightAction] ?: d.miniBarSwipeRightAction
        queueSwipeLeftAction = prefs[K.queueSwipeLeftAction] ?: d.queueSwipeLeftAction
        queueSwipeRightAction = prefs[K.queueSwipeRightAction] ?: d.queueSwipeRightAction
        playlistSwipeLeftAction = prefs[K.playlistSwipeLeftAction] ?: d.playlistSwipeLeftAction
        playlistSwipeRightAction = prefs[K.playlistSwipeRightAction] ?: d.playlistSwipeRightAction
        notificationsEnabled = prefs[K.notificationsEnabled] ?: d.notificationsEnabled
        notifDownloadsEnabled = prefs[K.notifDownloadsEnabled] ?: d.notifDownloadsEnabled
        artworkCacheSizeMb = prefs[K.artworkCacheSizeMb] ?: d.artworkCacheSizeMb
        playerSheetSpeed = prefs[K.playerSheetSpeed] ?: d.playerSheetSpeed
        proxyUsername = prefs[K.proxyUsername] ?: d.proxyUsername
        proxyPassword = prefs[K.proxyPassword] ?: d.proxyPassword
        sbColorSponsor = prefs[K.sbColorSponsor] ?: d.sbColorSponsor
        dearrowThumbnailsOnly = prefs[K.dearrowThumbnailsOnly] ?: d.dearrowThumbnailsOnly
        dearrowTitlesOnly = prefs[K.dearrowTitlesOnly] ?: d.dearrowTitlesOnly
        voiceOverRate = prefs[K.voiceOverRate] ?: d.voiceOverRate
        voiceOverOriginalVolume = prefs[K.voiceOverOriginalVolume] ?: d.voiceOverOriginalVolume
        voiceOverAdaptiveRate = prefs[K.voiceOverAdaptiveRate] ?: d.voiceOverAdaptiveRate
        seekbarThumbnails = prefs[K.seekbarThumbnails] ?: d.seekbarThumbnails
        seekbarChapters = prefs[K.seekbarChapters] ?: d.seekbarChapters
        rotateToFullscreen = prefs[K.rotateToFullscreen] ?: d.rotateToFullscreen
        controlsTimeoutSec = prefs[K.controlsTimeoutSec] ?: d.controlsTimeoutSec
        showTitleInPlayer = prefs[K.showTitleInPlayer] ?: d.showTitleInPlayer
        miniPlayerStyle = prefs[K.miniPlayerStyle] ?: d.miniPlayerStyle
        swipeBrightness = prefs[K.swipeBrightness] ?: d.swipeBrightness
        swipeVolume = prefs[K.swipeVolume] ?: d.swipeVolume
        swipeToDismissFullscreen = prefs[K.swipeToDismissFullscreen] ?: d.swipeToDismissFullscreen
        shortsAutoAdvance = prefs[K.shortsAutoAdvance] ?: d.shortsAutoAdvance
        shortsFullscreen = prefs[K.shortsFullscreen] ?: d.shortsFullscreen
        shortsInRegularPlayer = prefs[K.shortsInRegularPlayer] ?: d.shortsInRegularPlayer
        sbEnabled = prefs[K.sbEnabled] ?: d.sbEnabled
        sbActions = decodeSbActions(prefs[K.sbActions])
        sbShowToast = prefs[K.sbShowToast] ?: d.sbShowToast
        sbMinDuration = prefs[K.sbMinDuration] ?: d.sbMinDuration
        sbServer = prefs[K.sbServer] ?: d.sbServer
        sbUserId = prefs[K.sbUserId] ?: d.sbUserId
        rydEnabled = prefs[K.rydEnabled] ?: d.rydEnabled
        rydPercentage = prefs[K.rydPercentage] ?: d.rydPercentage
        rydShorts = prefs[K.rydShorts] ?: d.rydShorts
        daTitles = prefs[K.daTitles] ?: d.daTitles
        daThumbnails = prefs[K.daThumbnails] ?: d.daThumbnails
        daServer = prefs[K.daServer] ?: d.daServer
        daThumbServer = prefs[K.daThumbServer] ?: d.daThumbServer
        dlQuality = prefs[K.dlQuality] ?: d.dlQuality
        dlAudioOnly = prefs[K.dlAudioOnly] ?: d.dlAudioOnly
        dlWifiOnly = prefs[K.dlWifiOnly] ?: d.dlWifiOnly
        dlPublicFolder = prefs[K.dlPublicFolder] ?: d.dlPublicFolder
        saveWatchHistory = prefs[K.saveWatchHistory] ?: d.saveWatchHistory
        saveSearchHistory = prefs[K.saveSearchHistory] ?: d.saveSearchHistory
        ipv4Only = prefs[K.ipv4Only] ?: d.ipv4Only
        proxyType = prefs[K.proxyType] ?: d.proxyType
        proxyHost = prefs[K.proxyHost] ?: d.proxyHost
        proxyPort = prefs[K.proxyPort] ?: d.proxyPort
        checkUpdates = prefs[K.checkUpdates] ?: d.checkUpdates
        deleteApkAfterInstall = prefs[K.deleteApkAfterInstall] ?: d.deleteApkAfterInstall
        overlayVoiceOverEnabled = prefs[K.overlayVoiceOverEnabled] ?: d.overlayVoiceOverEnabled
        swipeRightOpensComments = prefs[K.swipeRightOpensComments] ?: d.swipeRightOpensComments
        incognito = prefs[K.incognito] ?: d.incognito
        sleepFadeOut = prefs[K.sleepFadeOut] ?: d.sleepFadeOut
        rememberCaptionsPerChannel = prefs[K.rememberCaptionsPerChannel] ?: d.rememberCaptionsPerChannel
        deepFlowStartedAtMs = prefs[K.deepFlowStartedAtMs] ?: d.deepFlowStartedAtMs
        channelSpeeds = prefs.asMap().entries.mapNotNull { (k, v) ->
            if (k.name.startsWith("speed:") && v is Float) k.name.removePrefix("speed:") to v else null
        }.toMap()
        channelCaptions = prefs.asMap().entries.mapNotNull { (k, v) ->
            if (k.name.startsWith("caption:") && v is Set<*>) k.name.removePrefix("caption:") to v.filterIsInstance<String>().toSet() else null
        }.toMap()
    }
}

class SettingsRepository(private val context: Context) {
    private val store get() = context.dataStore

    /** Read once at start so the first frame already has the right theme. */
    private val initial: AppSettings = runBlocking { store.data.first().toSettings() }

    private val state = MutableStateFlow(initial)

    /**
     * The current preferences. A write publishes its result here as soon as DataStore returns it,
     * so a change is visible at once instead of waiting for a background collector to be
     * scheduled, and a preference that fails to decode can never stop later updates.
     */
    val settings: StateFlow<AppSettings> = state

    val current: AppSettings get() = state.value

    private fun publish(prefs: Preferences) {
        val decoded = runCatching { prefs.toSettings() }
        if (decoded.isSuccess) state.value = decoded.getOrThrow()
        else android.util.Log.w("LiteTube", "settings: could not decode stored preferences", decoded.exceptionOrNull())
    }

    // Writes run on the IO dispatcher: DataStore's edit resumes on the caller's dispatcher between
    // steps, and a paused main looper (unit tests) would leave the write half done. Doing the
    // whole write and its publish on IO needs no other thread to advance.
    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        withContext(Dispatchers.IO) { publish(store.edit { it[key] = value }) }
    }

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        withContext(Dispatchers.IO) { publish(store.edit { block(it) }) }
    }

    suspend fun setSbAction(category: SbCategory, action: SegmentAction) {
        val m = current.sbActions.toMutableMap().apply { put(category.key, action) }
        set(K.sbActions, encodeSbActions(m))
    }

    fun channelSpeed(channelUrl: String): Float? = current.channelSpeeds[channelUrl.substringAfterLast('/')]

    suspend fun setChannelSpeed(channelUrl: String, speed: Float) = set(K.speedFor(channelUrl), speed)

    fun channelCaptions(channelUrl: String): Set<String>? = current.channelCaptions[channelUrl.substringAfterLast('/')]

    suspend fun setChannelCaptions(channelUrl: String, value: Set<String>) = set(K.captionFor(channelUrl), value)

    suspend fun resetAll() {
        withContext(Dispatchers.IO) { publish(store.edit { it.clear() }) }
    }

    /** All stored preferences, for a full backup. */
    suspend fun snapshot(): Map<String, Any> = store.data.first().asMap().mapKeys { it.key.name }

    suspend fun restore(values: Map<String, Any?>) {
        withContext(Dispatchers.IO) {
            publish(store.edit { prefs ->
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
            })
        }
    }
}
