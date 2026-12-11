package org.fossify.gallery.ui.browse

/** The single authoritative root destination used by the browse surface. */
enum class RootDestination { FOLDERS, ALL_MEDIA, IMMICH }

/** Ordered list of visible root tabs matching the bottom navigation bar and pager. */
internal fun rootDestinations(showImmich: Boolean): List<RootDestination> =
    if (showImmich) {
        listOf(RootDestination.FOLDERS, RootDestination.ALL_MEDIA, RootDestination.IMMICH)
    } else {
        listOf(RootDestination.FOLDERS, RootDestination.ALL_MEDIA)
    }

/** Stable pager key for [index], safe if a transient pager index falls outside [destinations]. */
internal fun rootPageKey(
    destinations: List<RootDestination>,
    index: Int,
): Any = destinations.getOrNull(index)?.name ?: index

/** Logical horizontal direction for sliding between peer root tabs (layout-direction aware). */
internal enum class TabSlideDirection {
    TOWARD_START,
    TOWARD_END,
}

/**
 * Computes the horizontal slide direction when switching from [from] to [to].
 * Moving to a later destination slides content toward Start (left in LTR, right in RTL);
 * moving to an earlier destination slides content toward End (right in LTR, left in RTL).
 */
internal fun rootTabSlideDirection(
    from: RootDestination,
    to: RootDestination,
): TabSlideDirection = if (to.ordinal >= from.ordinal) {
    TabSlideDirection.TOWARD_START
} else {
    TabSlideDirection.TOWARD_END
}
