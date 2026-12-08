package com.anydrop.app.data.repository

import android.content.Context
import android.os.SystemClock
import com.anydrop.app.data.model.MediaItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A library item as favorites and collections remember it: the gallery id, plus the file
 * name so the entry survives the id changing (an AnyDrop download is known by its file
 * name until the gallery indexes it, then by the gallery's id).
 */
data class MediaRef(val id: String, val name: String) {
    companion object {
        fun of(item: MediaItem) = MediaRef(item.id, nameOf(item))
        fun nameOf(item: MediaItem): String = File(item.title).nameWithoutExtension
    }
}

/** A user-made album ("Family", "Trip"...). Files are not copied: it only lists them. */
data class MediaCollection(val id: String, val name: String, val items: List<MediaRef>)

/** Which part of the library is on screen. */
sealed interface LibraryScope {
    data object All : LibraryScope
    /** Only what AnyDrop downloaded. */
    data object AnyDrop : LibraryScope
    data object Favorites : LibraryScope
    data class Collection(val id: String) : LibraryScope
}

/** Fast "is this item in there" checks for a set of [MediaRef]s. */
class MediaRefIndex(refs: Collection<MediaRef>) {
    private val ids = refs.mapTo(HashSet()) { it.id }
    private val names = refs.mapNotNullTo(HashSet()) { it.name.takeIf(String::isNotBlank) }
    val isEmpty: Boolean get() = ids.isEmpty()
    operator fun contains(item: MediaItem): Boolean =
        item.id in ids || MediaRef.nameOf(item).let { it.isNotBlank() && it in names }
}

/**
 * Favorites just removed in the Library, which "Undo" brings back until [until] (a time on
 * the phone's uptime clock). Removing more before then adds them: one Undo covers them all.
 */
data class RemovedFavorites(val refs: List<MediaRef>, val until: Long) {
    /** [favorites] with these back; one favorited again meanwhile isn't doubled. */
    fun restoredInto(favorites: List<MediaRef>): List<MediaRef> = (favorites + refs).distinct()

    companion object {
        const val UNDO_MS = 5_000L

        /** [removed] at [now], with what [earlier] still offered. */
        fun after(earlier: RemovedFavorites?, removed: List<MediaRef>, now: Long) =
            RemovedFavorites((earlier?.takeIf { it.until > now }?.refs.orEmpty() + removed).distinct(), now + UNDO_MS)
    }
}

/**
 * Favorites and collections, kept in SharedPreferences as JSON. Library items are
 * matched by [MediaRef]; deleting an item through AnyDrop also removes it from here.
 */
@Singleton
class CollectionsRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("anydrop_collections", Context.MODE_PRIVATE)

    private val _favorites = MutableStateFlow(loadRefs(prefs.getString(KEY_FAVORITES, null)))
    val favorites: StateFlow<List<MediaRef>> = _favorites.asStateFlow()

    private val _collections = MutableStateFlow(loadCollections(prefs.getString(KEY_COLLECTIONS, null)))
    val collections: StateFlow<List<MediaCollection>> = _collections.asStateFlow()

    private val _playlists = MutableStateFlow(loadCollections(prefs.getString(KEY_PLAYLISTS, null)))
    /**
     * The Audio tab's playlists, songs in the order added. Songs are kept by id only: a song's
     * title is no file name, and a video saved as sound shares its video's name.
     */
    val playlists: StateFlow<List<MediaCollection>> = _playlists.asStateFlow()

    fun isFavorite(item: MediaItem): Boolean = item in MediaRefIndex(_favorites.value)

    private val _removedFavorites = MutableStateFlow<RemovedFavorites?>(null)
    /** What the "Undo" pill offers to bring back (null: nothing to undo). */
    val removedFavorites: StateFlow<RemovedFavorites?> = _removedFavorites.asStateFlow()

    /**
     * Adds [items] to the favorites, or removes them when they all already are.
     * [undoable]: a removal can be taken back for a few seconds ([undoRemovedFavorites]).
     */
    fun toggleFavorite(items: List<MediaItem>, undoable: Boolean = false) {
        if (items.isEmpty()) return
        val index = MediaRefIndex(_favorites.value)
        if (items.all { it in index }) {
            val (removed, kept) = _favorites.value.partition { ref -> items.any { ref.matches(it) } }
            saveFavorites(kept)
            if (undoable) {
                _removedFavorites.value = RemovedFavorites.after(_removedFavorites.value, removed, SystemClock.elapsedRealtime())
            }
        } else {
            saveFavorites(_favorites.value + items.filterNot { it in index }.map(MediaRef::of))
        }
    }

    fun undoRemovedFavorites() {
        val removed = _removedFavorites.value ?: return
        _removedFavorites.value = null
        saveFavorites(removed.restoredInto(_favorites.value))
    }

    /** [shown]'s time is up; a removal made since keeps its own. */
    fun dismissRemovedFavorites(shown: RemovedFavorites) {
        _removedFavorites.compareAndSet(shown, null)
    }

    fun createCollection(name: String, items: List<MediaItem> = emptyList()): MediaCollection {
        val collection = MediaCollection(UUID.randomUUID().toString(), name.trim(), items.map(MediaRef::of).distinct())
        saveCollections(_collections.value + collection)
        return collection
    }

    fun renameCollection(id: String, name: String) =
        saveCollections(_collections.value.map { if (it.id == id) it.copy(name = name.trim()) else it })

    fun deleteCollection(id: String) = saveCollections(_collections.value.filterNot { it.id == id })

    /** Adds [items] to the collection; ones already in it are left alone. Returns how many were new. */
    fun addToCollection(id: String, items: List<MediaItem>): Int {
        var added = 0
        saveCollections(_collections.value.map { collection ->
            if (collection.id != id) return@map collection
            val index = MediaRefIndex(collection.items)
            val fresh = items.filterNot { it in index }.map(MediaRef::of)
            added = fresh.size
            collection.copy(items = collection.items + fresh)
        })
        return added
    }

    /**
     * Adds a file AnyDrop just downloaded, by its name without the extension ("Clip [720p]"):
     * the gallery lists it under that name with an id of its own.
     */
    fun addFile(id: String, name: String) {
        if (name.isBlank()) return
        val ref = MediaRef(name, name)
        saveCollections(_collections.value.map { if (it.id == id && ref !in it.items) it.copy(items = it.items + ref) else it })
    }

    fun removeFromCollection(id: String, items: List<MediaItem>) =
        saveCollections(_collections.value.map { collection ->
            if (collection.id != id) collection
            else collection.copy(items = collection.items.filterNot { ref -> items.any { ref.matches(it) } })
        })

    fun createPlaylist(name: String, songs: List<MediaItem> = emptyList()): MediaCollection {
        val playlist = MediaCollection(UUID.randomUUID().toString(), name.trim(), songs.map { MediaRef(it.id, "") }.distinct())
        savePlaylists(_playlists.value + playlist)
        return playlist
    }

    fun renamePlaylist(id: String, name: String) =
        savePlaylists(_playlists.value.map { if (it.id == id) it.copy(name = name.trim()) else it })

    fun deletePlaylist(id: String) = savePlaylists(_playlists.value.filterNot { it.id == id })

    /** Adds [songs] to the end of the playlist; ones already in it stay where they are. Returns how many were new. */
    fun addToPlaylist(id: String, songs: List<MediaItem>): Int {
        val playlist = _playlists.value.firstOrNull { it.id == id } ?: return 0
        val fresh = songs.map { MediaRef(it.id, "") }.distinct().filterNot { it in playlist.items }
        savePlaylists(_playlists.value.map { if (it.id == id) it.copy(items = it.items + fresh) else it })
        return fresh.size
    }

    fun removeFromPlaylist(id: String, songs: List<MediaItem>) {
        val ids = songs.mapTo(HashSet()) { it.id }
        savePlaylists(_playlists.value.map { if (it.id == id) it.copy(items = it.items.filterNot { ref -> ref.id in ids }) else it })
    }

    /** Songs deleted from the device leave every playlist. */
    fun forgetSongs(ids: Collection<String>) {
        if (ids.isEmpty() || _playlists.value.none { p -> p.items.any { it.id in ids } }) return
        savePlaylists(_playlists.value.map { p -> p.copy(items = p.items.filterNot { it.id in ids }) })
    }

    /** A renamed song that got a new id stays in its playlists. */
    fun renameSong(oldId: String, newId: String) {
        if (oldId == newId || _playlists.value.none { p -> p.items.any { it.id == oldId } }) return
        savePlaylists(_playlists.value.map { p -> p.copy(items = p.items.map { if (it.id == oldId) MediaRef(newId, "") else it }.distinct()) })
    }

    /** Deleted from the device: drop them from favorites and every collection. */
    fun forget(items: List<MediaItem>) {
        if (items.isEmpty()) return
        fun List<MediaRef>.without() = filterNot { ref -> items.any { ref.matches(it) } }
        saveFavorites(_favorites.value.without())
        saveCollections(_collections.value.map { it.copy(items = it.items.without()) })
        // Deleted for good: "Undo" must not bring its favorite back.
        _removedFavorites.value = _removedFavorites.value?.let { it.copy(refs = it.refs.without()) }?.takeIf { it.refs.isNotEmpty() }
    }

    /** The part of [items] the [scope] shows, in the order given. */
    /** [old] was renamed to [new]: favorites and collections keep holding it. */
    fun rename(old: MediaItem, new: MediaItem) {
        val ref = MediaRef.of(new)
        fun List<MediaRef>.renamed() = map { if (it.matches(old)) ref else it }.distinct()
        if (_favorites.value.any { it.matches(old) }) saveFavorites(_favorites.value.renamed())
        if (_collections.value.any { c -> c.items.any { it.matches(old) } }) {
            saveCollections(_collections.value.map { it.copy(items = it.items.renamed()) })
        }
    }

    fun filter(items: List<MediaItem>, scope: LibraryScope): List<MediaItem> = when (scope) {
        LibraryScope.All -> items
        LibraryScope.AnyDrop -> items.filter { it.fromAnyDrop }
        LibraryScope.Favorites -> MediaRefIndex(_favorites.value).let { index -> items.filter { it in index } }
        is LibraryScope.Collection -> {
            val collection = _collections.value.firstOrNull { it.id == scope.id }
            if (collection == null) items else MediaRefIndex(collection.items).let { index -> items.filter { it in index } }
        }
    }

    private fun MediaRef.matches(item: MediaItem) =
        id == item.id || (name.isNotBlank() && name == MediaRef.nameOf(item))

    private fun saveFavorites(list: List<MediaRef>) {
        prefs.edit().putString(KEY_FAVORITES, refsToJson(list).toString()).apply()
        _favorites.value = list
    }

    private fun saveCollections(list: List<MediaCollection>) {
        prefs.edit().putString(KEY_COLLECTIONS, collectionsToJson(list)).apply()
        _collections.value = list
    }

    private fun savePlaylists(list: List<MediaCollection>) {
        prefs.edit().putString(KEY_PLAYLISTS, collectionsToJson(list)).apply()
        _playlists.value = list
    }

    companion object {
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_COLLECTIONS = "collections"
        private const val KEY_PLAYLISTS = "playlists"

        private fun collectionsToJson(list: List<MediaCollection>) = JSONArray().apply {
            list.forEach { c -> put(JSONObject().put("id", c.id).put("name", c.name).put("items", refsToJson(c.items))) }
        }.toString()

        private fun refsToJson(refs: List<MediaRef>) = JSONArray().apply {
            refs.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
        }

        private fun refsFrom(arr: JSONArray?): List<MediaRef> = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
            val o = arr!!.optJSONObject(i) ?: return@mapNotNull null
            MediaRef(o.optString("id"), o.optString("name"))
        }

        fun loadRefs(json: String?): List<MediaRef> =
            json?.let { runCatching { refsFrom(JSONArray(it)) }.getOrNull() }.orEmpty()

        fun loadCollections(json: String?): List<MediaCollection> =
            json?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        MediaCollection(o.getString("id"), o.getString("name"), refsFrom(o.optJSONArray("items")))
                    }
                }.getOrNull()
            }.orEmpty()
    }
}
