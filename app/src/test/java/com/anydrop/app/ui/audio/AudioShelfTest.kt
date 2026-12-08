package com.anydrop.app.ui.audio

import com.anydrop.app.data.model.MediaItem
import com.anydrop.app.data.repository.MediaCollection
import com.anydrop.app.data.repository.MediaRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioShelfTest {

    private fun song(id: String, title: String, artist: String = "", album: String = "", at: Long = 0, ms: Long = 0) =
        MediaItem(id = id, title = title, creator = artist, album = album, downloadedAt = at, durationMs = ms, isAudio = true)

    private val a = song("a", "Zebra", "Beyoncé", "Live", at = 3, ms = 200)
    private val b = song("b", "apple", "beyonce", "Studio", at = 1, ms = 300)
    private val c = song("c", "Mango", "", "Live", at = 2, ms = 100)
    private val d = song("d", "Kiwi", "Adele", "", at = 4, ms = 400)
    private val all = listOf(a, b, c, d)

    private fun shelf(
        query: String = "",
        sort: AudioSort = AudioSort.DATE,
        view: AudioView = AudioView.SONGS,
        playlists: List<MediaCollection> = emptyList(),
        open: OpenGroup? = null
    ) = AudioShelf.shelf(all, query, sort, view, playlists, open)

    private fun List<MediaItem>.ids() = joinToString("") { it.id }

    @Test
    fun songs_areSortedAndSearchedByTitleArtistAndAlbum() {
        assertEquals("dacb", shelf(sort = AudioSort.DATE).songs.ids())
        assertEquals("bdca", shelf(sort = AudioSort.NAME).songs.ids())
        // Artist A to Z (case ignored), songs without one last.
        assertEquals("dbac", shelf(sort = AudioSort.ARTIST).songs.ids())
        assertEquals("dbac", shelf(sort = AudioSort.LENGTH).songs.ids())
        assertEquals("ab", shelf(query = "BEYONCE").songs.ids())
        assertEquals("ac", shelf(query = "live").songs.ids())
        assertEquals("", shelf(query = "nothing").songs.ids())
    }

    @Test
    fun artistsAndAlbums_groupTheFoundSongs_unknownLast() {
        val artists = shelf(view = AudioView.ARTISTS).groups
        assertEquals(listOf("Adele", "Beyoncé", ""), artists.map { it.name })
        // One group for "Beyoncé" and "beyonce", the songs in the chosen order.
        assertEquals("ab", artists[1].songs.ids())
        val albums = shelf(view = AudioView.ALBUMS, sort = AudioSort.NAME).groups
        assertEquals(listOf("Live", "Studio", ""), albums.map { it.name })
        assertEquals("ca", albums[0].songs.ids())
        assertEquals(listOf("Live"), shelf(query = "mango", view = AudioView.ALBUMS).groups.map { it.name })
    }

    @Test
    fun playlists_keepTheirOrder_andTheSearchKeepsNamedOrMatchingOnes() {
        val road = MediaCollection("p1", "Road trip", listOf(MediaRef("c", ""), MediaRef("gone", ""), MediaRef("a", "")))
        val empty = MediaCollection("p2", "Empty", emptyList())
        val lists = listOf(road, empty)
        val rows = shelf(view = AudioView.PLAYLISTS, sort = AudioSort.NAME, playlists = lists).groups
        assertEquals(listOf("Road trip", "Empty"), rows.map { it.name })
        // The playlist's order, not the sort; a song no longer on the phone is skipped.
        assertEquals("ca", rows[0].songs.ids())
        assertEquals("ca", shelf(query = "road", view = AudioView.PLAYLISTS, playlists = lists).groups.single().songs.ids())
        assertEquals("a", shelf(query = "zebra", view = AudioView.PLAYLISTS, playlists = lists).groups.single().songs.ids())
        assertTrue(shelf(query = "kiwi", view = AudioView.PLAYLISTS, playlists = lists).groups.isEmpty())
    }

    @Test
    fun theOpenGroup_staysOpenWhenTheSearchHidesIt() {
        val key = AudioShelf.keyOf("Adele")
        assertEquals("d", shelf(view = AudioView.ARTISTS, open = OpenGroup(key, "Adele")).opened!!.songs.ids())
        val hidden = shelf(query = "zebra", view = AudioView.ARTISTS, open = OpenGroup(key, "Adele")).opened!!
        assertEquals("Adele", hidden.name)
        assertTrue(hidden.songs.isEmpty())
        // A renamed playlist shows its new name.
        val renamed = MediaCollection("p1", "New name", listOf(MediaRef("a", "")))
        val open = shelf(query = "kiwi", view = AudioView.PLAYLISTS, playlists = listOf(renamed), open = OpenGroup("p1", "Old"))
        assertEquals("New name", open.opened!!.name)
        assertNull(shelf(view = AudioView.ARTISTS).opened)
    }
}
