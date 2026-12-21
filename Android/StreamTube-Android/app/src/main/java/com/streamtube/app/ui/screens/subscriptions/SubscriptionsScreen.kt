package com.streamtube.app.ui.screens.subscriptions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.streamtube.app.AppContainer
import com.streamtube.app.data.ContentFilter
import com.streamtube.app.data.db.Subscription
import com.streamtube.app.data.model.VideoItem
import com.streamtube.app.ui.LocalActions
import com.streamtube.app.ui.LocalContainer
import com.streamtube.app.ui.LocalSettings
import com.streamtube.app.ui.components.Avatar
import com.streamtube.app.ui.components.ChipRow
import com.streamtube.app.ui.components.HideOnScrollScaffold
import com.streamtube.app.ui.components.MainTopBar
import com.streamtube.app.ui.components.StateMessage
import com.streamtube.app.ui.components.VideoCard
import com.streamtube.app.ui.components.VideoCardSkeleton
import com.streamtube.app.ui.screens.home.ShortsShelf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RefreshState(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val failed: Int = 0)

class SubscriptionsViewModel(private val c: AppContainer) : ViewModel() {
    val subscriptions = c.library.subscriptions.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val feed = c.feed.feed.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val progress = c.library.progress.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val filter = combine(c.settings.settings, c.library.blocked, c.library.history, c.library.progress) { s, blocked, history, prog ->
        ContentFilter(s, blocked.map { it.url }.toSet(), history.map { it.videoId }.toSet(), prog)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val grid = androidx.compose.foundation.lazy.grid.LazyGridState()

    private val _refresh = MutableStateFlow(RefreshState())
    val refresh: StateFlow<RefreshState> = _refresh.asStateFlow()
    private var refreshedOnce = false

    fun refreshIfStale(subs: List<Subscription>) {
        if (refreshedOnce || subs.isEmpty()) return
        refreshedOnce = true
        val s = c.settings.current
        val intervalMin = s.subscriptionCheckIntervalMinutes
        // Flow's subs_refresh_on_startup / subs_refresh_when_opened.
        if (s.subsRefreshOnStartup || s.subsRefreshWhenOpened) { refresh(); return }
        if (System.currentTimeMillis() - c.feed.lastRefresh > (if (intervalMin > 0) intervalMin else 30) * 60_000L) refresh()
    }

    fun refresh() {
        if (_refresh.value.running) return
        refreshedOnce = true
        _refresh.value = RefreshState(running = true)
        viewModelScope.launch {
            val failed = c.feed.refresh { done, total -> _refresh.value = RefreshState(true, done, total) }
            _refresh.value = RefreshState(false, failed = failed)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SubscriptionsScreen() {
    val c = LocalContainer.current
    val actions = LocalActions.current
    val settings = LocalSettings.current
    val vm: SubscriptionsViewModel = viewModel { SubscriptionsViewModel(c) }
    val subs by vm.subscriptions.collectAsState()
    val feed by vm.feed.collectAsState()
    val refresh by vm.refresh.collectAsState()
    val progress by vm.progress.collectAsState()
    val filter by vm.filter.collectAsState()
    var chip by rememberSaveable { mutableIntStateOf(0) }
    // Flow's subs groups: selected group name ("" = all, "Ungrouped" = no group).
    var groupChip by rememberSaveable { mutableStateOf("") }
    // Flow's subs_posts_chip: a Posts chip (community posts aren't in the feed yet).
    val chips = if (settings.subsPostsChip) listOf("All", "Today", "Videos", "Shorts", "Live", "Posts") else listOf("All", "Today", "Videos", "Shorts", "Live")

    LaunchedEffect(subs) { subs?.let { vm.refreshIfStale(it) } }
    com.streamtube.app.ui.OnTabReselect(com.streamtube.app.ui.SubscriptionsRoute) {
        val g = vm.grid
        if (g.firstVisibleItemIndex == 0 && g.firstVisibleItemScrollOffset == 0) vm.refresh()
        else if (g.firstVisibleItemIndex > 12) g.scrollToItem(0) else g.animateScrollToItem(0)
    }
    // A new chip starts from the top.
    LaunchedEffect(chip) { if (vm.grid.firstVisibleItemIndex > 0) vm.grid.scrollToItem(0) }
    LaunchedEffect(refresh.failed, refresh.running) {
        if (!refresh.running && refresh.failed > 0) actions.toast("${refresh.failed} channel${if (refresh.failed == 1) "" else "s"} couldn't be refreshed")
    }

    HideOnScrollScaffold(header = {
        Column {
            MainTopBar()
            val list = subs.orEmpty().filter { !settings.hideUnplayableSubscriptions || it.channelUrl !in settings.unplayableChannels }
            if (list.isNotEmpty()) {
                if (settings.subsGroupsEnabled) {
                    val groupNames = settings.channelGroupNames
                    val allChips = listOf("") + groupNames + if (settings.subsUngroupedEnabled) listOf("Ungrouped") else emptyList()
                    if (allChips.size > 1) {
                        ChipRow(allChips.map { if (it.isEmpty()) "All" else it }, allChips.indexOf(groupChip).coerceAtLeast(0), { idx -> groupChip = allChips.getOrElse(idx) { "" } }, Modifier.padding(bottom = 4.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LazyRow(Modifier.weight(1f), contentPadding = PaddingValues(start = 8.dp, end = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        items(list, key = { it.channelUrl }) { s -> ChannelBubble(s) { actions.openChannel(s.channelUrl, s.name) } }
                    }
                    TextButton(onClick = { actions.openSubscriptionsManager() }) { Text("All") }
                }
                if (settings.subsShowCheckedVideoCount) {
                    Text("${feed.orEmpty().size} videos", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                }
                ChipRow(chips, chip, { idx ->
                    if (chips.getOrNull(idx) == "Posts") actions.toast("Community posts aren't in this feed yet")
                    else chip = idx
                }, Modifier.padding(bottom = 8.dp))
            }
            AnimatedVisibility(refresh.running, enter = expandVertically(), exit = shrinkVertically()) {
                val f = if (refresh.total > 0) refresh.done.toFloat() / refresh.total else 0f
                LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().height(2.dp))
            }
        }
    }) { padding ->
        val list = subs
        when {
            list == null -> Unit
            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                StateMessage(
                    Icons.Outlined.Subscriptions, "No subscriptions yet",
                    "Subscribe to channels to see their latest videos here, or import your subscriptions from YouTube, NewPipe or FreeTube.",
                    actionLabel = "Import subscriptions", onAction = { actions.openSettings("backup") },
                )
            }
            else -> {
                val all = feed.orEmpty()
                val visible = remember(all, filter, chip, groupChip, settings.channelGroups, settings.subsGroupsEnabled) {
                    val dayAgo = System.currentTimeMillis() - 86_400_000L
                    val filtered0 = filter?.apply(all, allowShorts = true)?.filterIsInstance<VideoItem>() ?: all
                    // Flow's subs groups: keep only the selected group's channels.
                    val grouped = if (settings.subsGroupsEnabled && groupChip.isNotEmpty()) {
                        val keep = if (groupChip == "Ungrouped") { url: String -> settings.channelGroupOf(url) == null }
                            else { url: String -> settings.channelGroupOf(url) == groupChip }
                        filtered0.filter { keep(it.channelUrl) }
                    } else filtered0
                    // Flow's subscription_show_*: feed-type filters for the All view.
                    val base = grouped.filter { v ->
                        (v.isShort && settings.subscriptionShowShorts) ||
                        (v.isLive && settings.subscriptionShowLive) ||
                        (v.isUpcoming && settings.subscriptionShowUpcoming) ||
                        (!v.isShort && !v.isLive && !v.isUpcoming && settings.subscriptionShowVideos)
                    }
                    val chipped = when (chip) {
                        1 -> base.filter { (it.uploadedAt ?: 0) >= dayAgo }
                        2 -> base.filter { !it.isShort && !it.isLive }
                        3 -> base.filter { it.isShort }
                        4 -> base.filter { it.isLive || it.isUpcoming }
                        else -> base
                    }
                    // Flow's subs_sort_mode / subs_pinned_channels.
                    val sorted = when (settings.subsSortMode) {
                        "name" -> chipped.sortedBy { it.channelName.lowercase() }
                        "unread" -> chipped.sortedWith(compareByDescending<VideoItem> { it.uploadedAt ?: 0L })
                        else -> chipped
                    }
                    if (settings.subsPinnedChannels.isNotEmpty()) {
                        sorted.sortedBy { v ->
                            settings.subsPinnedChannels.indexOfFirst { it == v.channelUrl || it == v.channelName }.let { if (it < 0) Int.MAX_VALUE else it }
                        }
                    } else sorted
                }
                val gridState = vm.grid
                // Flow's subs_full_width_view: single full-width column.
                val columns = if (settings.subsFullWidthView) GridCells.Fixed(1) else if (settings.gridColumns > 0) GridCells.Fixed(settings.gridColumns) else GridCells.Adaptive(340.dp)
                com.streamtube.app.ui.components.RefreshBox(refresh.running && all.isNotEmpty(), { vm.refresh() }, padding.calculateTopPadding(), Modifier.fillMaxSize()) {
                    when {
                        feed == null || (all.isEmpty() && refresh.running) -> LazyVerticalGrid(columns, contentPadding = padding, userScrollEnabled = false) {
                            items(4) { VideoCardSkeleton() }
                        }
                        visible.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                            StateMessage(Icons.Outlined.Subscriptions, "Nothing new", "Pull down to check for new videos.")
                        }
                        else -> {
                            val shorts = if (chip == 0 && !settings.hideShorts) visible.filter { it.isShort }.take(12) else emptyList()
                            val regular = if (chip == 3) visible else visible.filter { !it.isShort }
                            LazyVerticalGrid(columns, state = gridState, contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 16.dp), modifier = Modifier.fillMaxSize()) {
                                val head = if (shorts.isNotEmpty()) regular.take(3) else regular
                                items(head, key = { it.id }) { VideoCard(it, Modifier.animateItem(), progress = progress[it.id] ?: 0f) }
                                if (shorts.isNotEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "shelf") { ShortsShelf(shorts) }
                                    items(regular.drop(3), key = { it.id }) { VideoCard(it, Modifier.animateItem(), progress = progress[it.id] ?: 0f) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelBubble(s: Subscription, onClick: () -> Unit) {
    val settings = com.streamtube.app.ui.LocalSettings.current
    Column(
        Modifier.width(68.dp).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Avatar(s.avatar, 52.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            s.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp),
        )
        // Flow's show_channel_group_badges.
        if (settings.showChannelGroupBadges) {
            settings.channelGroupOf(s.channelUrl)?.let { g ->
                Text(g, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}
