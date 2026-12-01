package lol.djungelskog.applemusic.m3e.host

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.Executor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one module that talks to the unmodified Apple Music host
 * (`com.apple.android.music`, pinned 7.0.3 / versionCode 1626) from outside.
 *
 * Per D1 § bridge apis:
 *  - plain media3 [MediaController] (never MediaLibraryController: no library
 *    root is requested, so the host allowlist in r2 §1 is never hit),
 *  - transport/state only through the standard [Player] api, always gated on
 *    `availableCommands` (the host masks seek/skip/shuffle for live radio),
 *  - play-by-store-id via `setMediaItem(mediaId = adamId)`,
 *  - play-by-search via the host MainActivity MEDIA_PLAY_FROM_SEARCH intent,
 *    with a session RequestMetadata.searchQuery fallback,
 *  - browse via package-pinned deep links into the host's own screens,
 *  - artwork via metadata uri -> ArtworkProvider -> WidgetImageProvider.
 *
 * No reflection, no host classes, and none of the raw destructive
 * MediaPlaybackService start intents from r2 §4 (ACTION_LOGOUT/KILL_SERVICE
 * are never fired).
 *
 * Threading: all controller interaction happens on the main thread (the
 * controller is built on the main looper, listeners fire there, and the
 * position poller is a main-thread Handler). Call every public method from
 * the main thread, as Compose UI code naturally does.
 */
@OptIn(UnstableApi::class)
class HostBridge(context: Context) {

    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mainExecutor = Executor { command -> mainHandler.post(command) }

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    /** Play requests made before the controller finished connecting. */
    private var pendingStoreId: String? = null
    private var pendingSearchQuery: String? = null

    private val _state = MutableStateFlow(currentHostSnapshot(connected = false))
    val state: StateFlow<NowPlayingUi> = _state.asStateFlow()

    // ------------------------------------------------------------------ //
    // connection lifecycle
    // ------------------------------------------------------------------ //

    /** Idempotent: safe to call from every recomposition / onStart. */
    fun connect() {
        if (controller != null || controllerFuture != null) return
        publish() // refresh installed/version honesty even if connect fails
        val token = SessionToken(
            appContext,
            ComponentName(AppleMusicHost.PACKAGE, AppleMusicHost.SERVICE_CLASS),
        )
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (controllerFuture !== future) return@addListener // disconnected meanwhile
                val built = try {
                    future.get()
                } catch (e: Exception) {
                    // Host not installed / service refused / process died:
                    // surface the honest disconnected state, never hang.
                    controllerFuture = null
                    publish()
                    return@addListener
                }
                controller = built
                built.addListener(playerListener)
                publish()
                startPolling()
                // Flush a play request that arrived while connecting.
                pendingStoreId?.let { id ->
                    pendingStoreId = null
                    playStoreId(id)
                } ?: pendingSearchQuery?.let { q ->
                    pendingSearchQuery = null
                    playViaSessionSearch(q)
                }
            },
            mainExecutor,
        )
    }

    /** Releases the controller and its future; state drops to disconnected. */
    fun disconnect() {
        stopPolling()
        pendingStoreId = null
        pendingSearchQuery = null
        controller?.let { c ->
            try {
                c.removeListener(playerListener)
            } catch (_: Exception) {
            }
        }
        val future = controllerFuture
        controller = null
        controllerFuture = null
        try {
            // Canonical media3 pattern: releaseFuture also releases a
            // controller that has already been delivered by the future.
            // (controller is only ever set alongside a tracked future.)
            if (future != null) MediaController.releaseFuture(future)
        } catch (_: Exception) {
        }
        _state.value = currentHostSnapshot(connected = false)
    }

    // ------------------------------------------------------------------ //
    // transport
    // ------------------------------------------------------------------ //

    fun playPause() {
        val c = controller ?: return
        try {
            if (c.isPlaying) {
                c.pause()
            } else {
                if (c.playbackState == Player.STATE_IDLE && c.mediaItemCount > 0) c.prepare()
                c.play()
            }
        } catch (_: Exception) {
            publish()
        }
        publish()
    }

    fun next() {
        val c = controller ?: return
        try {
            when {
                c.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) -> c.seekToNextMediaItem()
                c.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT) -> c.seekToNext()
            }
        } catch (_: Exception) {
        }
        publish()
    }

    fun previous() {
        val c = controller ?: return
        try {
            when {
                c.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) -> c.seekToPreviousMediaItem()
                c.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS) -> c.seekToPrevious()
            }
        } catch (_: Exception) {
        }
        publish()
    }

    fun seekTo(ms: Long) {
        val c = controller ?: return
        try {
            if (!c.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)) return
            val duration = c.duration
            var target = ms.coerceAtLeast(0L)
            if (duration != C.TIME_UNSET && duration > 0) target = target.coerceAtMost(duration)
            c.seekTo(target)
        } catch (_: Exception) {
        }
        publish()
    }

    /** Used for the ±30s buttons (mirrors the host's own 30s actions, via seekTo). */
    fun seekBy(deltaMs: Long) {
        val c = controller ?: return
        try {
            seekTo(c.currentPosition + deltaMs)
        } catch (_: Exception) {
        }
    }

    fun toggleShuffle() {
        val c = controller ?: return
        try {
            if (c.isCommandAvailable(Player.COMMAND_SET_SHUFFLE_MODE)) {
                c.setShuffleModeEnabled(!c.shuffleModeEnabled)
            }
        } catch (_: Exception) {
        }
        publish()
    }

    /** Cycles off -> all -> one -> off. */
    fun cycleRepeat() {
        val c = controller ?: return
        try {
            if (!c.isCommandAvailable(Player.COMMAND_SET_REPEAT_MODE)) return
            val nextMode = when (c.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            c.setRepeatMode(nextMode)
        } catch (_: Exception) {
        }
        publish()
    }

    fun playQueueItem(index: Int) {
        val c = controller ?: return
        try {
            if (index < 0 || index >= c.mediaItemCount) return
            when {
                c.isCommandAvailable(Player.COMMAND_SEEK_TO_DEFAULT_POSITION) ->
                    c.seekToDefaultPosition(index)
                c.isCommandAvailable(Player.COMMAND_SEEK_TO_MEDIA_ITEM) ->
                    c.seekTo(index, 0L)
                else -> return
            }
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        } catch (_: Exception) {
        }
        publish()
    }

    // ------------------------------------------------------------------ //
    // play something now
    // ------------------------------------------------------------------ //

    /**
     * Parses a `music.apple.com` / `apple-music://` link or a bare store
     * (adam) id and plays it via `setMediaItem` (r2 §2c store-id fallthrough).
     *
     * Accepts: bare digits, `…/album/{slug}/{id}` (with `?i={songId}` winning),
     * `…/song/…/{id}`, `…/playlist/…/{pl.…}`, `…/station/…/{ra.…}`,
     * `…/artist/…/{id}`, and the same shapes without a slug.
     *
     * @return false when nothing playable could be extracted — the caller can
     * then offer the input as a deep link via [openDeepLink] instead (D1).
     */
    fun playByIdOrLink(input: String): Boolean {
        val storeId = extractStoreId(input) ?: return false
        val c = controller
        if (c == null) {
            pendingStoreId = storeId
            connect()
        } else {
            playStoreId(storeId)
        }
        return true
    }

    /**
     * "Play by search": fires the host's MEDIA_PLAY_FROM_SEARCH handling
     * (r2 §3, MainActivity) so the host searches and plays the top hit.
     * Falls back to a session `RequestMetadata.searchQuery` item if the
     * intent cannot be delivered.
     */
    fun playSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val intent = Intent(AppleMusicHost.ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            component = ComponentName(AppleMusicHost.PACKAGE, AppleMusicHost.MAIN_ACTIVITY_CLASS)
            // The host handler reads getStringExtra("query"); SearchManager.QUERY
            // is the standard "user_query" extra it also understands.
            putExtra("query", q)
            putExtra(SearchManager.QUERY, q)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val delivered = try {
            appContext.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
        if (!delivered) {
            val c = controller
            if (c == null) {
                pendingSearchQuery = q
                connect()
            } else {
                playViaSessionSearch(q)
            }
        }
    }

    /**
     * Opens a host screen/content page (r2 §3 route table). [path] may be a
     * full `https://music.apple.com/…` or `apple-music://…` url, a bare
     * `music.apple.com/…` string, or a route like `"album/123"` / `"/foryou"`.
     * The intent is package-pinned so a browser never intercepts it; on
     * failure the `apple-music://` equivalent is tried.
     */
    fun openDeepLink(path: String) {
        val raw = path.trim()
        if (raw.isEmpty()) return
        val httpsUri: Uri = when {
            raw.startsWith("https://") || raw.startsWith("http://") -> Uri.parse(raw)
            raw.startsWith("apple-music://") || raw.startsWith("apple-musics://") -> {
                // Normalise custom scheme to https for the primary attempt.
                val rest = raw.substringAfter("://").trimStart('/')
                Uri.parse("https://music.apple.com/$rest")
            }
            raw.startsWith("music.apple.com/") -> Uri.parse("https://$raw")
            else -> Uri.parse("https://music.apple.com/${raw.trimStart('/')}")
        }
        val view = Intent(Intent.ACTION_VIEW, httpsUri).apply {
            setPackage(AppleMusicHost.PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            appContext.startActivity(view)
            return
        } catch (_: Exception) {
            // fall through to the custom-scheme form
        }
        val appleMusicUri = Uri.Builder()
            .scheme("apple-music")
            .appendEncodedPath(httpsUri.encodedPath?.trimStart('/').orEmpty())
            .encodedQuery(httpsUri.encodedQuery)
            .build()
        try {
            appContext.startActivity(
                Intent(Intent.ACTION_VIEW, appleMusicUri).apply {
                    setPackage(AppleMusicHost.PACKAGE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        } catch (_: Exception) {
            // Host missing/unreachable: a launcher, not a crash. UI surfaces
            // hostInstalled separately.
        }
    }

    // ------------------------------------------------------------------ //
    // artwork (D1 priority chain)
    // ------------------------------------------------------------------ //

    /**
     * Resolves one artwork url in D1 priority order:
     *  1. the session metadata uri itself ([remoteUrl], a remote http(s) url
     *     as published in `MediaMetadata.artworkUri`), returned as-is;
     *  2. `ArtworkContentProvider`:
     *     `content://com.apple.android.music.provider.ArtworkProvider/library/<contentType>/<persistentId>`
     *     (exported, no permission, r2 §5);
     *  3. `WidgetImageProvider` image proxy wrapping an otherwise-unusable
     *     [remoteUrl] (e.g. protocol-relative), r2 §5.
     *
     * The session bridge does not receive the host's artwork `token`, so the
     * provider uri is built without `?token=/trackPid=`; the provider fetches
     * on a cache miss without them (r2 §5). Returns null when no source is
     * usable — the UI then falls back to a placeholder (joe colours etc.).
     *
     * [contentType] is best-effort: the bridge feeds it from the
     * `METADATA_KEY_MEDIA_ITEM_TYPE` extra, whose mapping onto the provider's
     * contentType int is not runtime-confirmed (host library code uses its own
     * contentType, preferring the collection id with type 3 for albums).
     * The remote-url tier therefore wins whenever the host published one.
     */
    fun artworkUrl(persistentId: Long?, contentType: Int?, remoteUrl: String?): String? {
        val remote = remoteUrl?.trim()?.takeIf { it.isNotEmpty() }
        // 1) metadata uri, directly loadable.
        if (remote != null && (remote.startsWith("https://") || remote.startsWith("http://") ||
                remote.startsWith("content://") || remote.startsWith("file://"))
        ) {
            return remote
        }
        // 2) ArtworkProvider by persistent id.
        if (persistentId != null && persistentId != 0L && contentType != null) {
            return Uri.Builder()
                .scheme("content")
                .authority(AppleMusicHost.ARTWORK_PROVIDER_AUTHORITY)
                .appendPath("library")
                .appendPath(contentType.toString())
                .appendPath(persistentId.toString())
                .build()
                .toString()
        }
        // 3) WidgetImageProvider proxy for a remote url we could not return
        // directly (protocol-relative or scheme-less).
        if (remote != null) {
            val normalised = if (remote.startsWith("//")) "https:$remote" else remote
            return Uri.Builder()
                .scheme("content")
                .authority(AppleMusicHost.WIDGET_IMAGE_PROVIDER_AUTHORITY)
                .appendPath("image")
                .appendQueryParameter("url", normalised)
                .appendQueryParameter("size", "540")
                .build()
                .toString()
        }
        return null
    }

    // ------------------------------------------------------------------ //
    // internals
    // ------------------------------------------------------------------ //

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            publish()
            if (isPlaying) startPolling() else publish()
        }

        override fun onPlaybackStateChanged(playbackState: Int) = publish()
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = publish()
        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = publish()
        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = publish()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = publish()
        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) = publish()
        override fun onRepeatModeChanged(repeatMode: Int) = publish()
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = publish()
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) = publish()

        override fun onPlayerError(error: androidx.media3.common.PlaybackException) = publish()
        override fun onPlayerErrorChanged(error: androidx.media3.common.PlaybackException?) = publish()
    }

    private val pollRunnable = object : Runnable {
        override fun run() {
            val c = controller ?: return
            try {
                if (!c.isPlaying) {
                    publish()
                    return // loop restarts from onIsPlayingChanged/connect
                }
                // Cheap path: only the position moves between full snapshots.
                _state.value = _state.value.copy(
                    positionMs = c.currentPosition.coerceAtLeast(0L),
                    isPlaying = true,
                )
            } catch (_: Exception) {
                publish()
                return
            }
            mainHandler.postDelayed(this, POSITION_POLL_MS)
        }
    }

    private fun startPolling() {
        mainHandler.removeCallbacks(pollRunnable)
        mainHandler.post(pollRunnable)
    }

    private fun stopPolling() {
        mainHandler.removeCallbacks(pollRunnable)
    }

    private fun publish() {
        _state.value = snapshot()
    }

    private fun playStoreId(storeId: String) {
        val c = controller ?: run {
            pendingStoreId = storeId
            connect()
            return
        }
        try {
            // r2 §2c: a non-auto mediaId falls through to the host's
            // StorePlaybackQueueItemProvider and plays if entitled.
            c.setMediaItem(MediaItem.Builder().setMediaId(storeId).build())
            c.prepare()
            c.play()
        } catch (_: Exception) {
        }
        publish()
    }

    private fun playViaSessionSearch(query: String) {
        val c = controller ?: run {
            pendingSearchQuery = query
            connect()
            return
        }
        try {
            // r2 §2c voice-search path: requestMetadata.searchQuery.
            val item = MediaItem.Builder()
                .setRequestMetadata(
                    MediaItem.RequestMetadata.Builder().setSearchQuery(query).build(),
                )
                .build()
            c.setMediaItem(item)
            c.prepare()
            c.play()
        } catch (_: Exception) {
        }
        publish()
    }

    // --- snapshot building ---

    private fun snapshot(): NowPlayingUi {
        val c = controller ?: return currentHostSnapshot(connected = false)
        return try {
            buildSnapshot(c)
        } catch (_: Exception) {
            // Controller died mid-read (host process gone): report honestly.
            currentHostSnapshot(connected = false)
        }
    }

    private fun buildSnapshot(c: MediaController): NowPlayingUi {
        val (installed, versionOk) = hostStatus()
        val currentIndex = if (c.mediaItemCount > 0) c.currentMediaItemIndex else -1
        val currentItem = c.currentMediaItem
        val currentMeta = currentItem?.mediaMetadata
        val currentExtras = currentMeta?.extras
        val isLive = extraBoolean(currentExtras, AppleMusicExtras.METADATA_KEY_IS_LIVE_RADIO_STATION) == true

        val queue = ArrayList<QueueItemUi>(c.mediaItemCount)
        for (i in 0 until c.mediaItemCount) {
            val item = try {
                c.getMediaItemAt(i)
            } catch (_: Exception) {
                null
            } ?: continue
            queue += item.toQueueItemUi(
                index = i,
                isCurrent = i == currentIndex,
                currentDurationMs = if (i == currentIndex) safeDuration(c) else 0L,
            )
        }

        val duration = safeDuration(c)
        val canSeekByCommand = c.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
        val canNextByCommand = c.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) ||
            c.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT)
        val canPrevByCommand = c.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) ||
            c.isCommandAvailable(Player.COMMAND_SEEK_TO_PREVIOUS)

        return NowPlayingUi(
            connected = true,
            hostInstalled = installed,
            hostVersionOk = versionOk,
            isPlaying = c.isPlaying,
            isBuffering = c.playbackState == Player.STATE_BUFFERING,
            title = currentMeta?.title?.toString()?.takeIf { it.isNotBlank() },
            artist = currentMeta?.artist?.toString()?.takeIf { it.isNotBlank() },
            album = currentMeta?.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            artworkUri = artworkUrl(
                persistentId = extraLong(currentExtras, AppleMusicExtras.METADATA_KEY_PERSISTENT_ID),
                contentType = extraInt(currentExtras, AppleMusicExtras.METADATA_KEY_MEDIA_ITEM_TYPE),
                remoteUrl = currentMeta?.artworkUri?.toString(),
            ),
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = duration,
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
            // The host capability mask already disables these for live radio;
            // the explicit live extra is belt-and-braces (D1 § mvp 1).
            canSeek = canSeekByCommand && !isLive,
            canSkipNext = canNextByCommand && !isLive,
            canSkipPrev = canPrevByCommand && !isLive,
            queue = queue,
            currentIndex = currentIndex,
        )
    }

    private fun MediaItem.toQueueItemUi(index: Int, isCurrent: Boolean, currentDurationMs: Long): QueueItemUi {
        val meta = mediaMetadata
        val extras = meta.extras
        val metaDuration = meta.durationMs?.takeIf { it > 0 } ?: 0L
        return QueueItemUi(
            index = index,
            mediaId = extraString(extras, AppleMusicExtras.METADATA_KEY_MEDIA_ID)
                ?: mediaId.takeIf { it.isNotBlank() },
            title = meta.title?.toString()?.takeIf { it.isNotBlank() }
                ?: extraString(extras, AppleMusicExtras.METADATA_KEY_MEDIA_ID)
                ?: "",
            artist = meta.artist?.toString()?.takeIf { it.isNotBlank() },
            album = meta.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            durationMs = when {
                metaDuration > 0 -> metaDuration
                isCurrent -> currentDurationMs
                else -> 0L
            },
            artworkUri = artworkUrl(
                persistentId = extraLong(extras, AppleMusicExtras.METADATA_KEY_PERSISTENT_ID),
                contentType = extraInt(extras, AppleMusicExtras.METADATA_KEY_MEDIA_ITEM_TYPE),
                remoteUrl = meta.artworkUri?.toString(),
            ),
            isCurrent = isCurrent,
        )
    }

    private fun safeDuration(c: MediaController): Long {
        val d = try {
            c.duration
        } catch (_: Exception) {
            C.TIME_UNSET
        }
        return if (d == C.TIME_UNSET || d < 0) 0L else d
    }

    // --- host presence / version ---

    private fun currentHostSnapshot(connected: Boolean): NowPlayingUi {
        val (installed, versionOk) = hostStatus()
        return NowPlayingUi.disconnected(hostInstalled = installed, hostVersionOk = versionOk)
    }

    /** (installed, versionOk) — best-effort, never throws. */
    private fun hostStatus(): Pair<Boolean, Boolean?> {
        return try {
            val info = appContext.packageManager.getPackageInfo(AppleMusicHost.PACKAGE, 0)
            val ok = info.longVersionCode == AppleMusicHost.PINNED_VERSION_CODE ||
                info.versionName == AppleMusicHost.PINNED_VERSION_NAME
            true to ok
        } catch (_: PackageManager.NameNotFoundException) {
            false to null
        } catch (_: Exception) {
            // Installed state indeterminate (e.g. package visibility): report
            // not-installed styling only via connected state; version unknown.
            false to null
        }
    }

    // --- extras helpers: unknown/absent/wrong-typed = null, never an error ---

    private fun extraString(extras: Bundle?, key: String): String? {
        if (extras == null || !extras.containsKey(key)) return null
        return try {
            extras.getString(key)?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun extraLong(extras: Bundle?, key: String): Long? {
        if (extras == null || !extras.containsKey(key)) return null
        return try {
            extras.getLong(key, 0L).takeIf { it != 0L }
        } catch (_: Exception) {
            null
        }
    }

    private fun extraInt(extras: Bundle?, key: String): Int? {
        if (extras == null || !extras.containsKey(key)) return null
        return try {
            extras.getInt(key, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }
        } catch (_: Exception) {
            null
        }
    }

    private fun extraBoolean(extras: Bundle?, key: String): Boolean? {
        if (extras == null || !extras.containsKey(key)) return null
        return try {
            extras.getBoolean(key, false)
        } catch (_: Exception) {
            null
        }
    }

    // --- link / id parsing ---

    private fun extractStoreId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        // Bare adam id (songs/albums/artists are numeric; playlists/stations
        // also appear bare as pl.… / ra.… when shared from the host).
        if (trimmed.all { it.isDigit() }) return trimmed
        if (trimmed.startsWith("pl.") || trimmed.startsWith("ra.")) return trimmed

        val uri = try {
            Uri.parse(trimmed)
        } catch (_: Exception) {
            return null
        }
        // ?i={songId} inside an album link wins: it names the exact song.
        uri.getQueryParameter("i")?.takeIf { it.all { ch -> ch.isDigit() } }?.let { return it }

        val segments = uri.pathSegments
        if (segments.isEmpty()) return null
        val playableKinds = setOf("album", "song", "playlist", "station", "artist", "music-video")
        val kindIndex = segments.indexOfFirst { it in playableKinds }
        // The id is the last segment when it looks like an id, wherever the
        // route keyword sits (slug may be present or absent, and a storefront
        // prefix like /us/ may precede the keyword).
        val last = segments.last()
        val lastLooksLikeId = last.all { it.isDigit() } || last.startsWith("pl.") || last.startsWith("ra.")
        if (kindIndex >= 0) {
            if (lastLooksLikeId) return last
            // /album/{id} with no slug, or keyword directly followed by id.
            val afterKind = segments.getOrNull(kindIndex + 1)
            if (afterKind != null && (afterKind.all { it.isDigit() } ||
                    afterKind.startsWith("pl.") || afterKind.startsWith("ra."))
            ) {
                return afterKind
            }
            return null
        }
        // No recognised route keyword: only accept a trailing numeric id.
        return last.takeIf { it.all { ch -> ch.isDigit() } }
    }

    companion object {
        private const val POSITION_POLL_MS = 500L
    }
}
