package lol.djungelskog.applemusic.m3e.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * expressive corner family (d2 §2.4). artwork is the shape hero:
 * `extraLarge` on the full player, `medium`/`small` on thumbnails.
 * cards use `large`; buttons keep their m3e full-round defaults.
 */
val M3eShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
