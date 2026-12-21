package com.litetube.app.ui.screens.watch

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.litetube.app.player.PlayerManager
import com.litetube.app.player.PlayerState
import com.litetube.app.util.Format
import com.litetube.app.util.speed
import kotlinx.coroutines.launch

private enum class Page { Main, Quality, Speed, Captions, Audio, Sleep }

/** The player's gear menu: quality, speed, captions, audio track, loop, sleep timer... */
@Composable
fun PlayerSettingsSheet(
    manager: PlayerManager,
    state: PlayerState,
    zoom: Boolean,
    onZoom: (Boolean) -> Unit,
    showStats: Boolean,
    onStats: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(Page.Main) }
    val cfg = LocalConfiguration.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = if (isLandscape) 340.dp else BottomSheetDefaults.SheetMaxWidth,
        dragHandle = if (isLandscape) null else { { BottomSheetDefaults.DragHandle() } },
    ) {
        AnimatedContent(
            page,
            transitionSpec = {
                if (targetState != Page.Main) (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut())
                else (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut())
            },
            label = "playerSettings",
        ) { p ->
            Column(Modifier.fillMaxWidth().heightIn(max = if (isLandscape) 220.dp else 560.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = if (isLandscape) 6.dp else 0.dp, bottom = if (isLandscape) 6.dp else 12.dp)) {
                when (p) {
                    Page.Main -> {
                        val qualityLabel = when {
                            state.audioOnly -> "Audio only"
                            state.selectedQuality == 0 -> "Auto" + (state.playingQuality.takeIf { it > 0 }?.let { " (${it}p)" } ?: "")
                            else -> "${state.selectedQuality}p"
                        }
                        val container = com.litetube.app.ui.LocalContainer.current
                        // Flow's sheet layout: Video / Playback / Audio / Captions / Overlay / Display.
                        SectionTitle("Video", isLandscape)
                        if (!state.audioOnly && state.qualities.isNotEmpty()) MenuRow(Icons.Outlined.Tune, "Quality", qualityLabel, isLandscape) { page = Page.Quality }
                        SectionTitle("Playback", isLandscape)
                        val incognitoScope = rememberCoroutineScope()
                        val incognitoOn = container.settings.current.incognito
                        Row(Modifier.fillMaxWidth().clickable { val v = !incognitoOn; incognitoScope.launch { container.settings.set(com.litetube.app.data.prefs.K.incognito, v) } }.padding(horizontal = 20.dp, vertical = if (isLandscape) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.VisibilityOff, null)
                            Spacer(Modifier.width(20.dp))
                            Text("Incognito (don't save history)", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Switch(checked = incognitoOn, onCheckedChange = { v -> incognitoScope.launch { container.settings.set(com.litetube.app.data.prefs.K.incognito, v) } }, modifier = if (isLandscape) Modifier.scale(0.8f) else Modifier)
                        }
                        if (state.current?.isLive != true) MenuRow(Icons.Outlined.Speed, "Playback speed", if (state.speed == 1f) "Normal" else Format.speed(state.speed), isLandscape) { page = Page.Speed }
                        ToggleRow(Icons.Outlined.Loop, "Loop video", state.loop, isLandscape) { manager.setLoop(it) }
                        if (state.current?.isLive != true) {
                            val cfg2 = com.litetube.app.ui.LocalContainer.current.settings.current
                            val autoplayScope = rememberCoroutineScope()
                            Row(Modifier.fillMaxWidth().clickable { val v = !cfg2.autoplayNext; autoplayScope.launch { container.settings.set(com.litetube.app.data.prefs.K.autoplayNext, v) } }.padding(horizontal = 20.dp, vertical = if (isLandscape) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.SkipNext, null)
                                Spacer(Modifier.width(20.dp))
                                Text("Autoplay next", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Switch(checked = cfg2.autoplayNext, onCheckedChange = { v -> autoplayScope.launch { container.settings.set(com.litetube.app.data.prefs.K.autoplayNext, v) } }, modifier = if (isLandscape) Modifier.scale(0.8f) else Modifier)
                            }
                        }
                        if (state.segments.isNotEmpty()) {
                            val cfg3 = com.litetube.app.ui.LocalContainer.current.settings.current
                            val sbScope = rememberCoroutineScope()
                            Row(Modifier.fillMaxWidth().clickable { val v = !cfg3.sbEnabled; sbScope.launch { container.settings.set(com.litetube.app.data.prefs.K.sbEnabled, v) } }.padding(horizontal = 20.dp, vertical = if (isLandscape) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Tune, null)
                                Spacer(Modifier.width(20.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("SponsorBlock on this video", style = MaterialTheme.typography.bodyLarge)
                                    Text("${state.segments.size} segments", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = cfg3.sbEnabled, onCheckedChange = { v -> sbScope.launch { container.settings.set(com.litetube.app.data.prefs.K.sbEnabled, v) } }, modifier = if (isLandscape) Modifier.scale(0.8f) else Modifier)
                            }
                        }
                        if (state.audioTracks.size > 1) {
                            SectionTitle("Audio", isLandscape)
                            MenuRow(Icons.AutoMirrored.Outlined.VolumeUp, "Audio track", state.audioTracks.firstOrNull { it.id == state.selectedAudio }?.label ?: "Default", isLandscape) { page = Page.Audio }
                        }
                        SectionTitle("Captions", isLandscape)
                        MenuRow(Icons.Outlined.ClosedCaption, "Captions", state.captions.firstOrNull { it.id == state.selectedCaption }?.label ?: state.externalCaption?.label ?: if (state.captions.isEmpty()) "Unavailable" else "Off", isLandscape) {
                            page = Page.Captions
                        }
                        val sheetScope = rememberCoroutineScope()
                        val voVolume = container.settings.current.voiceOverOriginalVolume
                        var voVol by remember { mutableFloatStateOf(voVolume) }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (isLandscape) 2.dp else 6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.RecordVoiceOver, null)
                                Spacer(Modifier.width(20.dp))
                                Text("Voice-over volume", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                Text("${(voVol * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Slider(
                                value = voVol,
                                onValueChange = {
                                    voVol = (Math.round(it * 20) / 20f)
                                    sheetScope.launch { container.settings.set(com.litetube.app.data.prefs.K.voiceOverOriginalVolume, voVol) }
                                },
                                valueRange = 0f..1f,
                            )
                        }
                        SectionTitle("Overlay controls", isLandscape)
                        val shareContext = LocalContext.current
                        val shareActions = com.litetube.app.ui.LocalActions.current
                        val shareVideo = state.current
                        MenuRow(Icons.Outlined.ContentCopy, "Copy link at timestamp", Format.position(manager.progress.value.positionMs), isLandscape) {
                            if (shareVideo != null) {
                                val sec = (manager.progress.value.positionMs / 1000).toInt()
                                val url = "https://youtu.be/${shareVideo.id}?t=$sec"
                                val clipboard = shareContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("LiteTube link", url))
                                shareActions.toast("Link at ${Format.position(manager.progress.value.positionMs)} copied")
                            }
                            onDismiss()
                        }
                        if (shareVideo != null && !shareVideo.isLive) {
                            MenuRow(Icons.Outlined.Headphones, "Play in background", "Audio only", isLandscape) {
                                manager.setAudioOnly(true)
                                onDismiss()
                            }
                        }
                        MenuRow(Icons.Outlined.Bedtime, "Sleep timer", when {
                            state.sleepAtEnd -> "End of video"
                            state.sleepAt > 0 -> "${((state.sleepAt - System.currentTimeMillis()) / 60_000 + 1)} min left"
                            else -> "Off"
                        }, isLandscape) { page = Page.Sleep }
                        if (container.settings.current.sbSubmitEnabled && container.settings.current.sbEnabled) {
                            MenuRow(Icons.Outlined.Tune, "Submit segment here", "30s sponsor from now", isLandscape) { manager.submitSegmentAtPlayhead(); onDismiss() }
                        }
                        SectionTitle("Display", isLandscape)
                        if (state.current?.isLive != true) ToggleRow(Icons.Outlined.Headphones, "Audio only", state.audioOnly, isLandscape) { manager.setAudioOnly(it); onDismiss() }
                        ToggleRow(Icons.Outlined.AspectRatio, "Zoom to fill", zoom, isLandscape) { onZoom(it) }
                        ToggleRow(Icons.Outlined.Info, "Stats for nerds", showStats, isLandscape) { onStats(it); onDismiss() }
                    }
                    Page.Quality -> {
                        Header("Quality", isLandscape) { page = Page.Main }
                        Choice("Auto", "Adjusts to your connection", state.selectedQuality == 0, isLandscape) { manager.applyQuality(0); onDismiss() }
                        val sheetCfg = com.litetube.app.ui.LocalContainer.current.settings.current
                        // Flow's quality_sizes_enabled: show each option's size tier in the label.
                        fun tierLabel(h: Int) = when {
                            h >= 2160 -> "4K"; h >= 1440 -> "QHD"; h >= 1080 -> "FHD"; h >= 720 -> "HD"; h >= 480 -> "SD"; else -> "Low"
                        }
                        if (sheetCfg.groupedQualitySelectorEnabled) {
                            // Flow's grouped_quality_selector_enabled: bucket by height tier.
                            val tiers = listOf(2160 to "2160p · 4K", 1440 to "1440p · QHD", 1080 to "1080p · FHD", 720 to "720p · HD", 480 to "480p · SD", 360 to "360p")
                            for ((cap, title) in tiers) {
                                val inTier = state.qualities.filter { it.height in (cap * 3 / 4)..cap }
                                if (inTier.isEmpty()) continue
                                Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
                                inTier.forEach { q ->
                                    Choice(q.label, if (sheetCfg.qualitySizesEnabled) tierLabel(q.height) else if (q.height >= 2160) "4K" else if (q.height >= 1440) "HD" else if (q.height >= 720) "HD" else null, state.selectedQuality == q.height, isLandscape) {
                                        manager.applyQuality(q.height); onDismiss()
                                    }
                                }
                            }
                            val rest = state.qualities.filter { q -> tiers.none { (cap, _) -> q.height in (cap * 3 / 4)..cap } }
                            rest.forEach { q ->
                                Choice(q.label, if (sheetCfg.qualitySizesEnabled) tierLabel(q.height) else null, state.selectedQuality == q.height, isLandscape) {
                                    manager.applyQuality(q.height); onDismiss()
                                }
                            }
                        } else {
                            state.qualities.forEach { q ->
                                Choice(q.label, if (sheetCfg.qualitySizesEnabled) tierLabel(q.height) else if (q.height >= 2160) "4K" else if (q.height >= 1440) "HD" else if (q.height >= 720) "HD" else null, state.selectedQuality == q.height, isLandscape) {
                                    manager.applyQuality(q.height); onDismiss()
                                }
                            }
                        }
                    }
                    Page.Speed -> {
                        Header("Playback speed", isLandscape) { page = Page.Main }
                        val cfg = com.litetube.app.ui.LocalContainer.current.settings.current
                        val speedScope = rememberCoroutineScope()
                        val speedSettings = com.litetube.app.ui.LocalContainer.current.settings
                        if (cfg.speedSliderEnabled) {
                            // Flow's player_sheet_speed: the sheet's own remembered level.
                            var custom by remember { mutableFloatStateOf(cfg.playerSheetSpeed.takeIf { it > 0f } ?: state.speed) }
                            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                                Text(Format.speed(custom), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
                                Slider(value = custom, onValueChange = { custom = (Math.round(it * 20) / 20f) }, valueRange = 0.25f..4f, onValueChangeFinished = {
                                    speedScope.launch { speedSettings.set(com.litetube.app.data.prefs.K.playerSheetSpeed, custom) }
                                    manager.setSpeed(custom)
                                })
                            }
                        }
                        val chips = if (cfg.customSpeedsEnabled) {
                            cfg.customSpeedPresets.split(',').mapNotNull { it.trim().toFloatOrNull() }.filter { it.isFinite() && it in 0.25f..4f }.ifEmpty { listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f) }
                        } else {
                            listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
                        }
                        chips.forEach { s ->
                            Choice(if (s == 1f) "Normal" else Format.speed(s), null, state.speed == s, isLandscape) { manager.setSpeed(s); onDismiss() }
                        }
                    }
                    Page.Captions -> {
                        val context = LocalContext.current
                        Header("Captions", isLandscape) { page = Page.Main }
                        val subtitleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                            if (uri != null) {
                                runCatching {
                                    context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                manager.addExternalCaption(uri)
                            }
                        }
                        Choice("Off", null, state.selectedCaption == null && state.externalCaption == null, isLandscape) { manager.selectCaption(null); onDismiss() }
                        state.captions.forEach { c -> Choice(c.label, null, state.selectedCaption == c.id, isLandscape) { manager.selectCaption(c.id); onDismiss() } }
                        // Flow's "Add subtitle file": a subtitle file from disk for this video
                        state.externalCaption?.let { ext ->
                            Choice(ext.label, "added", true, isLandscape) { onDismiss() }
                            Choice("Remove ${ext.label}", null, false, isLandscape) { manager.removeExternalCaption(); onDismiss() }
                        }
                        state.externalCaptionError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                        }
                        Row(
                            Modifier.fillMaxWidth().clickable { subtitleLauncher.launch(arrayOf("*/*")) }.padding(horizontal = 20.dp, vertical = if (isLandscape) 8.dp else 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.ClosedCaption, null)
                            Spacer(Modifier.width(20.dp))
                            Text("Add subtitle file…", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                    Page.Audio -> {
                        Header("Audio track", isLandscape) { page = Page.Main }
                        state.audioTracks.forEach { a -> Choice(a.label, null, state.selectedAudio == a.id, isLandscape) { manager.selectAudio(a.id); onDismiss() } }
                    }
                    Page.Sleep -> {
                        Header("Sleep timer", isLandscape) { page = Page.Main }
                        Choice("Off", null, state.sleepAt == 0L && !state.sleepAtEnd, isLandscape) { manager.setSleepTimer(0); onDismiss() }
                        listOf(10, 15, 20, 30, 45, 60).forEach { m -> Choice("$m minutes", null, false, isLandscape) { manager.setSleepTimer(m); onDismiss() } }
                        Choice("End of video", null, state.sleepAtEnd, isLandscape) { manager.setSleepTimer(-1); onDismiss() }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, compact: Boolean = false) {
    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = if (compact) 4.dp else 8.dp))
}

@Composable
private fun Header(title: String, compact: Boolean = false, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onBack).padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
        Spacer(Modifier.width(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, value: String, compact: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null)
        Spacer(Modifier.width(20.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, checked: Boolean, compact: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = if (compact) 2.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null)
        Spacer(Modifier.width(20.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange, modifier = if (compact) Modifier.scale(0.8f) else Modifier)
    }
}

@Composable
private fun Choice(title: String, badge: String?, selected: Boolean, compact: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Check, null, Modifier.size(22.dp), tint = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent)
        Spacer(Modifier.width(20.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (badge != null) {
            Spacer(Modifier.width(6.dp))
            Text(badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}
