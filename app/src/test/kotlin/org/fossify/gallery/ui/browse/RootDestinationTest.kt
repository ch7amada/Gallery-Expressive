package org.fossify.gallery.ui.browse

import org.junit.Assert.assertEquals
import org.junit.Test

class RootDestinationTest {

    @Test
    fun movingForwardSlidesTowardStart() {
        assertEquals(
            TabSlideDirection.TOWARD_START,
            rootTabSlideDirection(RootDestination.FOLDERS, RootDestination.ALL_MEDIA),
        )
        assertEquals(
            TabSlideDirection.TOWARD_START,
            rootTabSlideDirection(RootDestination.ALL_MEDIA, RootDestination.IMMICH),
        )
        assertEquals(
            TabSlideDirection.TOWARD_START,
            rootTabSlideDirection(RootDestination.FOLDERS, RootDestination.IMMICH),
        )
    }

    @Test
    fun movingBackwardSlidesTowardEnd() {
        assertEquals(
            TabSlideDirection.TOWARD_END,
            rootTabSlideDirection(RootDestination.ALL_MEDIA, RootDestination.FOLDERS),
        )
        assertEquals(
            TabSlideDirection.TOWARD_END,
            rootTabSlideDirection(RootDestination.IMMICH, RootDestination.ALL_MEDIA),
        )
        assertEquals(
            TabSlideDirection.TOWARD_END,
            rootTabSlideDirection(RootDestination.IMMICH, RootDestination.FOLDERS),
        )
    }

    @Test
    fun destinationOrderMatchesNavigationBarOrder() {
        assertEquals(
            listOf(RootDestination.FOLDERS, RootDestination.ALL_MEDIA, RootDestination.IMMICH),
            RootDestination.entries,
        )
        assertEquals(
            listOf(RootDestination.FOLDERS, RootDestination.ALL_MEDIA),
            rootDestinations(showImmich = false),
        )
        assertEquals(
            listOf(RootDestination.FOLDERS, RootDestination.ALL_MEDIA, RootDestination.IMMICH),
            rootDestinations(showImmich = true),
        )
    }

    @Test
    fun pageKeyUsesDestinationNameAndHandlesOutOfBoundsSafely() {
        val withoutImmich = rootDestinations(showImmich = false)
        assertEquals("FOLDERS", rootPageKey(withoutImmich, 0))
        assertEquals("ALL_MEDIA", rootPageKey(withoutImmich, 1))
        assertEquals(2, rootPageKey(withoutImmich, 2))
        assertEquals(-1, rootPageKey(withoutImmich, -1))

        val withImmich = rootDestinations(showImmich = true)
        assertEquals("IMMICH", rootPageKey(withImmich, 2))
    }
}
