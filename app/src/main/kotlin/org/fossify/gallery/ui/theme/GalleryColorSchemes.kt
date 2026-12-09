package org.fossify.gallery.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.fossify.gallery.helpers.GalleryThemePalette

internal fun Context.galleryColorScheme(palette: GalleryThemePalette, darkTheme: Boolean): ColorScheme {
    if (palette == GalleryThemePalette.System && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return if (darkTheme) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
    }
    val base = when (palette) {
        GalleryThemePalette.System, GalleryThemePalette.Indigo -> indigoSurfaces(darkTheme)
        GalleryThemePalette.Teal -> tealSurfaces(darkTheme)
        GalleryThemePalette.Violet -> violetSurfaces(darkTheme)
        GalleryThemePalette.Plum -> plumSurfaces(darkTheme)
    }
    return base.withPalette(palette.tones, darkTheme)
}

private data class AccentColors(
    val tone10: Long,
    val tone20: Long,
    val tone30: Long,
    val tone40: Long,
    val tone80: Long,
    val tone90: Long,
)

private data class PaletteTones(
    val primary: AccentColors,
    val secondary: AccentColors,
    val tertiary: AccentColors,
)

private val IndigoTones = PaletteTones(
    AccentColors(0xFF13174D, 0xFF292D63, 0xFF40447C, 0xFF575C96, 0xFFBFC2FF, 0xFFE0E0FF),
    AccentColors(0xFF1A1B2C, 0xFF2F3042, 0xFF46465A, 0xFF5E5D72, 0xFFC7C4DD, 0xFFE4E1FA),
    AccentColors(0xFF2E1121, 0xFF462638, 0xFF5F3C4F, 0xFF795367, 0xFFE8B9D0, 0xFFFFD8EB),
)
private val TealTones = PaletteTones(
    AccentColors(0xFF00201E, 0xFF003733, 0xFF00504A, 0xFF006A62, 0xFF78D7CB, 0xFF96F3E7),
    AccentColors(0xFF09201E, 0xFF1F3533, 0xFF354C49, 0xFF4D6361, 0xFFB4CCC8, 0xFFD0E8E4),
    AccentColors(0xFF081D34, 0xFF203249, 0xFF364962, 0xFF4E607B, 0xFFB6C8E9, 0xFFD4E3FF),
)
private val VioletTones = PaletteTones(
    AccentColors(0xFF24005A, 0xFF3D2172, 0xFF553989, 0xFF6E51A3, 0xFFD5BBFF, 0xFFEDDCFF),
    AccentColors(0xFF21182B, 0xFF372D41, 0xFF4E4359, 0xFF665A72, 0xFFD1C1DC, 0xFFEDDCF8),
    AccentColors(0xFF330D1C, 0xFF4B2231, 0xFF653849, 0xFF805062, 0xFFF1B7C9, 0xFFFFD9E3),
)
private val PlumTones = PaletteTones(
    AccentColors(0xFF3E0809, 0xFF60191B, 0xFF80302E, 0xFF9A4140, 0xFFFFB3AA, 0xFFFFDAD5),
    AccentColors(0xFF251331, 0xFF3D2948, 0xFF553F60, 0xFF6E5779, 0xFFDAC0E5, 0xFFF7DCFF),
    AccentColors(0xFF2F1227, 0xFF48283E, 0xFF624057, 0xFF7D5770, 0xFFEDBAD7, 0xFFFFD8EB),
)

private fun indigoSurfaces(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        background = Color(0xFF12131C),
        onBackground = Color(0xFFE3E1EE),
        surface = Color(0xFF12131C),
        onSurface = Color(0xFFE3E1EE),
        surfaceVariant = Color(0xFF444555),
        onSurfaceVariant = Color(0xFFC5C5D6),
        inverseSurface = Color(0xFFE3E1EE),
        inverseOnSurface = Color(0xFF2F303A),
        outline = Color(0xFF8F8FA0),
        outlineVariant = Color(0xFF444555),
        surfaceBright = Color(0xFF383944),
        surfaceDim = Color(0xFF12131C),
        surfaceContainerLowest = Color(0xFF0D0E16),
        surfaceContainerLow = Color(0xFF1A1B24),
        surfaceContainer = Color(0xFF1F202A),
        surfaceContainerHigh = Color(0xFF292A35),
        surfaceContainerHighest = Color(0xFF343541),
    )
} else {
    lightColorScheme(
        background = Color(0xFFFBF8FF),
        onBackground = Color(0xFF1A1B24),
        surface = Color(0xFFFBF8FF),
        onSurface = Color(0xFF1A1B24),
        surfaceVariant = Color(0xFFE2E1F0),
        onSurfaceVariant = Color(0xFF454654),
        inverseSurface = Color(0xFF2F303A),
        inverseOnSurface = Color(0xFFF2EFFA),
        outline = Color(0xFF767686),
        outlineVariant = Color(0xFFC6C5D6),
        surfaceBright = Color(0xFFFBF8FF),
        surfaceDim = Color(0xFFDBD8E4),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF5F2FC),
        surfaceContainer = Color(0xFFEFECF7),
        surfaceContainerHigh = Color(0xFFE9E6F2),
        surfaceContainerHighest = Color(0xFFE3E0EC),
    )
}

private fun tealSurfaces(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        background = Color(0xFF0E1514),
        onBackground = Color(0xFFDDE4E2),
        surface = Color(0xFF0E1514),
        onSurface = Color(0xFFDDE4E2),
        surfaceVariant = Color(0xFF3F4947),
        onSurfaceVariant = Color(0xFFBEC9C6),
        inverseSurface = Color(0xFFDDE4E2),
        inverseOnSurface = Color(0xFF2B3231),
        outline = Color(0xFF899391),
        outlineVariant = Color(0xFF3F4947),
        surfaceBright = Color(0xFF343B3A),
        surfaceDim = Color(0xFF0E1514),
        surfaceContainerLowest = Color(0xFF090F0F),
        surfaceContainerLow = Color(0xFF161D1C),
        surfaceContainer = Color(0xFF1B2221),
        surfaceContainerHigh = Color(0xFF252C2B),
        surfaceContainerHighest = Color(0xFF303736),
    )
} else {
    lightColorScheme(
        background = Color(0xFFF4FBF9),
        onBackground = Color(0xFF161D1C),
        surface = Color(0xFFF4FBF9),
        onSurface = Color(0xFF161D1C),
        surfaceVariant = Color(0xFFDAE5E2),
        onSurfaceVariant = Color(0xFF3F4947),
        inverseSurface = Color(0xFF2B3231),
        inverseOnSurface = Color(0xFFECF2F0),
        outline = Color(0xFF6F7977),
        outlineVariant = Color(0xFFBEC9C6),
        surfaceBright = Color(0xFFF4FBF9),
        surfaceDim = Color(0xFFD5DBD9),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFEEF5F3),
        surfaceContainer = Color(0xFFE9F0EE),
        surfaceContainerHigh = Color(0xFFE3EAE8),
        surfaceContainerHighest = Color(0xFFDDE4E2),
    )
}

private fun violetSurfaces(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        background = Color(0xFF15121B),
        onBackground = Color(0xFFE7E0EE),
        surface = Color(0xFF15121B),
        onSurface = Color(0xFFE7E0EE),
        surfaceVariant = Color(0xFF494452),
        onSurfaceVariant = Color(0xFFCBC3D4),
        inverseSurface = Color(0xFFE7E0EE),
        inverseOnSurface = Color(0xFF322F39),
        outline = Color(0xFF958E9E),
        outlineVariant = Color(0xFF494452),
        surfaceBright = Color(0xFF3B3842),
        surfaceDim = Color(0xFF15121B),
        surfaceContainerLowest = Color(0xFF100D16),
        surfaceContainerLow = Color(0xFF1D1A24),
        surfaceContainer = Color(0xFF211E28),
        surfaceContainerHigh = Color(0xFF2C2933),
        surfaceContainerHighest = Color(0xFF37333E),
    )
} else {
    lightColorScheme(
        background = Color(0xFFFDF7FF),
        onBackground = Color(0xFF1D1A23),
        surface = Color(0xFFFDF7FF),
        onSurface = Color(0xFF1D1A23),
        surfaceVariant = Color(0xFFE8DFEF),
        onSurfaceVariant = Color(0xFF494452),
        inverseSurface = Color(0xFF322F39),
        inverseOnSurface = Color(0xFFF5EEFA),
        outline = Color(0xFF7A7483),
        outlineVariant = Color(0xFFCBC3D4),
        surfaceBright = Color(0xFFFDF7FF),
        surfaceDim = Color(0xFFDDD7E3),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF7F1FC),
        surfaceContainer = Color(0xFFF2ECF7),
        surfaceContainerHigh = Color(0xFFECE6F1),
        surfaceContainerHighest = Color(0xFFE6E0EC),
    )
}

private fun plumSurfaces(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        background = Color(0xFF1B111E),
        onBackground = Color(0xFFF0DFEE),
        surface = Color(0xFF1B111E),
        onSurface = Color(0xFFF0DFEE),
        surfaceVariant = Color(0xFF4C3A4D),
        onSurfaceVariant = Color(0xFFE0C6DE),
        inverseSurface = Color(0xFFF0DFEE),
        inverseOnSurface = Color(0xFF382A3B),
        outline = Color(0xFFA08AA0),
        outlineVariant = Color(0xFF534054),
        surfaceBright = Color(0xFF443347),
        surfaceDim = Color(0xFF1B111E),
        surfaceContainerLowest = Color(0xFF150C18),
        surfaceContainerLow = Color(0xFF241A26),
        surfaceContainer = Color(0xFF291E2C),
        surfaceContainerHigh = Color(0xFF352638),
        surfaceContainerHighest = Color(0xFF403143),
    )
} else {
    lightColorScheme(
        background = Color(0xFFFFF7FD),
        onBackground = Color(0xFF251827),
        surface = Color(0xFFFFF7FD),
        onSurface = Color(0xFF251827),
        surfaceVariant = Color(0xFFF2E0EF),
        onSurfaceVariant = Color(0xFF514051),
        inverseSurface = Color(0xFF382A3B),
        inverseOnSurface = Color(0xFFF9EBF8),
        outline = Color(0xFF7E687D),
        outlineVariant = Color(0xFFD6BFD3),
        surfaceBright = Color(0xFFFFF7FD),
        surfaceDim = Color(0xFFE6D5E4),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFFEFFB),
        surfaceContainer = Color(0xFFF9E9F7),
        surfaceContainerHigh = Color(0xFFF3E3F1),
        surfaceContainerHighest = Color(0xFFEDDEEB),
    )
}

private val GalleryThemePalette.tones: PaletteTones
    get() = when (this) {
        GalleryThemePalette.System, GalleryThemePalette.Indigo -> IndigoTones
        GalleryThemePalette.Teal -> TealTones
        GalleryThemePalette.Violet -> VioletTones
        GalleryThemePalette.Plum -> PlumTones
    }

private fun ColorScheme.withPalette(tones: PaletteTones, darkTheme: Boolean): ColorScheme {
    val (primary, secondary, tertiary) = tones
    return copy(
        primary = Color(if (darkTheme) primary.tone80 else primary.tone40),
        onPrimary = if (darkTheme) Color(primary.tone20) else Color.White,
        primaryContainer = Color(if (darkTheme) primary.tone30 else primary.tone90),
        onPrimaryContainer = Color(if (darkTheme) primary.tone90 else primary.tone10),
        secondary = Color(if (darkTheme) secondary.tone80 else secondary.tone40),
        onSecondary = if (darkTheme) Color(secondary.tone20) else Color.White,
        secondaryContainer = Color(if (darkTheme) secondary.tone30 else secondary.tone90),
        onSecondaryContainer = Color(if (darkTheme) secondary.tone90 else secondary.tone10),
        tertiary = Color(if (darkTheme) tertiary.tone80 else tertiary.tone40),
        onTertiary = if (darkTheme) Color(tertiary.tone20) else Color.White,
        tertiaryContainer = Color(if (darkTheme) tertiary.tone30 else tertiary.tone90),
        onTertiaryContainer = Color(if (darkTheme) tertiary.tone90 else tertiary.tone10),
        inversePrimary = Color(if (darkTheme) primary.tone40 else primary.tone80),
        surfaceTint = Color(if (darkTheme) primary.tone80 else primary.tone40),
        primaryFixed = Color(primary.tone90),
        primaryFixedDim = Color(primary.tone80),
        onPrimaryFixed = Color(primary.tone10),
        onPrimaryFixedVariant = Color(primary.tone30),
        secondaryFixed = Color(secondary.tone90),
        secondaryFixedDim = Color(secondary.tone80),
        onSecondaryFixed = Color(secondary.tone10),
        onSecondaryFixedVariant = Color(secondary.tone30),
        tertiaryFixed = Color(tertiary.tone90),
        tertiaryFixedDim = Color(tertiary.tone80),
        onTertiaryFixed = Color(tertiary.tone10),
        onTertiaryFixedVariant = Color(tertiary.tone30),
    )
}
