package com.anydrop.app.ui.audio

import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.data.repository.MediaCollection
import com.anydrop.app.util.SearchText

/** How the Audio tab orders songs. */
enum class AudioSort { DATE, NAME, ARTIST, LENGTH }

/** The Audio tab's views. */
enum class AudioView { SONGS, ARTISTS, ALBUMS, PLAYLISTS }

/**
 * A row of the Artists, Albums or Playlists view and the songs it opens to, in the order they
 * play. [key]: the artist or album as compared (case and accents ignored), or the playlist id.
 * [name] is blank for songs without an artist or album.
 */
data class SongGroup(val key: String, val name: String, val songs: List<MediaItem>)

/** An artist, album or playlist the user opened: kept by key, named in case the search hides it. */
data class OpenGroup(val key: String, val name: String)

/** What the Audio tab shows: the songs the search finds, the rows of [AudioView] and the open group. */
data class Shelf(val songs: List<MediaItem>, val groups: List<SongGroup>, val opened: SongGroup?)

object AudioShelf {

    private val byTitle = compareBy<MediaItem, String>(String.CASE_INSENSITIVE_ORDER) { it.title }

    fun shelf(
        all: List<MediaItem>,
        query: String,
        sort: AudioSort,
        view: AudioView,
        playlists: List<MediaCollection>,
        open: OpenGroup?
    ): Shelf {
        val terms = SearchText.terms(query)
        val songs = sorted(if (terms.isEmpty()) all else all.filter { SearchText.matches(it, terms) }, sort)
        val groups = when (view) {
            AudioView.SONGS -> emptyList()
            AudioView.ARTISTS -> grouped(songs) { it.creator }
            AudioView.ALBUMS -> grouped(songs) { it.album }
            AudioView.PLAYLISTS -> playlistRows(all, songs, playlists, terms)
        }
        val opened = open?.let { o ->
            groups.firstOrNull { it.key == o.key }
                ?: SongGroup(o.key, playlists.firstOrNull { it.id == o.key }?.name ?: o.name, emptyList())
        }
        return Shelf(songs, groups, opened)
    }

    /** The key [SongGroup] uses for an artist or album name. */
    fun keyOf(name: String): String = SearchText.normalize(name.trim())

    private fun sorted(songs: List<MediaItem>, sort: AudioSort): List<MediaItem> = when (sort) {
        AudioSort.DATE -> songs.sortedByDescending { it.downloadedAt }
        AudioSort.NAME -> songs.sortedWith(byTitle)
        // Songs without an artist go last.
        AudioSort.ARTIST -> songs.sortedWith(
            compareBy<MediaItem> { it.creator.isBlank() }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.creator.trim() }
                .then(byTitle)
        )
        AudioSort.LENGTH -> songs.sortedByDescending { it.durationMs }
    }

    /** Names A to Z, the unknown one last; each group keeps the songs' order. */
    private fun grouped(songs: List<MediaItem>, nameOf: (MediaItem) -> String): List<SongGroup> =
        songs.groupBy { keyOf(nameOf(it)) }
            .map { (key, list) -> SongGroup(key, nameOf(list.first()).trim(), list) }
            .sortedWith(compareBy<SongGroup> { it.key.isEmpty() }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /**
     * Playlists in the order made, each with its songs in the playlist's order. A search keeps
     * the playlists it names (with all their songs) and the ones holding songs it finds (just those).
     */
    private fun playlistRows(
        all: List<MediaItem>,
        found: List<MediaItem>,
        playlists: List<MediaCollection>,
        terms: List<String>
    ): List<SongGroup> {
        val everySong = all.associateBy { it.id }
        val foundSongs = found.associateBy { it.id }
        return playlists.mapNotNull { playlist ->
            val named = terms.isNotEmpty() && SearchText.normalize(playlist.name).let { name -> terms.all { it in name } }
            val pool = if (terms.isEmpty() || named) everySong else foundSongs
            val songs = playlist.items.mapNotNull { pool[it.id] }
            SongGroup(playlist.id, playlist.name, songs).takeIf { terms.isEmpty() || named || songs.isNotEmpty() }
        }
    }
}
