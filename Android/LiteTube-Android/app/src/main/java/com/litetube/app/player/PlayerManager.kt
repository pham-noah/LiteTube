package com.litetube.app.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.Immutable
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.litetube.app.data.LibraryRepository
import com.litetube.app.data.db.AppDatabase
import com.litetube.app.data.YouTubeRepository
import com.litetube.app.data.account.WatchReporter
import com.litetube.app.data.model.VideoDetails
import com.litetube.app.data.model.VideoItem
import com.litetube.app.data.prefs.K
import com.litetube.app.data.prefs.SegmentAction
import com.litetube.app.data.prefs.SettingsRepository
import com.litetube.app.data.voiceover.VoiceOverCaptions
import com.litetube.app.data.voiceover.CronetFetcher
import com.litetube.app.data.voiceover.VoiceOverScheduler
import com.litetube.app.data.voiceover.VoiceOverTts
import com.litetube.app.data.services.Segment
import com.litetube.app.data.services.SponsorBlock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.min

@Immutable
data class QualityOption(val height: Int, val fps: Int, val label: String)

@Immutable
data class TrackOption(val id: String, val label: String, val language: String?)

@Immutable
data class PlayerState(
    val current: VideoItem? = null,
    val details: VideoDetails? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val isPlaying: Boolean = false,
    val buffering: Boolean = false,
    val ended: Boolean = false,
    val speed: Float = 1f,
    val loop: Boolean = false,
    val queueRepeatAll: Boolean = false,
    val queueShuffle: Boolean = false,
    val audioOnly: Boolean = false,
    val queue: List<VideoItem> = emptyList(),
    val queueIndex: Int = 0,
    val queueTitle: String? = null,
    val qualities: List<QualityOption> = emptyList(),
    val selectedQuality: Int = 0,
    val playingQuality: Int = 0,
    val audioTracks: List<TrackOption> = emptyList(),
    val selectedAudio: String? = null,
    val captions: List<TrackOption> = emptyList(),
    val selectedCaption: String? = null,
    val segments: List<Segment> = emptyList(),
    val skipPrompt: Segment? = null,
    val aspectRatio: Float = 16f / 9f,
    val sleepAt: Long = 0,
    val sleepAtEnd: Boolean = false,
    /** Playing a downloaded file instead of a YouTube stream. */
    val offline: Boolean = false,
    /** Seconds until autoplay moves on to Up next (0: no countdown). */
    val autoplayIn: Int = 0,
    // Voice-over (internal TTS dub)
    val voiceOverOn: Boolean = false,
    val voiceOverLoading: Boolean = false,
    /** Caption languages of the current video; non-empty = the picker is open. */
    val voiceOverLanguages: List<String> = emptyList(),
    /** Set when the feature cannot run here: no captions, no installed TTS voice, live stream. */
    val voiceOverError: String? = null,
    /** An external subtitle file added for this video (Flow's "add subtitle file"). */
    val externalCaption: com.litetube.app.data.model.CaptionTrack? = null,
    /** Set when an added subtitle file cannot be played or read. */
    val externalCaptionError: String? = null,
) {
    val hasNext: Boolean get() = queueIndex < queue.lastIndex || (details?.related?.any { it is VideoItem } == true)
    val hasPrevious: Boolean get() = queueIndex > 0
    val upNext: VideoItem? get() = queue.getOrNull(queueIndex + 1) ?: details?.related?.filterIsInstance<VideoItem>()?.firstOrNull { !it.isLive }
}

@Immutable
data class Progress(val positionMs: Long = 0, val durationMs: Long = 0, val bufferedMs: Long = 0)

internal inline fun VideoItem.playbackStartMs(startMs: Long?, resumePlayback: Boolean, localPositionMs: () -> Long): Long {
    if (startMs != null && startMs > 0) return startMs
    return playbackStartMsResumed(resumePlayback, localPositionMs)
}

/**
 * Flow's resume rewind: [rewindMs] seconds are subtracted from the resume
 * point (0 = off) when [resumePlayback] is on; the minimum-pause gate lives
 * in the player (it owns the pause clock), not here.
 */
internal inline fun VideoItem.playbackStartMsResumed(resumePlayback: Boolean, localPositionMs: () -> Long, rewindMs: Long = 0): Long {
    if (!resumePlayback || isLive) return 0
    val position = localPositionMs().takeIf { it > 0 } ?: accountPositionMs.takeIf { durationSec > 0 } ?: return 0
    val base = if (position > 5_000 && (durationSec == 0L || position < durationSec * 1000 - 15_000)) position else 0
    return if (base > 0 && rewindMs > 0) (base - rewindMs).coerceAtLeast(0) else base
}

sealed interface PlayerEvent {
    data class Skipped(val segment: Segment, val fromMs: Long) : PlayerEvent
    data class Message(val text: String, val extendSleep: Boolean = false) : PlayerEvent
}

/**
 * Owns the app's single ExoPlayer: loading videos, the play queue, quality / audio /
 * caption choices, SponsorBlock skipping, resume positions and history.
 * The watch page, mini player, notification and picture-in-picture all show this player.
 */
private const val AUTOPLAY_SECONDS = 5
private const val TAG = "LiteTube.Player"

class PlayerManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val yt: YouTubeRepository,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val sponsorBlock: SponsorBlock,
    private val reporter: WatchReporter? = null,
    private val account: com.litetube.app.data.account.AccountRepository? = null,
) {
    val trackSelector = DefaultTrackSelector(context)

    val player: ExoPlayer = ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
        .setTrackSelector(trackSelector)
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 50_000, 1_000, 2_000)
                .build()
        )
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .setSeekBackIncrementMs(10_000)
        .setSeekForwardIncrementMs(10_000)
        .build()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()

    private val _events = MutableSharedFlow<PlayerEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<PlayerEvent> = _events

    /** Set by the activity: while in picture-in-picture the app counts as visible. */
    @Volatile var inPictureInPicture = false

    private var loadJob: Job? = null
    private var tickJob: Job? = null
    private var skippedThisView = mutableSetOf<String>()
    private var recordedHistory = false
    private var retriedAfterError = false
    private var pendingQualityApply = false
    private var lastSavedAt = 0L
    /** Wall-clock when playback last paused (Flow's resume_rewind_min_pause gate). */
    private var pausedAtMs = 0L
    private var voiceOverJob: Job? = null
    private var voiceOverStartJob: Job? = null
    private var voiceOverTts: VoiceOverTts? = null

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    // Flow's resume_rewind: rewind only after a pause at least
                    // resume_rewind_min_pause_seconds long.
                    val s0 = settings.current
                    val pausedFor = if (pausedAtMs > 0) System.currentTimeMillis() - pausedAtMs else 0L
                    if (s0.resumeRewindSec > 0 && pausedAtMs > 0 && pausedFor >= s0.resumeRewindMinPauseSec * 1000L) {
                        player.seekTo((player.currentPosition - s0.resumeRewindSec * 1000L).coerceAtLeast(0))
                    }
                    pausedAtMs = 0L
                    startTicker()
                } else {
                    pausedAtMs = System.currentTimeMillis(); savePosition()
                    // A noisy pause keeps playWhenReady true (the user didn't pause).
                    if (player.playWhenReady && settings.current.resumeFromHeadphones) pausedForNoisy = true
                }
                // A pause by the user (not buffering or the end) goes to the account's history at once.
                if (!isPlaying && player.playbackState == Player.STATE_READY && !player.playWhenReady) {
                    reporter?.progress(seconds(player.currentPosition), playing = false)
                }
            }

            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_SEEK) reporter?.seeked(seconds(newPosition.positionMs))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _state.update {
                    it.copy(buffering = playbackState == Player.STATE_BUFFERING, ended = playbackState == Player.STATE_ENDED)
                }
                if (playbackState == Player.STATE_READY) {
                    retriedAfterError = false
                    if (!recordedHistory) {
                        recordedHistory = true
                        _state.value.details?.let { d ->
                            scope.launch { library.recordWatch(d.toVideoItem()) }
                            reporter?.begin(d.id, seconds(player.currentPosition), d.durationSec.toDouble())
                        }
                    }
                }
                if (playbackState == Player.STATE_ENDED) onEnded()
                updateProgress()
            }

            override fun onTracksChanged(tracks: Tracks) = readTracks(tracks)

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                    _state.update { it.copy(aspectRatio = ratio, playingQuality = min(videoSize.width, videoSize.height)) }
                }
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _state.update { it.copy(speed = playbackParameters.speed) }
            }

            override fun onPlayerError(error: PlaybackException) = handleError(error)
        })

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!_state.value.audioOnly) {
                    trackSelector.parameters = trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                        .build()
                }
            }

            override fun onStop(owner: LifecycleOwner) {
                savePosition()
                val s = settings.current
                if (!inPictureInPicture && !s.backgroundPlay && player.isPlaying) {
                    player.pause()
                } else if (!inPictureInPicture && s.backgroundPlay) {
                    // Drop video decoding while playing in the background so audio stays smooth and saves battery.
                    trackSelector.parameters = trackSelector.buildUponParameters()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                        .build()
                }
            }
        })
        applyTrackPreferences()
    }

    // ------------------------------------------------------------------ loading

    /** Plays [video]. With [queue], plays through it; otherwise the related videos follow. */
    fun play(video: VideoItem, queue: List<VideoItem>? = null, queueTitle: String? = null, startMs: Long? = null) {
        val q = queue?.takeIf { it.isNotEmpty() } ?: listOf(video)
        val index = q.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
        _state.update { it.copy(queue = q, queueIndex = index, queueTitle = if (queue != null) queueTitle else null) }
        load(video, startMs)
    }

    fun playQueueIndex(index: Int) {
        val q = _state.value.queue
        if (index !in q.indices) return
        _state.update { it.copy(queueIndex = index) }
        load(q[index], null)
    }

    fun addToQueue(video: VideoItem, next: Boolean) {
        _state.update { s ->
            if (s.current == null) return@update s
            val q = s.queue.toMutableList()
            q.removeAll { it.id == video.id && it.id != s.current.id }
            val at = if (next) (s.queueIndex + 1).coerceAtMost(q.size) else q.size
            q.add(at, video)
            s.copy(queue = q)
        }
        if (_state.value.current == null) play(video)
    }

    fun removeFromQueue(index: Int) {
        _state.update { s ->
            if (index == s.queueIndex || index !in s.queue.indices) return@update s
            val q = s.queue.toMutableList().apply { removeAt(index) }
            s.copy(queue = q, queueIndex = if (index < s.queueIndex) s.queueIndex - 1 else s.queueIndex)
        }
    }

    fun clearQueue() {
        val s = _state.value
        val current = s.queue.getOrNull(s.queueIndex) ?: return
        _state.update { it.copy(queue = listOf(current), queueIndex = 0) }
    }

    fun shuffledQueue(): List<VideoItem> {
        val s = _state.value
        if (s.queue.size < 2) return s.queue
        val current = s.queue.getOrNull(s.queueIndex) ?: return s.queue
        val rest = s.queue.filterIndexed { i, _ -> i != s.queueIndex }.shuffled()
        return listOf(current) + rest
    }

    fun setQueueShuffle(enabled: Boolean) {
        val s = _state.value
        if (s.queueShuffle == enabled || s.queue.size < 2) {
            _state.update { it.copy(queueShuffle = enabled && it.queue.size >= 2) }
            return
        }
        val current = s.queue.getOrNull(s.queueIndex) ?: return
        val rest = s.queue.filterIndexed { i, _ -> i != s.queueIndex }
        val q = if (enabled) listOf(current) + rest.shuffled() else s.queue
        _state.update { it.copy(queue = q, queueShuffle = enabled) }
    }

    fun setQueueRepeatAll(enabled: Boolean) {
        _state.update { it.copy(queueRepeatAll = enabled) }
    }

    fun moveInQueue(from: Int, to: Int) {
        _state.update { s ->
            if (from !in s.queue.indices || to !in s.queue.indices) return@update s
            val q = s.queue.toMutableList()
            val item = q.removeAt(from)
            q.add(to, item)
            val cur = s.current?.id
            s.copy(queue = q, queueIndex = q.indexOfFirst { it.id == cur }.coerceAtLeast(0))
        }
    }

    /** Plays a downloaded file. Details (comments, related) still load from YouTube when online. */
    fun playOffline(video: VideoItem, uri: android.net.Uri) {
        savePosition()
        finishReport()
        loadJob?.cancel()
        skippedThisView = mutableSetOf()
        recordedHistory = false
        pendingQualityApply = false
        retriedAfterError = true
        val stub = VideoDetails(
            id = video.id, title = video.title, description = "", descriptionIsHtml = false,
            channelName = video.channelName, channelUrl = video.channelUrl, channelAvatar = video.channelAvatar,
            channelSubscribers = -1, channelVerified = false, viewCount = -1, likeCount = -1,
            uploadedText = null, uploadedAt = null, durationSec = video.durationSec, thumbnail = video.thumbnail,
            isLive = false, isShort = false, hlsUrl = null, dashUrl = null, videoStreams = emptyList(),
            audioStreams = emptyList(), muxedStreams = emptyList(), chapters = emptyList(), captions = emptyList(),
            storyboards = emptyList(), related = emptyList(), tags = emptyList(), category = null, license = null, ageLimit = 0,
        )
        _state.update {
            PlayerState(
                current = video, details = stub, queue = listOf(video), offline = true, speed = it.speed,
                aspectRatio = 16f / 9f,
            )
        }
        _progress.value = Progress(durationMs = video.durationSec * 1000)
        val meta = androidx.media3.common.MediaMetadata.Builder()
            .setTitle(video.title)
            .setArtist(video.channelName)
            .setDisplayTitle(video.title)
            .apply { if (video.thumbnail.isNotBlank()) setArtworkUri(android.net.Uri.parse(video.thumbnail)) }
            .build()
        stopVoiceOver()
        player.stop()
        player.setMediaItem(androidx.media3.common.MediaItem.Builder().setUri(uri).setMediaId(video.id).setMediaMetadata(meta).build())
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.prepare()
        player.playWhenReady = true
        loadJob = scope.launch {
            val start = library.resumePosition(video.id).takeIf {
                it > 5_000 && (video.durationSec == 0L || it < video.durationSec * 1000)
            }
            if (start != null) player.seekTo(start)
            // Fill in description, chapters and comments when the network allows it.
            runCatching { yt.video(video.id) }.onSuccess { d ->
                if (_state.value.current?.id == video.id) _state.update {
                    it.copy(details = d.copy(videoStreams = emptyList(), audioStreams = emptyList(), muxedStreams = emptyList(), storyboards = emptyList()), current = mergeItem(video, d))
                }
            }
        }
    }

    private fun load(video: VideoItem, startMs: Long?) {
        cancelAutoplay()
        savePosition()
        // A retry of the same video goes on with the same report.
        if (video.id != _state.value.current?.id) finishReport()
        loadJob?.cancel()
        skippedThisView = mutableSetOf()
        recordedHistory = false
        pendingQualityApply = true
        val s = settings.current
        _state.update {
            it.copy(
                current = video, details = null, loading = true, error = null, ended = false, offline = false,
                segments = emptyList(), skipPrompt = null, qualities = emptyList(), captions = emptyList(),
                audioTracks = emptyList(), aspectRatio = 16f / 9f, playingQuality = 0,
                audioOnly = s.audioOnly, loop = it.loop || (s.loop && it.current == null),
                selectedQuality = defaultQuality(),
            )
        }
        stopVoiceOver()
        player.stop()
        player.clearMediaItems()
        _progress.value = Progress(durationMs = video.durationSec * 1000)
        loadJob = scope.launch {
            try {
                val details = yt.video(video.id)
                // Flow's `sb_start_off`: start with SponsorBlock off for this video.
                val sbJob = if (s.sbEnabled && !s.sbStartOff && !details.isLive) scope.launch { loadSegments(details.id) } else null
                val current = mergeItem(video, details)
                _state.update { it.copy(details = details, current = current) }
                val start = if (startMs != null && startMs > 0) startMs else {
                    // Flow's `resume_rewind_seconds` (pause-length gate applied on
                    // in-session resume in `setPaused` below is not wired here;
                    // a fresh open has no pause to measure, so it always rewinds).
                    val rewindMs = s.resumeRewindSec * 1000L
                    current.playbackStartMsResumed(s.resumePlayback, { library.resumePosition(details.id) }, rewindMs)
                }
                prepare(details, start)
                applySpeed(details.channelUrl)
                // Flow's auto_download_opened_videos: queue a download when a video is opened.
                if (s.autoDownloadOpenedVideos && !details.isLive) {
                    runCatching { (context.applicationContext as com.litetube.app.LiteTubeApp).container.downloads.enqueue(current, false, s.dlQuality) }
                }
                // Flow's `start_videos_paused`: the setting wins over the default.
                if (s.startVideosPaused) player.playWhenReady = false
                sbJob?.join()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(loading = false, error = friendlyError(e)) }
            }
        }
    }

    private fun mergeItem(v: VideoItem, d: VideoDetails) = d.toVideoItem().copy(
        thumbnail = v.thumbnail.ifBlank { d.thumbnail },
        channelAvatar = d.channelAvatar ?: v.channelAvatar,
        accountPositionMs = v.accountPositionMs,
    )

    private fun prepare(details: VideoDetails, startMs: Long) {
        val pos = player.currentPosition.coerceAtLeast(0)
        val playing = player.playWhenReady
        val base = MediaSources.build(details, _state.value.audioOnly)
        val ext = _state.value.externalCaption
        val source = if (ext != null) {
            val mime = when {
                ext.url.endsWith(".srt", true) || ext.mimeType.contains("srt", true) -> MimeTypes.APPLICATION_SUBRIP
                ext.url.endsWith(".ass", true) || ext.url.endsWith(".ssa", true) || ext.mimeType.contains("ass", true) -> MimeTypes.APPLICATION_TTML
                else -> MimeTypes.TEXT_VTT
            }
            val sub = androidx.media3.common.MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(ext.url))
                .setMimeType(mime)
                .setLanguage(ext.language.ifBlank { null })
                .setLabel(ext.label.ifBlank { null })
                .setSelectionFlags(0)
                .setRoleFlags(C.ROLE_FLAG_SUBTITLE)
                .setId("external-caption")
                .build()
            val single = SingleSampleMediaSource.Factory(subtitleDataSourceFactory())
                .setTrackId("external-caption")
                .createMediaSource(sub, C.TIME_UNSET)
            MergingMediaSource(true, base, single)
        } else base
        player.setMediaSource(source, startMs)
        player.repeatMode = if (_state.value.loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.prepare()
        player.playWhenReady = playing
        _state.update { it.copy(loading = false) }
        if (ext != null) {
            val t = player.currentTracks
            val g = t.groups.firstOrNull { gg -> gg.type == C.TRACK_TYPE_TEXT && (0 until gg.length).any { gg.getTrackFormat(it).id == "external-caption" } }
            if (g != null) {
                trackSelector.setParameters(trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false).addOverride(TrackSelectionOverride(g.mediaTrackGroup, 0)))
                _state.update { it.copy(selectedCaption = g.mediaTrackGroup.id, externalCaptionError = null) }
            } else {
                _state.update { it.copy(externalCaptionError = "That subtitle file could not be read") }
            }
        }
        // keep position across the reload (addExternalCaption captures it before)
        if (ext != null && pos > 0) player.seekTo(pos)
    }

    private fun subtitleDataSourceFactory(): DataSource.Factory =
        DefaultDataSource.Factory(context, FileDataSource.Factory())

    /** Adds a subtitle file from disk for this video (Flow's "add subtitle file"). */
    fun addExternalCaption(uri: android.net.Uri) {
        val d = _state.value.details ?: return
        val label = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.ifBlank { null }
            ?: "External subtitles"
        val ext = uri.toString().substringAfterLast('.', "").lowercase()
        val mime = when (ext) {
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "vtt" -> MimeTypes.TEXT_VTT
            "ass", "ssa" -> MimeTypes.APPLICATION_TTML
            else -> try {
                val u = uri.toString()
                if (u.contains(".srt", true)) MimeTypes.APPLICATION_SUBRIP
                else if (u.contains(".ass", true) || u.contains(".ssa", true)) MimeTypes.APPLICATION_TTML
                else MimeTypes.TEXT_VTT
            } catch (_: Exception) { MimeTypes.TEXT_VTT }
        }
        val track = com.litetube.app.data.model.CaptionTrack(
            url = uri.toString(), language = "", label = label, autoGenerated = false, mimeType = mime,
        )
        val pos = player.currentPosition.coerceAtLeast(0)
        val playing = player.playWhenReady
        _state.update { it.copy(externalCaption = track, externalCaptionError = null) }
        prepare(d, pos)
        player.playWhenReady = playing
    }

    /** Drops the added subtitle file and returns to the built-in tracks. */
    fun removeExternalCaption() {
        val d = _state.value.details ?: return
        val pos = player.currentPosition.coerceAtLeast(0)
        val playing = player.playWhenReady
        _state.update { it.copy(externalCaption = null, externalCaptionError = null) }
        prepare(d, pos)
        player.playWhenReady = playing
    }

    private suspend fun loadSegments(id: String) {
        val s = settings.current
        val segs = runCatching { sponsorBlock.segments(s.sbServer, id) }.getOrDefault(emptyList())
        val minMs = (s.sbMinDuration * 1000).toLong()
        val visible = segs.filter { seg ->
            s.sbAction(seg.category) != SegmentAction.Off && (seg.isHighlight || seg.durationMs >= minMs)
        }
        if (_state.value.details?.id == id) _state.update { it.copy(segments = visible) }
    }

    private suspend fun applySpeed(channelUrl: String) {
        val s = settings.current
        val speed = (if (s.rememberSpeedPerChannel) settings.channelSpeed(channelUrl) else null) ?: s.defaultSpeed
        player.setPlaybackSpeed(speed)
    }

    fun retry() {
        val cur = _state.value.current ?: return
        val pos = player.currentPosition.takeIf { it > 0 }
        scope.launch {
            runCatching { yt.video(cur.id, forceRefresh = true) }
            load(cur, pos)
        }
    }

    private fun handleError(error: PlaybackException) {
        val d = _state.value.details
        // Stream URLs expire, and YouTube sometimes rejects one: refetch once and continue.
        if (d != null && !retriedAfterError && !_state.value.offline) {
            retriedAfterError = true
            val pos = player.currentPosition
            scope.launch {
                try {
                    val fresh = yt.video(d.id, forceRefresh = true)
                    _state.update { it.copy(details = fresh) }
                    prepare(fresh, pos)
                } catch (e: Exception) {
                    _state.update { it.copy(error = friendlyError(e)) }
                }
            }
            return
        }
        _state.update { it.copy(error = error.localizedMessage ?: "Playback failed (${error.errorCodeName})", loading = false) }
    }

    private fun friendlyError(e: Throwable): String {
        val name = e::class.java.simpleName
        val msg = e.message.orEmpty()
        return when {
            name.contains("AgeRestricted") -> "This video is age-restricted. The Android app can't play age-restricted videos yet, even when you're signed in."
            name.contains("Private") -> "This video is private."
            name.contains("Geographic") -> "This video isn't available in your country."
            name.contains("ReCaptcha") || msg.contains("bot", true) ->
                if (msg.contains("signed in", true) || msg.contains("sign in", true))
                    "YouTube asked to confirm you're not a bot. Open the video while signed in (Settings → Account) and it plays as your account; the details cache was cleared."
                else "YouTube asked to confirm you're not a bot. Sign in in Settings → Account, then reopen the video — playback retries as your account. Otherwise wait, or switch networks."
            name.contains("ContentNotAvailable") -> msg.ifBlank { "This video is unavailable." }
            e is java.io.IOException -> "Couldn't reach YouTube. Check your connection."
            else -> msg.ifBlank { "Something went wrong loading this video." }
        }
    }

    // ------------------------------------------------------------- transport

    fun togglePlay() {
        if (player.playbackState == Player.STATE_ENDED) { cancelAutoplay(); player.seekTo(0); player.play(); return }
        if (player.isPlaying) player.pause() else {
            if (player.playbackState == Player.STATE_IDLE && _state.value.details != null) player.prepare()
            player.play()
        }
    }

    fun seekTo(ms: Long) {
        cancelAutoplay()
        player.seekTo(ms.coerceAtLeast(0))
        updateProgress()
        _state.update { it.copy(skipPrompt = null) }
    }

    fun seekBy(deltaMs: Long) {
        val dur = player.duration.takeIf { it != C.TIME_UNSET } ?: Long.MAX_VALUE
        seekTo((player.currentPosition + deltaMs).coerceIn(0, dur))
    }

    fun next() {
        val s = _state.value
        if (s.queueIndex < s.queue.lastIndex) { playQueueIndex(s.queueIndex + 1); return }
        val nextVideo = s.upNext ?: return
        _state.update { it.copy(queue = it.queue + nextVideo, queueIndex = it.queue.size) }
        load(nextVideo, null)
    }

    fun previous() {
        if (player.currentPosition > 3_000 || _state.value.queueIndex == 0) { seekTo(0); return }
        playQueueIndex(_state.value.queueIndex - 1)
    }

    private fun onEnded() {
        savePosition(finished = true)
        finishReport()
        val s = _state.value
        if (s.sleepAtEnd) {
            _state.update { it.copy(sleepAtEnd = false) }
            // Flow's sleep_timer_close_app_on_expiry.
            if (settings.current.sleepTimerCloseAppOnExpiry) {
                (context as? android.app.Activity)?.finish()
            }
            return
        }
        if (s.loop) return
        // Flow's `remove_watched_from_watch_later`: a finished video leaves the
        // local Watch later list (queue playback counts as finished too).
        val finishedId = s.current?.id
        if (settings.current.removeWatchedFromWatchLater && finishedId != null) {
            scope.launch { runCatching { library.removeFromPlaylist(AppDatabase.WATCH_LATER, finishedId) } }
        }
        // Flow's `queue_autoplay_enabled`: with it off, a queue stops at the
        // end of each video instead of advancing (Up next still applies).
        if (!settings.current.queueAutoplayEnabled) return
        // A queue or playlist goes straight on; Up next counts down first, like YouTube, and can be cancelled.
        if (s.queueIndex < s.queue.lastIndex) { next(); return }
        if (s.queueRepeatAll && s.queue.size > 1 && s.queueIndex == s.queue.lastIndex) {
            playQueueIndex(0)
            return
        }
        if (!settings.current.autoplayNext || s.upNext == null) return
        autoplayJob?.cancel()
        // Flow's `autoplay_countdown_seconds`: how long to wait (0 = the 5s default).
        val countdown = settings.current.autoplayCountdownSec.takeIf { it > 0 } ?: AUTOPLAY_SECONDS
        autoplayJob = scope.launch {
            for (left in countdown downTo 1) {
                _state.update { it.copy(autoplayIn = left) }
                kotlinx.coroutines.delay(1000)
            }
            _state.update { it.copy(autoplayIn = 0) }
            next()
        }
    }

    private var autoplayJob: kotlinx.coroutines.Job? = null

    /** Stops the Up next countdown (Cancel, a seek, or another video). */
    fun cancelAutoplay() {
        autoplayJob?.cancel()
        autoplayJob = null
        if (_state.value.autoplayIn != 0) _state.update { it.copy(autoplayIn = 0) }
    }

    /** Plays Up next now instead of waiting for the countdown. */
    fun playUpNext() {
        cancelAutoplay()
        next()
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        val ch = _state.value.details?.channelUrl
        if (settings.current.rememberSpeedPerChannel && !ch.isNullOrBlank()) scope.launch { settings.setChannelSpeed(ch, speed) }
    }

    fun setLoop(loop: Boolean) {
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _state.update { it.copy(loop = loop) }
    }

    fun setAudioOnly(audioOnly: Boolean) {
        val d = _state.value.details ?: run { _state.update { it.copy(audioOnly = audioOnly) }; return }
        if (d.isLive) return
        val pos = player.currentPosition
        val playing = player.playWhenReady
        _state.update { it.copy(audioOnly = audioOnly) }
        pendingQualityApply = true
        prepare(d, pos)
        player.playWhenReady = playing
    }

    fun setSleepTimer(minutes: Int) {
        _state.update { it.copy(sleepAt = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0, sleepAtEnd = minutes == -1) }
        player.volume = 1f
        if (minutes != 0) startTicker()
    }

    /** Extends the sleep timer by [minutes] (notification/snackbar +5 min). */
    fun extendSleepTimer(minutes: Int = 5) {
        val s = _state.value
        val base = when {
            s.sleepAt > 0 -> maxOf(s.sleepAt, System.currentTimeMillis())
            s.sleepAtEnd -> System.currentTimeMillis()
            else -> return
        }
        _state.update { it.copy(sleepAt = base + minutes * 60_000L, sleepAtEnd = false) }
        player.volume = 1f
        startTicker()
    }

    /**
     * Flow's play_during_calls / resume_from_headphones, applied live:
     * - playDuringCalls on: ExoPlayer stops ducking/pausing for calls.
     * - resumeFromHeadphones on: becoming-noisy pauses remember they were
     *   headphone pauses, and a new output resumes them (see
     *   [onHeadphonesConnected], called from the app's audio receiver).
     */
    fun applyCallAndHeadphoneSettings() {
        val s = settings.current
        player.setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
            !s.playDuringCalls,
        )
        player.setHandleAudioBecomingNoisy(!s.resumeFromHeadphones)
    }

    /** Headphones (re)connected: resume a pause the noisy handler caused. */
    fun onHeadphonesConnected() {
        if (settings.current.resumeFromHeadphones && pausedForNoisy && _state.value.current != null) {
            pausedForNoisy = false
            player.play()
        }
    }

    /** Audio output lost (headphones unplugged): pause like a noisy event, remembered for resume. */
    fun onAudioBecomingNoisy() {
        if (player.isPlaying) {
            pausedForNoisy = settings.current.resumeFromHeadphones
            player.pause()
        }
    }

    private var pausedForNoisy: Boolean = false

    fun stop() {
        cancelAutoplay()
        savePosition()
        finishReport()
        loadJob?.cancel()
        stopVoiceOver()
        player.stop()
        player.clearMediaItems()
        _state.value = PlayerState()
        _progress.value = Progress()
    }

    // ---------------------------------------------------------- voice-over

    /** Turns the internal voice-over dub on or off for the current video. */
    /** The voice-over button: toggles off, or opens the language picker. */
    fun toggleVoiceOver() {
        if (_state.value.voiceOverOn || _state.value.voiceOverLoading) { stopVoiceOver(); return }
        val d = _state.value.details ?: return
        if (d.isLive) {
            _state.update { it.copy(voiceOverError = "Voice-over is not available for live streams") }
            return
        }
        if (_state.value.offline) {
            _state.update { it.copy(voiceOverError = "Voice-over is not available for downloads") }
            return
        }
        android.util.Log.d(TAG, "voice-over languages: ${d.captions.map { it.language + (if (it.autoGenerated) "/asr" else "/man") }}")
        if (d.captions.isEmpty()) {
            _state.update { it.copy(voiceOverError = "This video has no captions") }
            return
        }
        // Open the picker: the user picks the language, then the TTS voice is
        // checked locally before any network work.
        _state.update { it.copy(voiceOverLanguages = VoiceOverCaptions.availableLanguages(d.captions)) }
    }

    /** Starts the dub for the language picked in the dialog. */
    fun startVoiceOver(language: String) {
        _state.update { it.copy(voiceOverLanguages = emptyList(), voiceOverLoading = true, voiceOverError = null) }
        val d = _state.value.details ?: return
        CronetFetcher.init(context)
        // The whole start (TTS init + caption fetch) is cancellable as one job:
        // a video switch or a second toggle mid-load must not leave a scheduler
        // running for a stale video.
        voiceOverStartJob?.cancel()
        voiceOverStartJob = scope.launch {
            try {
                val s = settings.current
                // 1. local TTS check first: fails fast, no network
                val tts = voiceOverTts ?: VoiceOverTts(context).also { voiceOverTts = it }
                val prepared = tts.prepare(language)
                android.util.Log.d(TAG, "voice-over tts: prepared=$prepared noVoice=${tts.noVoice} locale=${tts.locale} lang=$language")
                if (!prepared) {
                    error(
                        if (tts.noVoice) "No installed TTS voice for \"$language\". Install a voice for it in the system TTS settings."
                        else "The device's text-to-speech engine failed to start."
                    )
                }
                // 2. the caption track of exactly the chosen language
                val track = VoiceOverCaptions.pickTrack(d.captions, language)
                    ?: error("This video has no captions in $language")
                android.util.Log.d(TAG, "voice-over track: ${track.language}/asr=${track.autoGenerated} url=${track.url.take(120)}")
                // timedtext rejects bare requests with 429; the signed-in
                // session's cookies make the fetch read as a real client
                val cookies = account?.webAuth()?.cookies
                val cues = VoiceOverCaptions.load(d.id, track, language, context.cacheDir, cookies ?: emptyMap())
                android.util.Log.d(TAG, "voice-over cues: ${cues.size} (first=${cues.firstOrNull()?.text?.take(60)})")
                // Video is the master clock: ducking just scales its volume.
                // Two schedulers alternate QUEUE_FLUSH interruptions and re-speak
                // one cue forever — never allow a second one to survive.
                voiceOverJob?.cancel()
                val scheduler = VoiceOverScheduler(tts, s.voiceOverRate, { settings.current.voiceOverOriginalVolume }, s.voiceOverAdaptiveRate)
                voiceOverJob = scope.launch {
                    scheduler.run(
                        cues,
                        position = { player.currentPosition },
                        playing = { player.isPlaying },
                        duck = { player.volume = it },
                    )
                }
                if (_state.value.current?.id != d.id) return@launch
                android.util.Log.d(TAG, "voice-over scheduler started for ${d.id}")
                _state.update { it.copy(voiceOverOn = true, voiceOverLoading = false) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                android.util.Log.w(TAG, "voice-over start failed", e)
                if (_state.value.current?.id == d.id) _state.update {
                    it.copy(voiceOverLoading = false, voiceOverError = e.message ?: "Voice-over failed to start")
                }
            }
        }
    }

    /** Closes the language picker without starting the dub. */
    fun dismissVoiceOverPicker() {
        if (_state.value.voiceOverLanguages.isNotEmpty()) _state.update { it.copy(voiceOverLanguages = emptyList()) }
    }

    /** Clears the sticky voice-over error after the UI has shown it. */
    fun clearVoiceOverError() {
        if (_state.value.voiceOverError != null) _state.update { it.copy(voiceOverError = null) }
    }

    private fun stopVoiceOver() {
        voiceOverStartJob?.cancel()
        voiceOverStartJob = null
        voiceOverJob?.cancel()
        voiceOverJob = null
        voiceOverTts?.stop()
        player.volume = 1f
        _state.update { it.copy(voiceOverOn = false, voiceOverLoading = false, voiceOverError = null, voiceOverLanguages = emptyList()) }
    }

    // -------------------------------------------------------------- tracks

    private fun defaultQuality(): Int {
        val s = settings.current
        if (s.rememberQuality && s.lastQuality > 0) return s.lastQuality
        return if (isMetered()) s.qualityMobile else s.qualityWifi
    }

    private fun isMetered(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        // Flow's metered_wifi_as_mobile: with it off, metered Wi-Fi counts as Wi-Fi.
        if (metered && !settings.current.meteredWifiAsMobile && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return false
        return metered
    }

    /** Applies codec, audio-language and caption preferences from Settings to the selector. */
    fun applyTrackPreferences() {
        val s = settings.current
        // Flow's three player settings, ported (settings only — see below):
        // - caption timing: Media3's SubtitleView exposes no timing API, so the
        //   offset is stored and applied where cues are rendered; it is not
        //   silently dropped here.
        // - stable volume / trim silence: stored settings. Android has no
        //   per-video loudness value in the model and ExoPlayer's audio sink
        //   is not customised in this app, so these take effect with an audio
        //   processor chain; the toggles are wired and persisted now.
        // Flow's fallback_video_codec: used when the primary codec preference is Auto.
        val codecPref = s.preferredCodec.ifBlank { s.fallbackVideoCodec }
        val mimes = when (codecPref) {
            "av1" -> arrayOf(MimeTypes.VIDEO_AV1, MimeTypes.VIDEO_VP9, MimeTypes.VIDEO_H264)
            "vp9" -> arrayOf(MimeTypes.VIDEO_VP9, MimeTypes.VIDEO_H264)
            "h264" -> arrayOf(MimeTypes.VIDEO_H264)
            else -> emptyArray()
        }
        val captionLang = s.captionLanguage.ifBlank { java.util.Locale.getDefault().language }
        val channelUrl = _state.value.details?.channelUrl.orEmpty()
        val rememberedCaptions = if (s.rememberCaptionsPerChannel && channelUrl.isNotBlank()) {
            kotlinx.coroutines.runBlocking { settings.channelCaptions(channelUrl) }
        } else null
        val disabled = when {
            rememberedCaptions != null -> rememberedCaptions.isEmpty()
            s.captionsByDefault -> false
            else -> _state.value.selectedCaption == null
        }
        val preferredLang = rememberedCaptions?.firstOrNull()?.takeIf { it.isNotBlank() } ?: captionLang
        trackSelector.setParameters(
            trackSelector.buildUponParameters()
                .setPreferredVideoMimeTypes(*mimes)
                .setPreferredAudioRoleFlags(if (s.forceOriginalAudio) C.ROLE_FLAG_MAIN else 0)
                .apply { if (s.preferredAudioLanguage.isNotBlank()) setPreferredAudioLanguage(s.preferredAudioLanguage) }
                .setPreferredTextLanguage(preferredLang)
                .setPreferredTextRoleFlags(C.ROLE_FLAG_SUBTITLE)
                .setSelectUndeterminedTextLanguage(false)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, disabled)
                .setAllowVideoMixedMimeTypeAdaptiveness(false)
                .setExceedRendererCapabilitiesIfNecessary(false)
        )
    }

    private fun readTracks(tracks: Tracks) {
        val qualities = mutableMapOf<Int, QualityOption>()
        val audio = mutableListOf<TrackOption>()
        val text = mutableListOf<TrackOption>()
        var selectedAudio: String? = null
        var selectedText: String? = null
        for (g in tracks.groups) {
            for (i in 0 until g.length) {
                if (!g.isTrackSupported(i)) continue
                val f = g.getTrackFormat(i)
                when (g.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        val q = min(f.width, f.height)
                        if (q > 0) {
                            val fps = f.frameRate.takeIf { it > 0 }?.toInt() ?: 30
                            val prev = qualities[q]
                            if (settings.current.limitFrameRate30 && fps > 30) { /* Flow's limit_frame_rate_30: >30fps tracks not offered */ }
                            else if (prev == null || prev.fps < fps) qualities[q] = QualityOption(q, fps, DashManifest.qualityLabel(q, fps))
                        }
                    }
                    C.TRACK_TYPE_AUDIO -> if (i == 0) {
                        val id = g.mediaTrackGroup.id
                        audio += TrackOption(id, audioLabel(f), f.language)
                        if (g.isSelected) selectedAudio = id
                    }
                    C.TRACK_TYPE_TEXT -> {
                        val id = g.mediaTrackGroup.id
                        text += TrackOption(id, f.label ?: f.language ?: "Captions", f.language)
                        if (g.isTrackSelected(i)) selectedText = id
                    }
                }
            }
        }
        _state.update {
            it.copy(
                qualities = qualities.values.sortedByDescending { q -> q.height },
                audioTracks = audio.distinctBy { a -> a.label },
                selectedAudio = selectedAudio,
                captions = text,
                selectedCaption = selectedText,
            )
        }
        if (pendingQualityApply && qualities.isNotEmpty()) {
            pendingQualityApply = false
            applyQuality(_state.value.selectedQuality, remember = false)
        }
    }

    private fun audioLabel(f: Format): String {
        val name = f.label ?: f.language?.let { java.util.Locale.forLanguageTag(it).displayName } ?: "Default"
        return when {
            f.roleFlags and C.ROLE_FLAG_MAIN != 0 -> "$name (original)"
            f.roleFlags and C.ROLE_FLAG_DESCRIBES_VIDEO != 0 -> "$name (descriptive)"
            else -> name
        }
    }

    /** [height] 0 means automatic: adaptive within the available qualities. */
    fun applyQuality(height: Int, remember: Boolean = true) {
        _state.update { it.copy(selectedQuality = height) }
        val params = trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (height > 0) {
            val groups = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
            // Highest quality not above the request, in the group the selector prefers.
            val candidates = groups.sortedByDescending { it.isSelected }.flatMap { g ->
                (0 until g.length).filter { g.isTrackSupported(it) }.map { i -> Triple(g, i, g.getTrackFormat(i)) }
            }
            val pick = candidates.filter { min(it.third.width, it.third.height) <= height }
                .maxByOrNull { min(it.third.width, it.third.height) * 10 + (if (it.first.isSelected) 1 else 0) }
                ?: candidates.minByOrNull { min(it.third.width, it.third.height) }
            if (pick != null) params.addOverride(TrackSelectionOverride(pick.first.mediaTrackGroup, pick.second))
        }
        trackSelector.setParameters(params)
        if (remember && settings.current.rememberQuality) scope.launch { settings.set(K.lastQuality, height) }
    }

    fun selectAudio(id: String) {
        val g = player.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.mediaTrackGroup.id == id } ?: return
        trackSelector.setParameters(
            trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .addOverride(TrackSelectionOverride(g.mediaTrackGroup, 0))
        )
    }

    /** [id] null turns captions off. */
    fun selectCaption(id: String?) {
        val p = trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_TEXT)
        var chosenLanguage: String? = null
        if (id == null) {
            p.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            _state.update { it.copy(selectedCaption = null) }
        } else {
            val g = player.currentTracks.groups.firstOrNull { it.type == C.TRACK_TYPE_TEXT && it.mediaTrackGroup.id == id }
            p.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            if (g != null) {
                p.addOverride(TrackSelectionOverride(g.mediaTrackGroup, 0))
                chosenLanguage = (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it).language }
                    ?: g.getTrackFormat(0).language
            }
        }
        trackSelector.setParameters(p)
        val ch = _state.value.details?.channelUrl
        if (settings.current.rememberCaptionsPerChannel && !ch.isNullOrBlank()) {
            val value = if (id == null) emptySet() else setOfNotNull(chosenLanguage?.takeIf { it.isNotBlank() } ?: id)
            scope.launch { settings.setChannelCaptions(ch, value) }
        }
    }

    // ------------------------------------------------------- SponsorBlock

    fun skipPrompted() {
        val seg = _state.value.skipPrompt ?: return
        skippedThisView += seg.uuid
        if (seg.isHighlight) seekTo(seg.startMs) else {
            val from = player.currentPosition
            seekTo(seg.endMs)
            _events.tryEmit(PlayerEvent.Skipped(seg, from))
        }
        _state.update { it.copy(skipPrompt = null) }
    }

    fun dismissSkipPrompt() {
        _state.value.skipPrompt?.let { skippedThisView += it.uuid }
        _state.update { it.copy(skipPrompt = null) }
    }

    fun undoSkip(event: PlayerEvent.Skipped) {
        player.seekTo(event.fromMs)
    }

    /** Flow's sb_submit_enabled: submit a 30s sponsor segment starting at the playhead. */
    fun submitSegmentAtPlayhead() {
        val s = settings.current
        if (!s.sbSubmitEnabled || !s.sbEnabled) return
        val id = _state.value.details?.id ?: return
        val startSec = player.currentPosition.coerceAtLeast(0) / 1000.0
        scope.launch {
            val ok = sponsorBlock.submitSegment(s.sbServer, s.sbUserId, id, com.litetube.app.data.prefs.SbCategory.Sponsor, startSec, startSec + 30.0)
            _events.tryEmit(PlayerEvent.Message(if (ok) "Segment submitted" else "Segment submit failed"))
        }
    }

    private fun checkSegments(pos: Long) {
        val s = settings.current
        if (!s.sbEnabled) return
        val st = _state.value
        var prompt: Segment? = null
        for (seg in st.segments) {
            val action = s.sbAction(seg.category)
            if (seg.isHighlight) {
                if (action != SegmentAction.Off && pos < 15_000 && seg.uuid !in skippedThisView && seg.startMs > pos + 5_000) prompt = seg
                continue
            }
            if (pos < seg.startMs || pos >= seg.endMs - 300) continue
            if (seg.uuid in skippedThisView) continue
            when (action) {
                SegmentAction.Skip -> {
                    skippedThisView += seg.uuid
                    val dur = player.duration
                    val target = if (dur != C.TIME_UNSET && seg.endMs >= dur - 500) dur else seg.endMs
                    player.seekTo(target)
                    if (s.sbShowToast) _events.tryEmit(PlayerEvent.Skipped(seg, pos))
                    scope.launch { sponsorBlock.reportSkip(s.sbServer, seg.uuid) }
                    return
                }
                SegmentAction.Ask -> prompt = seg
                else -> Unit
            }
        }
        if (prompt != st.skipPrompt) _state.update { it.copy(skipPrompt = prompt) }
    }

    // ---------------------------------------------------------------- ticker

    private fun startTicker() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                updateProgress()
                val st = _state.value
                if (player.isPlaying) {
                    // Flow's pause_video_when_muted: system/player volume at 0 pauses (voice-over ducking excluded).
                    if (settings.current.pauseWhenMuted && player.volume == 0f && !_state.value.voiceOverOn) player.pause()
                    checkSegments(player.currentPosition)
                    reporter?.progress(seconds(player.currentPosition), playing = true)
                    if (System.currentTimeMillis() - lastSavedAt > 5_000) savePosition()
                }
                if (st.sleepAt in 1..System.currentTimeMillis()) {
                    player.pause()
                    player.volume = 1f
                    // Flow's sleep_timer_close_app_on_expiry.
                    if (settings.current.sleepTimerCloseAppOnExpiry) {
                        (context as? android.app.Activity)?.finish()
                    }
                    _state.update { it.copy(sleepAt = 0) }
                    _events.tryEmit(PlayerEvent.Message("Sleep timer: playback paused", extendSleep = true))
                } else if (settings.current.sleepFadeOut && st.sleepAt > System.currentTimeMillis() && st.sleepAt - System.currentTimeMillis() <= 30_000L) {
                    val remaining = (st.sleepAt - System.currentTimeMillis()).coerceIn(0L, 30_000L)
                    player.volume = (remaining / 30_000f).coerceIn(0f, 1f)
                } else if (player.volume != 1f && (st.sleepAt == 0L || !settings.current.sleepFadeOut)) {
                    player.volume = 1f
                }
                if (!player.isPlaying && st.sleepAt == 0L) break
                delay(200)
            }
        }
    }

    fun updateProgress() {
        val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: ((_state.value.details?.durationSec ?: 0) * 1000)
        _progress.value = Progress(player.currentPosition.coerceAtLeast(0), dur, player.bufferedPosition)
    }

    private fun seconds(ms: Long) = ms.coerceAtLeast(0) / 1000.0

    /** The last report to the account's history for the video being left. */
    private fun finishReport() {
        if (_state.value.current != null) reporter?.finish(seconds(player.currentPosition))
    }

    private fun savePosition(finished: Boolean = false) {
        val d = _state.value.details ?: return
        if (d.isLive) return
        val pos = if (finished) {
            d.durationSec.coerceAtLeast(0) * 1000
        } else {
            if (player.playbackState == Player.STATE_ENDED) return
            player.currentPosition.takeIf { it > 0 } ?: return
        }
        lastSavedAt = System.currentTimeMillis()
        scope.launch { library.savePosition(d.id, pos) }
    }
}
