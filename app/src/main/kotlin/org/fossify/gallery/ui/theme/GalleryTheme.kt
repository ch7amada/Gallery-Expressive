package org.fossify.gallery.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.GalleryAppearance

/** Semantic roles handed to Compose surfaces that still read the palette. */
data class GalleryPalette(
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val accent: Color,
    val onAccent: Color,
    val quietSurface: Color,
    val quietInk: Color,
    val scrim: Color,
    val isDark: Boolean,
)

val LocalGalleryPalette = staticCompositionLocalOf {
    GalleryPalette(
        heroStart = Color.Unspecified,
        heroEnd = Color.Unspecified,
        onHero = Color.Unspecified,
        accent = Color.Unspecified,
        onAccent = Color.Unspecified,
        quietSurface = Color.Unspecified,
        quietInk = Color.Unspecified,
        scrim = Color.Unspecified,
        isDark = false,
    )
}

private val GalleryTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 56.sp,
            lineHeight = 58.sp,
            letterSpacing = (-1.2).sp,
        ),
        displayMedium = base.displayMedium.copy(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 48.sp,
            lineHeight = 51.sp,
            letterSpacing = (-0.8).sp,
        ),
        displaySmall = base.displaySmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 38.sp,
            lineHeight = 42.sp,
        ),
        headlineLarge = base.headlineLarge.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 36.sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 26.sp,
            lineHeight = 31.sp,
        ),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val GalleryShapes = Shapes(
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Picks a readable foreground for an arbitrary user color. */
fun onColorFor(color: Color): Color {
    val argb = color.toArgbCompat()
    return if (ColorUtils.calculateContrast(android.graphics.Color.WHITE, argb) >= 4.5) {
        Color.White
    } else {
        Color.Black
    }
}

private fun Color.toArgbCompat(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(),
    (red * 255).toInt(),
    (green * 255).toInt(),
    (blue * 255).toInt(),
)

val LocalGalleryAppearance = staticCompositionLocalOf { GalleryAppearance() }

private data class GalleryThemeState(
    val appearance: GalleryAppearance,
    val scheme: ColorScheme,
)

@Composable
private fun rememberGalleryThemeState(): GalleryThemeState {
    val context = LocalContext.current
    val preview = LocalInspectionMode.current
    val configuration = LocalConfiguration.current
    val systemDark = isSystemInDarkTheme()
    val config = remember(context, preview) { if (!preview) context.config else null }
    var appearance by remember(config) { mutableStateOf(config?.appearance ?: GalleryAppearance()) }
    var resumeCount by remember { mutableStateOf(0) }

    if (config != null) {
        DisposableEffect(config) {
            val stopObserving = config.observeAppearance { appearance = it }
            onDispose(stopObserving)
        }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            appearance = config.appearance
            resumeCount++
        }
    }

    val darkTheme = appearance.mode.isDark(systemDark)
    val scheme = remember(context, configuration, darkTheme, appearance.palette, resumeCount) {
        context.galleryColorScheme(appearance.palette, darkTheme).withTonalSurface()
    }
    return GalleryThemeState(appearance, scheme)
}

private fun ColorScheme.withTonalSurface(): ColorScheme =
    copy(surface = lerp(surface, primary, 0.04f))

@Composable
fun GalleryExpressiveTheme(content: @Composable () -> Unit) {
    val themeState = rememberGalleryThemeState()
    val scheme = themeState.scheme
    val dark = scheme.surface.luminance() < 0.5f
    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val palette = GalleryPalette(
        heroStart = scheme.primary,
        heroEnd = scheme.primary,
        onHero = scheme.onPrimary,
        accent = scheme.primary,
        onAccent = scheme.onPrimary,
        quietSurface = scheme.surfaceContainer,
        quietInk = scheme.onSurface,
        scrim = scheme.scrim,
        isDark = dark,
    )
    CompositionLocalProvider(
        LocalGalleryPalette provides palette,
        LocalGalleryAppearance provides themeState.appearance,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = GalleryShapes,
            typography = GalleryTypography,
            content = content,
        )
    }
}
