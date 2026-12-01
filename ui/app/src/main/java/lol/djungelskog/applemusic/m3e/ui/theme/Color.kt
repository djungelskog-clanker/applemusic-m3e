package lol.djungelskog.applemusic.m3e.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * apple music red seed (`#FA243C`, d2 §2.2.1). swatch / seed only —
 * never used directly as a text or button background (white on it is
 * only ~3.9:1; the light scheme's `primary` below darkens it to
 * `#C8102E` for ~5.9:1).
 */
val AppleMusicRedSeed = Color(0xFFFA243C)

// hardcoded snapshots generated from the seed with material color
// utilities (hct), exactly as specified in d2 §2.2.1 — snapshotted so
// the build needs no color-utilities library at runtime. roles not
// listed here fall back to the material baseline defaults of
// lightColorScheme()/darkColorScheme().
val AppleRedLight = lightColorScheme(
    primary = Color(0xFFC8102E), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDADF), onPrimaryContainer = Color(0xFF41000E),
    secondary = Color(0xFF775659), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9DC), onSecondaryContainer = Color(0xFF2C1517),
    tertiary = Color(0xFF755A2B), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDEA6), onTertiaryContainer = Color(0xFF261900),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    surface = Color(0xFFFFF8F7), onSurface = Color(0xFF22191A),
    surfaceVariant = Color(0xFFF4DDDF), onSurfaceVariant = Color(0xFF524345),
    outline = Color(0xFF857374), outlineVariant = Color(0xFFD7C1C4),
)

val AppleRedDark = darkColorScheme(
    primary = Color(0xFFFFB2B9), onPrimary = Color(0xFF67001A),
    primaryContainer = Color(0xFF92002A), onPrimaryContainer = Color(0xFFFFDADF),
    secondary = Color(0xFFE7BDBF), onSecondary = Color(0xFF44292B),
    secondaryContainer = Color(0xFF5D3F41), onSecondaryContainer = Color(0xFFFFD9DC),
    tertiary = Color(0xFFE5C365), onTertiary = Color(0xFF402D00),
    tertiaryContainer = Color(0xFF5A4400), onTertiaryContainer = Color(0xFFFFDEA6),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    surface = Color(0xFF191011), onSurface = Color(0xFFF1DEDF),
    surfaceVariant = Color(0xFF524345), onSurfaceVariant = Color(0xFFD7C1C4),
    outline = Color(0xFF9F8C8F), outlineVariant = Color(0xFF524345),
)
