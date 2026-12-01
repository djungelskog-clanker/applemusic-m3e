package lol.djungelskog.applemusic.m3e.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** colour source for the whole app (d2 §2.2, appearance §5.6). */
enum class ColourMode { Dynamic, AppleRed }

/** light/dark behaviour (d2 §2.6, appearance §5.6). */
enum class ThemeMode { System, Light, Dark }

/**
 * resolves the active [ColorScheme] (d2 §2.2):
 * dynamic colour is the default (wallpaper-derived on api 31+);
 * api 30 and the opt-in apple-red mode both fall back to the seeded
 * schemes from [AppleRedLight]/[AppleRedDark].
 *
 * colour-role contract: `primary` is reserved for play/pause, the
 * active scrubber, the selected nav indicator and favourite-on;
 * `tertiaryContainer` is the live-radio badge; `error` only appears
 * inside destructive confirmations; surfaces stay neutral so artwork
 * keeps its own colours.
 */
fun resolveColourScheme(
    context: Context,
    colourMode: ColourMode,
    darkTheme: Boolean,
): ColorScheme = when (colourMode) {
    ColourMode.AppleRed -> if (darkTheme) AppleRedDark else AppleRedLight
    ColourMode.Dynamic ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (darkTheme) {
            AppleRedDark
        } else {
            AppleRedLight
        }
}

/**
 * root theme (d2 §2.1): expressive theme + expressive motion scheme.
 * all motion in feature code goes through
 * `MaterialTheme.motionScheme` (stable access path in 1.5.0) — never
 * hardcoded durations or easings.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun M3eTheme(
    colourMode: ColourMode = ColourMode.Dynamic,
    themeMode: ThemeMode = ThemeMode.System,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val colourScheme = resolveColourScheme(context, colourMode, darkTheme)

    MaterialExpressiveTheme(
        colorScheme = colourScheme,
        typography = M3eTypography,
        shapes = M3eShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
