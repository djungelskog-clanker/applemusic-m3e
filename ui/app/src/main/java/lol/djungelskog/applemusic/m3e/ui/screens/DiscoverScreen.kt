package lol.djungelskog.applemusic.m3e.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lol.djungelskog.applemusic.m3e.host.HostBridge
import lol.djungelskog.applemusic.m3e.host.NowPlayingUi
import lol.djungelskog.applemusic.m3e.ui.Handoffs
import lol.djungelskog.applemusic.m3e.ui.MissingHostState

private data class Shortcut(
    val label: String,
    val subtitle: String,
    val url: String,
    val icon: ImageVector,
)

// d2 §5.5 handoff grid. icons are the closest material-icons-core glyphs
// (core has no Explore / Radio / LibraryMusic / History vectors); labels and
// subtitles carry the meaning, icons are decorative.
private val Shortcuts = listOf(
    Shortcut("listen now", "home, made for you", Handoffs.HOME, Icons.Filled.Home),
    Shortcut("browse", "new music and charts", Handoffs.NEW, Icons.Filled.Star),
    Shortcut("radio", "stations and live radio", Handoffs.RADIO, Icons.Filled.PlayArrow),
    Shortcut("library", "your music", Handoffs.LIBRARY, Icons.AutoMirrored.Filled.List),
    Shortcut("search", "find anything in apple music", Handoffs.SEARCH, Icons.Filled.Search),
    Shortcut("replay", "your year in music", Handoffs.REPLAY, Icons.Filled.Refresh),
)

/**
 * discover destination (d2 §5.3–§5.5): a launcher, honestly.
 * native play-by-search + play-by-link/id through the bridge, handoff
 * shortcut grid for everything browsable. no fake result lists (d2 §0).
 *
 * split-button (d2 §5.3) fallback: a filled play Button plus an
 * "open in apple music" OutlinedButton instead of SplitButtonLayout --
 * same two actions, stable api, noted in the job report. queue-replacement
 * confirms (d2 §5.3) are handled bridge/host-side semantics in v1: the
 * bridge calls replace the queue, and success lands on playing.
 *
 * recent searches are in-memory for the session (d2 §5.3 wants local
 * persistence; that needs the s1 storage layer, so the list is one
 * remember{} away from a datastore swap and is labelled as ours).
 */
@Composable
fun DiscoverScreen(
    state: NowPlayingUi,
    bridge: HostBridge,
    onNavigateToPlaying: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text("discover") })

        if (!state.hostInstalled) {
            MissingHostState(bridge)
            return@Column
        }

        var query by rememberSaveable { mutableStateOf("") }
        var linkText by rememberSaveable { mutableStateOf("") }
        var linkError by remember { mutableStateOf<String?>(null) }
        var recents by remember { mutableStateOf<List<String>>(emptyList()) }

        fun submitSearch() {
            val q = query.trim()
            if (q.isEmpty()) return
            recents = (listOf(q) + recents.filterNot { it.equals(q, ignoreCase = true) })
                .take(8)
            bridge.playSearch(q)
            onNavigateToPlaying()
        }

        fun submitLink() {
            val text = linkText.trim()
            if (text.isEmpty()) return
            val accepted = bridge.playByIdOrLink(text)
            if (accepted) {
                linkError = null
                onNavigateToPlaying()
            } else {
                linkError = "couldn't play that — check the link or id, " +
                    "or open it in apple music instead."
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.title == null) {
                item {
                    Text(
                        text = "nothing playing yet — start something here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // --- play by search (d2 §5.3) ---------------------------------
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("song, artist or album") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        },
                        singleLine = true,
                        shape = TextFieldDefaults.roundedShape,
                        colors = TextFieldDefaults.tonalColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { submitSearch() },
                            enabled = query.isNotBlank(),
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("play top result")
                        }
                        OutlinedButton(
                            onClick = { bridge.openDeepLink(Handoffs.SEARCH) },
                        ) {
                            Text("open search in apple music")
                        }
                    }
                    Text(
                        text = "search plays the top result and replaces your current queue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // --- play a pasted link / store id (d2 §5.4) -------------------
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "play a link or id",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    TextField(
                        value = linkText,
                        onValueChange = {
                            linkText = it
                            linkError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("music.apple.com link or store id") },
                        leadingIcon = {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        },
                        singleLine = true,
                        isError = linkError != null,
                        supportingText = linkError?.let { error ->
                            {
                                Text(
                                    text = error,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        shape = TextFieldDefaults.roundedShape,
                        colors = TextFieldDefaults.tonalColors(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitLink() }),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { submitLink() },
                            enabled = linkText.isNotBlank(),
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("play")
                        }
                        OutlinedButton(
                            onClick = {
                                val text = linkText.trim()
                                if (text.startsWith("http")) {
                                    bridge.openDeepLink(text)
                                } else {
                                    bridge.openDeepLink(Handoffs.HOME)
                                }
                            },
                            enabled = linkText.isNotBlank(),
                        ) {
                            Text("open instead")
                        }
                    }
                }
            }

            // --- handoff shortcut grid (d2 §5.5) ---------------------------
            item {
                Text(
                    text = "open in apple music",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            items(Shortcuts.chunked(2)) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { shortcut ->
                        ElevatedCard(
                            onClick = { bridge.openDeepLink(shortcut.url) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 72.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = shortcut.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = shortcut.label,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = shortcut.subtitle + " · opens in apple music",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            item {
                // station is a play route (autoplays host-side) -- labelled (d2 §5.5).
                ElevatedCard(
                    onClick = { bridge.openDeepLink(Handoffs.MY_STATION) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "my station",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "plays in apple music",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // --- your recent searches (d2 §5.3, local only) ----------------
            if (recents.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "your recent searches",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        TextButton(onClick = { recents = emptyList() }) {
                            Text("clear all")
                        }
                    }
                }
                items(recents) { recent ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = recent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Filled.Refresh, contentDescription = null)
                        },
                        trailingContent = {
                            IconButton(
                                onClick = {
                                    recents = recents.filterNot { it == recent }
                                },
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "forget $recent",
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                query = recent
                                bridge.playSearch(recent)
                                onNavigateToPlaying()
                            }
                            .heightIn(min = 48.dp),
                    )
                }
            }
        }
    }
}
