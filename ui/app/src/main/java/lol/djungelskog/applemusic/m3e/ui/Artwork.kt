package lol.djungelskog.applemusic.m3e.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** m:ss, hours only when >= 1h (d2 §6.2). negative / unknown -> "--:--". */
fun formatMs(ms: Long): String {
    if (ms < 0L) return "--:--"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * artwork with the d2 §5.0 priority chain, ui side: session artwork url via
 * coil3, else the neutral placeholder (surfaceContainerHighest + glyph in
 * onSurfaceVariant; joe colours are not parsed in v1, d2 §2.2).
 * [saturation] < 1 desaturates (paused state, d2 §5.1 item 7).
 */
@Composable
fun ArtworkImage(
    artworkUri: String?,
    contentDescription: String?,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    saturation: Float = 1f,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (artworkUri.isNullOrBlank()) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null, // decorative placeholder glyph (d2 §3.3)
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        } else {
            AsyncImage(
                model = artworkUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                colorFilter = if (saturation < 1f) {
                    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
                } else {
                    null
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
