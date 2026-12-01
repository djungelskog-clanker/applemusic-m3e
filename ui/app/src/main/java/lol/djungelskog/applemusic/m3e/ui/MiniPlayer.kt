package lol.djungelskog.applemusic.m3e.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lol.djungelskog.applemusic.m3e.host.HostBridge
import lol.djungelskog.applemusic.m3e.host.NowPlayingUi

/**
 * mini-player (d2 §6.1): docked above the navigation bar (compact) or at the
 * content bottom (rail layouts) on queue/discover only — AppRoot owns that
 * placement. tap anywhere except the buttons opens the full player.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(
    state: NowPlayingUi,
    bridge: HostBridge,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            HorizontalDivider()
            // 3dp progress strip, decorative for talkback (d2 §6.1).
            val stripModifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clearAndSetSemantics {}
            when {
                state.isBuffering -> LinearWavyProgressIndicator(modifier = stripModifier)
                state.durationMs > 0L -> LinearProgressIndicator(
                    progress = {
                        (state.positionMs.toFloat() / state.durationMs.toFloat())
                            .coerceIn(0f, 1f)
                    },
                    modifier = stripModifier,
                )
                else -> LinearWavyProgressIndicator(modifier = stripModifier) // live
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clickable { onOpenPlayer() }
                    .padding(horizontal = 12.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "now playing: ${state.title ?: ""}" +
                            (state.artist?.let { " by $it" } ?: "") +
                            ". tap to open player."
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkImage(
                    artworkUri = state.artworkUri,
                    contentDescription = null,
                    cornerRadius = 8.dp,
                    modifier = Modifier.size(48.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = state.title ?: "",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    state.artist?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = { bridge.playPause() }) {
                    if (state.isBuffering) {
                        ContainedLoadingIndicator(modifier = Modifier.size(28.dp))
                    } else if (state.isPlaying) {
                        Icon(
                            imageVector = PauseGlyph,
                            contentDescription = "pause",
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "play",
                        )
                    }
                }
                if (state.canSkipNext) {
                    IconButton(onClick = { bridge.next() }) {
                        Icon(
                            imageVector = SkipNextGlyph,
                            contentDescription = "next track",
                        )
                    }
                }
            }
        }
    }
}
