package com.streamtube.app

import android.content.Context
import com.streamtube.app.data.FeedRepository
import com.streamtube.app.data.LibraryRepository
import com.streamtube.app.data.YouTubeRepository
import com.streamtube.app.data.db.AppDatabase
import com.streamtube.app.data.net.NetworkOptions
import com.streamtube.app.data.prefs.K
import com.streamtube.app.data.prefs.SettingsRepository
import com.streamtube.app.data.services.DeArrow
import com.streamtube.app.data.services.ReturnYouTubeDislike
import com.streamtube.app.data.services.SponsorBlock
import com.streamtube.app.download.DownloadRepository
import com.streamtube.app.player.PlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Hand-wired dependencies shared by the whole app. */
class AppContainer(val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsRepository(context, scope)
    val db = AppDatabase.build(context)
    val account = com.streamtube.app.data.account.AccountRepository(secureStore(context))
    val youtube = YouTubeRepository(account)
    val library = LibraryRepository(db, settings)
    val feed = FeedRepository(db, youtube, settings)
    init {
        // Flow's channel_auto_download_enabled: queue new uploads seen during a refresh.
        feed.onNewUploads = { fresh ->
            if (settings.current.channelAutoDownloadEnabled) {
                scope.launch { fresh.forEach { runCatching { downloads.enqueue(it, false, settings.current.dlQuality) } } }
            }
        }
    }
    val sponsorBlock = SponsorBlock()
    val dislikes = ReturnYouTubeDislike()
    val deArrow = DeArrow()
    val watchReporter = com.streamtube.app.data.account.WatchReporter(account, settings, scope)
    val player by lazy { PlayerManager(context, scope, youtube, library, settings, sponsorBlock, watchReporter, account) }

    /** Flow's shorts_pip_enabled: a Short is on screen and eligible for PiP. */
    @Volatile var shortsPipActive: Boolean = false
    val downloads = DownloadRepository(context, db, settings)

    init {
        // Flow's auto_download_playlist_additions (see LibraryRepository.onPlaylistAddition):
        // download the new video when someone already in the playlist is downloaded.
        library.onPlaylistAddition = { pid, v ->
            val memberIds = library.playlistVideos(pid).first().map { it.videoId }.toSet()
            val downloadedIds = downloads.downloads.first().map { it.videoId }.toSet()
            if (v.id !in downloadedIds && memberIds.any { it in downloadedIds }) {
                downloads.enqueue(v, false, settings.current.dlQuality)
            }
        }
    }
    val engagement = com.streamtube.app.data.Engagement(this)
    val accountSync = com.streamtube.app.data.account.AccountSync(account, library)
    val updater = com.streamtube.app.data.update.AppUpdater(context, scope, settings)

    init {
        scope.launch {
            // Flow's auto_backup_frequency: write a full backup when one is due
            // (the newest file in files/backups/ is the last-run record).
            val freq = settings.current.autoBackupFrequency
            if (freq == "daily" || freq == "weekly") {
                val dir = java.io.File(context.filesDir, "backups")
                val newest = dir.listFiles()?.maxByOrNull { it.lastModified() }
                val dueMs = if (freq == "daily") 86_400_000L else 7 * 86_400_000L
                if (newest == null || System.currentTimeMillis() - newest.lastModified() > dueMs) {
                    runCatching {
                        dir.mkdirs()
                        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
                        val text = com.streamtube.app.data.backup.FullBackup.export(db, settings)
                        java.io.File(dir, "litetube-backup-$stamp.json").writeText(text)
                        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }
                    }
                }
            }
        }
        scope.launch {
            settings.settings.collect { s ->
                NetworkOptions.ipv4Only = s.ipv4Only
                NetworkOptions.proxyType = s.proxyType
                NetworkOptions.proxyHost = s.proxyHost
                NetworkOptions.proxyPort = s.proxyPort
                NetworkOptions.proxyUsername = s.proxyUsername
                NetworkOptions.proxyPassword = s.proxyPassword
                player.applyCallAndHeadphoneSettings()
            }
        }
        scope.launch {
            settings.settings.map { it.contentLanguage to it.region }.distinctUntilChanged().collect { (lang, region) ->
                youtube.setLocale(lang, region)
                com.streamtube.app.data.innertube.InnerTube.language = lang.ifBlank { java.util.Locale.getDefault().language }
                com.streamtube.app.data.innertube.InnerTube.region = region.ifBlank { java.util.Locale.getDefault().country.ifBlank { "US" } }
            }
        }
        scope.launch {
            settings.settings.map { listOf(it.preferredCodec, it.forceOriginalAudio, it.captionsByDefault, it.captionLanguage) }
                .distinctUntilChanged().collect { player.applyTrackPreferences() }
        }
        // Signing in (either way) brings the account's subscriptions and history in; so does each start.
        scope.launch {
            var wasSignedIn: Boolean? = null
            account.account.map { it != null }.distinctUntilChanged().collect { signedIn ->
                if (signedIn && wasSignedIn != null && wasSignedIn == false) accountSync.sync()
                else if (signedIn && wasSignedIn == null) accountSync.syncIfStale()
                wasSignedIn = signedIn
            }
        }
        scope.launch {
            if (settings.current.sbUserId.isBlank()) settings.set(K.sbUserId, SponsorBlock.newUserId())
        }
    }
}

/** The Keystore-backed store, or memory where there is no Keystore (unit tests). */
private fun secureStore(context: Context): com.streamtube.app.data.account.SecureStore =
    runCatching { java.security.KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }; com.streamtube.app.data.account.KeystoreSecureStore(context) }
        .getOrElse { com.streamtube.app.data.account.MemorySecureStore() }
