package lol.djungelskog.applemusic.m3e.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import lol.djungelskog.applemusic.m3e.host.HostBridge
import lol.djungelskog.applemusic.m3e.ui.screens.DiscoverScreen
import lol.djungelskog.applemusic.m3e.ui.screens.PlayingScreen
import lol.djungelskog.applemusic.m3e.ui.screens.QueueScreen

// destinations (d2 §3.1). icons are material-icons-core stand-ins for
// music_note / queue_music / search (only search exists in core); the
// labels carry the destination names and are always visible (§3.1).
private enum class Destination(val label: String, val icon: ImageVector) {
    Playing("playing", Icons.Filled.PlayArrow),
    Queue("queue", Icons.AutoMirrored.Filled.List),
    Discover("discover", Icons.Filled.Search),
}

/**
 * app root (d2 §3). owns the single HostBridge for the whole ui:
 * created with remember, connected/disconnected with the lifecycle via
 * DisposableEffect, state collected from its StateFlow. MainActivity wraps
 * this in M3eTheme; AppRoot itself takes no theme params.
 *
 * chrome: NavigationBar below 600dp, NavigationRail at >= 600dp
 * (BoxWithConstraints, per the brief — no window-size-class dependency).
 * mini-player docks above the bar on queue/discover, or at the content
 * bottom next to the rail, whenever there is a current item (§3.2, §6.1).
 */
@Composable
fun AppRoot() {
    val appContext = LocalContext.current.applicationContext
    val bridge = remember(appContext) { HostBridge(appContext) }
    DisposableEffect(bridge) {
        bridge.connect()
        onDispose { bridge.disconnect() }
    }
    val state by bridge.state.collectAsState()

    var destinationName by rememberSaveable { mutableStateOf(Destination.Playing.name) }
    val destination = Destination.valueOf(destinationName)
    val snackbarHostState = remember { SnackbarHostState() }

    val hasCurrentItem = state.title != null ||
        state.currentIndex in state.queue.indices ||
        state.queue.any { it.isCurrent }
    val showMiniPlayer = destination != Destination.Playing &&
        hasCurrentItem && state.hostInstalled

    val screen: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            if (state.hostVersionOk == false) {
                // d1 § mvp 6: surface the pinned-version mismatch, never hide it.
                Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        text = "built for apple music 7.0.3 — this host version " +
                            "may behave differently.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                when (destination) {
                    Destination.Playing -> PlayingScreen(
                        state = state,
                        bridge = bridge,
                        onGoToDiscover = {
                            destinationName = Destination.Discover.name
                        },
                    )
                    Destination.Queue -> QueueScreen(state = state, bridge = bridge)
                    Destination.Discover -> DiscoverScreen(
                        state = state,
                        bridge = bridge,
                        onNavigateToPlaying = {
                            destinationName = Destination.Playing.name
                        },
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                    Spacer(Modifier.height(12.dp))
                    Destination.entries.forEach { dest ->
                        NavigationRailItem(
                            selected = destination == dest,
                            onClick = { destinationName = dest.name },
                            icon = {
                                Icon(dest.icon, contentDescription = dest.label)
                            },
                            label = { Text(dest.label) },
                            alwaysShowLabel = true,
                        )
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (showMiniPlayer) {
                            MiniPlayer(
                                state = state,
                                bridge = bridge,
                                onOpenPlayer = {
                                    destinationName = Destination.Playing.name
                                },
                            )
                        }
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                    ) { screen() }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column {
                        if (showMiniPlayer) {
                            MiniPlayer(
                                state = state,
                                bridge = bridge,
                                onOpenPlayer = {
                                    destinationName = Destination.Playing.name
                                },
                            )
                        }
                        NavigationBar {
                            Destination.entries.forEach { dest ->
                                NavigationBarItem(
                                    selected = destination == dest,
                                    onClick = { destinationName = dest.name },
                                    icon = {
                                        Icon(dest.icon, contentDescription = dest.label)
                                    },
                                    label = { Text(dest.label) },
                                    alwaysShowLabel = true,
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) { screen() }
            }
        }
    }
}
