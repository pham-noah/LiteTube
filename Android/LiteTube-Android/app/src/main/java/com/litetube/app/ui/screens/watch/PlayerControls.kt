package com.litetube.app.ui.screens.watch

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.RecordVoiceOver as RecordVoiceOverOutlined
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.ClosedCaptionOff
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowRight
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ModeComment
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.litetube.app.player.PlayerManager
import com.litetube.app.player.PlayerState
import com.litetube.app.ui.FocusSurface
import com.litetube.app.ui.LocalSettings
import com.litetube.app.util.Format
import com.litetube.app.util.speed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class SeekSide { Back, Forward }

/** The see-through dark circle behind each control, as in YouTube's 2025 player. */
private val ControlBg = Color.Black.copy(alpha = 0.4f)

/**
 * Everything drawn over the video: the controls shade, double-tap seeking, hold for 2x,
 * fullscreen swipe controls, the seek bar with previews, and SponsorBlock's skip button.
 */
@Composable
fun PlayerControls(
    manager: PlayerManager,
    state: PlayerState,
    fullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onCollapse: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenChapters: () -> Unit,
    modifier: Modifier = Modifier,
    /** Like, dislike, comments, save and share, under the seek bar in fullscreen (as on YouTube). */
    fullscreenActions: (@Composable () -> Unit)? = null,
    /** Fullscreen: swiping up on the video shows More videos. */
    onSwipeUp: () -> Unit = {},
    /** Fullscreen: swiping down closes More videos, else leaves fullscreen (when that setting is on). */
    onSwipeDown: () -> Unit = {},
    /** Fullscreen: a vertical swipe in progress, as a share of the height (down > 0). */
    onSwipeDrag: (Float) -> Unit = {},
    /** Fullscreen: the swipe ended, whatever it did. */
    onSwipeRelease: () -> Unit = {},
    /** Fullscreen: tapping the title opens the description beside the video, as on YouTube. */
    onTitleClick: () -> Unit = {},
    /** Fullscreen: a right swipe opens comments when that gesture option is on. */
    onSwipeRight: (() -> Unit)? = null,
    /** Opens the comments (or live chat) panel; null hides the comments button. */
    onComments: (() -> Unit)? = null,
    /** Enters picture-in-picture; null hides the PiP button. */
    onTogglePip: (() -> Unit)? = null,
) {
    val appActions = com.litetube.app.ui.LocalActions.current
    val container = com.litetube.app.ui.LocalContainer.current
    val uiScope = rememberCoroutineScope()
    val settings = LocalSettings.current
    val progress by manager.progress.collectAsState()
    val context = LocalContext.current
    // Surface voice-over failures once: toast, then clear the sticky error.
    LaunchedEffect(state.voiceOverError) {
        state.voiceOverError?.let { appActions.toast(it); manager.clearVoiceOverError() }
    }

    // Voice-over language picker: the video's caption languages, one tap to dub.
    if (state.voiceOverLanguages.isNotEmpty()) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { manager.dismissVoiceOverPicker() },
            title = { Text("Voice-over language", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    state.voiceOverLanguages.forEach { lang ->
                        Text(
                            lang,
                            color = Color.White,
                            fontSize = 16.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { manager.startVoiceOver(lang) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { manager.dismissVoiceOverPicker() }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            },
            containerColor = Color(0xE6101010),
        )
    }
    var visible by remember { mutableStateOf(true) }
    var interaction by remember { mutableIntStateOf(0) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    val latestProgress by rememberUpdatedState(progress)
    var seekSide by remember { mutableStateOf<SeekSide?>(null) }
    var seekAmount by remember { mutableIntStateOf(0) }
    var seekTick by remember { mutableIntStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    var swipe by remember { mutableStateOf<Pair<ImageVector, Float>?>(null) }
    // Flow's overlay_lock_mode_enabled: when locked, only the unlock button responds.
    var controlsLocked by remember { mutableStateOf(false) }
    var sleepMenuOpen by remember { mutableStateOf(false) }
    // Sleep timer quick menu (the overlay button when enabled in settings).
    if (sleepMenuOpen) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { sleepMenuOpen = false },
            title = { Text("Sleep timer", color = Color.White) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    listOf(0 to "Off", 10 to "10 minutes", 15 to "15 minutes", 20 to "20 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "60 minutes", -1 to "End of video").forEach { (mins, label) ->
                        Text(
                            label, color = Color.White,
                            modifier = Modifier.fillMaxWidth().clickable {
                                manager.setSleepTimer(mins); sleepMenuOpen = false; interaction++
                                appActions.toast(if (mins == 0) "Sleep timer off" else "Sleep timer: $label")
                            }.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { sleepMenuOpen = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            },
            containerColor = Color(0xE6101010),
        )
    }
    val step = settings.doubleTapSeekSec

    // Auto-hide while playing.
    LaunchedEffect(visible, interaction, state.isPlaying, scrubMs) {
        if (visible && state.isPlaying && scrubMs == null) {
            // Flow's controls_show_delay_ms: extra linger before controls fade.
            delay(settings.controlsTimeoutSec * 1000L + settings.controlsShowDelayMs.toLong())
            visible = false
        }
    }
    LaunchedEffect(seekTick) {
        if (seekSide != null) {
            delay(800)
            seekSide = null
            seekAmount = 0
        }
    }
    val latestState by rememberUpdatedState(state)
    val latestSettings by rememberUpdatedState(settings)
    val latestStep by rememberUpdatedState(step)
    val tapScope = rememberCoroutineScope()
    val latestSwipeUp by rememberUpdatedState(onSwipeUp)
    val latestSwipeDown by rememberUpdatedState(onSwipeDown)
    val latestSwipeDrag by rememberUpdatedState(onSwipeDrag)
    val latestSwipeRelease by rememberUpdatedState(onSwipeRelease)
    val latestSwipeRight by rememberUpdatedState(onSwipeRight)

    BoxWithConstraints(modifier.fillMaxSize()) {
        // Gesture layer.
        Box(
            Modifier.fillMaxSize()
                .pointerInput(Unit) {
                    // YouTube's taps: one tap shows or hides the controls; a double tap on the left or
                    // right seeks; while that seek is showing, each further tap on the same side seeks
                    // again at once. Sides come from the player's size now, never a stale one.
                    var lastUpAt = 0L
                    var lastUpPos = Offset.Zero
                    var pendingTap: kotlinx.coroutines.Job? = null
                    val slop = 48.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                        if (up == null) {
                            // Held (or dragged away): hold for 2x while it stays down.
                            val s = latestSettings
                            val pressed = currentEvent.changes.any { it.pressed }
                            if (pressed && s.holdForSpeed && latestState.isPlaying && latestState.current?.isLive != true &&
                                currentEvent.changes.none { it.isConsumed }) {
                                pendingTap?.cancel()
                                holding = true
                                var holdNow = s.holdSpeed
                                manager.player.setPlaybackSpeed(holdNow)
                                visible = false
                                if (s.holdSpeedSlide) {
                                    // Flow's hold_speed_slide: slide while holding to change speed.
                                    var lastX = currentEvent.changes.firstOrNull()?.position?.x ?: 0f
                                    var slideAccum = 0f
                                    while (true) {
                                        val moved = withTimeoutOrNull(16) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Main) }
                                        if (moved == null) {
                                            if (currentEvent.changes.none { it.pressed }) break
                                            continue
                                        }
                                        if (moved.changes.none { it.pressed }) break
                                        val x = moved.changes.firstOrNull()?.position?.x ?: lastX
                                        slideAccum += (x - lastX)
                                        lastX = x
                                        val step = (slideAccum / 120f).toInt()
                                        if (step != 0) {
                                            slideAccum -= step * 120f
                                            holdNow = (holdNow + step * 0.25f).coerceIn(0.25f, 4f)
                                            manager.player.setPlaybackSpeed(holdNow)
                                        }
                                    }
                                } else {
                                    waitForUpOrCancellation()
                                }
                                holding = false
                                manager.player.setPlaybackSpeed(latestState.speed.takeIf { it != holdNow } ?: 1f)
                            }
                            return@awaitEachGesture
                        }
                        // Flow's chapter_skip_gesture_enabled: two-finger double tap jumps chapters.
                        if (latestSettings.chapterSkipGestureEnabled && currentEvent.changes.size >= 2) {
                            val chapters = latestState.details?.chapters.orEmpty()
                            if (chapters.isNotEmpty()) {
                                val posSec = latestProgress.positionMs / 1000L
                                val forward = up.position.x > size.width.toFloat() / 2f
                                val target = if (forward) {
                                    chapters.firstOrNull { it.startSec > posSec + 1 }?.startSec
                                } else {
                                    chapters.lastOrNull { it.startSec < posSec - 1 }?.startSec
                                }
                                if (target != null) {
                                    manager.seekTo(target * 1000L)
                                    lastUpAt = up.uptimeMillis
                                    lastUpPos = up.position
                                    return@awaitEachGesture
                                }
                            }
                        }
                        val w = size.width.toFloat()
                        val x = up.position.x
                        // Flow's double_tap_seek_zone: edges (default) / sides / full width.
                        val zone = latestSettings.doubleTapSeekZone
                        val side = when {
                            zone == "full" -> if (x < w * 0.5f) SeekSide.Back else SeekSide.Forward
                            zone == "sides" && x >= w * 0.25f && x <= w * 0.75f -> null
                            x < w * 0.4f -> SeekSide.Back
                            x > w * 0.6f -> SeekSide.Forward
                            else -> null
                        }
                        val stepMs = latestStep * 1000L
                        val now = up.uptimeMillis
                        val quick = now - lastUpAt < viewConfiguration.doubleTapTimeoutMillis + 100 && (up.position - lastUpPos).getDistance() < slop * 3
                        val active = seekSide
                        when {
                            active != null && side == active -> {
                                pendingTap?.cancel()
                                manager.seekBy(if (side == SeekSide.Back) -stepMs else stepMs)
                                seekAmount += latestStep; seekTick++
                            }
                            quick && (pendingTap?.isActive == true || !latestSettings.waitForDoubleTap) -> {
                                pendingTap?.cancel()
                                if (side != null) {
                                    manager.seekBy(if (side == SeekSide.Back) -stepMs else stepMs)
                                    seekSide = side; seekAmount = latestStep; seekTick++
                                    visible = false
                                } else {
                                    manager.togglePlay(); visible = true; interaction++
                                }
                            }
                            else -> {
                                seekSide = null
                                // Flow's wait_for_double_tap: when off, a single tap acts at once.
                                if (!latestSettings.waitForDoubleTap) {
                                    visible = !visible; interaction++
                                } else {
                                    pendingTap = tapScope.launch {
                                        delay(viewConfiguration.doubleTapTimeoutMillis)
                                        visible = !visible; interaction++
                                    }
                                }
                            }
                        }
                        lastUpAt = now
                        lastUpPos = up.position
                    }
                }
                .then(
                    if (fullscreen) Modifier.pointerInput(settings.swipeBrightness, settings.swipeVolume, settings.swipeToDismissFullscreen, settings.seekSwipeGesturesEnabled, settings.swipeGesturesEnabled, settings.speedSwipeSide, settings.speedSwipeStep, settings.moreVideosSwipeEnabled, settings.chapterSkipGestureEnabled) {
                        var mode = 0 // 1 brightness, 2 volume, 3 dismiss / more videos
                        var startY = 0f
                        var value = 0f
                        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
                        detectVerticalDragGestures(
                            onDragStart = { o ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                startY = o.y
                                // Flow's speed_swipe_side: that side's vertical swipe changes
                                // speed instead of brightness/volume.
                                val onSpeedSide = settings.swipeGesturesEnabled && (when (settings.speedSwipeSide) {
                                    "left" -> o.x < w * 0.28f
                                    "right" -> o.x > w * 0.72f
                                    else -> false
                                } || (latestState.audioOnly && settings.musicSideSwipes && settings.musicSpeedSwipe && o.x < w * 0.28f))
                                mode = when {
                                    o.y > h * 0.72f && settings.moreVideosSwipeEnabled -> 3
                                    onSpeedSide -> 4
                                    o.x < w * 0.28f && settings.swipeBrightness -> 1
                                    o.x > w * 0.72f && (settings.swipeVolume || (latestState.audioOnly && settings.musicSideSwipes && settings.musicVolumeSwipe)) -> 2
                                    else -> 3
                                }
                                value = when (mode) {
                                    1 -> currentBrightness(context)
                                    2 -> audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol
                                    4 -> latestState.speed
                                    else -> 0f
                                }
                            },
                            onDragEnd = {
                                if (mode == 3) {
                                    // Flow's more_videos_swipe_enabled gates the pull-up (more videos).
                                    if (settings.moreVideosSwipeEnabled && value < -0.06f) latestSwipeUp()
                                    else if (value > 0.10f) latestSwipeDown()
                                    latestSwipeRelease()
                                }
                                swipe = null; mode = 0
                            },
                            onDragCancel = { if (mode == 3) latestSwipeRelease(); swipe = null; mode = 0 },
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                when (mode) {
                                    1 -> {
                                        value = (value - dy / (h * 0.8f)).coerceIn(0.01f, 1f)
                                        setBrightness(context, value)
                                        swipe = Icons.Filled.BrightnessMedium to value
                                    }
                                    2 -> {
                                        value = (value - dy / (h * 0.8f)).coerceIn(0f, 1f)
                                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * maxVol).roundToInt(), 0)
                                        swipe = Icons.AutoMirrored.Filled.VolumeUp to value
                                    }
                                    3 -> { value += dy / h; latestSwipeDrag(value) }
                                    4 -> {
                                        // Flow's speed_swipe_step (0 = 0.25 default).
                                        val stepV = settings.speedSwipeStep.takeIf { it > 0f } ?: 0.25f
                                        val steps = (-dy / 140f).toInt()
                                        if (steps != 0) {
                                            val next = (value + steps * stepV).coerceIn(0.25f, 4f)
                                            if (next != value) {
                                                value = next
                                                manager.setSpeed(next)
                                                swipe = Icons.Filled.FastForward to (next / 4f)
                                            }
                                        }
                                    }
                                }
                            },
                        )
                    } else Modifier
                )
                .then(
                    // Optional right swipe: opens comments and takes precedence over seek scrubbing.
                    if (fullscreen && settings.swipeRightOpensComments && onSwipeRight != null) Modifier.pointerInput(settings.swipeRightOpensComments) {
                        var startedRight = false
                        var fired = false
                        var distance = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val w = size.width.toFloat()
                                startedRight = offset.x > w * 0.55f
                                fired = false
                                distance = 0f
                            },
                            onDragEnd = { if (startedRight && fired) { latestSwipeRight?.invoke(); interaction++ } },
                            onDragCancel = { },
                            onHorizontalDrag = { change, dx ->
                                if (startedRight && dx > 0f) {
                                    change.consume()
                                    distance += dx
                                    val threshold = 64.dp.toPx()
                                    if (!fired && distance >= threshold) {
                                        fired = true
                                        latestSwipeRight?.invoke()
                                        interaction++
                                    }
                                }
                            },
                        )
                    } else Modifier
                )
                .then(
                    // Flow's seek_swipe_gestures_enabled: horizontal drag scrubs (preview, seek on end).
                    if (fullscreen && settings.swipeGesturesEnabled && settings.seekSwipeGesturesEnabled && !settings.swipeRightOpensComments) Modifier.pointerInput(settings.seekSwipeGesturesEnabled, settings.swipeGesturesEnabled, settings.swipeRightOpensComments) {
                        var seekAccum = 0f
                        var seekBase = 0L
                        detectHorizontalDragGestures(
                            onDragStart = { seekAccum = 0f; seekBase = latestProgress.positionMs },
                            onDragEnd = { scrubMs?.let { manager.seekTo(it) }; scrubMs = null; interaction++ },
                            onDragCancel = { scrubMs = null },
                            onHorizontalDrag = { change, dx ->
                                change.consume()
                                seekAccum += dx
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val durMs = latestProgress.durationMs.coerceAtLeast(1L)
                                scrubMs = (seekBase + (seekAccum / w * durMs).toLong()).coerceIn(0L, durMs)
                                interaction++
                            },
                        )
                    } else Modifier
                )
                .then(
                    // Flow's speed_two_finger_swipe: two-finger vertical swipe changes speed.
                    if (fullscreen && settings.speedTwoFingerSwipe) Modifier.pointerInput(settings.speedTwoFingerSwipe, settings.speedSwipeStep) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var twoDown = false
                            var lastY: Float? = null
                            while (true) {
                                val ev = awaitPointerEvent()
                                val pressed = ev.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2) twoDown = true
                                if (!twoDown) continue
                                val y = pressed.minByOrNull { it.id.value }?.position?.y ?: continue
                                val prevY = lastY; lastY = y
                                if (prevY == null) continue
                                val stepsT = (-(y - prevY) / 140f).toInt()
                                if (stepsT != 0) {
                                    val stepV = settings.speedSwipeStep.takeIf { it > 0f } ?: 0.25f
                                    val cur = latestState.speed
                                    val nextT = (cur + stepsT * stepV).coerceIn(0.25f, 4f)
                                    if (nextT != cur) {
                                        manager.setSpeed(nextT)
                                        swipe = Icons.Filled.FastForward to (nextT / 4f)
                                        interaction++
                                    }
                                }
                            }
                        }
                    } else Modifier
                )
        )

        // Double-tap seek feedback.
        AnimatedVisibility(seekSide == SeekSide.Back, Modifier.align(Alignment.CenterStart).fillMaxHeight().width(maxWidth * 0.4f), enter = fadeIn(), exit = fadeOut()) {
            SeekRipple(seekAmount, forward = false, style = settings.seekIndicatorStyle)
        }
        AnimatedVisibility(seekSide == SeekSide.Forward, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(maxWidth * 0.4f), enter = fadeIn(), exit = fadeOut()) {
            SeekRipple(seekAmount, forward = true, style = settings.seekIndicatorStyle)
        }

        // Hold-for-speed pill.
        AnimatedVisibility(holding && settings.overlaySpeedIndicatorEnabled, Modifier.align(Alignment.TopCenter).padding(top = 14.dp), enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut()) {
            Pill { Text(Format.speed(settings.holdSpeed), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Icon(Icons.Filled.FastForward, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
        }

        // Brightness / volume indicator.
        // Flow's gesture_overlay_style: "" circular (default pill) / vertical / horizontal (bar) / minimal / slim.
        // The choice colours the bar: minimal hides the icon, slim thins the pill.
        swipe?.let { (icon, v) ->
            val overlay = settings.gestureOverlayStyle
            Box(Modifier.align(Alignment.TopCenter).padding(top = 24.dp)) {
                Pill {
                    if (overlay != "minimal") {
                        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    LinearProgressIndicator(
                        progress = { v },
                        modifier = when (overlay) {
                            "slim" -> Modifier.width(120.dp).height(2.dp).clip(CircleShape)
                            "vertical" -> Modifier.height(80.dp).width(4.dp).clip(CircleShape)
                            else -> Modifier.width(120.dp).height(4.dp).clip(CircleShape)
                        },
                        color = Color.White, trackColor = Color.White.copy(alpha = 0.3f),
                    )
                }
            }
        }

        // Main controls.
        AnimatedVisibility(
            visible = visible || scrubMs != null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val fsPad = if (fullscreen) Modifier.displayCutoutPadding().navigationBarsPadding() else Modifier
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)))
                // Top row
                Row(
                    fsPad.fillMaxWidth().align(Alignment.TopStart).padding(horizontal = 4.dp, vertical = if (fullscreen) 12.dp else 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.padding(6.dp)) {
                        CircleButton(Icons.Rounded.KeyboardArrowDown, "Minimize", 40.dp) { if (fullscreen) onToggleFullscreen() else onCollapse() }
                    }
                    if (fullscreen && settings.showTitleInPlayer) {
                        Column(Modifier.weight(1f).padding(start = 4.dp).clip(RoundedCornerShape(8.dp)).clickable { interaction++; onTitleClick() }.padding(horizontal = 4.dp, vertical = 2.dp)) {
                            Text(state.current?.title.orEmpty(), color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(state.current?.channelName.orEmpty(), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    } else Spacer(Modifier.weight(1f))
                    // Autoplay switch, captions and settings: the top-right of YouTube's player, on one pill.
                    if (controlsLocked) {
                        Box(Modifier.padding(end = 6.dp)) {
                            CircleButton(Icons.Rounded.LockOpen, "Unlock controls", 40.dp) { controlsLocked = false; interaction++ }
                        }
                    } else Row(
                        Modifier.padding(end = 6.dp).height(40.dp).clip(RoundedCornerShape(20.dp)).background(ControlBg).padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    if (settings.overlayAutoplayEnabled && state.current?.isLive != true) {
                        androidx.compose.material3.Switch(
                            checked = settings.autoplayNext,
                            onCheckedChange = { on ->
                                interaction++
                                uiScope.launch { container.settings.set(com.litetube.app.data.prefs.K.autoplayNext, on) }
                                appActions.toast(if (on) "Autoplay is on" else "Autoplay is off")
                            },
                            thumbContent = {
                                Icon(if (settings.autoplayNext) Icons.Filled.PlayArrow else Icons.Filled.Pause, null, Modifier.size(14.dp))
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedTrackColor = Color.White.copy(alpha = 0.5f), checkedThumbColor = Color.White, checkedIconColor = Color.Black,
                                uncheckedTrackColor = Color.White.copy(alpha = 0.2f), uncheckedThumbColor = Color.White.copy(alpha = 0.9f),
                                uncheckedIconColor = Color.Black, uncheckedBorderColor = Color.Transparent,
                            ),
                            modifier = Modifier.scale(0.72f).semantics { contentDescription = "Autoplay" },
                        )
                    }
                    if (settings.overlayCcEnabled) IconButton(onClick = {
                        interaction++
                        when {
                            state.captions.isEmpty() -> appActions.toast("Captions aren't available for this video")
                            state.selectedCaption != null -> manager.selectCaption(null)
                            else -> manager.selectCaption(state.captions.firstOrNull { it.language?.startsWith(java.util.Locale.getDefault().language) == true }?.id ?: state.captions.first().id)
                        }
                    }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            if (state.selectedCaption != null) Icons.Filled.ClosedCaption else Icons.Outlined.ClosedCaptionOff, "Captions",
                            tint = Color.White.copy(alpha = if (state.captions.isEmpty()) 0.5f else 1f), modifier = Modifier.size(22.dp),
                        )
                    }
                    if (settings.overlayVoiceOverEnabled || state.voiceOverOn || state.voiceOverLoading || state.voiceOverLanguages.isNotEmpty()) IconButton(onClick = { interaction++; manager.toggleVoiceOver() }, modifier = Modifier.size(40.dp)) {
                        if (state.voiceOverLoading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        } else {
                            Icon(
                                if (state.voiceOverOn) Icons.Filled.RecordVoiceOver else Icons.Outlined.RecordVoiceOverOutlined, "Voice-over translation",
                                tint = if (state.voiceOverOn) Color.White else Color.White.copy(alpha = if (state.voiceOverError == null) 1f else 0.6f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (settings.overlaySleeptimerEnabled) IconButton(onClick = { interaction++; sleepMenuOpen = true }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Outlined.Bedtime, "Sleep timer",
                            tint = Color.White.copy(alpha = if (state.sleepAt > 0 || state.sleepAtEnd) 1f else 0.85f), modifier = Modifier.size(22.dp),
                        )
                    }
                    if (settings.overlayCommentsEnabled && onComments != null) IconButton(onClick = { interaction++; onComments?.invoke() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.ModeComment, "Comments", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    if (settings.overlayPipEnabled && onTogglePip != null) IconButton(onClick = { interaction++; onTogglePip?.invoke() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.PictureInPictureAlt, "Picture-in-picture", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    if (settings.overlayLockModeEnabled) IconButton(onClick = { interaction++; controlsLocked = true; appActions.toast("Controls locked — tap the lock to unlock") }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Lock, "Lock controls", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    IconButton(onClick = { interaction++; onOpenSettings() }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.Settings, "Settings", tint = Color.White, modifier = Modifier.size(22.dp)) }
                    }
                }

                // Center row
                Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (fullscreen) 56.dp else 36.dp)) {
                    if (settings.overlayNextPrevEnabled) CircleButton(Icons.Rounded.SkipPrevious, "Previous", 52.dp, enabled = state.hasPrevious || progress.positionMs > 3000) { manager.previous(); interaction++ }
                    Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                        if (state.buffering || state.loading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(52.dp))
                        } else {
                            Box(Modifier.size(68.dp).clip(CircleShape).background(ControlBg).clickable { manager.togglePlay(); interaction++ }, contentAlignment = Alignment.Center) {
                                AnimatedContent(
                                    targetState = when { state.ended -> 2; state.isPlaying -> 1; else -> 0 },
                                    transitionSpec = { (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut()) },
                                    label = "playIcon",
                                ) { s ->
                                    Icon(
                                        when (s) { 2 -> Icons.Rounded.Replay; 1 -> Icons.Rounded.Pause; else -> Icons.Rounded.PlayArrow },
                                        if (s == 1) "Pause" else "Play", tint = Color.White, modifier = Modifier.size(44.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (settings.overlayNextPrevEnabled) CircleButton(Icons.Rounded.SkipNext, "Next", 52.dp, enabled = state.hasNext) { manager.next(); interaction++ }
                }

                // Bottom row: time, chapter, fullscreen (fullscreen icon pinned to the right)
                val bottomPadding = when {
                    fullscreen -> 16.dp
                    state.current?.isLive == true -> 10.dp
                    else -> SeekbarHeight
                }
                Column(fsPad.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = bottomPadding)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            val live = state.current?.isLive == true
                            if (live) {
                                Box(Modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xFFCC0000)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                                    Text("LIVE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text(
                                    Format.position(scrubMs ?: progress.positionMs) + " / " + Format.position(progress.durationMs),
                                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(ControlBg).padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            val chapters = state.details?.chapters.orEmpty()
                            val chapter = chapters.lastOrNull { it.startSec * 1000 <= progress.positionMs }
                            if (chapter != null && !settings.hideChapters) {
                                Text("  •  ", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                                Row(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(6.dp)).clickable { onOpenChapters() }, verticalAlignment = Alignment.CenterVertically) {
                                    Text(chapter.title, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                                    Icon(Icons.Rounded.ChevronRight, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        Box(Modifier.padding(end = 4.dp)) {
                            CircleButton(if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fullscreen", 40.dp) { interaction++; onToggleFullscreen() }
                        }
                    }
                    if (fullscreen && state.current?.isLive != true) {
                        Seekbar(
                            positionMs = progress.positionMs, bufferedMs = progress.bufferedMs, durationMs = progress.durationMs,
                            segments = if (settings.sbEnabled) state.segments else emptyList(),
                            chapters = if (settings.seekbarChapters) state.details?.chapters.orEmpty() else emptyList(),
                            showThumb = true, scrubMs = scrubMs,
                            onScrub = { scrubMs = it; interaction++ }, onSeek = { manager.seekTo(it) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    if (fullscreen && fullscreenActions != null) {
                        Box(Modifier.padding(top = 6.dp)) { fullscreenActions() }
                    }
                }
            }
        }

        // Keep the entire inline seek target inside the video.
        if (!fullscreen && state.current?.isLive != true) {
            Seekbar(
                positionMs = progress.positionMs, bufferedMs = progress.bufferedMs, durationMs = progress.durationMs,
                segments = if (settings.sbEnabled) state.segments else emptyList(),
                chapters = if (settings.seekbarChapters) state.details?.chapters.orEmpty() else emptyList(),
                showThumb = visible || scrubMs != null, scrubMs = scrubMs,
                onScrub = { scrubMs = it; interaction++ }, onSeek = { manager.seekTo(it) },
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }

        // Scrub preview.
        // Flow's scrub_preview_style: hidden suppresses it; small/large size it.
        if (settings.scrubPreviewStyle != "hidden") scrubMs?.let { ms ->
            val frac = (ms.toFloat() / progress.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val previewW = when (settings.scrubPreviewStyle) {
                    "small" -> 120.dp; "large" -> 230.dp; else -> 170.dp
                }
                val x = (maxWidth * frac - previewW / 2).coerceIn(8.dp, maxWidth - previewW - 8.dp)
                ScrubPreview(
                    ms, progress.durationMs, state.details?.storyboards.orEmpty(), state.details?.chapters.orEmpty(),
                    showThumbnail = settings.seekbarThumbnails,
                    modifier = Modifier.align(Alignment.BottomStart).offset(x = x, y = if (fullscreen) (-130).dp else (-30).dp).width(previewW),
                )
            }
        }

        // SponsorBlock skip prompt.
        AnimatedVisibility(
            state.skipPrompt != null && settings.overlaySponsorblockEnabled,
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = if (fullscreen) 140.dp else 40.dp),
            enter = slideInHorizontally { it / 2 } + fadeIn(), exit = slideOutHorizontally { it / 2 } + fadeOut(),
        ) {
            val seg = state.skipPrompt
            FocusSurface(onClick = { manager.skipPrompted() }, shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.72f), contentColor = Color.White) {
                Row(Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(seg?.category?.color ?: 0xFF00D400)))
                    Spacer(Modifier.width(8.dp))
                    Text(if (seg?.isHighlight == true) "Skip to highlight" else "Skip ${seg?.category?.label?.lowercase() ?: "segment"}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Icon(Icons.Rounded.KeyboardDoubleArrowRight, null, Modifier.size(20.dp))
                }
            }
        }

        // Error overlay.
        state.error?.let { err ->
            Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(err, color = Color.White, style = MaterialTheme.typography.bodyMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { manager.retry() }) { Text("Retry", color = Color.White, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun SeekRipple(seconds: Int, forward: Boolean, style: String = "") {
    // Flow's seek_indicator_style: "" classic dome / "line" thin edge bar / "dot" small pill.
    if (style == "line") {
        Box(Modifier.fillMaxSize(), contentAlignment = if (forward) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.fillMaxHeight().width(4.dp).background(Color.White.copy(alpha = 0.55f)))
        }
        return
    }
    if (style == "dot") {
        Box(Modifier.fillMaxSize(), contentAlignment = if (forward) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.padding(horizontal = 18.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("$seconds s", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        return
    }
    val shape = if (forward) RoundedCornerShape(topStartPercent = 100, bottomStartPercent = 100) else RoundedCornerShape(topEndPercent = 100, bottomEndPercent = 100)
    Box(Modifier.fillMaxSize().clip(shape).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Chevrons(forward)
            Spacer(Modifier.height(4.dp))
            Text("$seconds seconds", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Three chevrons that light up in sequence, pointing the way of the seek. */
@Composable
private fun Chevrons(forward: Boolean) {
    var phase by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(160); phase = (phase + 1) % 4 } }
    Row {
        for (i in 0 until 3) {
            val idx = if (forward) i else 2 - i
            val a = if (idx == phase || idx == phase - 1) 1f else 0.35f
            Icon(
                if (forward) Icons.Filled.PlayArrow else Icons.Filled.PlayArrow, null,
                tint = Color.White.copy(alpha = a),
                modifier = Modifier.size(18.dp).graphicsLayer { scaleX = if (forward) 1f else -1f },
            )
        }
    }
}


@Composable
private fun CircleButton(icon: ImageVector, desc: String, size: androidx.compose.ui.unit.Dp, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(ControlBg).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = Color.White.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(size * 0.62f)) }
}

@Composable
private fun Pill(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

private fun currentBrightness(context: Context): Float {
    val activity = context as? Activity ?: return 0.5f
    val b = activity.window.attributes.screenBrightness
    if (b >= 0) return b
    return runCatching {
        android.provider.Settings.System.getInt(context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrDefault(0.5f)
}

private fun setBrightness(context: Context, value: Float) {
    val activity = context as? Activity ?: return
    val lp = activity.window.attributes
    lp.screenBrightness = value
    activity.window.attributes = lp
}

