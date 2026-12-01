package lol.djungelskog.applemusic.m3e.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lol.djungelskog.applemusic.m3e.host.HostBridge
import lol.djungelskog.applemusic.m3e.host.NowPlayingUi
import lol.djungelskog.applemusic.m3e.ui.ArtworkImage
import lol.djungelskog.applemusic.m3e.ui.ConnectingState
import lol.djungelskog.applemusic.m3e.ui.Handoffs
import lol.djungelskog.applemusic.m3e.ui.MissingHostState
import lol.djungelskog.applemusic.m3e.ui.formatMs

/**
 * queue destination (d2 §5.2): session timeline, current highlighted,
 * tap -> playQueueItem(index).
 *
 * not rendered (bridge-gated, d2 §0 "absent, never dead"): remove /
 * clear-up-next / drag-reorder — HostBridge v1 has no queue-mutation calls
 * and d2 §5.2 itself holds reorder until the move-target enum is decoded.
 * rows are keyed by timeline index, which the bridge re-derives per item.
 */
@Composable
fun QueueScreen(
    state: NowPlayingUi,
    bridge: HostBridge,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("queue") },
            actions = {
                IconButton(onClick = { bridge.openDeepLink(Handoffs.HOME) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "open in apple music",
                    )
                }
            },
        )

        when {
            !state.hostInstalled -> MissingHostState(bridge)
            !state.connected && state.queue.isEmpty() -> ConnectingState(bridge)
            state.queue.isEmpty() -> QueueEmptyState()
            else -> {
                Text(
                    text = if (state.queue.size == 1) {
                        "1 song · up next is empty"
                    } else {
                        "${state.queue.size} songs"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.queue, key = { it.index }) { item ->
                        val isCurrent = item.isCurrent || item.index == state.currentIndex
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                val supporting = listOfNotNull(item.artist, item.album)
                                    .joinToString(" • ")
                                if (supporting.isNotEmpty()) {
                                    Text(
                                        text = supporting,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            leadingContent = {
                                ArtworkImage(
                                    artworkUri = item.artworkUri,
                                    contentDescription = null,
                                    cornerRadius = 8.dp,
                                    modifier = Modifier.size(48.dp),
                                )
                            },
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = if (state.isPlaying) {
                                                Icons.Filled.PlayArrow
                                            } else {
                                                Icons.AutoMirrored.Filled.List
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    if (item.durationMs > 0L) {
                                        Text(
                                            text = formatMs(item.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                    }
                                }
                            },
                            colors = ListItemDefaults.colors(
                                containerColor = if (isCurrent) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { bridge.playQueueItem(item.index) }
                                .semantics(mergeDescendants = true) {
                                    contentDescription = if (isCurrent) {
                                        "now playing: ${item.title}"
                                    } else {
                                        "play ${item.title}" +
                                            (item.artist?.let { " by $it" } ?: "")
                                    }
                                },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueEmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.List,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "nothing in the queue",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "play something from discover or in apple music.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
