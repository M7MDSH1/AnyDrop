package com.anydrop.app.ui.audio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.data.repository.CollectionsRepository
import com.anydrop.app.data.repository.DeletionResult
import com.anydrop.app.data.repository.LibraryRepository
import com.anydrop.app.data.repository.MediaCollection
import com.anydrop.app.data.repository.PlaybackProgressRepository
import com.anydrop.app.data.repository.RenameResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AudioViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val collectionsRepository: CollectionsRepository,
    private val progressRepository: PlaybackProgressRepository
) : ViewModel() {

    private val _audioItems = MutableStateFlow<List<MediaItem>>(emptyList())
    val audioItems: StateFlow<List<MediaItem>> = _audioItems.asStateFlow()

    // Kept here, not in the screen, so coming back from the player finds the same search and group.
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _sort = MutableStateFlow(AudioSort.DATE)
    val sort: StateFlow<AudioSort> = _sort.asStateFlow()

    private val _view = MutableStateFlow(AudioView.SONGS)
    val view: StateFlow<AudioView> = _view.asStateFlow()

    private val _open = MutableStateFlow<OpenGroup?>(null)

    val playlists: StateFlow<List<MediaCollection>> = collectionsRepository.playlists

    /** What the tab shows: the songs found, the view's rows and the open artist, album or playlist. */
    val shelf: StateFlow<Shelf> =
        combine(_audioItems, _query, _sort, _view, combine(playlists, _open, ::Pair)) { items, query, sort, view, (lists, open) ->
            AudioShelf.shelf(items, query, sort, view, lists, open)
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, Shelf(emptyList(), emptyList(), null))

    /** How many of each playlist's songs are on the phone, for "Add to playlist". */
    val playlistCounts: StateFlow<Map<String, Int>> =
        combine(_audioItems, playlists) { items, lists ->
            val ids = items.mapTo(HashSet()) { it.id }
            lists.associate { playlist -> playlist.id to playlist.items.count { it.id in ids } }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    init {
        viewModelScope.launch {
            libraryRepository.audioItems.collect { items ->
                _audioItems.value = items
            }
        }
        // Show the cached audio list instantly, then refresh in the background.
        viewModelScope.launch {
            libraryRepository.loadCachedIndex()
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            libraryRepository.refreshLibrary()
        }
    }

    fun setQuery(query: String) {
        _query.value = query
    }

    fun setSort(sort: AudioSort) {
        _sort.value = sort
    }

    fun setView(view: AudioView) {
        _view.value = view
        _open.value = null
    }

    fun open(group: SongGroup) {
        _open.value = OpenGroup(group.key, group.name)
    }

    fun close() {
        _open.value = null
    }

    /** The list a song is played from becomes what plays after it. */
    fun playFrom(queue: List<MediaItem>) = libraryRepository.setAudioQueue(queue.map { it.id })

    fun createPlaylist(name: String, songs: List<MediaItem>): MediaCollection = collectionsRepository.createPlaylist(name, songs)

    fun renamePlaylist(id: String, name: String) = collectionsRepository.renamePlaylist(id, name)

    fun deletePlaylist(id: String) {
        collectionsRepository.deletePlaylist(id)
        if (_open.value?.key == id) _open.value = null
    }

    fun addToPlaylist(id: String, songs: List<MediaItem>): Int = collectionsRepository.addToPlaylist(id, songs)

    fun removeFromPlaylist(id: String, songs: List<MediaItem>) = collectionsRepository.removeFromPlaylist(id, songs)

    /**
     * Renames [item] (see [LibraryRepository.renameItem]); favorites, collections, playlists and
     * the saved playback position follow it. [onResult] runs on the main thread.
     */
    fun rename(item: MediaItem, name: String, onResult: (RenameResult) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { libraryRepository.renameItem(item, name) }
            if (result is RenameResult.Done) {
                collectionsRepository.rename(item, result.item)
                if (result.item.id != item.id) {
                    collectionsRepository.renameSong(item.id, result.item.id)
                    progressRepository.getPosition(item.id)?.let { position ->
                        progressRepository.savePosition(result.item.id, position)
                        progressRepository.clearPosition(item.id)
                    }
                }
                libraryRepository.refreshLibrary()
            }
            onResult(result)
        }
    }

    fun deleteItem(item: MediaItem): DeletionResult = deleteItems(listOf(item))

    fun deleteItems(items: List<MediaItem>): DeletionResult {
        val result = libraryRepository.deleteItems(items)
        // Songs that still need the system's consent may stay; only the deleted ones leave playlists.
        collectionsRepository.forgetSongs(items.filter { it.localUri == null || it.localUri !in result.consentUris }.map { it.id })
        refresh()
        return result
    }
}
