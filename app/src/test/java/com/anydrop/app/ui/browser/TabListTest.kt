package com.anydrop.app.ui.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabListTest {

    private val news = TabGroup(id = 100, name = "News", argb = TabList.COLORS[0])
    private val shop = TabGroup(id = 200, name = "", argb = TabList.COLORS[1])

    @Test
    fun aGroupIsOneCardWhereItsFirstTabIs() {
        // Tab 3 joined News later, from further down the list; tab 6's group is gone.
        val tabs = listOf(1L to null, 2L to 100L, 4L to null, 3L to 100L, 5L to 200L, 6L to 999L)
        assertEquals(
            listOf(
                TabCard.Single(1),
                TabCard.Group(news, listOf(2L, 3L)),
                TabCard.Single(4),
                TabCard.Group(shop, listOf(5L)),
                TabCard.Single(6)
            ),
            TabList.cards(tabs, listOf(news, shop))
        )
    }

    @Test
    fun swipingTheAddressBarGoesThroughTheTabsAsTheGridShowsThem() {
        // The grid: 1, News (2, 3), 4. Tab 3 joined News from after tab 4.
        val tabs = listOf(1L to null, 2L to 100L, 4L to null, 3L to 100L)
        assertEquals(2L, TabList.neighbour(tabs, listOf(news), current = 1, step = 1))
        assertEquals(3L, TabList.neighbour(tabs, listOf(news), current = 2, step = 1))
        assertEquals(4L, TabList.neighbour(tabs, listOf(news), current = 3, step = 1))
        assertEquals(3L, TabList.neighbour(tabs, listOf(news), current = 4, step = -1))
        assertNull(TabList.neighbour(tabs, listOf(news), current = 4, step = 1))
        assertNull(TabList.neighbour(tabs, listOf(news), current = 1, step = -1))
        assertNull(TabList.neighbour(tabs, listOf(news), current = 9, step = 1))
    }

    @Test
    fun aSlideGoesOnWhenFarOrFastEnough_asInChromium() {
        // A 1280 px wide phone at 3x: 90dp is 270 px.
        fun goes(moved: Float, speed: Float, width: Float = 1280f) = TabList.slideGoesOn(moved, speed, width, commit = 270f)
        assertFalse(goes(-150f, -190f))       // 50dp, slowly: springs back
        assertTrue(goes(-180f, -4400f))       // 60dp, flicked
        assertTrue(goes(300f, 300f))          // 100dp, slowly
        assertFalse(goes(100f, -6000f))       // flicked back against the slide: stays
        assertFalse(goes(30f, -100000f))      // so far back it would cross: never the other way
        assertTrue(goes(30f, 100000f))        // the fling counts half the width at most, which is enough
        assertTrue(goes(210f, 0f, width = 600f)) // narrow screen: a third of it (200 px) is less than 90dp
    }

    @Test
    fun aCardGoesOffWhenFlickedOrDraggedPastAThird() {
        fun goes(moved: Float, speed: Float) = TabList.swipeGoesOff(moved, speed, far = 195f, fast = 375f)
        assertTrue(goes(-60f, -1300f))   // a short flick
        assertTrue(goes(70f, 900f))      // either way
        assertFalse(goes(150f, 100f))    // a slow drag, not far enough: back
        assertTrue(goes(-200f, 0f))      // a slow drag past a third
        assertFalse(goes(300f, -1500f))  // dragged far, then flicked back: back
    }

    @Test
    fun closingTheTabOnScreenShowsTheNextOne_thenThePrevious() {
        val order = listOf(1L to null, 2L to 100L, 3L to 100L, 4L to null)
        assertEquals(3L, TabList.afterClose(order, setOf(2L), current = 2L))
        assertEquals(3L, TabList.afterClose(order, setOf(4L), current = 4L))
        // Its whole group closed: past the group.
        assertEquals(4L, TabList.afterClose(order, setOf(2L, 3L), current = 2L))
        assertEquals(2L, TabList.afterClose(order, setOf(3L, 4L), current = 4L))
        // Another tab closed: the one on screen stays.
        assertEquals(2L, TabList.afterClose(order, setOf(3L), current = 2L))
        assertNull(TabList.afterClose(order, order.map { it.first }.toSet(), current = 1L))
    }

    @Test
    fun undoPutsTabsClosedTogetherBackWhereTheyWere() {
        // A group spread through the list (tabs joined it from elsewhere), closed at once.
        val order = listOf(1L, 2L, 3L, 4L, 5L)
        val closing = setOf(1L, 3L, 5L)
        val places = TabList.undoPlaces(order, closing)
        assertEquals(listOf(1L to 0, 3L to 1, 5L to 2), places)
        // Put back last first, as BrowserTabs.undoClose does.
        val back = order.filter { it !in closing }.toMutableList()
        places.asReversed().forEach { (id, at) -> back.add(at, id) }
        assertEquals(order, back)
        assertEquals(emptyList<Pair<Long, Int>>(), TabList.undoPlaces(order, setOf(9L)))
    }

    @Test
    fun closingATabInAGroupStaysInTheGroupWhileItHasTabs() {
        // News is 2 and 5; tab 5 joined it from further down the list.
        val order = listOf(1L to null, 2L to 100L, 3L to null, 4L to 200L, 5L to 100L)
        assertEquals(5L, TabList.afterClose(order, setOf(2L), current = 2L))
        assertEquals(2L, TabList.afterClose(order, setOf(5L), current = 5L))
        // Its last tab: the nearest tab of all.
        assertEquals(4L, TabList.afterClose(order, setOf(2L, 5L), current = 5L))
    }

    @Test
    fun aNewTabGoesAfterItsTab_elseAtItsGroupsEnd_elseLast() {
        val order = listOf(1L to null, 2L to 100L, 3L to 100L, 4L to null)
        assertEquals(2, TabList.insertAt(order, after = 2L, groupId = 100L))
        assertEquals(3, TabList.insertAt(order, after = null, groupId = 100L))
        assertEquals(4, TabList.insertAt(order, after = null, groupId = null))
        assertEquals(4, TabList.insertAt(order, after = 99L, groupId = null))
    }

    @Test
    fun theTabsShownLongestAgoLetGoOfTheirPage_neverTheOneOnScreen() {
        assertEquals(emptyList<Long>(), TabList.toRelease(listOf(1L, 2L, 3L), current = 3L, max = 5))
        assertEquals(listOf(1L, 2L), TabList.toRelease(listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L), current = 7L, max = 5))
        // The one on screen is oldest in the list (shown again without being moved): skipped.
        assertEquals(listOf(2L), TabList.toRelease(listOf(1L, 2L, 3L, 4L, 5L, 6L), current = 1L, max = 5))
    }

    @Test
    fun newGroupsGetAColourNotUsedYet() {
        assertEquals(TabList.COLORS[0], TabList.nextColor(emptyList()))
        assertEquals(TabList.COLORS[2], TabList.nextColor(listOf(TabList.COLORS[0], TabList.COLORS[1])))
        assertEquals(TabList.COLORS[0], TabList.nextColor(TabList.COLORS))
    }

    @Test
    fun tabsAndGroupsComeBackAsKept() {
        val saved = SavedTabs(
            tabs = listOf(
                SavedTab("https://example.com/a", "A page", null, id = 3),
                SavedTab(null, "", 100, id = 5),
                SavedTab("http://localhost:8765/clip.mp4", "", 100)
            ),
            groups = listOf(news),
            current = 2
        )
        assertEquals(saved, TabList.fromJson(TabList.toJson(saved)))
    }

    @Test
    fun whatCantBeUsedIsDropped() {
        assertNull(TabList.fromJson(null))
        assertNull(TabList.fromJson("not json"))
        assertNull(TabList.fromJson("""{"tabs":[],"groups":[]}"""))
        // A page that isn't a web address opens as the start page; a tab's unknown group and
        // a group without tabs go; the tab on screen stays within the list.
        val raw = """{"tabs":[{"url":"javascript:alert(1)","title":"x","group":7},{"url":"https://a.com","title":"A","group":100}],
            "groups":[{"id":100,"name":"News","argb":${TabList.COLORS[0]}},{"id":300,"name":"Empty","argb":1}],"current":9}"""
        assertEquals(
            SavedTabs(listOf(SavedTab(null, "x", null), SavedTab("https://a.com", "A", 100)), listOf(news), current = 1),
            TabList.fromJson(raw)
        )
    }
}
