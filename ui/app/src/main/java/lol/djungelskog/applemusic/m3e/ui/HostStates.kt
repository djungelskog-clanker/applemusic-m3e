package lol.djungelskog.applemusic.m3e.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import lol.djungelskog.applemusic.m3e.host.HostBridge

// shared connection states (d2 §5.0). every screen renders these in its own
// body so the user is never stuck on a dead tab; navigation stays enabled.
//
// fallback note: Icons.Filled.CloudOff / Error from the d2 icon list are not
// in material-icons-core, so Warning stands in for both state icons here.

@Composable
fun MissingHostState(bridge: HostBridge, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "apple music isn't available",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "the original app could not be found on this device.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { bridge.connect() }) { Text("try again") }
        TextButton(onClick = { bridge.openDeepLink(Handoffs.APPLE_MUSIC_WEB) }) {
            Text("open apple music")
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectingState(bridge: HostBridge, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        LoadingIndicator()
        Spacer(Modifier.height(16.dp))
        Text(
            text = "connecting to apple music…",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        // d2 §5.0.2: the host may need a foreground nudge before it binds.
        TextButton(onClick = { bridge.openDeepLink(Handoffs.HOME) }) {
            Text("open apple music instead")
        }
    }
}

@Composable
fun DisconnectState(bridge: HostBridge, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "connection to apple music was lost",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = { bridge.connect() }) { Text("reconnect") }
        TextButton(onClick = { bridge.openDeepLink(Handoffs.HOME) }) {
            Text("open apple music")
        }
    }
}

/** d2 §5.0.3: connected, but nothing queued yet. */
@Composable
fun NothingPlayingState(
    bridge: HostBridge,
    onGoToDiscover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ArtworkImage(
            artworkUri = null,
            contentDescription = null,
            cornerRadius = 32.dp,
            modifier = Modifier.size(200.dp),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "nothing playing",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "start something in apple music, or play a search from discover.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(onClick = onGoToDiscover) { Text("go to discover") }
        TextButton(onClick = { bridge.openDeepLink(Handoffs.HOME) }) {
            Text("open apple music")
        }
    }
}
