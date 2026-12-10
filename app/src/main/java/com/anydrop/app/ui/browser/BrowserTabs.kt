package com.anydrop.app.ui.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

/** A tab group: its name (may be blank) and colour (ARGB). */
data class TabGroup(val id: Long, val name: String, val argb: Long)

/** A card in the grid of tabs: one tab, or a group holding its tabs. */
sealed interface TabCard {
    data class Single(val id: Long) : TabCard
    data class Group(val group: TabGroup, val ids: List<Long>) : TabCard
}

/** A tab as kept: the page it shows (null: the start page), its title, its group and its id (0: unknown). */
data class SavedTab(val url: String?, val title: String, val groupId: Long?, val id: Long = 0)

/** All tabs as kept, with their groups and the index of the tab on screen. */
data class SavedTabs(val tabs: List<SavedTab>, val groups: List<TabGroup>, val current: Int)

/** The tab list's rules, kept free of Android so they are unit-tested. */
object TabList {
    /** Group colours, as other browsers offer them, light enough for the dark theme. */
    val COLORS = listOf(
        0xFF8AB4F8, 0xFFF28B82, 0xFFFDD663, 0xFF81C995, 0xFFFF8BCB, 0xFFC58AF9, 0xFF78D9EC, 0xFFFCAD70, 0xFFDADCE0
    )

    /** A colour no group has yet (the first ones again once all are taken). */
    fun nextColor(used: List<Long>): Long = COLORS.firstOrNull { it !in used } ?: COLORS[used.size % COLORS.size]

    /**
     * The grid as shown: [tabs] (id to group id) in order, each group as one card holding its
     * tabs, where its first tab is.
     */
    fun cards(tabs: List<Pair<Long, Long?>>, groups: List<TabGroup>): List<TabCard> {
        val byId = groups.associateBy { it.id }
        val shown = mutableSetOf<Long>()
        val out = mutableListOf<TabCard>()
        for ((id, groupId) in tabs) {
            val group = groupId?.let(byId::get)
            if (group == null) out += TabCard.Single(id)
            else if (shown.add(group.id)) out += TabCard.Group(group, tabs.filter { it.second == group.id }.map { it.first })
        }
        return out
    }

    /** The tab [step] places from [current] in the grid's order (a group's tabs side by side); null past either end. */
    fun neighbour(tabs: List<Pair<Long, Long?>>, groups: List<TabGroup>, current: Long, step: Int): Long? {
        val order = cards(tabs, groups).flatMap { card ->
            when (card) {
                is TabCard.Single -> listOf(card.id)
                is TabCard.Group -> card.ids
            }
        }
        val at = order.indexOf(current)
        return if (at < 0) null else order.getOrNull(at + step)
    }

    /**
     * Whether a page slid [moved] px under the finger, let go at [speed] px/s, goes on to the tab beside, as
     * Chromium (so Brave too) decides: where it would be 1/30 s on at that speed (half the [width] more at most)
     * is past [commit] or a third of the width, on the side it was going.
     */
    fun slideGoesOn(moved: Float, speed: Float, width: Float, commit: Float): Boolean {
        val ahead = moved + (speed / 30).coerceIn(-width / 2, width / 2)
        return abs(ahead) > min(commit, width / 3) && sign(ahead) == sign(moved)
    }

    /**
     * Whether a card dragged [moved] px sideways and let go at [speed] px/s goes off the list, as in
     * Android's own swipe-to-dismiss lists: let go faster than [fast], the way it was going; slower,
     * dragged past [far].
     */
    fun swipeGoesOff(moved: Float, speed: Float, far: Float, fast: Float): Boolean =
        if (abs(speed) > fast) sign(speed) == sign(moved) else abs(moved) > far

    /**
     * The tab on screen once [closing] are closed, from [order] (id to group id): [current] if it
     * stays, else the nearest tab after it, then before it, in its group while one is left there;
     * null when none is left.
     */
    fun afterClose(order: List<Pair<Long, Long?>>, closing: Set<Long>, current: Long): Long? {
        if (current !in closing) return current
        fun nearest(ids: List<Long>): Long? {
            val at = ids.indexOf(current)
            return ids.drop(at + 1).firstOrNull { it !in closing } ?: ids.take(at.coerceAtLeast(0)).lastOrNull { it !in closing }
        }
        val group = order.firstOrNull { it.first == current }?.second
        return group?.let { g -> nearest(order.filter { it.second == g }.map { it.first }) } ?: nearest(order.map { it.first })
    }

    /**
     * Where each of [closing] goes back on Undo, in [order]'s order: its place once the ones
     * before it are out, so that putting them back last first fits each one.
     */
    fun undoPlaces(order: List<Long>, closing: Set<Long>): List<Pair<Long, Int>> =
        order.filter { it in closing }.mapIndexed { i, id -> id to order.indexOf(id) - i }

    /**
     * Where a new tab goes in [order] (id to group id): right after the tab [after] it was
     * opened from, else after the last tab of its group [groupId], else at the end.
     */
    fun insertAt(order: List<Pair<Long, Long?>>, after: Long?, groupId: Long?): Int {
        val from = after?.let { a -> order.indexOfFirst { it.first == a } } ?: -1
        if (from >= 0) return from + 1
        val last = groupId?.let { g -> order.indexOfLast { it.second == g } } ?: -1
        return if (last >= 0) last + 1 else order.size
    }

    /**
     * The tabs whose WebView goes so that at most [max] remain: [live] holds the tabs that
     * have one, least recently shown first. Never [current].
     */
    fun toRelease(live: List<Long>, current: Long, max: Int): List<Long> =
        live.filter { it != current }.take((live.size - max).coerceAtLeast(0))

    fun toJson(saved: SavedTabs): String {
        val groups = JSONArray()
        saved.groups.forEach {
            groups.put(JSONObject().put("id", it.id).put("name", it.name).put("argb", it.argb))
        }
        val tabs = JSONArray()
        saved.tabs.forEach { t ->
            tabs.put(JSONObject().put("title", t.title).apply {
                if (t.id > 0) put("id", t.id)
                t.url?.let { put("url", it) }
                t.groupId?.let { put("group", it) }
            })
        }
        return JSONObject().put("tabs", tabs).put("groups", groups).put("current", saved.current).toString()
    }

    /** What [toJson] wrote; null when there is nothing usable (no tab). Groups without tabs are dropped. */
    fun fromJson(raw: String?): SavedTabs? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val groupArr = o.optJSONArray("groups") ?: JSONArray()
            val groups = (0 until groupArr.length()).mapNotNull { i ->
                val g = groupArr.optJSONObject(i) ?: return@mapNotNull null
                if (!g.has("id")) return@mapNotNull null
                TabGroup(g.getLong("id"), g.optString("name"), g.optLong("argb", COLORS[0]))
            }
            val ids = groups.map { it.id }.toSet()
            val tabArr = o.optJSONArray("tabs") ?: JSONArray()
            val tabs = (0 until tabArr.length()).mapNotNull { i ->
                val t = tabArr.optJSONObject(i) ?: return@mapNotNull null
                val url = t.optString("url").takeIf { it.startsWith("http://") || it.startsWith("https://") }
                val group = if (t.has("group")) t.optLong("group").takeIf { it in ids } else null
                SavedTab(url, t.optString("title"), group, t.optLong("id"))
            }
            if (tabs.isEmpty()) return@runCatching null
            val used = tabs.mapNotNull { it.groupId }.toSet()
            SavedTabs(tabs, groups.filter { it.id in used }, o.optInt("current").coerceIn(0, tabs.lastIndex))
        }.getOrNull()
    }
}

/** A browser tab: its page, and the group it is in (null: none). */
@Stable
class BrowserTab(val id: Long, val page: BrowserState, groupId: Long? = null) {
    var groupId by mutableStateOf(groupId)
}

/**
 * The browser's tabs, as in Chrome or Brave: any number of pages, one on screen, in named,
 * coloured groups if wanted. Each tab is a [BrowserState] with its own WebView; only the
 * [MAX_LIVE] tabs shown last keep theirs, the others keep their page and history and load it
 * again when shown. Kept with the screen (pages with their history, see [save]) and on the
 * device (addresses and groups), so the tabs come back after the app was closed.
 */
@Stable
class BrowserTabs(private val appContext: Context) {
    val tabs = mutableStateListOf<BrowserTab>()
    val groups = mutableStateListOf<TabGroup>()
    var currentId by mutableLongStateOf(0L)
        private set

    /** The tab on screen. */
    val current: BrowserTab get() = tabs.firstOrNull { it.id == currentId } ?: tabs.first()

    // Tab and group ids, never reused.
    private var nextId = 1L

    // Tabs that have a WebView, least recently shown first.
    private val live = mutableListOf<Long>()

    private val prefs = appContext.getSharedPreferences("anydrop_browser_tabs", Context.MODE_PRIVATE)

    fun group(id: Long?): TabGroup? = id?.let { g -> groups.firstOrNull { it.id == g } }

    fun tabsIn(groupId: Long): List<BrowserTab> = tabs.filter { it.groupId == groupId }

    /**
     * Opens a tab on [url] (the start page when null), after the tab [from] it came from and
     * in [groupId] (that tab's group unless told otherwise); [show] puts it on screen. A tab
     * opened behind the one on screen loads its page when it is first shown.
     */
    fun open(url: String? = null, from: BrowserTab? = null, groupId: Long? = from?.groupId, show: Boolean = true): BrowserTab {
        val tab = BrowserTab(nextId++, BrowserState(appContext), groupId)
        url?.let(tab.page::load)
        tabs.add(TabList.insertAt(tabs.map { it.id to it.groupId }, from?.id, groupId), tab)
        if (show) select(tab)
        return tab
    }

    /**
     * Opens [url] behind [from] in a group, as Chrome's "Open in new tab in group": [from]'s
     * group, or a new one made of the two tabs.
     */
    fun openInGroup(url: String, from: BrowserTab): BrowserTab {
        val groupId = from.groupId ?: newGroup(from, "", nextColor()).id
        return open(url, from = from, groupId = groupId, show = false)
    }

    fun select(tab: BrowserTab) {
        if (tab.id != currentId) tabs.firstOrNull { it.id == currentId }?.let {
            capture(it)
            it.page.pauseMedia()
        }
        // Its WebView comes back on screen: under its picture until it has drawn there.
        if (tab.id != currentId && tab.id in live) tab.page.covered = true
        currentId = tab.id
        live.remove(tab.id)
        live.add(tab.id)
        trimLive()
    }

    private fun trimLive() = TabList.toRelease(live, currentId, MAX_LIVE).forEach { id ->
        live.remove(id)
        tabs.firstOrNull { it.id == id }?.page?.release()
    }

    /** Takes a picture of [tab]'s page for the grid of tabs, kept on the device for when the app starts afresh. */
    fun capture(tab: BrowserTab) {
        tab.page.capturePreview()
        val picture = tab.page.preview
        val file = pictureOf(tab.id)
        io.execute {
            runCatching {
                if (picture == null) file.delete()
                else file.apply { parentFile?.mkdirs() }.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 75, it) }
            }
        }
    }

    fun closeAll() = close(tabs.toList())

    fun closeGroup(group: TabGroup) = close(tabsIn(group.id))

    private fun close(closing: List<BrowserTab>) {
        forgetClosed()
        closing.forEach { it.page.destroy() }
        io.execute { closing.forEach { pictureOf(it.id).delete() } }
        takeOut(closing)
    }

    /**
     * [closing] leave the list, and their groups if left empty; the tab on screen goes to the
     * nearest. Returns the start page opened when no tab was left.
     */
    private fun takeOut(closing: List<BrowserTab>): BrowserTab? {
        val ids = closing.map { it.id }.toSet()
        val next = TabList.afterClose(tabs.map { it.id to it.groupId }, ids, currentId)
        live.removeAll(ids)
        tabs.removeAll { it.id in ids }
        groups.removeAll { g -> tabs.none { it.groupId == g.id } }
        val stays = tabs.firstOrNull { it.id == next }
        // The last tab closed leaves a new one on the start page, as other browsers do.
        if (stays == null) return open()
        if (stays.id != currentId) select(stays)
        return null
    }

    /** A tab closed with Undo on offer: where it was, its group (gone with its last tab) and whether it was on screen. */
    class ClosedTab(val tab: BrowserTab, val at: Int, val group: TabGroup?, val wasCurrent: Boolean)

    /** Tabs closed a moment ago (from the group bar or the list of tabs), oldest first: Undo brings them all back, until [UNDO_MS] pass. */
    val closed = mutableStateListOf<ClosedTab>()

    // The start page opened because the last tab closed; Undo takes it away again if still unused.
    private var blank: BrowserTab? = null
    private val forgetLater = Runnable { forgetClosed() }

    fun closeForUndo(tab: BrowserTab) = closeForUndo(listOf(tab))

    fun closeGroupForUndo(group: TabGroup) = closeForUndo(tabsIn(group.id))

    /** Closes [closing] with Undo on offer: their pages wait aside, paused, for [UNDO_MS]. */
    private fun closeForUndo(closing: List<BrowserTab>) {
        val places = TabList.undoPlaces(tabs.map { it.id }, closing.map { it.id }.toSet())
        if (places.isEmpty()) return
        places.forEach { (id, at) ->
            val tab = tabs.first { it.id == id }
            val onScreen = id == currentId
            if (onScreen) capture(tab)
            tab.page.pauseMedia()
            closed += ClosedTab(tab, at, group(tab.groupId), onScreen)
        }
        takeOut(closing)?.let { blank = it }
        main.removeCallbacks(forgetLater)
        main.postDelayed(forgetLater, UNDO_MS)
    }

    /** Brings back the tabs in [closed] where they were, newest first so each place still fits, and shows the one that was on screen. */
    fun undoClose() {
        main.removeCallbacks(forgetLater)
        val back = closed.toList()
        closed.clear()
        back.asReversed().forEach { c ->
            c.group?.let { g -> if (groups.none { it.id == g.id }) groups.add(g) }
            tabs.add(c.at.coerceAtMost(tabs.size), c.tab)
            if (c.tab.page.webView != null) live.add(0, c.tab.id)
        }
        val shown = back.firstOrNull { it.wasCurrent }?.tab
        if (shown != null) select(shown) else trimLive()
        blank?.takeIf { it in tabs && it.id != currentId && it.page.currentUrl == null }?.let { stray ->
            stray.page.destroy()
            live.remove(stray.id)
            tabs.remove(stray)
        }
        blank = null
    }

    /** The tabs in [closed] go for good. */
    fun forgetClosed() {
        main.removeCallbacks(forgetLater)
        closed.forEach { c ->
            c.tab.page.destroy()
            io.execute { pictureOf(c.tab.id).delete() }
        }
        closed.clear()
        blank = null
    }

    /** Puts [tab] in a new group and returns the group. */
    fun newGroup(tab: BrowserTab, name: String, argb: Long): TabGroup {
        val group = TabGroup(nextId++, name.trim(), argb)
        groups.add(group)
        moveToGroup(tab, group.id)
        return group
    }

    /** Moves [tab] into the group [groupId], or out of its group when null. A group left empty goes. */
    fun moveToGroup(tab: BrowserTab, groupId: Long?) {
        val old = tab.groupId
        tab.groupId = groupId
        if (old != null && old != groupId && tabs.none { it.groupId == old }) groups.removeAll { it.id == old }
    }

    /** Renames or recolours a group. */
    fun updateGroup(group: TabGroup) {
        val i = groups.indexOfFirst { it.id == group.id }
        if (i >= 0) groups[i] = group
    }

    /** The group goes; its tabs stay open, in no group. */
    fun ungroup(group: TabGroup) {
        tabsIn(group.id).forEach { it.groupId = null }
        groups.removeAll { it.id == group.id }
    }

    fun nextColor(): Long = TabList.nextColor(groups.map { it.argb })

    /** The tabs as kept on the device: addresses and titles, not the pages' histories. */
    fun snapshot(): SavedTabs = SavedTabs(
        tabs = tabs.map { SavedTab(it.page.currentUrl, it.page.pageTitle, it.groupId, it.id) },
        groups = groups.toList(),
        current = tabs.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    )

    /**
     * For when Android rebuilds the screen: every tab, and the pages' histories while they
     * fit. The tab on screen comes first; once [MAX_SAVED_TOTAL] is used up the others keep
     * only their page, as a page too big for Android's saved state would crash the app.
     */
    fun save(): Bundle {
        val out = Bundle()
        out.putString(KEY_LIST, TabList.toJson(snapshot()))
        var room = MAX_SAVED_TOTAL
        (listOf(current) + tabs.filter { it.id != currentId }).forEach { tab ->
            val full = tab.page.saveState() ?: return@forEach
            val size = BrowserState.sizeOf(full)
            val kept = if (size <= room) full.also { room -= size } else tab.page.saveState(withHistory = false) ?: return@forEach
            out.putBundle(KEY_PAGE + tabs.indexOf(tab), kept)
        }
        return out
    }

    /** Brings back what [save] kept. */
    fun restore(saved: Bundle) {
        TabList.fromJson(saved.getString(KEY_LIST))?.let { list -> rebuild(list) { i -> saved.getBundle(KEY_PAGE + i) } }
        ensureTab()
    }

    /** Brings back the tabs kept on the device, when the app starts afresh. */
    fun restoreFromDevice() {
        TabList.fromJson(prefs.getString(KEY_LIST, null))?.let { list -> rebuild(list) { null } }
        ensureTab()
    }

    fun keepOnDevice(json: String) = prefs.edit().putString(KEY_LIST, json).apply()

    private fun rebuild(list: SavedTabs, pageOf: (Int) -> Bundle?) {
        groups.addAll(list.groups)
        nextId = maxOf(list.groups.maxOfOrNull { it.id } ?: 0L, list.tabs.maxOfOrNull { it.id } ?: 0L) + 1
        val taken = mutableSetOf<Long>()
        list.tabs.forEachIndexed { i, saved ->
            val tab = BrowserTab(saved.id.takeIf { it > 0 && taken.add(it) } ?: nextId++, BrowserState(appContext), saved.groupId)
            (pageOf(i) ?: saved.url?.let { BrowserState.pageOnly(it, saved.title) })?.let(tab.page::restore)
            tabs.add(tab)
            // shortcut: every kept picture is loaded at start (about 0.5 MB each); load them as cards show if people keep hundreds of tabs.
            if (saved.url != null) io.execute {
                val picture = BitmapFactory.decodeFile(pictureOf(tab.id).path, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 })
                // The tab's state is the screen's: set on the main thread, as reading it here can fail.
                if (picture != null) main.post { if (tab.page.preview == null) tab.page.preview = picture }
            }
        }
        tabs.getOrNull(list.current)?.let(::select)
    }

    private fun ensureTab() {
        if (tabs.isEmpty()) open() else if (tabs.none { it.id == currentId }) select(tabs.first())
        // Pictures of tabs that are gone.
        val kept = tabs.map { pictureOf(it.id).name }.toSet()
        io.execute { pictureOf(0).parentFile?.listFiles()?.forEach { if (it.name !in kept) it.delete() } }
    }

    private fun pictureOf(id: Long) = File(appContext.cacheDir, "tab_pictures/$id.jpg")

    companion object {
        /** Tabs that keep their WebView; the others reload their page when shown again. */
        const val MAX_LIVE = 5

        /** How long closed tabs can be brought back. */
        const val UNDO_MS = 5_000L

        // Writes and reads the tabs' pictures in order, off the main thread.
        private val io = Executors.newSingleThreadExecutor()
        private val main = Handler(Looper.getMainLooper())

        // Well under Android's limit for everything an app saves when it goes to the background.
        private const val MAX_SAVED_TOTAL = 300_000

        private const val KEY_LIST = "tabs"
        private const val KEY_PAGE = "page"
    }
}

@Composable
fun rememberBrowserTabs(): BrowserTabs {
    val context = LocalContext.current.applicationContext
    val tabs = rememberSaveable(
        saver = Saver(save = { it.save() }, restore = { saved -> BrowserTabs(context).apply { restore(saved) } })
    ) { BrowserTabs(context).apply { restoreFromDevice() } }
    // Kept on the device a moment after each change (a page loading changes its address and title).
    LaunchedEffect(tabs) {
        snapshotFlow { TabList.toJson(tabs.snapshot()) }.collectLatest { json ->
            delay(1000)
            tabs.keepOnDevice(json)
        }
    }
    // The screen is gone (closed, or rebuilt after being saved above): its pages go with it.
    DisposableEffect(tabs) {
        onDispose {
            tabs.keepOnDevice(TabList.toJson(tabs.snapshot()))
            tabs.forgetClosed()
            tabs.tabs.forEach { it.page.destroy() }
        }
    }
    return tabs
}
