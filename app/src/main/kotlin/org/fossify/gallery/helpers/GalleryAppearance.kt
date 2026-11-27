package org.fossify.gallery.helpers

enum class GalleryThemeMode {
    System, Dark, Light;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Dark -> true
        Light -> false
    }
}

enum class GalleryThemePalette {
    System, Indigo, Teal, Violet, Plum,
}

data class GalleryAppearance(
    val mode: GalleryThemeMode = GalleryThemeMode.System,
    val palette: GalleryThemePalette = GalleryThemePalette.System,
)
