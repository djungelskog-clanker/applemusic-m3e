package lol.djungelskog.applemusic.m3e.host

/**
 * UI-facing snapshot types for the Apple Music host bridge.
 *
 * These are deliberately plain, immutable values: S3 (Compose UI) renders
 * exactly what is in here and never talks to media3 types directly.
 */

/** One row of the host session queue/timeline. */
data class QueueItemUi(
    /** Index into the session timeline; pass back to [HostBridge.playQueueItem]. */
    val index: Int,
    /** Store (adam) id when known (Apple `METADATA_KEY_MEDIA_ID` extra, else media3 mediaId). */
    val mediaId: String?,
    val title: String,
    val artist: String?,
    val album: String?,
    /** 0 when the host did not publish a duration for this item. */
    val durationMs: Long,
    /** Already resolved through the D1 artwork priority chain; load with Coil. */
    val artworkUri: String?,
    val isCurrent: Boolean,
)

/** Everything the now-playing + queue screens need, in one StateFlow value. */
data class NowPlayingUi(
    /** True once a [androidx.media3.session.MediaController] is bound to the host session. */
    val connected: Boolean,
    /** True when `com.apple.android.music` is installed at all. */
    val hostInstalled: Boolean,
    /**
     * True = host matches the pinned 7.0.3 (versionCode 1626) build this bridge
     * was derived from, false = installed but a different version, null =
     * unknown (not installed, or PackageManager lookup failed).
     */
    val hostVersionOk: Boolean?,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val title: String?,
    val artist: String?,
    val album: String?,
    val artworkUri: String?,
    val positionMs: Long,
    /** 0 when unknown / live. */
    val durationMs: Long,
    val shuffle: Boolean,
    /** media3 `Player.REPEAT_MODE_*` value (0=off, 1=one, 2=all). */
    val repeatMode: Int,
    val canSeek: Boolean,
    val canSkipNext: Boolean,
    val canSkipPrev: Boolean,
    val queue: List<QueueItemUi>,
    /** Index of the current item in [queue], or -1 when nothing is queued. */
    val currentIndex: Int,
) {
    companion object {
        /** The disconnected/empty snapshot used before [HostBridge.connect] succeeds. */
        fun disconnected(hostInstalled: Boolean, hostVersionOk: Boolean?): NowPlayingUi =
            NowPlayingUi(
                connected = false,
                hostInstalled = hostInstalled,
                hostVersionOk = hostVersionOk,
                isPlaying = false,
                isBuffering = false,
                title = null,
                artist = null,
                album = null,
                artworkUri = null,
                positionMs = 0L,
                durationMs = 0L,
                shuffle = false,
                repeatMode = 0,
                canSeek = false,
                canSkipNext = false,
                canSkipPrev = false,
                queue = emptyList(),
                currentIndex = -1,
            )
    }
}
