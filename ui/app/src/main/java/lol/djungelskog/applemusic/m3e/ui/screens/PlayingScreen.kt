package lol.djungelskog.applemusic.m3e.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import lol.djungelskog.applemusic.m3e.host.HostBridge
import lol.djungelskog.applemusic.m3e.host.NowPlayingUi
import lol.djungelskog.applemusic.m3e.ui.ArtworkImage
import lol.djungelskog.applemusic.m3e.ui.ConnectingState
import lol.djungelskog.applemusic.m3e.ui.DisconnectState
import lol.djungelskog.applemusic.m3e.ui.Handoffs
import lol.djungelskog.applemusic.m3e.ui.MissingHostState
import lol.djungelskog.applemusic.m3e.ui.NothingPlayingState
import lol.djungelskog.applemusic.m3e.ui.PauseGlyph
import lol.djungelskog.applemusic.m3e.ui.SkipNextGlyph
import lol.djungelskog.applemusic.m3e.ui.SkipPreviousGlyph
import lol.djungelskog.applemusic.m3e.ui.formatMs

/**
 * playing destination (d2 §5.1, §6.2–§6.4).
 *
 * fallbacks / deviations, all forced by the shipped bridge + core icons:
 * - pause / skip glyphs come from ui/Glyphs.kt (material-icons-core has no
 *   Pause / SkipNext / SkipPrevious vectors).
 * - favourite / add-to-library / create-station / fab "more actions" menu
 *   (d2 §5.1 items 5–6, §6.5) are not rendered: HostBridge exposes no
 *   favourite or custom-command calls in v1, and d2 §0 says gated controls
 *   are absent, never dead. they return when the bridge grows those calls.
 * - live detection: NowPlayingUi carries no isLive flag, so live is inferred
 *   from durationMs <= 0 while a title is present (plus canSeek == false
 *   gates the scrubber, per d2 §6.2 unavailable cases).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayingScreen(
    state: NowPlayingUi,
    bridge: HostBridge,
    onGoToDiscover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        LargeTopAppBar(
            title = { Text("now playing") },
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
            !state.connected && state.title == null && state.queue.isEmpty() ->
                ConnectingState(bridge)
            state.title == null && state.queue.isEmpty() ->
                NothingPlayingState(bridge = bridge, onGoToDiscover = onGoToDiscover)
            state.title == null -> DisconnectState(bridge)
            else -> NowPlayingContent(state = state, bridge = bridge)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NowPlayingContent(state: NowPlayingUi, bridge: HostBridge) {
    val isLive = state.durationMs <= 0L
    // two-column at >= 600dp wide content (d2 §8), stacked otherwise.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        val wide = maxWidth >= 600.dp
        val artworkSize = when {
            wide -> 420.dp
            maxWidth * 0.72f < 360.dp -> maxWidth * 0.72f
            else -> 360.dp
        }
        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtworkBlock(state = state, sizeDp = artworkSize)
                Spacer(Modifier.width(32.dp))
                Column(modifier = Modifier.weight(1f)) {
                    TitleBlock(state = state, isLive = isLive)
                    Spacer(Modifier.height(24.dp))
                    Scrubber(state = state, bridge = bridge, isLive = isLive)
                    Spacer(Modifier.height(16.dp))
                    Transport(state = state, bridge = bridge, isLive = isLive)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ArtworkBlock(state = state, sizeDp = artworkSize)
                Spacer(Modifier.height(24.dp))
                TitleBlock(state = state, isLive = isLive)
                Spacer(Modifier.height(16.dp))
                Scrubber(state = state, bridge = bridge, isLive = isLive)
                Spacer(Modifier.height(8.dp))
                Transport(state = state, bridge = bridge, isLive = isLive)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ArtworkBlock(state: NowPlayingUi, sizeDp: androidx.compose.ui.unit.Dp) {
    // crossfade on track change (d2 §7); paused artwork desaturates (§5.1.7).
    Crossfade(targetState = state.artworkUri, label = "artwork") { uri ->
        ArtworkImage(
            artworkUri = uri,
            contentDescription = state.title?.let { "artwork for $it" },
            cornerRadius = 32.dp,
            saturation = if (state.isPlaying) 1f else 0.75f,
            modifier = Modifier.size(sizeDp),
        )
    }
}

@Composable
private fun TitleBlock(state: NowPlayingUi, isLive: Boolean) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = state.title ?: "",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            // explicit badge slot (d2 §5.1.3): NowPlayingUi has no explicit
            // flag in v1, so nothing renders here yet -- do not invent one.
        }
        state.artist?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isLive) {
            Spacer(Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                shape = RoundedCornerShape(4.dp),
            ) {
                Text(
                    text = "live",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        } else {
            state.album?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Scrubber(state: NowPlayingUi, bridge: HostBridge, isLive: Boolean) {
    val durationMs = state.durationMs
    if (!state.canSeek || durationMs <= 0L) {
        // live / no-seek: scrubber is replaced, not disabled (d2 §6.2, §6.4).
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isLive) "live stream" else "seeking isn't available for this stream.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    // material3 1.5.0 stateful slider (verified against the 1.5.0 sources:
    // SliderState(value, steps, trackRange); onValueChangeFinished lives on
    // the Slider composable, not the state -- d2 §6.2's snippet predates that).
    val sliderState = remember(durationMs) {
        SliderState(
            value = state.positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
            steps = 0,
            trackRange = 0f..durationMs.toFloat(),
        )
    }
    // scrub lockout (d2 §6.2): host position never writes into the slider
    // while the user is dragging it.
    LaunchedEffect(state.positionMs) {
        if (!sliderState.isDragging) {
            sliderState.value =
                state.positionMs.toFloat().coerceIn(0f, durationMs.toFloat())
        }
    }

    var showTotal by remember { mutableStateOf(false) }
    val shownMs = sliderState.value.toLong()

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            state = sliderState,
            onValueChange = { sliderState.value = it },
            onValueChangeFinished = { bridge.seekTo(sliderState.value.toLong()) },
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "seek"
                    stateDescription = formatMs(shownMs)
                },
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = formatMs(shownMs),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (showTotal) {
                    formatMs(durationMs)
                } else {
                    "-" + formatMs((durationMs - shownMs).coerceAtLeast(0L))
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { showTotal = !showTotal }
                    .padding(4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Transport(state: NowPlayingUi, bridge: HostBridge, isLive: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (state.canSkipPrev) {
                IconButton(
                    onClick = { bridge.previous() },
                    enabled = !state.isBuffering, // visible-but-disabled only here (d2 §6.3)
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        imageVector = SkipPreviousGlyph,
                        contentDescription = "previous track",
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { bridge.playPause() },
                modifier = Modifier.size(72.dp),
            ) {
                if (state.isBuffering) {
                    ContainedLoadingIndicator(modifier = Modifier.size(36.dp))
                } else if (state.isPlaying) {
                    Icon(
                        imageVector = PauseGlyph,
                        contentDescription = "pause",
                        modifier = Modifier.size(36.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "play",
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (state.canSkipNext) {
                IconButton(
                    onClick = { bridge.next() },
                    enabled = !state.isBuffering,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        imageVector = SkipNextGlyph,
                        contentDescription = "next track",
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }

        if (state.canSeek && !isLive) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(
                    onClick = { bridge.seekBy(-30_000L) },
                    modifier = Modifier.size(56.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "back 30 seconds",
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { scaleX = -1f }, // mirror = counter-clockwise
                        )
                        Text("30", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.width(24.dp))
                IconButton(
                    onClick = { bridge.seekBy(30_000L) },
                    modifier = Modifier.size(56.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "forward 30 seconds",
                            modifier = Modifier.size(22.dp),
                        )
                        Text("30", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        // shuffle / repeat toggles (d2 §5.1.5, §6.3). text-labelled
        // ToggleButtons: material-icons-core has no shuffle/repeat glyphs,
        // and the label doubles as the state announcement (§8 repeat modes).
        // state is always read back from the player via `state`, never local.
        val repeatDescription = when (state.repeatMode) {
            1 -> "repeat one"
            2 -> "repeat all"
            else -> "repeat off"
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleButton(
                checked = state.shuffle,
                onCheckedChange = { bridge.toggleShuffle() },
                modifier = Modifier.semantics {
                    contentDescription = if (state.shuffle) "shuffle on" else "shuffle off"
                    stateDescription = if (state.shuffle) "on" else "off"
                },
            ) {
                Text("shuffle")
            }
            ToggleButton(
                checked = state.repeatMode != 0,
                onCheckedChange = { bridge.cycleRepeat() },
                modifier = Modifier.semantics {
                    contentDescription = repeatDescription
                    stateDescription = repeatDescription
                },
            ) {
                Text(
                    when (state.repeatMode) {
                        1 -> "repeat one"
                        2 -> "repeat all"
                        else -> "repeat"
                    }
                )
            }
        }
        if (state.isBuffering) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "buffering…",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = "buffering" },
            )
        }
    }
}
