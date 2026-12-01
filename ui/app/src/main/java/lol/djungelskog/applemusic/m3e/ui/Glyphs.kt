package lol.djungelskog.applemusic.m3e.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// fallback glyphs (noted in the job report): material-icons-core — the only
// icons artifact v1 ships (d2 §3.3 dependency call in the task brief) — has
// no pause / skip-next / skip-previous vectors at all (verified against the
// 1.7.x core aar: 25 unique glyphs). these three transport glyphs are drawn
// here as plain ImageVectors (24dp material viewport, simple geometry) so
// Icon() tinting / content-description behaviour is identical to a library
// icon. every other glyph in the app comes from androidx.compose.material.icons.

val PauseGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "PauseGlyph",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(6f, 5f)
            lineTo(10f, 5f)
            lineTo(10f, 19f)
            lineTo(6f, 19f)
            close()
            moveTo(14f, 5f)
            lineTo(18f, 5f)
            lineTo(18f, 19f)
            lineTo(14f, 19f)
            close()
        }
    }.build()
}

val SkipNextGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "SkipNextGlyph",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5f, 6f)
            lineTo(5f, 18f)
            lineTo(14.5f, 12f)
            close()
            moveTo(16f, 6f)
            lineTo(19f, 6f)
            lineTo(19f, 18f)
            lineTo(16f, 18f)
            close()
        }
    }.build()
}

val SkipPreviousGlyph: ImageVector by lazy {
    ImageVector.Builder(
        name = "SkipPreviousGlyph",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(5f, 6f)
            lineTo(8f, 6f)
            lineTo(8f, 18f)
            lineTo(5f, 18f)
            close()
            moveTo(19f, 6f)
            lineTo(19f, 18f)
            lineTo(9.5f, 12f)
            close()
        }
    }.build()
}
