package com.litetube.app.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwipeVertical
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import com.litetube.app.AppContainer
import com.litetube.app.BuildConfig
import com.litetube.app.R
import com.litetube.app.data.backup.FullBackup
import com.litetube.app.data.backup.SubscriptionFormats
import com.litetube.app.data.db.DownloadEntity
import com.litetube.app.data.prefs.AppSettings
import com.litetube.app.data.prefs.K
import com.litetube.app.data.prefs.SbCategory
import com.litetube.app.data.prefs.SegmentAction
import com.litetube.app.data.services.SponsorBlock
import com.litetube.app.ui.AppActions
import com.litetube.app.ui.LocalActions
import com.litetube.app.ui.LocalContainer
import com.litetube.app.ui.LocalSettings
import com.litetube.app.ui.components.AppLogo
import com.litetube.app.ui.components.BackTopBar
import com.litetube.app.ui.components.StateMessage
import com.litetube.app.ui.theme.LiteTubeTheme
import androidx.compose.ui.platform.LocalResources
import com.litetube.app.util.Format
import com.litetube.app.util.speed
import java.util.Locale
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsCategory(val key: String, val title: String, val summary: String, val icon: ImageVector)

private fun settingsCategories(context: Context) = listOf(
    SettingsCategory("general", context.getString(R.string.settings_category_general), context.getString(R.string.settings_category_general_summary), Icons.Outlined.Palette),
    SettingsCategory("content", context.getString(R.string.settings_category_content), context.getString(R.string.settings_category_content_summary), Icons.Outlined.Visibility),
    SettingsCategory("player", context.getString(R.string.settings_category_player), context.getString(R.string.settings_category_player_summary), Icons.Outlined.PlayCircle),
    SettingsCategory("gestures", context.getString(R.string.settings_category_gestures), context.getString(R.string.settings_category_gestures_summary), Icons.Outlined.SwipeVertical),
    SettingsCategory("captions", context.getString(R.string.settings_category_captions), context.getString(R.string.settings_category_captions_summary), Icons.Outlined.ClosedCaption),
    SettingsCategory("voiceover", context.getString(R.string.settings_category_voiceover), context.getString(R.string.settings_category_voiceover_summary), Icons.Outlined.RecordVoiceOver),
    SettingsCategory("shorts", context.getString(R.string.settings_category_shorts), context.getString(R.string.settings_category_shorts_summary), com.litetube.app.ui.icons.AppIcons.ShortsOutlined),
    SettingsCategory("sponsorblock", context.getString(R.string.settings_category_sponsorblock), context.getString(R.string.settings_category_sponsorblock_summary), Icons.Outlined.Block),
    SettingsCategory("ryd", context.getString(R.string.settings_category_ryd), context.getString(R.string.settings_category_ryd_summary), Icons.Outlined.ThumbDown),
    SettingsCategory("dearrow", context.getString(R.string.settings_category_dearrow), context.getString(R.string.settings_category_dearrow_summary), Icons.Outlined.Title),
    SettingsCategory("downloads", context.getString(R.string.settings_category_downloads), context.getString(R.string.settings_category_downloads_summary), Icons.Outlined.Download),
    SettingsCategory("privacy", context.getString(R.string.settings_category_privacy), context.getString(R.string.settings_category_privacy_summary), Icons.Outlined.PrivacyTip),
    SettingsCategory("backup", context.getString(R.string.settings_category_backup), context.getString(R.string.settings_category_backup_summary), Icons.Outlined.FileUpload),
    SettingsCategory("network", context.getString(R.string.settings_category_network), context.getString(R.string.settings_category_network_summary), Icons.Outlined.Lan),
    SettingsCategory("about", context.getString(R.string.settings_category_about), context.getString(R.string.settings_category_about_summary), Icons.Outlined.Info),
)

private val ACCENTS = listOf(
    0xFFFF0033 to R.string.settings_accent_red,
    0xFF3EA6FF to R.string.settings_accent_blue,
    0xFF2BA640 to R.string.settings_accent_green,
    0xFFFFA000 to R.string.settings_accent_amber,
    0xFFAB47BC to R.string.settings_accent_purple,
    0xFF00BFA5 to R.string.settings_accent_teal,
    0xFFF0307E to R.string.settings_accent_pink,
)

private val QUALITIES = listOf(0 to "Auto", 2160 to "2160p (4K)", 1440 to "1440p", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p", 240 to "240p", 144 to "144p")
private val DL_QUALITIES = listOf(2160 to "2160p (4K)", 1440 to "1440p", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p")
private val LANGUAGES = listOf(
    "" to "", "en" to "English", "es" to "Español", "fr" to "Français", "de" to "Deutsch", "it" to "Italiano",
    "pt" to "Português", "ru" to "Русский", "uk" to "Українська", "pl" to "Polski", "nl" to "Nederlands", "tr" to "Türkçe",
    "ar" to "العربية", "hi" to "हिन्दी", "ja" to "日本語", "ko" to "한국어", "zh-CN" to "中文 (简体)", "zh-TW" to "中文 (繁體)",
    "id" to "Bahasa Indonesia", "vi" to "Tiếng Việt", "th" to "ไทย",
)
private val REGION_CODES = listOf(
    "", "US", "GB", "IN", "CA", "AU", "DE", "FR", "ES", "IT", "NL", "PL", "SE", "BR", "MX",
    "AR", "JP", "KR", "TW", "RU", "UA", "TR", "ID", "PH", "VN", "TH", "EG", "SA", "ZA", "NG",
)

/** What a settings page needs to change things. */
class SettingsEnv(
    val c: AppContainer,
    val actions: AppActions,
    val scope: CoroutineScope,
    val context: Context,
    val pickImport: () -> Unit,
    val pickRestore: () -> Unit,
    val export: (ExportKind) -> Unit,
) {
    fun <T> set(key: Preferences.Key<T>, value: T) { scope.launch { c.settings.set(key, value) } }
    fun copy(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) actions.toast("$label copied")
    }
}

enum class ExportKind(val fileName: String, val mime: String) {
    NewPipe("newpipe_subscriptions.json", "application/json"),
    Opml("subscriptions.opml", "text/x-opml"),
    Takeout("subscriptions.csv", "text/csv"),
    Full("litetube_backup.json", "application/json"),
}

private fun qualityIndex(list: List<Pair<Int, String>>, v: Int) = list.indexOfFirst { it.first == v }.coerceAtLeast(0)
private fun <T> idx(list: List<Pair<T, *>>, v: T) = list.indexOfFirst { it.first == v }.coerceAtLeast(0)

/** Settings items of one category, built from the current settings. */
fun categoryItems(key: String, s: AppSettings, env: SettingsEnv): List<PrefItem> = when (key) {
    "general" -> generalItems(s, env)
    "content" -> contentItems(s, env)
    "player" -> playerItems(s, env)
    "gestures" -> gestureItems(s, env)
    "captions" -> captionItems(s, env)
    "voiceover" -> voiceOverItems(s, env)
    "shorts" -> shortsItems(s, env)
    "sponsorblock" -> sponsorBlockItems(s, env)
    "ryd" -> rydItems(s, env)
    "dearrow" -> deArrowItems(s, env)
    "downloads" -> downloadItems(s, env)
    "privacy" -> privacyItems(s, env)
    "backup" -> backupItems(env)
    "network" -> networkItems(s, env)
    "about" -> aboutItems(s, env)
    else -> emptyList()
}

private fun generalItems(s: AppSettings, e: SettingsEnv): List<PrefItem> {
    val context = e.context
    val appLocale = context.resources.configuration.locales[0]
    val themes = listOf("system" to R.string.settings_theme_system, "light" to R.string.settings_theme_light, "dark" to R.string.settings_theme_dark)
    val starts = listOf("home" to R.string.nav_home, "shorts" to R.string.nav_shorts, "subscriptions" to R.string.nav_subs, "library" to R.string.nav_you)
    val columns = listOf(context.getString(R.string.settings_automatic)) + (1..4).map {
        context.resources.getQuantityString(R.plurals.settings_column_count, it, it)
    }
    val accents = ACCENTS.map { (color, label) -> color to context.getString(label) }
    val accentTitle = context.getString(R.string.settings_accent)
    val accentSummary = if (s.dynamicColor) context.getString(R.string.settings_accent_wallpaper)
        else accents.firstOrNull { it.first == s.accent }?.second ?: context.getString(R.string.settings_accent_custom)
    return listOf(
        PrefItem.Group(context.getString(R.string.settings_group_appearance)),
        PrefItem.Choice(
            context.getString(R.string.settings_theme), themes.map { context.getString(it.second) },
            idx(themes, s.theme), icon = Icons.Outlined.DarkMode,
        ) { e.set(K.theme, themes[it].first) },
        PrefItem.Toggle(
            context.getString(R.string.settings_amoled), context.getString(R.string.settings_amoled_on), context.getString(R.string.settings_amoled_off),
            s.amoled, enabled = s.theme != "light", icon = Icons.Outlined.Contrast,
        ) { e.set(K.amoled, it) },
        PrefItem.Toggle(
            context.getString(R.string.settings_dynamic_color), context.getString(R.string.settings_dynamic_color_on), context.getString(R.string.settings_dynamic_color_off),
            s.dynamicColor, enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S, icon = Icons.Outlined.Wallpaper,
        ) { e.set(K.dynamicColor, it) },
        PrefItem.Custom(accentTitle, "$accentSummary ${accents.joinToString(" ") { it.second }}") {
            AccentPicker(accentTitle, accentSummary, accents, s.accent, enabled = !s.dynamicColor) { e.set(K.accent, it) }
        },
        PrefItem.Toggle(
            context.getString(R.string.settings_rounded), context.getString(R.string.settings_rounded_on), context.getString(R.string.settings_rounded_off),
            s.roundedThumbnails, icon = Icons.Outlined.RoundedCorner,
        ) { e.set(K.roundedThumbnails, it) },
        PrefItem.Group(context.getString(R.string.settings_group_layout)),
        PrefItem.Choice(
            context.getString(R.string.settings_start_page), starts.map { context.getString(it.second) },
            idx(starts, s.startPage), description = context.getString(R.string.settings_start_page_summary), icon = Icons.Outlined.Home,
        ) { e.set(K.startPage, starts[it].first) },
        PrefItem.Choice(
            context.getString(R.string.settings_grid_columns), columns, s.gridColumns.takeIf { it in columns.indices } ?: 0,
            description = context.getString(R.string.settings_grid_columns_summary), icon = Icons.Outlined.GridView,
        ) { e.set(K.gridColumns, it) },
        PrefItem.Toggle(
            context.getString(R.string.settings_nav_labels), context.getString(R.string.settings_nav_labels_on), context.getString(R.string.settings_nav_labels_off),
            s.showNavLabels, icon = Icons.AutoMirrored.Outlined.Label,
        ) { e.set(K.showNavLabels, it) },
        PrefItem.Toggle("Channel opens on Videos", "Channel pages open on the Videos tab", "Channel pages open on Home", s.channelOpensOnVideos) { e.set(K.channelOpensOnVideos, it) },
        PrefItem.Toggle("Feed autoplay previews", "Muted previews play while you scroll feeds", "Static thumbnails only", s.feedAutoplay) { e.set(K.feedAutoplay, it) },
        PrefItem.Toggle("Remember brightness per video", "Player brightness is kept per video", "Brightness resets each video", s.rememberBrightnessEnabled) { e.set(K.rememberBrightnessEnabled, it) },
        PrefItem.Toggle("Lock screen on launch", "Require your screen lock before opening the app", "Opens straight away", s.appLockEnabled) { e.set(K.appLockEnabled, it) },
        PrefItem.Choice("Auto-backup backups", listOf("Off", "Daily", "Weekly"), listOf("", "daily", "weekly").indexOf(s.autoBackupFrequency).coerceAtLeast(0), description = "Save a backup automatically on this schedule.") { e.set(K.autoBackupFrequency, listOf("", "daily", "weekly")[it]) },
        PrefItem.Toggle("Linked accounts sync", "Keep subscriptions in step across your devices when signed in", "This device only", s.linkedAutoSync) { e.set(K.linkedAutoSync, it) },
        PrefItem.Choice("Media cache size", listOf("Default", "100 MB", "500 MB", "1 GB"), listOf(0, 100, 500, 1024).indexOf(s.mediaCacheSizeMb).coerceAtLeast(0), description = "How much streamed video to keep cached on disk.") { e.set(K.mediaCacheSizeMb, listOf(0, 100, 500, 1024)[it]) },
        PrefItem.Choice("Artwork cache size", listOf("Default", "50 MB", "200 MB", "500 MB"), listOf(0, 50, 200, 500).indexOf(s.artworkCacheSizeMb).coerceAtLeast(0), description = "How much thumbnail artwork to keep cached on disk.") { e.set(K.artworkCacheSizeMb, listOf(0, 50, 200, 500)[it]) },
        PrefItem.Choice("Bandwidth seeds", listOf("Off", "1", "2", "4"), listOf(0, 1, 2, 4).indexOf(s.bandwidthSeeds).coerceAtLeast(0), description = "Extra connections that help deliver video faster.") { e.set(K.bandwidthSeeds, listOf(0, 1, 2, 4)[it]) },
        PrefItem.Toggle("Read ahead only on unmetered", "Only read ahead on unmetered networks", "Read ahead on any network", s.diskReadAheadUnmeteredOnly) { e.set(K.diskReadAheadUnmeteredOnly, it) },
        PrefItem.Input("App font", s.appFont, s.appFont.ifBlank { "System default" }, "System default") { e.set(K.appFont, it) },
        PrefItem.Input("App icon suffix", s.appIconSuffix, s.appIconSuffix.ifBlank { "Default icon" }, "Default") { e.set(K.appIconSuffix, it) },
        PrefItem.Group("Notifications"),
        PrefItem.Toggle("Notifications", "LiteTube may post notifications", "No notifications", s.notificationsEnabled) { e.set(K.notificationsEnabled, it) },
        PrefItem.Toggle("New videos", "Notify about new subscription uploads", "No new-video alerts", s.notifNewVideosEnabled, enabled = s.notificationsEnabled) { e.set(K.notifNewVideosEnabled, it) },
        PrefItem.Toggle("Shorts notifications", "Notify about new Shorts", "No Shorts alerts", s.notifShortsEnabled, enabled = s.notificationsEnabled) { e.set(K.notifShortsEnabled, it) },
        PrefItem.Toggle("Reminder notifications", "Premiere reminders", "No reminders", s.notifRemindersEnabled, enabled = s.notificationsEnabled) { e.set(K.notifRemindersEnabled, it) },
        PrefItem.Toggle("General notifications", "General app notices", "No general notices", s.notifGeneralEnabled, enabled = s.notificationsEnabled) { e.set(K.notifGeneralEnabled, it) },
        PrefItem.Toggle("Download notifications", "Show progress and completion notices for downloads", "No download notices", s.notifDownloadsEnabled, enabled = s.notificationsEnabled) { e.set(K.notifDownloadsEnabled, it) },
        PrefItem.Toggle("Update notifications", "New version alerts", "No update alerts", s.notifUpdatesEnabled, enabled = s.notificationsEnabled) { e.set(K.notifUpdatesEnabled, it) },
        PrefItem.Toggle("Notification seek buttons", "Add back/forward seek buttons to the player notification", "Play/pause only", s.notifSeekButtons, enabled = s.notificationsEnabled) { e.set(K.notifSeekButtons, it) },
        PrefItem.Group(context.getString(R.string.settings_language_group)),
        PrefItem.Action(
            context.getString(R.string.settings_app_language),
            context.getString(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) R.string.settings_app_language_picker else R.string.settings_app_language_system),
            icon = Icons.Outlined.Translate,
            enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val uri = Uri.fromParts("package", context.packageName, null)
                try {
                    context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, uri))
                } catch (_: ActivityNotFoundException) {
                    e.actions.toast(context.getString(R.string.settings_app_language_unavailable))
                }
            }
        },
        PrefItem.Choice(
            context.getString(R.string.settings_youtube_language),
            LANGUAGES.map { (code, _) ->
                if (code.isEmpty()) context.getString(R.string.settings_device_language)
                else Locale.forLanguageTag(code).getDisplayName(appLocale)
            },
            idx(LANGUAGES, s.contentLanguage), description = context.getString(R.string.settings_youtube_language_summary),
            icon = Icons.Outlined.Translate,
        ) { e.set(K.contentLanguage, LANGUAGES[it].first) },
        PrefItem.Choice(
            context.getString(R.string.settings_region),
            REGION_CODES.map { code ->
                if (code.isEmpty()) context.getString(R.string.settings_automatic)
                else Locale.Builder().setRegion(code).build().getDisplayCountry(appLocale)
            },
            REGION_CODES.indexOf(s.region).coerceAtLeast(0), description = context.getString(R.string.settings_region_summary),
            icon = Icons.Outlined.Public,
        ) { e.set(K.region, REGION_CODES[it]) },
    )
}

private fun contentItems(s: AppSettings, e: SettingsEnv): List<PrefItem> {
    val feeds = listOf("foryou" to "For you", "subscriptions" to "Subscriptions only")
    return listOf(
        PrefItem.Group(e.context.getString(R.string.nav_home)),
        PrefItem.Choice(
            "Home feed", feeds.map { it.second }, idx(feeds, s.homeFeed),
            optionDescriptions = listOf("Related to what you watch, mixed with new uploads from subscriptions", "Only the latest videos from channels you follow"),
        ) { e.set(K.homeFeed, feeds[it].first) },
        PrefItem.Toggle("Hide Explore chips", "Home shows only All and Recently uploaded", "Home shows Gaming, Music, Podcasts, Live and Movies", s.hideExplore) { e.set(K.hideExplore, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_hidden_videos)),
        PrefItem.Toggle("Hide Shorts", "Shorts are hidden from feeds, search and the Shorts shelf", "Shorts are shown", s.hideShorts) { e.set(K.hideShorts, it) },
        PrefItem.Toggle("Hide Shorts button", "The Shorts tab is removed from the navigation bar", "The Shorts tab is shown", s.hideShortsNavButton) { e.set(K.hideShortsNavButton, it) },
        PrefItem.Toggle("Hide live streams", "Live streams are hidden from feeds", "Live streams are shown", s.hideLive) { e.set(K.hideLive, it) },
        PrefItem.Toggle("Hide upcoming / premieres", "Scheduled videos are hidden", "Scheduled videos are shown", s.hideUpcoming) { e.set(K.hideUpcoming, it) },
        PrefItem.Toggle("Hide watched videos", "Videos in your history are hidden from feeds", "Watched videos show a progress bar", s.hideWatched) { e.set(K.hideWatched, it) },
        PrefItem.Choice("Watched threshold", listOf("50%", "75%", "90%", "95%", "100%"), listOf(50, 75, 90, 95, 100).indexOf(s.watchedThresholdPct).coerceAtLeast(2), description = "How much of a video must play before it counts as watched.") { e.set(K.watchedThresholdPct, listOf(50, 75, 90, 95, 100)[it]) },
        PrefItem.Toggle("Show watch progress", "Progress bars show on tiles", "No progress bars", s.showWatchProgress) { e.set(K.showWatchProgress, it) },
        PrefItem.Toggle("Hide watched Shorts", "Watched Shorts are hidden from the Shorts feed", "Watched Shorts still show", s.hideWatchedShorts) { e.set(K.hideWatchedShorts, it) },
        PrefItem.Toggle("Count imported history as watched", "Account history imports count as watched", "Imported entries start unwatched", s.countImportedAsWatched) { e.set(K.countImportedAsWatched, it) },
        PrefItem.Toggle("Remove watched from Watch later", "Finished videos leave Watch later", "Videos stay in Watch later", s.removeWatchedFromWatchLater) { e.set(K.removeWatchedFromWatchLater, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_video_details)),
        PrefItem.Toggle("Hide channel avatars", "Feeds show no channel pictures", "Channel pictures are shown", s.hideChannelAvatars) { e.set(K.hideChannelAvatars, it) },
        PrefItem.Toggle("Hide view counts", "View counts are hidden", "View counts are shown", s.hideViewCounts) { e.set(K.hideViewCounts, it) },
        PrefItem.Toggle("Hide subscriber counts", "Subscriber counts are hidden", "Subscriber counts are shown", s.hideSubscriberCounts) { e.set(K.hideSubscriberCounts, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_watch_page)),
        PrefItem.Toggle("Hide comments", "The comments section is hidden", "Comments are shown", s.hideComments) { e.set(K.hideComments, it) },
        PrefItem.Toggle("Hide related videos", "No suggestions under the video", "Related videos are shown", s.hideRelated) { e.set(K.hideRelated, it) },
        PrefItem.Toggle("Show related videos", "Related videos are shown under the video", "Related videos are hidden", s.showRelatedVideos) { e.set(K.showRelatedVideos, it) },
        PrefItem.Toggle("Live chat", "Live chat shows on live streams", "No live chat panel", s.liveChatEnabled) { e.set(K.liveChatEnabled, it) },
        PrefItem.Toggle("Search keyboard stays up", "The search box and keyboard stay open after searching", "Keyboard closes after searching", s.searchAutoKeyboard) { e.set(K.searchAutoKeyboard, it) },
        PrefItem.Toggle("Remind about upcoming videos", "Premieres from your subscriptions are highlighted", "No premiere reminders", s.upcomingVideoReminders) { e.set(K.upcomingVideoReminders, it) },
        PrefItem.Toggle("Hide description", "The description box is hidden", "The description box is shown", s.hideDescription) { e.set(K.hideDescription, it) },
        PrefItem.Toggle("Hide chapters", "Chapters are hidden from the page and the seek bar", "Chapters are shown", s.hideChapters) { e.set(K.hideChapters, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_filters)),
        PrefItem.Custom("Blocked keywords", s.blockedKeywords.joinToString(" ")) { BlockedKeywords(s, e) },
        PrefItem.Custom("Blocked channels", "unblock") { BlockedChannels(e) },
        PrefItem.Action(
            "Videos marked Not interested",
            if (s.notInterested.isEmpty()) "None" else "${s.notInterested.size} hidden from your feeds. Tap to show them again.",
            Icons.Outlined.RestartAlt,
        ) {
            if (s.notInterested.isNotEmpty()) { e.set(K.notInterested, emptySet()); e.actions.toast("Those videos can show up in your feeds again") }
        },
        PrefItem.Group("Cards & watch page"),
        PrefItem.Toggle("Mark watched from card menu", "The card menu can mark a video watched", "No mark-watched entry", s.videoCardMarkWatchedEnabled) { e.set(K.videoCardMarkWatchedEnabled, it) },
        PrefItem.Toggle("Video card actions", "Save/History entries on cards", "Plain cards", s.videoCardActionsEnabled) { e.set(K.videoCardActionsEnabled, it) },
        PrefItem.Choice("Video card style", listOf("Standard", "Compact", "Large"), listOf("standard", "compact", "large").indexOf(s.videoCardStyle).coerceAtLeast(0)) { e.set(K.videoCardStyle, listOf("standard", "compact", "large")[it]) },
        PrefItem.Choice("Video title lines", listOf("Default", "1 line", "2 lines", "3 lines"), listOf(0, 1, 2, 3).indexOf(s.videoTitleMaxLines).coerceAtLeast(0), description = "Maximum lines shown for a video title on cards.") { e.set(K.videoTitleMaxLines, listOf(0, 1, 2, 3)[it]) },
        PrefItem.Toggle("Hashtags above title", "Hashtags show first above the title on the watch page", "Hashtags stay in the title", s.videoHashtagsAboveTitle) { e.set(K.videoHashtagsAboveTitle, it) },
        PrefItem.Toggle("Watch actions icon only", "Show only icons in the watch action row", "Labels on actions", s.watchActionsIconOnly) { e.set(K.watchActionsIconOnly, it) },
        PrefItem.Toggle("Comment previews", "Show a preview line under each comment", "No previews", s.commentsPreviewEnabled) { e.set(K.commentsPreviewEnabled, it) },
        PrefItem.Toggle("Comment GIFs", "Play animated GIF comments", "No GIF comments", s.commentGifsEnabled) { e.set(K.commentGifsEnabled, it) },
        PrefItem.Toggle("Comment GIFs on Wi-Fi only", "Only load GIF comments on Wi-Fi", "GIFs on any network", s.commentGifsWifiOnly, enabled = s.commentGifsEnabled) { e.set(K.commentGifsWifiOnly, it) },
        PrefItem.Toggle("Timed comments follow", "Timed comments follow the playhead", "Comments scroll freely", s.timedCommentsFollow) { e.set(K.timedCommentsFollow, it) },
        PrefItem.Group("AI channels & Deep Focus"),
        PrefItem.Toggle("Block AI-generated channels", "Hide channels on the AI list", "All channels show", s.aiListBlockEnabled) { e.set(K.aiListBlockEnabled, it) },
        PrefItem.Toggle("Warn about AI channels", "Badge listed channels instead of hiding", "No warning", s.aiListWarnEnabled) { e.set(K.aiListWarnEnabled, it) },
        PrefItem.Toggle("Report AI channels", "Allow reporting listed channels", "No report entry", s.aiListReportEnabled) { e.set(K.aiListReportEnabled, it) },
        PrefItem.Input("AI list source", s.aiListSourceUrl, s.aiListSourceUrl.ifBlank { "Not set" }, "https://…/ai-channels.txt") { e.set(K.aiListSourceUrl, it) },
        PrefItem.Toggle("Deep Flow", "A distraction-free session: history and recommendations stay quiet", "Normal viewing", s.deepFlowActive) { on ->
            e.set(K.deepFlowActive, on)
            e.set(K.deepFlowStartedAtMs, if (on) System.currentTimeMillis() else 0L)
        },
        PrefItem.Choice("Deep Flow expires after", listOf("Never", "1 hour", "4 hours", "24 hours"), listOf(0, 1, 4, 24).indexOf(s.deepFlowExpireHours).coerceAtLeast(0)) { e.set(K.deepFlowExpireHours, listOf(0, 1, 4, 24)[it]) },
        PrefItem.Toggle("Deep Flow on search", "Videos found by search join the session too", "Search stays normal", s.deepFlowOnSearch) { e.set(K.deepFlowOnSearch, it) },
        PrefItem.Toggle("Deep Flow saves history", "Still save to watch history during the session", "History paused in Deep Flow", s.deepFlowSaveHistory) { e.set(K.deepFlowSaveHistory, it) },
        PrefItem.Toggle("Deep Flow scrobbles", "Report plays to your Google account during the session", "No scrobbling", s.deepFlowScrobble) { e.set(K.deepFlowScrobble, it) },
        PrefItem.Group("Translation"),
        PrefItem.Toggle("Use translation server", "Translate captions/tracks via your server", "Built-in translation", s.translationUseServer) { e.set(K.translationUseServer, it) },
        PrefItem.Input("Translation server URL", s.translationServerUrl, s.translationServerUrl.ifBlank { "Not set" }, "http://localhost:5000") { e.set(K.translationServerUrl, it) },
        PrefItem.Choice("Translation server type", listOf("Auto", "LibreTranslate", "Custom"), listOf("", "libre", "custom").indexOf(s.translationServerType).coerceAtLeast(0)) { e.set(K.translationServerType, listOf("", "libre", "custom")[it]) },
        PrefItem.Input("Translation API key", s.translationApiKey, s.translationApiKey.ifBlank { "Not set" }, "API key") { e.set(K.translationApiKey, it) },
        PrefItem.Group("Subscriptions feed"),
        PrefItem.Toggle("Show videos in Subscriptions", "Regular videos appear in the All view", "Only Shorts/live/upcoming", s.subscriptionShowVideos) { e.set(K.subscriptionShowVideos, it) },
        PrefItem.Toggle("Show Shorts in Subscriptions", "Shorts appear in the All view", "No Shorts on the All view", s.subscriptionShowShorts) { e.set(K.subscriptionShowShorts, it) },
        PrefItem.Toggle("Show live in Subscriptions", "Live streams appear in the All view", "No live streams on the All view", s.subscriptionShowLive) { e.set(K.subscriptionShowLive, it) },
        PrefItem.Toggle("Show upcoming in Subscriptions", "Upcoming premieres appear in the All view", "No upcoming on the All view", s.subscriptionShowUpcoming) { e.set(K.subscriptionShowUpcoming, it) },
        PrefItem.Toggle("Hide unplayable subscriptions", "Hide channels whose feed never loads", "All subscribed channels show", s.hideUnplayableSubscriptions) { e.set(K.hideUnplayableSubscriptions, it) },
        PrefItem.Toggle("Auto-download new uploads", "Download new uploads as they appear", "Downloads only on request", s.channelAutoDownloadEnabled) { e.set(K.channelAutoDownloadEnabled, it) },
        PrefItem.Choice("Subscription check interval", listOf("On open (30 min)", "15 minutes", "1 hour", "6 hours", "Daily"), listOf(0, 15, 60, 360, 1440).indexOf(s.subscriptionCheckIntervalMinutes).coerceAtLeast(0), description = "How often subscription feeds check for new videos.") { e.set(K.subscriptionCheckIntervalMinutes, listOf(0, 15, 60, 360, 1440)[it]) },
        PrefItem.Toggle("Subscription groups", "Organize subscriptions into folders (long-press a channel)", "Flat list", s.subsGroupsEnabled) { e.set(K.subsGroupsEnabled, it) },
        PrefItem.Choice("Subscription sort", listOf("Newest", "Name", "Unread first"), listOf("", "name", "unread").indexOf(s.subsSortMode).coerceAtLeast(0)) { e.set(K.subsSortMode, listOf("", "name", "unread")[it]) },
        PrefItem.Toggle("Refresh subscriptions on startup", "Refresh subscriptions when the app starts", "Refresh on open only", s.subsRefreshOnStartup) { e.set(K.subsRefreshOnStartup, it) },
        PrefItem.Toggle("Refresh subscriptions when opened", "Refresh subscriptions each time you open the tab", "Use the cache", s.subsRefreshWhenOpened) { e.set(K.subsRefreshWhenOpened, it) },
        PrefItem.Toggle("Ungrouped section", "Show channels that have no group", "Grouped channels only", s.subsUngroupedEnabled) { e.set(K.subsUngroupedEnabled, it) },
        PrefItem.Toggle("Full-width subscriptions", "Use wider, full-width cards in subscription feeds", "Standard width", s.subsFullWidthView) { e.set(K.subsFullWidthView, it) },
        PrefItem.Toggle("Community posts chip", "Show a Posts filter chip in Subscriptions", "No posts chip", s.subsPostsChip) { e.set(K.subsPostsChip, it) },
        PrefItem.Toggle("Subscriptions search opens global search", "Searching a channel jumps to global search", "Local filter", s.subsSearchOpensGlobal) { e.set(K.subsSearchOpensGlobal, it) },
        PrefItem.Toggle("Show checked video count", "Show new-video counts on each channel", "No counts", s.subsShowCheckedVideoCount) { e.set(K.subsShowCheckedVideoCount, it) },
        PrefItem.Toggle("Channel group badges", "Show group badges on channel bubbles", "No group badges", s.showChannelGroupBadges) { e.set(K.showChannelGroupBadges, it) },
        PrefItem.Toggle("Collaborations", "Include videos made with other channels", "Own uploads only", s.subscriptionCollaborationsEnabled) { e.set(K.subscriptionCollaborationsEnabled, it) },
        PrefItem.Toggle("Home chips", "Show topic chips across the top of Home", "No chips row", s.homeChipsEnabled) { e.set(K.homeChipsEnabled, it) },
        PrefItem.Toggle("New videos button on Home", "Show the New videos button on Home", "No button", s.homeNewVideosButtonEnabled) { e.set(K.homeNewVideosButtonEnabled, it) },
        PrefItem.Choice("Home view mode", listOf("Grid", "List"), listOf("", "list").indexOf(s.homeViewMode).coerceAtLeast(0)) { e.set(K.homeViewMode, listOf("", "list")[it]) },
        PrefItem.Toggle("Search as grid", "Show search results as a grid instead of rows", "List results", s.searchIsGridMode) { e.set(K.searchIsGridMode, it) },
        PrefItem.Toggle("Channel watched filter", "Hide watched videos on channel pages", "Watched show on channels", s.channelWatchFilter) { e.set(K.channelWatchFilter, it) },
        PrefItem.Choice("Date display", listOf("Relative", "Absolute"), listOf("", "absolute").indexOf(s.dateDisplayMode).coerceAtLeast(0)) { e.set(K.dateDisplayMode, listOf("", "absolute")[it]) },
        PrefItem.Toggle("Refresh Home on reselect", "Tapping Home again reloads the feed", "No reload", s.refreshHomeOnReselect) { e.set(K.refreshHomeOnReselect, it) },
        PrefItem.Choice("Related card style", listOf("Cards", "Compact rows"), listOf("", "compact").indexOf(s.relatedCardStyle).coerceAtLeast(0)) { e.set(K.relatedCardStyle, listOf("", "compact")[it]) },
        PrefItem.Toggle("Playlists in related", "Playlists and mixes appear among related videos", "Videos only", s.showRelatedCollections) { e.set(K.showRelatedCollections, it) },
        PrefItem.Choice("Date format style", listOf("Default", "Absolute", "Compact"), listOf("", "absolute", "compact").indexOf(s.dateFormatStyle).coerceAtLeast(0)) { e.set(K.dateFormatStyle, listOf("", "absolute", "compact")[it]) },
    )
}

private fun playerItems(s: AppSettings, e: SettingsEnv): List<PrefItem> {
    val codecs = listOf("auto" to "Automatic", "av1" to "AV1", "vp9" to "VP9", "h264" to "H.264 (AVC)")
    val timeouts = listOf(2, 3, 4, 5, 8)
    val miniPlayers = listOf("classic" to "Docked bar (Classic)", "youtube" to "Floating window (YouTube)")
    return listOf(
        PrefItem.Group(e.context.getString(R.string.settings_group_quality)),
        PrefItem.Choice("Default quality on Wi-Fi", QUALITIES.map { it.second }, qualityIndex(QUALITIES, s.qualityWifi), description = "Maximum resolution to start videos at.") { e.set(K.qualityWifi, QUALITIES[it].first) },
        PrefItem.Choice("Default quality on mobile data", QUALITIES.map { it.second }, qualityIndex(QUALITIES, s.qualityMobile)) { e.set(K.qualityMobile, QUALITIES[it].first) },
        PrefItem.Toggle("Remember last quality", "The quality you pick becomes the default", "Each video starts at the default quality", s.rememberQuality) { e.set(K.rememberQuality, it) },
        PrefItem.Choice(
            "Preferred codec", codecs.map { it.second }, idx(codecs, s.preferredCodec),
            optionDescriptions = listOf("Picks what your device decodes best", "Best quality per bit; needs hardware support for smooth playback", "Widely supported, up to 4K", "Most compatible, max 1080p, least battery use"),
        ) { e.set(K.preferredCodec, codecs[it].first) },
        PrefItem.Group(e.context.getString(R.string.settings_group_playback)),
        floatChoice("Default speed", SPEEDS, s.defaultSpeed, { Format.speed(it) }) { e.set(K.defaultSpeed, it) },
        PrefItem.Toggle("Remember speed per channel", "Each channel keeps the speed you last used", "Every video starts at the default speed", s.rememberSpeedPerChannel) { e.set(K.rememberSpeedPerChannel, it) },
        PrefItem.Toggle("Remember captions per channel", "Each channel keeps the caption language (and off state) you last picked", "Caption choice follows the defaults above", s.rememberCaptionsPerChannel) { e.set(K.rememberCaptionsPerChannel, it) },
        PrefItem.Toggle("Autoplay next video", "The next video in the queue or Up next plays", "Playback stops at the end", s.autoplayNext) { e.set(K.autoplayNext, it) },
        PrefItem.Toggle("End screen cards", "The creator's suggested videos and channel show over the last seconds", "End screen cards are hidden", s.showEndScreens) { e.set(K.showEndScreens, it) },
        PrefItem.Toggle("Loop videos by default", "Videos repeat", "Videos play once", s.loop) { e.set(K.loop, it) },
        PrefItem.Toggle("Resume where you left off", "Videos continue from where you stopped", "Videos start from the beginning", s.resumePlayback) { e.set(K.resumePlayback, it) },
        PrefItem.Toggle("Audio only by default", "Videos start as audio, saving data", "Videos start with picture", s.audioOnly) { e.set(K.audioOnly, it) },
        PrefItem.Toggle("Force original audio", "Plays the original language instead of auto-dubbed tracks", "Uses YouTube's default audio track", s.forceOriginalAudio) { e.set(K.forceOriginalAudio, it) },
        PrefItem.Toggle("Stable volume", "Quiet videos are raised to the same level as loud ones", "Only loud peaks are kept in check", s.stableVolume) { e.set(K.stableVolume, it) },
        PrefItem.Choice("Trim silence", listOf("Off", "1 second", "2 seconds", "5 seconds"), listOf(0, 1, 2, 5).indexOf(s.trimSilenceSec).coerceAtLeast(0), description = "Trim silence from the start and end of the audio. Desktop-only effect here.") { e.set(K.trimSilenceSec, listOf(0, 1, 2, 5)[it]) },
        PrefItem.Toggle("Start videos paused", "Videos open paused", "Videos play immediately", s.startVideosPaused) { e.set(K.startVideosPaused, it) },
        PrefItem.Toggle("Open videos fullscreen", "Opening a video goes straight to fullscreen", "Videos open in the player sheet", s.openVideosFullscreen) { e.set(K.openVideosFullscreen, it) },
        PrefItem.Toggle("Pause when muted", "Playback pauses when the volume reaches zero", "Muted playback continues", s.pauseWhenMuted) { e.set(K.pauseWhenMuted, it) },
        PrefItem.Choice("Preferred audio language", listOf("Original", "English", "Spanish", "German", "French", "Portuguese", "Russian", "Japanese", "Korean", "Hindi"), listOf("", "en", "es", "de", "fr", "pt", "ru", "ja", "ko", "hi").indexOf(s.preferredAudioLanguage).coerceAtLeast(0), description = "Preferred dubbed audio language. Original uses the video's default track.") { e.set(K.preferredAudioLanguage, listOf("", "en", "es", "de", "fr", "pt", "ru", "ja", "ko", "hi")[it]) },
        PrefItem.Toggle("Limit frame rate to 30", "60fps tracks are not offered", "All frame rates offered", s.limitFrameRate30) { e.set(K.limitFrameRate30, it) },
        PrefItem.Choice("Resume rewind", listOf("Off", "5 seconds", "10 seconds", "30 seconds"), listOf(0, 5, 10, 30).indexOf(s.resumeRewindSec).coerceAtLeast(0), description = "Seconds rewound when playback resumes.") { e.set(K.resumeRewindSec, listOf(0, 5, 10, 30)[it]) },
        PrefItem.Choice("Resume rewind after pause", listOf("Any pause", "30 seconds", "2 minutes", "10 minutes"), listOf(0, 30, 120, 600).indexOf(s.resumeRewindMinPauseSec).coerceAtLeast(0), description = "Shortest pause before a resume rewind happens.") { e.set(K.resumeRewindMinPauseSec, listOf(0, 30, 120, 600)[it]) },
        PrefItem.Toggle("Queue autoplay", "Queues and playlists advance automatically", "Queues stop at each video's end", s.queueAutoplayEnabled) { e.set(K.queueAutoplayEnabled, it) },
        PrefItem.Choice("Autoplay countdown", listOf("Default (5s)", "3 seconds", "10 seconds", "15 seconds"), listOf(0, 3, 10, 15).indexOf(s.autoplayCountdownSec).coerceAtLeast(0), description = "Wait after a video ends before Up next starts.") { e.set(K.autoplayCountdownSec, listOf(0, 3, 10, 15)[it]) },
        PrefItem.Toggle("Speed slider", "Show a continuous speed slider in the player menu", "Preset chips only", s.speedSliderEnabled) { e.set(K.speedSliderEnabled, it) },
        PrefItem.Toggle("Custom speed presets", "Use your own speed chips instead of the built-in ones", "Built-in speed chips", s.customSpeedsEnabled) { e.set(K.customSpeedsEnabled, it) },
        PrefItem.Input("Custom speeds", s.customSpeedPresets, s.customSpeedPresets.ifBlank { "e.g. 0.75,1.25,1.75" }, "0.75,1.25,1.75", enabled = s.customSpeedsEnabled) { e.set(K.customSpeedPresets, it) },
        PrefItem.Toggle("Lower quality when player is small", "Lower quality while the player is small", "Full quality everywhere", s.lowerQualityWhenSmall) { e.set(K.lowerQualityWhenSmall, it) },
        PrefItem.Group("Player"),
        PrefItem.Toggle("Adaptive player size", "The player follows the video's shape", "Fixed player size", s.adaptivePlayerSizeEnabled) { e.set(K.adaptivePlayerSizeEnabled, it) },
        PrefItem.Toggle("Scroll player away", "The player shrinks as you scroll", "Player stays put", s.playerScrollAwayEnabled) { e.set(K.playerScrollAwayEnabled, it) },
        PrefItem.Toggle("Grouped quality menu", "Qualities grouped by resolution", "Flat quality list", s.groupedQualitySelectorEnabled) { e.set(K.groupedQualitySelectorEnabled, it) },
        PrefItem.Toggle("Show quality sizes", "Show size hints in the quality menu", "No size hints", s.qualitySizesEnabled) { e.set(K.qualitySizesEnabled, it) },
        PrefItem.Toggle("Zoom to fill fullscreen", "Fullscreen starts zoomed to fill the screen", "Fullscreen letterboxed", s.fullscreenZoomToFill) { e.set(K.fullscreenZoomToFill, it) },
        PrefItem.Toggle("Show controls while loading", "Keep controls visible while buffering", "Controls hide while loading", s.showControlsWhileLoading) { e.set(K.showControlsWhileLoading, it) },
        PrefItem.Choice("Controls show delay", listOf("Default", "3 seconds", "5 seconds"), listOf(0, 3000, 5000).indexOf(s.controlsShowDelayMs).coerceAtLeast(0)) { e.set(K.controlsShowDelayMs, listOf(0, 3000, 5000)[it]) },
        PrefItem.Toggle("Seek bar drag", "Allow dragging the seek bar to scrub", "Tap to seek only", s.seekBarDrag) { e.set(K.seekBarDrag, it) },
        PrefItem.Choice("Seek indicator style", listOf("Default", "Line", "Dot"), listOf("", "line", "dot").indexOf(s.seekIndicatorStyle).coerceAtLeast(0)) { e.set(K.seekIndicatorStyle, listOf("", "line", "dot")[it]) },
        PrefItem.Choice("Double-tap seek zone", listOf("Edges", "Sides", "Full width"), listOf("", "sides", "full").indexOf(s.doubleTapSeekZone).coerceAtLeast(0)) { e.set(K.doubleTapSeekZone, listOf("", "sides", "full")[it]) },
        PrefItem.Toggle("Wait for double-tap", "Single taps wait briefly in case a second tap follows", "Single taps act at once", s.waitForDoubleTap) { e.set(K.waitForDoubleTap, it) },
        PrefItem.Choice("Scrub preview style", listOf("Default", "Small", "Large", "Hidden"), listOf("", "small", "large", "hidden").indexOf(s.scrubPreviewStyle).coerceAtLeast(0)) { e.set(K.scrubPreviewStyle, listOf("", "small", "large", "hidden")[it]) },
        PrefItem.Toggle("Keep playing after swipe", "Keep playing after swiping the player away", "Swipe stops playback", s.keepPlayingAfterSwipe) { e.set(K.keepPlayingAfterSwipe, it) },
        PrefItem.Toggle("Resume from headphones", "Resume playback when headphones reconnect", "No auto-resume", s.resumeFromHeadphones) { e.set(K.resumeFromHeadphones, it) },
        PrefItem.Toggle("Play during calls", "Keep playing while a call is active", "Pause during calls", s.playDuringCalls) { e.set(K.playDuringCalls, it) },
        PrefItem.Toggle("Close app when sleep timer ends", "Close the app when the sleep timer ends", "App stays open", s.sleepTimerCloseAppOnExpiry) { e.set(K.sleepTimerCloseAppOnExpiry, it) },
        PrefItem.Toggle("Fade volume before sleep timer", "Volume fades out over the last 30 seconds", "Playback cuts off at full volume", s.sleepFadeOut) { e.set(K.sleepFadeOut, it) },
        PrefItem.Toggle("Lock screen player", "Show player controls on the lock screen", "No lock-screen controls", s.lockScreenPlayer) { e.set(K.lockScreenPlayer, it) },
        PrefItem.Choice("Pitch level", listOf("Default", "Low", "High"), listOf(0f, -1f, 1f).indexOf(s.pitchLevel).coerceAtLeast(0), description = "Pitch shift applied with playback speed.") { e.set(K.pitchLevel, listOf(0f, -1f, 1f)[it]) },
        PrefItem.Choice("Speed level", listOf("Default", "Slow", "Fast"), listOf(0f, -1f, 1f).indexOf(s.speedLevel).coerceAtLeast(0), description = "Base speed offset for every video.") { e.set(K.speedLevel, listOf(0f, -1f, 1f)[it]) },
        PrefItem.Toggle("Fade pause/resume", "Fade out when pausing and back in on resume", "Hard cuts", s.fadePauseResume) { e.set(K.fadePauseResume, it) },
        PrefItem.Toggle("Seek crossfade", "Crossfade audio when seeking", "Hard seeks", s.seekCrossfade) { e.set(K.seekCrossfade, it) },
        PrefItem.Toggle("Spherical look-around", "Drag to look around 360° video", "No look-around", s.sphericalMotionEnabled) { e.set(K.sphericalMotionEnabled, it) },
        PrefItem.Choice("Spherical drag speed", listOf("Default", "Slow", "Normal", "Fast"), listOf(0f, 0.5f, 1f, 1.5f).indexOf(s.sphericalDragSpeed).coerceAtLeast(0)) { e.set(K.sphericalDragSpeed, listOf(0f, 0.5f, 1f, 1.5f)[it]) },
        PrefItem.Group("Player buttons"),
        PrefItem.Toggle("Sleep timer button", "Show a sleep-timer button on the player", "No sleep timer button", s.overlaySleeptimerEnabled) { e.set(K.overlaySleeptimerEnabled, it) },
        PrefItem.Toggle("Comments button", "Show a comments button on the player", "No comments button", s.overlayCommentsEnabled) { e.set(K.overlayCommentsEnabled, it) },
        PrefItem.Toggle("Picture-in-picture button", "Show a picture-in-picture button on the player", "No PiP button", s.overlayPipEnabled) { e.set(K.overlayPipEnabled, it) },
        PrefItem.Toggle("Closed captions button", "Show the captions button on the player", "No CC button", s.overlayCcEnabled) { e.set(K.overlayCcEnabled, it) },
        PrefItem.Toggle("Autoplay toggle", "Show the autoplay switch on the player", "No autoplay switch", s.overlayAutoplayEnabled) { e.set(K.overlayAutoplayEnabled, it) },
        PrefItem.Toggle("Lock mode button", "Block accidental touches until you unlock", "No lock button", s.overlayLockModeEnabled) { e.set(K.overlayLockModeEnabled, it) },
        PrefItem.Toggle("Playback speed indicator", "Show the speed while you hold to speed up", "No speed indicator", s.overlaySpeedIndicatorEnabled) { e.set(K.overlaySpeedIndicatorEnabled, it) },
        PrefItem.Toggle("Previous / next buttons", "Show previous/next buttons beside play and pause", "No skip buttons", s.overlayNextPrevEnabled) { e.set(K.overlayNextPrevEnabled, it) },
        PrefItem.Toggle("SponsorBlock button", "Show the SponsorBlock skip pill on the player", "No skip pill", s.overlaySponsorblockEnabled) { e.set(K.overlaySponsorblockEnabled, it) },
        PrefItem.Toggle("Audio-only button", "Show the audio-only toggle in the player", "No audio-only button", s.overlayAudioOnlyEnabled) { e.set(K.overlayAudioOnlyEnabled, it) },
        PrefItem.Toggle("Fullscreen actions row", "Show like, save and more actions in fullscreen", "No fullscreen actions", s.overlayFullscreenActionsEnabled) { e.set(K.overlayFullscreenActionsEnabled, it) },
        PrefItem.Toggle("Cast button", "Reserved for when casting is supported", "Hidden", s.overlayCastEnabled) { e.set(K.overlayCastEnabled, it) },
        PrefItem.Toggle("Voice-over button", "Show the voice-over dub button on the player", "Hidden", s.overlayVoiceOverEnabled) { e.set(K.overlayVoiceOverEnabled, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_background_pip)),
        PrefItem.Toggle("Background play", "Keeps playing with the screen off or in other apps", "Pauses when you leave the app", s.backgroundPlay) { e.set(K.backgroundPlay, it) },
        PrefItem.Toggle("Picture-in-picture", "Leaving the app during playback opens a small window", "Leaving the app doesn't open a window", s.autoPip) { e.set(K.autoPip, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_player_layout)),
        PrefItem.Choice(
            "Mini player style", miniPlayers.map { it.second }, idx(miniPlayers, s.miniPlayerStyle),
            optionDescriptions = listOf("A full-width bar above the tabs, with title and buttons", "A small video you can drag, pinch to resize and tuck into the screen edge, like the YouTube app"),
        ) { e.set(K.miniPlayerStyle, miniPlayers[it].first) },
        PrefItem.Toggle("Rotate to fullscreen", "Turning the phone sideways opens fullscreen", "Fullscreen opens only from its button", s.rotateToFullscreen) { e.set(K.rotateToFullscreen, it) },
        PrefItem.Choice("Hide controls after", timeouts.map { "$it seconds" }, timeouts.indexOf(s.controlsTimeoutSec).coerceAtLeast(1)) { e.set(K.controlsTimeoutSec, timeouts[it]) },
        PrefItem.Toggle("Show video title in player", "The title shows in the top corner of the player", "The player shows no title", s.showTitleInPlayer) { e.set(K.showTitleInPlayer, it) },
        PrefItem.Toggle("Seek bar preview thumbnails", "Dragging the seek bar shows a preview frame", "Dragging shows only the time", s.seekbarThumbnails) { e.set(K.seekbarThumbnails, it) },
        PrefItem.Toggle("Chapters on the seek bar", "The seek bar is split at chapters", "The seek bar is one line", s.seekbarChapters) { e.set(K.seekbarChapters, it) },
    )
}

private fun gestureItems(s: AppSettings, e: SettingsEnv): List<PrefItem> {
    val seeks = listOf(5, 10, 15, 20, 30)
    return listOf(
        PrefItem.Group(e.context.getString(R.string.settings_group_taps)),
        PrefItem.Choice("Double-tap to seek", seeks.map { "$it seconds" }, seeks.indexOf(s.doubleTapSeekSec).coerceAtLeast(1), description = "Double-tap the left or right side of the player to jump back or ahead. Tap again to add more.") { e.set(K.doubleTapSeekSec, seeks[it]) },
        PrefItem.Toggle("Wait for double tap", "Single taps wait to see if a second follows", "Single taps act at once", s.waitForDoubleTap) { e.set(K.waitForDoubleTap, it) },
        PrefItem.Toggle("Chapter skip gestures", "Two-finger double tap jumps to the next or previous chapter", "No chapter gestures", s.chapterSkipGestureEnabled) { e.set(K.chapterSkipGestureEnabled, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_swipe_controls)),
        PrefItem.Toggle("Swipe gestures", "Master switch for all player swipe gestures", "No swipe gestures", s.swipeGesturesEnabled) { e.set(K.swipeGesturesEnabled, it) },
        PrefItem.Toggle("Swipe for brightness", "Swipe up or down on the left side to change brightness", "Swiping on the left side does nothing", s.swipeBrightness) { e.set(K.swipeBrightness, it) },
        PrefItem.Toggle("Swipe for volume", "Swipe up or down on the right side to change volume", "Swiping on the right side does nothing", s.swipeVolume) { e.set(K.swipeVolume, it) },
        PrefItem.Toggle("Seek swipe gestures", "Swipe sideways on the video to scrub through it", "No seek swipes", s.seekSwipeGesturesEnabled) { e.set(K.seekSwipeGesturesEnabled, it) },
        PrefItem.Toggle("Swipe right for comments", "Swipe right in fullscreen to open the comments panel", "Right swipes still scrub the video", s.swipeRightOpensComments) { e.set(K.swipeRightOpensComments, it) },
        PrefItem.Toggle("Swipe down to exit fullscreen", "Swiping down in the middle leaves fullscreen", "Use the button to leave fullscreen", s.swipeToDismissFullscreen) { e.set(K.swipeToDismissFullscreen, it) },
        PrefItem.Toggle("More videos swipe", "Pull up in fullscreen to open more videos", "No more-videos swipe", s.moreVideosSwipeEnabled) { e.set(K.moreVideosSwipeEnabled, it) },
        PrefItem.Group("Speed gestures"),
        PrefItem.Toggle("Hold for speed", "Touch and hold the player to play faster", "Holding does nothing", s.holdForSpeed) { e.set(K.holdForSpeed, it) },
        floatChoice("Hold speed", HOLD_SPEEDS, s.holdSpeed, { Format.speed(it) }, enabled = s.holdForSpeed) { e.set(K.holdSpeed, it) },
        PrefItem.Toggle("Hold speed slide", "Slide sideways during a hold to change its speed", "Fixed hold speed", s.holdSpeedSlide) { e.set(K.holdSpeedSlide, it) },
        PrefItem.Choice("Speed swipe side", listOf("Off", "Left", "Right"), listOf("", "left", "right").indexOf(s.speedSwipeSide).coerceAtLeast(0)) { e.set(K.speedSwipeSide, listOf("", "left", "right")[it]) },
        PrefItem.Choice("Speed swipe step", listOf("Default", "0.25×", "0.5×", "1×"), listOf(0f, 0.25f, 0.5f, 1f).indexOf(s.speedSwipeStep).coerceAtLeast(0)) { e.set(K.speedSwipeStep, listOf(0f, 0.25f, 0.5f, 1f)[it]) },
        PrefItem.Toggle("Two-finger speed swipe", "Swipe up or down with two fingers to change speed", "One finger only", s.speedTwoFingerSwipe) { e.set(K.speedTwoFingerSwipe, it) },
        PrefItem.Toggle("Music side swipes", "In audio-only mode: left side for speed, right side for volume", "No music swipes", s.musicSideSwipes) { e.set(K.musicSideSwipes, it) },
        PrefItem.Toggle("Music speed swipe", "Left-side swipe changes speed in audio-only mode", "No speed swipe in music mode", s.musicSpeedSwipe) { e.set(K.musicSpeedSwipe, it) },
        PrefItem.Toggle("Music volume swipe", "Right-side swipe changes volume in audio-only mode", "No volume swipe in music mode", s.musicVolumeSwipe) { e.set(K.musicVolumeSwipe, it) },
        PrefItem.Group("On-screen feedback"),
        PrefItem.Choice("Gesture overlay style", listOf("Default", "Minimal", "Detailed"), listOf("", "minimal", "detailed").indexOf(s.gestureOverlayStyle).coerceAtLeast(0)) { e.set(K.gestureOverlayStyle, listOf("", "minimal", "detailed")[it]) },
        PrefItem.Choice("Seek slider style", listOf("Default", "Thin", "Thick"), listOf("", "thin", "thick").indexOf(s.sliderStyle).coerceAtLeast(0)) { e.set(K.sliderStyle, listOf("", "thin", "thick")[it]) },
        PrefItem.Toggle("Player haptics", "Vibrate on player gestures", "No haptics", s.playerHapticsEnabled) { e.set(K.playerHapticsEnabled, it) },
        PrefItem.Toggle("Ignore system haptics", "Vibrate even when touch feedback is off", "Follow system", s.hapticsIgnoreSystem) { e.set(K.hapticsIgnoreSystem, it) },
        PrefItem.Toggle("Ignore system animations", "Keep app animations at full speed regardless of the system setting", "Follow system", s.animationsIgnoreSystem) { e.set(K.animationsIgnoreSystem, it) },
        PrefItem.Choice("Pinch zoom mode", listOf("Default", "Zoom", "Off"), listOf("", "zoom", "off").indexOf(s.pinchZoomMode).coerceAtLeast(0)) { e.set(K.pinchZoomMode, listOf("", "zoom", "off")[it]) },
        PrefItem.Group("Row swipes"),
        PrefItem.Choice("Mini bar swipe left", listOf("None", "Close", "Next", "Previous", "Watch later", "Like", "Download", "Not interested", "Remove from queue"), listOf("", "close", "next", "previous", "watch_later", "like", "download", "not_interested", "remove_from_queue").indexOf(s.miniBarSwipeLeftAction).coerceAtLeast(0)) { e.set(K.miniBarSwipeLeftAction, listOf("", "close", "next", "previous", "watch_later", "like", "download", "not_interested", "remove_from_queue")[it]) },
        PrefItem.Choice("Mini bar swipe right", listOf("None", "Close", "Next", "Previous", "Watch later", "Like", "Download", "Not interested", "Remove from queue"), listOf("", "close", "next", "previous", "watch_later", "like", "download", "not_interested", "remove_from_queue").indexOf(s.miniBarSwipeRightAction).coerceAtLeast(0)) { e.set(K.miniBarSwipeRightAction, listOf("", "close", "next", "previous", "watch_later", "like", "download", "not_interested", "remove_from_queue")[it]) },
        PrefItem.Choice("Queue swipe left", listOf("None", "Play next", "Move to end", "Remove"), listOf("", "play_next", "move_to_end", "remove").indexOf(s.queueSwipeLeftAction).coerceAtLeast(0)) { e.set(K.queueSwipeLeftAction, listOf("", "play_next", "move_to_end", "remove")[it]) },
        PrefItem.Choice("Queue swipe right", listOf("None", "Play next", "Move to end", "Remove"), listOf("", "play_next", "move_to_end", "remove").indexOf(s.queueSwipeRightAction).coerceAtLeast(0)) { e.set(K.queueSwipeRightAction, listOf("", "play_next", "move_to_end", "remove")[it]) },
        PrefItem.Choice("Playlist swipe left", listOf("None", "Move to top", "Move to bottom", "Remove"), listOf("", "move_to_top", "move_to_bottom", "remove").indexOf(s.playlistSwipeLeftAction).coerceAtLeast(0)) { e.set(K.playlistSwipeLeftAction, listOf("", "move_to_top", "move_to_bottom", "remove")[it]) },
        PrefItem.Choice("Playlist swipe right", listOf("None", "Move to top", "Move to bottom", "Remove"), listOf("", "move_to_top", "move_to_bottom", "remove").indexOf(s.playlistSwipeRightAction).coerceAtLeast(0)) { e.set(K.playlistSwipeRightAction, listOf("", "move_to_top", "move_to_bottom", "remove")[it]) },
    )
}

private fun captionItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Toggle("Captions on by default", "Captions turn on when a video has them", "Turn captions on from the player", s.captionsByDefault) { e.set(K.captionsByDefault, it) },
    PrefItem.Choice("Preferred language", LANGUAGES.map { if (it.first.isEmpty()) "Same as the app" else it.second }, idx(LANGUAGES, s.captionLanguage), description = "Used when captions turn on automatically. Auto-generated captions are used if no others exist.") { e.set(K.captionLanguage, LANGUAGES[it].first) },
    floatChoice("Caption size", CAPTION_SIZES, s.captionScale, { if (it == 1f) "100% (default)" else "${(it * 100).toInt()}%" }) { e.set(K.captionScale, it) },
    PrefItem.Toggle("Caption background", "Captions sit on a dark box", "Captions have an outline and no box", s.captionBackground) { e.set(K.captionBackground, it) },
    PrefItem.Toggle("Bold captions", "Make caption text bold", "Caption text is regular weight", s.captionBold) { e.set(K.captionBold, it) },
    PrefItem.Choice("Subtitle box shape", listOf("Default", "Rounded", "Square"), listOf("", "rounded", "square").indexOf(s.subtitleBoxShape).coerceAtLeast(0)) { e.set(K.subtitleBoxShape, listOf("", "rounded", "square")[it]) },
    PrefItem.Choice("Subtitle corner radius", listOf("Default", "Small", "Medium", "Large"), listOf(0, 4, 8, 16).indexOf(s.subtitleCornerRadius).coerceAtLeast(0)) { e.set(K.subtitleCornerRadius, listOf(0, 4, 8, 16)[it]) },
    PrefItem.Choice("Subtitle border width", listOf("None", "Thin", "Medium", "Thick"), listOf(0, 1, 2, 4).indexOf(s.subtitleBorderWidth).coerceAtLeast(0)) { e.set(K.subtitleBorderWidth, listOf(0, 1, 2, 4)[it]) },
    PrefItem.Input("Subtitle border colour", s.subtitleBorderColor, s.subtitleBorderColor.ifBlank { "Theme default" }, "#000000") { e.set(K.subtitleBorderColor, it) },
    PrefItem.Input("Subtitle window colour", s.subtitleWindowColor, s.subtitleWindowColor.ifBlank { "Theme default" }, "#000000") { e.set(K.subtitleWindowColor, it) },
    PrefItem.Choice("Subtitle fullscreen bottom padding", listOf("Default", "16px", "32px", "64px"), listOf(0, 16, 32, 64).indexOf(s.subtitleFullscreenBottomPadding).coerceAtLeast(0)) { e.set(K.subtitleFullscreenBottomPadding, listOf(0, 16, 32, 64)[it]) },
    PrefItem.Choice("Subtitle vertical fullscreen padding", listOf("Default", "16px", "32px", "64px"), listOf(0, 16, 32, 64).indexOf(s.subtitleVerticalFullscreenBottomPadding).coerceAtLeast(0)) { e.set(K.subtitleVerticalFullscreenBottomPadding, listOf(0, 16, 32, 64)[it]) },
    PrefItem.Choice("Caption timing", listOf("250 ms early", "100 ms early", "On time", "100 ms late", "250 ms late"), listOf(-250, -100, 0, 100, 250).indexOf(s.captionDelayMs).coerceAtLeast(2), description = "Shift captions earlier or later when they drift from the speech.") { e.set(K.captionDelayMs, listOf(-250, -100, 0, 100, 250)[it]) },
    PrefItem.Custom("Preview", "") { CaptionPreview(s) },
)

private fun voiceOverItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Custom("Note", "") {
        Text(
            "Turn it on from Settings → Player → Player buttons for the player's voice-over button. Speech is synthesized on the device from the video's own captions; a TTS voice for the target language must be installed.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    },
    PrefItem.Choice("Target language", LANGUAGES.map { it.second }, idx(LANGUAGES, s.voiceOverLanguage), description = "What the dub speaks. Auto-generated captions are translated by YouTube.") { e.set(K.voiceOverLanguage, LANGUAGES[it].first) },
    PrefItem.Toggle("Adaptive speech rate", "Fit each phrase into the speaker's timing", "Keep the speech rate constant", s.voiceOverAdaptiveRate) { e.set(K.voiceOverAdaptiveRate, it) },
    floatChoice("Speech rate", listOf(0.75f, 1f, 1.25f, 1.5f, 2f), s.voiceOverRate, { Format.speed(it) }) { e.set(K.voiceOverRate, it) },
    floatChoice("Original volume while speaking", listOf(0f, 0.15f, 0.3f, 0.5f, 0.75f, 1f), s.voiceOverOriginalVolume, { "${(it * 100).toInt()}%" }) { e.set(K.voiceOverOriginalVolume, it) },
)

private fun shortsItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Toggle("Play next automatically", "The next Short plays when one ends", "Shorts loop until you swipe", s.shortsAutoAdvance) { e.set(K.shortsAutoAdvance, it) },
    PrefItem.Toggle("Full screen Shorts", "The navigation bar and system bars hide while you watch Shorts; go back to leave", "The navigation bar stays below Shorts", s.shortsFullscreen) { e.set(K.shortsFullscreen, it) },
    PrefItem.Toggle("Open Shorts in the regular player", "Shorts open like normal videos, with the seek bar and settings", "Shorts open in the vertical Shorts player", s.shortsInRegularPlayer) { e.set(K.shortsInRegularPlayer, it) },
    PrefItem.Toggle("Dislikes on Shorts", "Return YouTube Dislike counts show on Shorts", "Shorts show no dislike count", s.rydShorts, enabled = s.rydEnabled) { e.set(K.rydShorts, it) },
    PrefItem.Toggle("Hide Shorts", "Shorts are hidden from feeds and search", "Shorts are shown", s.hideShorts) { e.set(K.hideShorts, it) },
    PrefItem.Toggle("Hide watched Shorts", "Watched Shorts leave the Shorts feed", "Watched Shorts still show", s.hideWatchedShorts) { e.set(K.hideWatchedShorts, it) },
    PrefItem.Choice("Shorts playback speed", listOf("Default", "0.5×", "1×", "1.5×", "2×"), listOf(0f, 0.5f, 1f, 1.5f, 2f).indexOf(s.shortsPlaybackSpeed).coerceAtLeast(0)) { e.set(K.shortsPlaybackSpeed, listOf(0f, 0.5f, 1f, 1.5f, 2f)[it]) },
    PrefItem.Toggle("Shorts captions", "Turn captions on for Shorts by default", "Captions off on Shorts", s.shortsCaptions) { e.set(K.shortsCaptions, it) },
    PrefItem.Choice("Shorts playback mode", listOf("Autoplay", "Loop", "Pause at end"), listOf("", "loop", "pause").indexOf(s.shortsPlaybackMode).coerceAtLeast(0)) { e.set(K.shortsPlaybackMode, listOf("", "loop", "pause")[it]) },
    PrefItem.Toggle("Shorts player prompt", "Suggest opening Shorts in the full player", "No prompt", s.showShortsPlayerPrompt) { e.set(K.showShortsPlayerPrompt, it) },
    PrefItem.Toggle("Shorts background play", "Keep Shorts playing while minimized", "Shorts pause minimized", s.shortsBackgroundPlay) { e.set(K.shortsBackgroundPlay, it) },
    PrefItem.Toggle("Shorts picture-in-picture", "Allow Shorts in picture-in-picture", "No Shorts PiP", s.shortsPipEnabled) { e.set(K.shortsPipEnabled, it) },
    PrefItem.Toggle("Continue into the Shorts feed", "Opening a Short keeps its feed context", "Shorts open standalone", s.shortsQueueContinueIntoFeed) { e.set(K.shortsQueueContinueIntoFeed, it) },
    PrefItem.Choice("Shorts quality (Wi-Fi)", listOf("Auto", "1080p", "720p", "480p"), listOf("", "1080", "720", "480").indexOf(s.shortsQualityWifi).coerceAtLeast(0)) { e.set(K.shortsQualityWifi, listOf("", "1080", "720", "480")[it]) },
    PrefItem.Choice("Shorts quality (mobile)", listOf("Auto", "1080p", "720p", "480p"), listOf("", "1080", "720", "480").indexOf(s.shortsQualityCellular).coerceAtLeast(0)) { e.set(K.shortsQualityCellular, listOf("", "1080", "720", "480")[it]) },
)

private fun sponsorBlockItems(s: AppSettings, e: SettingsEnv): List<PrefItem> {
    val actions = SegmentAction.entries
    val mins = listOf(0f, 1f, 2f, 3f, 5f, 10f)
    val items = mutableListOf<PrefItem>(
        PrefItem.Toggle("Enable SponsorBlock", "Segments are skipped or shown as you choose below", "SponsorBlock is off", s.sbEnabled) { e.set(K.sbEnabled, it) },
        PrefItem.Custom("About SponsorBlock", "crowdsourced") {
            Text(
                "SponsorBlock is a crowdsourced database of sponsor segments, intros and other parts of videos you may want to skip. Videos are looked up by a short hash prefix, so the server never learns what you watch.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        },
        PrefItem.Group(e.context.getString(R.string.settings_group_segments)),
    )
    SbCategory.entries.forEach { cat ->
        items += PrefItem.Choice(
            cat.label, actions.map { it.label }, actions.indexOf(s.sbAction(cat)),
            summary = s.sbAction(cat).label, description = cat.description, enabled = s.sbEnabled,
            leading = Color(cat.color),
        ) { e.scope.launch { e.c.settings.setSbAction(cat, actions[it]) } }
    }
    items += listOf(
        PrefItem.Group(e.context.getString(R.string.settings_group_behavior)),
        PrefItem.Toggle("Show skip notifications", "A message with Undo appears after a skip", "Segments are skipped silently", s.sbShowToast, enabled = s.sbEnabled) { e.set(K.sbShowToast, it) },
        PrefItem.Toggle("Start SponsorBlock off", "Segments do nothing until you enable them for a video", "SponsorBlock starts on", s.sbStartOff, enabled = s.sbEnabled) { e.set(K.sbStartOff, it) },
        PrefItem.Toggle("Allow segment submits", "Let the player menu submit a segment at the playhead", "No submit action", s.sbSubmitEnabled, enabled = s.sbEnabled) { e.set(K.sbSubmitEnabled, it) },
        PrefItem.Choice("Skip button style", listOf("Default", "Compact", "Full"), listOf("", "compact", "full").indexOf(s.sbSkipButtonStyle).coerceAtLeast(0)) { e.set(K.sbSkipButtonStyle, listOf("", "compact", "full")[it]) },
        PrefItem.Input("Sponsor colour", s.sbColorSponsor, s.sbColorSponsor.ifBlank { "Default green" }, "#00D400") { e.set(K.sbColorSponsor, it) },
        PrefItem.Choice("Minimum segment duration", mins.map { if (it == 0f) "No minimum" else "${it.toInt()} seconds" }, mins.indexOf(s.sbMinDuration).coerceAtLeast(0), description = "Shorter segments are ignored.", enabled = s.sbEnabled) { e.set(K.sbMinDuration, mins[it]) },
        PrefItem.Group(e.context.getString(R.string.settings_group_contributions)),
        PrefItem.Custom("Your SponsorBlock stats", "stats time saved") { SponsorBlockStats(s, e) },
        PrefItem.Action("Private user ID", "Tap to copy. Keep it secret: it lets anyone submit as you.", Icons.Outlined.ContentCopy) { e.copy("Private ID", s.sbUserId) },
        PrefItem.Input("Change private user ID", "", "Paste an ID from another device to keep your stats", "At least 30 characters") { v ->
            if (v.length >= 30) e.set(K.sbUserId, v) else e.actions.toast("A private ID has at least 30 characters")
        },
        PrefItem.Action("Generate a new ID", "Starts fresh stats", Icons.Outlined.Refresh, confirm = "Your current ID will be replaced. Copy it first if you want to keep your stats.") {
            e.set(K.sbUserId, SponsorBlock.newUserId()); e.actions.toast("New SponsorBlock ID created")
        },
        PrefItem.Input("Server", s.sbServer, s.sbServer, "https://sponsor.ajay.app") { v -> e.set(K.sbServer, v.ifBlank { AppSettings().sbServer }.trimEnd('/')) },
    )
    return items
}

private fun rydItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Toggle("Show dislikes", "Dislike counts appear next to the dislike button", "Dislike counts are hidden", s.rydEnabled) { e.set(K.rydEnabled, it) },
    PrefItem.Toggle("Show as percentage", "Dislikes show as a percentage of votes", "Dislikes show as a number", s.rydPercentage, enabled = s.rydEnabled) { e.set(K.rydPercentage, it) },
    PrefItem.Toggle("Dislikes on Shorts", "Shorts show dislike counts", "Shorts show no dislike count", s.rydShorts, enabled = s.rydEnabled) { e.set(K.rydShorts, it) },
    PrefItem.Custom("About", "returnyoutubedislike.com") {
        Text(
            "Dislike counts come from returnyoutubedislikeapi.com. They're estimated from archived data and extension users' votes, so they aren't exact.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        )
    },
)

private fun deArrowItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Toggle("DeArrow titles", "Clickbait titles are replaced with community ones", "Original video titles", s.daTitles) { e.set(K.daTitles, it) },
    PrefItem.Toggle("DeArrow badge", "Badge thumbnails replaced by DeArrow", "No badge", s.dearrowBadgeEnabled, enabled = s.daThumbnails) { e.set(K.dearrowBadgeEnabled, it) },
    PrefItem.Toggle("Random frame fallback", "Pick a random frame when no community thumbnail exists", "Uses the default thumbnail", s.dearrowRandomFrame, enabled = s.daThumbnails) { e.set(K.dearrowRandomFrame, it) },
    PrefItem.Toggle("DeArrow thumbnails only", "Ignore DeArrow titles; use thumbnails only", "Titles and thumbnails", s.dearrowThumbnailsOnly) { e.set(K.dearrowThumbnailsOnly, it) },
    PrefItem.Toggle("DeArrow titles only", "Ignore DeArrow thumbnails; use titles only", "Titles and thumbnails", s.dearrowTitlesOnly) { e.set(K.dearrowTitlesOnly, it) },
    PrefItem.Toggle("Animated artwork", "Play animated thumbnails where available", "Static thumbnails", s.animatedArtwork) { e.set(K.animatedArtwork, it) },
    PrefItem.Choice("Animated artwork quality", listOf("Auto", "Low", "High"), listOf("", "low", "high").indexOf(s.animatedArtworkQuality).coerceAtLeast(0)) { e.set(K.animatedArtworkQuality, listOf("", "low", "high")[it]) },
    PrefItem.Choice("Animated artwork source", listOf("Auto", "Server", "Local"), listOf("", "server", "local").indexOf(s.animatedArtworkSource).coerceAtLeast(0)) { e.set(K.animatedArtworkSource, listOf("", "server", "local")[it]) },
    PrefItem.Toggle("DeArrow thumbnails", "Thumbnails are replaced with a frame from the video", "Original thumbnails", s.daThumbnails) { e.set(K.daThumbnails, it) },
    PrefItem.Group(e.context.getString(R.string.settings_group_servers)),
    PrefItem.Input("API server", s.daServer, s.daServer, "https://sponsor.ajay.app") { e.set(K.daServer, it.ifBlank { AppSettings().daServer }.trimEnd('/')) },
    PrefItem.Input("Thumbnail server", s.daThumbServer, s.daThumbServer, "https://dearrow-thumb.ajay.app") { e.set(K.daThumbServer, it.ifBlank { AppSettings().daThumbServer }.trimEnd('/')) },
)

private fun downloadItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Choice("Default quality", DL_QUALITIES.map { it.second }, qualityIndex(DL_QUALITIES, s.dlQuality), description = "Video and audio are downloaded separately and joined into one MP4.") { e.set(K.dlQuality, DL_QUALITIES[it].first) },
    PrefItem.Toggle("Audio only by default", "Downloads save just the audio (M4A)", "Downloads save video with audio", s.dlAudioOnly) { e.set(K.dlAudioOnly, it) },
    PrefItem.Toggle("Download on Wi-Fi only", "Downloads wait for an unmetered network", "Downloads use any network", s.dlWifiOnly) { e.set(K.dlWifiOnly, it) },
    PrefItem.Toggle(
        "Save to Downloads folder", "Files go to Download/LiteTube, visible to other apps", "Files stay private to LiteTube",
        s.dlPublicFolder, enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
    ) { e.set(K.dlPublicFolder, it) },
    PrefItem.Toggle("Download subtitle file", "Save a caption file next to each download", "No subtitle file", s.downloadSubtitleFile) { e.set(K.downloadSubtitleFile, it) },
    PrefItem.Toggle("Ask about subtitles each time", "Ask about subtitles in the download dialog", "Uses the setting above silently", s.downloadAskEveryTime) { e.set(K.downloadAskEveryTime, it) },
    PrefItem.Choice("Download connections", listOf("Default (8)", "1", "4", "8", "16"), listOf(0, 1, 4, 8, 16).indexOf(s.downloadThreads).coerceAtLeast(0), description = "Parallel connections used by each download.") { e.set(K.downloadThreads, listOf(0, 1, 4, 8, 16)[it]) },
    PrefItem.Choice("Simultaneous downloads", listOf("Default (3)", "1", "2", "3", "5"), listOf(0, 1, 2, 3, 5).indexOf(s.concurrentDownloads).coerceAtLeast(0), description = "How many downloads can run at the same time.") { e.set(K.concurrentDownloads, listOf(0, 1, 2, 3, 5)[it]) },
    PrefItem.Toggle("Confirm before deleting", "Ask before deleting a download", "Deletes immediately", s.downloadsConfirmDelete) { e.set(K.downloadsConfirmDelete, it) },
    PrefItem.Toggle("Download opened videos", "Queue a download when you open a video", "Downloads only on request", s.autoDownloadOpenedVideos) { e.set(K.autoDownloadOpenedVideos, it) },
    PrefItem.Choice("Download dialog style", listOf("Menu", "Dialog"), listOf("", "dialog").indexOf(s.downloadDialogStyle).coerceAtLeast(0)) { e.set(K.downloadDialogStyle, listOf("", "dialog")[it]) },
    PrefItem.Toggle("Downloads storage card", "Show used space on the Downloads page", "No storage card", s.downloadsStorageCard) { e.set(K.downloadsStorageCard, it) },
    PrefItem.Toggle("Auto-download playlist additions", "Download new playlist videos automatically", "Downloads only on request", s.autoDownloadPlaylistAdditions) { e.set(K.autoDownloadPlaylistAdditions, it) },
    PrefItem.Action("Open downloads", null, Icons.AutoMirrored.Outlined.ArrowForward) { e.actions.openDownloads() },
    PrefItem.Group("Storage on this device"),
    PrefItem.Custom("Downloads used", "storage downloads") { StorageRows(e, StorageKind.Downloads) },
    PrefItem.Custom("Artwork cache used", "storage cache images") { StorageRows(e, StorageKind.Artwork) },
    PrefItem.Custom("Backups used", "storage backups") { StorageRows(e, StorageKind.Backups) },
    PrefItem.Custom("Database used", "storage database") { StorageRows(e, StorageKind.Database) },
)

private enum class StorageKind { Downloads, Artwork, Backups, Database }

@Composable
private fun StorageRows(e: SettingsEnv, kind: StorageKind) {
    var bytes by remember(kind) { mutableStateOf<Long?>(null) }
    LaunchedEffect(kind) {
        bytes = withContext(Dispatchers.IO) {
            val ctx = e.context
            fun dirSize(f: java.io.File): Long = when {
                !f.exists() -> 0L
                f.isFile -> f.length()
                else -> f.listFiles()?.sumOf { dirSize(it) } ?: 0L
            }
            when (kind) {
                StorageKind.Downloads -> {
                    val listed = e.c.downloads.downloads.first().filter { it.status == DownloadEntity.DONE }.sumOf { it.totalBytes }
                    val priv = dirSize(java.io.File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir, "LiteTube"))
                    maxOf(listed, priv)
                }
                StorageKind.Artwork -> dirSize(ctx.cacheDir.resolve("images"))
                StorageKind.Backups -> dirSize(java.io.File(ctx.filesDir, "backups"))
                StorageKind.Database -> dirSize(ctx.getDatabasePath("litetube.db")) + dirSize(ctx.getDatabasePath("litetube.db-wal")) + dirSize(ctx.getDatabasePath("litetube.db-shm"))
            }
        }
    }
    val title = when (kind) {
        StorageKind.Downloads -> "Downloaded videos & audio"
        StorageKind.Artwork -> "Artwork cache"
        StorageKind.Backups -> "Automatic backups"
        StorageKind.Database -> "Library database"
    }
    val summary = bytes?.let { Format.bytes(it) } ?: "Measuring…"
    BaseRow(title, summary, onClick = null, leading = { Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant) }) {
        TextButton(onClick = {
            e.scope.launch {
                withContext(Dispatchers.IO) {
                    val ctx = e.context
                    when (kind) {
                        StorageKind.Artwork -> ctx.cacheDir.resolve("images").deleteRecursively()
                        StorageKind.Backups -> java.io.File(ctx.filesDir, "backups").listFiles()?.forEach { it.delete() }
                        else -> Unit
                    }
                }
                bytes = 0L
                e.actions.toast("Cleared")
            }
        }) { Text("Clear") }
    }
}

private fun privacyItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Group(e.context.getString(R.string.settings_group_watch_history)),
    PrefItem.Toggle("Save watch history", "Kept on this device, and in your YouTube history when signed in with the TV code", "Watch history is paused", s.saveWatchHistory) { e.set(K.saveWatchHistory, it) },
    PrefItem.Toggle("Incognito", "Videos you watch now aren't added to history here or on your account", "Watching is recorded normally", s.incognito) { e.set(K.incognito, it) },
    PrefItem.Action("Clear watch history", "Removes every watched video and resume position", Icons.Outlined.DeleteOutline, destructive = true, confirm = "All watch history will be deleted. This can't be undone.") {
        e.scope.launch { e.c.library.clearHistory(); e.actions.toast("Watch history cleared") }
    },
    PrefItem.Group(e.context.getString(R.string.settings_group_search_history)),
    PrefItem.Toggle("Save search history", "Searches are suggested again later", "Searches aren't saved", s.saveSearchHistory) { e.set(K.saveSearchHistory, it) },
    PrefItem.Action("Clear search history", null, Icons.Outlined.DeleteOutline, destructive = true, confirm = "All saved searches will be deleted.") {
        e.scope.launch { e.c.library.clearSearches(); e.actions.toast("Search history cleared") }
    },
    PrefItem.Custom("Privacy", "account google") {
        Text(
            "LiteTube has no account. Everything (subscriptions, history, playlists) stays on this device. Video pages are fetched straight from YouTube; SponsorBlock and DeArrow use hash prefixes so they don't learn what you watch.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
    },
)

private fun backupItems(e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Group(e.context.getString(R.string.settings_group_import)),
    PrefItem.Action("Import subscriptions", "Google Takeout CSV, NewPipe JSON, FreeTube, OPML or a LiteTube backup", Icons.Outlined.FileDownload) { e.pickImport() },
    PrefItem.Action("Restore full backup", "Subscriptions, history, playlists and settings", Icons.Outlined.RestartAlt) { e.pickRestore() },
    PrefItem.Group(e.context.getString(R.string.settings_group_export)),
    PrefItem.Action("Export subscriptions (NewPipe JSON)", "Works with NewPipe, LibreTube, Tubular and others", Icons.Outlined.FileUpload) { e.export(ExportKind.NewPipe) },
    PrefItem.Action("Export subscriptions (OPML)", "For RSS readers", Icons.Outlined.FileUpload) { e.export(ExportKind.Opml) },
    PrefItem.Action("Export subscriptions (YouTube CSV)", "The format of Google Takeout", Icons.Outlined.FileUpload) { e.export(ExportKind.Takeout) },
    PrefItem.Action("Export full backup", "Everything LiteTube stores, in one file", Icons.Outlined.FileUpload) { e.export(ExportKind.Full) },
)

private fun networkItems(s: AppSettings, e: SettingsEnv): List<PrefItem> {
    val types = listOf("none" to "No proxy", "http" to "HTTP", "socks" to "SOCKS5")
    return listOf(
        PrefItem.Toggle("Use IPv4 only", "New requests use IPv4. Turn off if YouTube flags your IPv4 address", "IPv4 and IPv6 are used", s.ipv4Only) { e.set(K.ipv4Only, it) },
        PrefItem.Group(e.context.getString(R.string.settings_group_proxy)),
        PrefItem.Choice("Proxy type", types.map { it.second }, idx(types, s.proxyType)) { e.set(K.proxyType, types[it].first) },
        PrefItem.Input("Host", s.proxyHost, s.proxyHost.ifBlank { "Not set" }, "127.0.0.1", enabled = s.proxyType != "none") { e.set(K.proxyHost, it) },
        PrefItem.Input("Proxy username", s.proxyUsername, s.proxyUsername.ifBlank { "Not set" }, "user", enabled = s.proxyType != "none") { e.set(K.proxyUsername, it) },
        PrefItem.Input("Proxy password", s.proxyPassword, s.proxyPassword.ifBlank { "Not set" }, "password", enabled = s.proxyType != "none") { e.set(K.proxyPassword, it) },
        PrefItem.Toggle("Proxy bypass on VPN", "Skip the proxy while a VPN is active", "Proxy always applies", s.proxyBypassOnVpn) { e.set(K.proxyBypassOnVpn, it) },
        PrefItem.Toggle("Treat metered Wi-Fi as mobile", "Treat metered Wi-Fi as mobile data for quality", "Metered Wi-Fi counts as Wi-Fi", s.meteredWifiAsMobile) { e.set(K.meteredWifiAsMobile, it) },
        PrefItem.Choice("Thumbnail quality (Wi-Fi)", listOf("Auto", "High", "Medium", "Low"), listOf("", "high", "medium", "low").indexOf(s.thumbnailQualityWifi).coerceAtLeast(0)) { e.set(K.thumbnailQualityWifi, listOf("", "high", "medium", "low")[it]) },
        PrefItem.Choice("Thumbnail quality (mobile)", listOf("Auto", "High", "Medium", "Low"), listOf("", "high", "medium", "low").indexOf(s.thumbnailQualityCellular).coerceAtLeast(0)) { e.set(K.thumbnailQualityCellular, listOf("", "high", "medium", "low")[it]) },
        PrefItem.Choice("Fallback codec", listOf("Auto", "AV1", "VP9", "H.264"), listOf("", "av1", "vp9", "h264").indexOf(s.fallbackVideoCodec).coerceAtLeast(0)) { e.set(K.fallbackVideoCodec, listOf("", "av1", "vp9", "h264")[it]) },
        PrefItem.Choice("Download codec", listOf("Auto", "AV1", "VP9", "H.264"), listOf("", "av1", "vp9", "h264").indexOf(s.defaultDownloadCodec).coerceAtLeast(0)) { e.set(K.defaultDownloadCodec, listOf("", "av1", "vp9", "h264")[it]) },
        PrefItem.Input("Port", if (s.proxyPort > 0) s.proxyPort.toString() else "", if (s.proxyPort > 0) s.proxyPort.toString() else "Not set", "8080", numeric = true, enabled = s.proxyType != "none") {
            e.set(K.proxyPort, it.toIntOrNull()?.coerceIn(0, 65535) ?: 0)
        },
    )
}

private fun aboutItems(s: AppSettings, e: SettingsEnv): List<PrefItem> = listOf(
    PrefItem.Custom("LiteTube", "version") { AboutHeader() },
    PrefItem.Group(e.context.getString(R.string.settings_group_updates)),
    PrefItem.Custom("App updates", "check update") { UpdateStatusRow(e) },
    PrefItem.Toggle("Check for updates at startup", "Prompts when a new Android APK is released", "Check manually from About", s.checkUpdates) { e.set(K.checkUpdates, it) },
    PrefItem.Toggle("Update page on launch", "Open the update dialog at startup when an update is available", "Only a banner prompts", s.updatePageOnLaunch) { e.set(K.updatePageOnLaunch, it) },
    PrefItem.Toggle("Delete APK after installation", "Removes downloaded update APKs to save storage space", "Downloaded APKs are kept", s.deleteApkAfterInstall) { e.set(K.deleteApkAfterInstall, it) },
    PrefItem.Group(e.context.getString(R.string.settings_group_built_with)),
    PrefItem.Action("NewPipe Extractor", "Reads YouTube without the official API (GPLv3)") { e.actions.openUrl("https://github.com/TeamNewPipe/NewPipeExtractor") },
    PrefItem.Action("SponsorBlock", "sponsor.ajay.app") { e.actions.openUrl("https://sponsor.ajay.app") },
    PrefItem.Action("Return YouTube Dislike", "returnyoutubedislike.com") { e.actions.openUrl("https://returnyoutubedislike.com") },
    PrefItem.Action("DeArrow", "dearrow.ajay.app") { e.actions.openUrl("https://dearrow.ajay.app") },
    PrefItem.Action("Jetpack Compose, Media3 (ExoPlayer), Room, Coil, OkHttp", "Apache License 2.0") {},
    PrefItem.Group(e.context.getString(R.string.settings_group_reset)),
    PrefItem.Action("Reset all settings", "Subscriptions, history and playlists are kept", Icons.Outlined.RestartAlt, destructive = true, confirm = "Every setting goes back to its default. Your subscriptions, history and playlists are kept.") {
        e.scope.launch {
            val id = e.c.settings.current.sbUserId
            e.c.settings.resetAll()
            e.c.settings.set(K.sbUserId, id)
            e.actions.toast("Settings reset")
        }
    },
)

// ------------------------------------------------------------------ custom rows

@Composable
private fun AboutHeader() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppLogo()
        Spacer(Modifier.height(10.dp))
        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text("A private YouTube client. No ads, no account, no tracking.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun UpdateStatusRow(e: SettingsEnv) {
    val state by e.c.updater.state.collectAsState()
    UpdateStatusRow(state, onCheck = { e.c.updater.checkForUpdate(manual = true) }, onUpdate = { e.c.updater.openDialog() })
}

@Composable
internal fun UpdateStatusRow(state: com.litetube.app.data.update.UpdateState, onCheck: () -> Unit, onUpdate: () -> Unit) {
    val idleText = "Check GitHub Releases for a newer APK"
    val currentText = "You have the latest version (${BuildConfig.VERSION_NAME})"
    val subtitle = when (val st = state) {
        com.litetube.app.data.update.UpdateState.Idle -> idleText
        com.litetube.app.data.update.UpdateState.Checking -> "Checking…"
        com.litetube.app.data.update.UpdateState.UpToDate -> currentText
        is com.litetube.app.data.update.UpdateState.Available -> "Version ${st.release.version} is available"
        is com.litetube.app.data.update.UpdateState.Downloading -> "Downloading… ${(st.progress * 100).toInt()}%"
        is com.litetube.app.data.update.UpdateState.ReadyToInstall -> "Version ${st.release.version} ready to install"
        is com.litetube.app.data.update.UpdateState.Error -> st.message
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val padding = ButtonDefaults.TextButtonContentPadding
    val slotWidth = with(LocalDensity.current) {
        maxOf(measurer.measure("Check", labelStyle).size.width, measurer.measure("Update", labelStyle).size.width).toDp()
    } + padding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + padding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)
    val actionSlot = Modifier.width(maxOf(ButtonDefaults.MinWidth, slotWidth))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Updates", style = MaterialTheme.typography.bodyLarge)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val style = MaterialTheme.typography.bodyMedium
                // Reserve only the lines the resting status needs at this width and font scale.
                val lines = maxOf(
                    measurer.measure(idleText, style, constraints = constraints).lineCount,
                    measurer.measure(currentText, style, constraints = constraints).lineCount,
                )
                Text(subtitle, minLines = lines, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        when (val st = state) {
            is com.litetube.app.data.update.UpdateState.Available,
            is com.litetube.app.data.update.UpdateState.ReadyToInstall -> {
                TextButton(onClick = onUpdate, modifier = actionSlot) { Text("Update") }
            }
            com.litetube.app.data.update.UpdateState.Checking,
            is com.litetube.app.data.update.UpdateState.Downloading -> {
                Box(actionSlot.height(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            }
            else -> {
                TextButton(onClick = onCheck, modifier = actionSlot) { Text("Check") }
            }
        }
    }
}

@Composable
private fun CaptionPreview(s: AppSettings) {
    Box(
        Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().height(120.dp).clip(RoundedCornerShape(12.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF3A4A5A), Color(0xFF1B2530)))),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            "Captions look like this",
            color = Color.White,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize * s.captionScale,
            style = if (s.captionBackground) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyLarge.copy(
                shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 6f),
            ),
            modifier = Modifier.padding(bottom = 14.dp)
                .then(if (s.captionBackground) Modifier.background(Color.Black.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp) else Modifier),
        )
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun BlockedKeywords(s: AppSettings, e: SettingsEnv) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        val k = text.trim()
        if (k.isNotEmpty()) e.set(K.blockedKeywords, s.blockedKeywords + k)
        text = ""
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Blocked keywords", style = MaterialTheme.typography.bodyLarge)
        Text("Videos whose title or channel contains one of these are hidden.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            text, { text = it }, singleLine = true, placeholder = { Text("Add a keyword") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
            trailingIcon = { TextButton(onClick = { add() }, enabled = text.isNotBlank()) { Text("Add") } },
            modifier = Modifier.fillMaxWidth(),
        )
        if (s.blockedKeywords.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            s.blockedKeywords.sorted().forEach { k ->
                InputChip(
                    selected = false, onClick = { e.set(K.blockedKeywords, s.blockedKeywords - k) }, label = { Text(k) },
                    trailingIcon = { Icon(Icons.Outlined.Close, "Remove $k", Modifier.size(16.dp)) },
                )
            }
        }
    }
}

@Composable
private fun BlockedChannels(e: SettingsEnv) {
    val blocked by e.c.library.blocked.collectAsState(emptyList())
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("Blocked channels", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            if (blocked.isEmpty()) "Block channels from a video's menu or the channel page." else "Their videos are hidden everywhere.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp),
        )
        blocked.forEach { b ->
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(b.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).clickable { e.actions.openChannel(b.url, b.name) }.padding(vertical = 12.dp))
                TextButton(onClick = { e.scope.launch { e.c.library.unblock(b.url) } }) { Text("Unblock") }
            }
        }
    }
}

@Composable
private fun SponsorBlockStats(s: AppSettings, e: SettingsEnv) {
    var reload by remember { mutableIntStateOf(0) }
    val stats by produceState<Result<com.litetube.app.data.services.SbUserInfo>?>(null, s.sbUserId, s.sbServer, reload) {
        value = null
        value = runCatching { e.c.sponsorBlock.userInfo(s.sbServer, s.sbUserId) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        val r = stats
        when {
            s.sbUserId.isBlank() -> Text("No ID yet.", style = MaterialTheme.typography.bodyMedium)
            r == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp))
                Text("Loading your stats…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            r.isFailure -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Couldn't load stats", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { reload++ }) { Text("Retry") }
            }
            else -> {
                val u = r.getOrThrow()
                if (u.segmentCount == 0) Text("No submissions yet for this ID. Segments you submit will count here.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Segments", u.segmentCount.toString(), Modifier.weight(1f))
                    StatTile("Skips by others", Format.compact(LocalResources.current, u.viewCount), Modifier.weight(1f))
                    StatTile("Time saved", "${(u.minutesSaved / 60).let { if (it >= 1) "%.1f h".format(it) else "${u.minutesSaved.toInt()} min" }}", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(LiteTubeTheme.extra.chip).padding(12.dp)) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------- the screen

@Composable
fun SettingsScreen(category: String?) {
    val c = LocalContainer.current
    val actions = LocalActions.current
    val s = LocalSettings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf<ExportKind?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = "Importing…"
            val msg = runCatching { importSubscriptions(c, context, uri) }.getOrElse { "Import failed: ${it.message ?: it::class.java.simpleName}" }
            busy = null
            actions.toast(msg)
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = "Restoring…"
            val msg = runCatching {
                val text = readText(context, uri)
                if (SubscriptionFormats.detect(text) != SubscriptionFormats.Format.LiteTube) error("This isn't a LiteTube backup")
                val r = FullBackup.restore(text, c.db, c.settings)
                "Restored ${r.subscriptions} new subscriptions, ${r.history} history entries and ${r.playlists} playlists"
            }.getOrElse { "Restore failed: ${it.message ?: it::class.java.simpleName}" }
            busy = null
            actions.toast(msg)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val kind = pendingExport
        pendingExport = null
        if (uri != null && kind != null) scope.launch {
            busy = "Exporting…"
            val msg = runCatching {
                val subs = c.db.subscriptions().list()
                val text = when (kind) {
                    ExportKind.NewPipe -> SubscriptionFormats.toNewPipe(subs)
                    ExportKind.Opml -> SubscriptionFormats.toOpml(subs)
                    ExportKind.Takeout -> SubscriptionFormats.toTakeoutCsv(subs)
                    ExportKind.Full -> FullBackup.export(c.db, c.settings)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }
                if (kind == ExportKind.Full) "Backup saved" else "Exported ${subs.size} subscriptions"
            }.getOrElse { "Export failed: ${it.message ?: it::class.java.simpleName}" }
            busy = null
            actions.toast(msg)
        }
    }
    val env = SettingsEnv(
        c, actions, scope, context,
        pickImport = { importLauncher.launch(arrayOf("*/*")) },
        pickRestore = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
        export = { kind -> pendingExport = kind; exportLauncher.launch(kind.fileName) },
    )

    val categories = settingsCategories(context)
    val cat = categories.firstOrNull { it.key == category }
    Column(Modifier.fillMaxSize()) {
        if (cat == null) RootSettings(s, env, categories) else {
            BackTopBar(cat.title)
            Box(Modifier.fillMaxSize()) {
                PrefList(categoryItems(cat.key, s, env), Modifier.fillMaxSize())
                busy?.let { BusyBanner(it, Modifier.align(Alignment.BottomCenter)) }
            }
        }
    }
}

@Composable
private fun BusyBanner(text: String, modifier: Modifier) {
    Row(
        modifier.padding(16.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.inverseSurface).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.inverseOnSurface)
        Spacer(Modifier.width(12.dp))
        Text(text, color = MaterialTheme.colorScheme.inverseOnSurface)
    }
}

@Composable
private fun RootSettings(s: AppSettings, env: SettingsEnv, categories: List<SettingsCategory>) {
    var query by rememberSaveable { mutableStateOf("") }
    BackTopBar(stringResource(R.string.settings_title))
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(LiteTubeTheme.extra.chip).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.settings_search), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            BasicTextField(
                query, { query = it }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) IconButton(onClick = { query = "" }, modifier = Modifier.size(24.dp)) { Icon(Icons.Outlined.Close, stringResource(R.string.settings_clear)) }
    }
    AnimatedContent(query.isBlank(), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "settingsSearch") { browsing ->
        if (browsing) LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "account") { AccountEntry(env) }
            items(categories, key = { it.key }) { cat ->
                BaseRow(cat.title, cat.summary, onClick = { env.actions.openSettings(cat.key) }, leading = {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(cat.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                    }
                })
            }
        } else {
            val words = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
            val index = remember(categories, s, env) {
                categories.map { it to categoryItems(it.key, s, env) }
            }
            val results = index.flatMap { (cat, items) ->
                var group = ""
                items.mapNotNull { item ->
                    if (item is PrefItem.Group) {
                        group = item.title
                        null
                    } else {
                        val text = "${cat.title} $group ${item.search}"
                        if (words.all { text.contains(it, ignoreCase = true) }) cat to item else null
                    }
                }
            }
            if (results.isEmpty()) StateMessage(Icons.Outlined.Tune, stringResource(R.string.settings_empty))
            else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                var last: SettingsCategory? = null
                results.forEachIndexed { i, (cat, item) ->
                    if (cat != last) {
                        last = cat
                        item(key = "h:${cat.key}") {
                            Text(cat.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp))
                        }
                    }
                    item(key = "r:$i:${item.title}") { PrefRow(item) }
                }
            }
        }
    }
}

/** The account row at the top of Settings, like ReVanced's account entry. */
@Composable
private fun AccountEntry(env: SettingsEnv) {
    val account by env.c.account.account.collectAsState(null)
    BaseRow(
        account?.name ?: stringResource(R.string.settings_sign_in),
        account?.let { listOfNotNull(it.handle, stringResource(R.string.settings_account_signed_in)).joinToString(" · ") } ?: stringResource(R.string.settings_account_signed_out),
        onClick = { env.actions.openAccount() },
        leading = {
            if (account?.avatar != null) com.litetube.app.ui.components.Avatar(account?.avatar, 40.dp)
            else Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.AccountCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
        },
    )
}

private suspend fun readText(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
}

/** Imports subscriptions from any supported file; a full backup restores just its subscriptions. */
suspend fun importSubscriptions(c: AppContainer, context: Context, uri: Uri): String {
    val text = readText(context, uri)
    val format = SubscriptionFormats.detect(text) ?: error("Unrecognised file")
    val subs = withContext(Dispatchers.Default) { SubscriptionFormats.parse(text, format) }
    if (subs.isEmpty()) return "No YouTube channels found in this ${format.label} file"
    val added = c.library.importSubscriptions(subs)
    if (added > 0) c.scope.launch { runCatching { c.feed.refresh() } }
    return "Imported $added new of ${subs.size} channels from ${format.label}"
}


private val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
private val HOLD_SPEEDS = listOf(1.5f, 2f, 2.5f, 3f, 4f)
private val CAPTION_SIZES = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** A choice between fixed numbers; a stored value between two steps selects the nearest. */
private fun floatChoice(
    title: String,
    values: List<Float>,
    current: Float,
    label: (Float) -> String,
    enabled: Boolean = true,
    set: (Float) -> Unit,
) = PrefItem.Choice(
    title, values.map(label), values.indices.minBy { kotlin.math.abs(values[it] - current) }, enabled = enabled,
) { set(values[it]) }
