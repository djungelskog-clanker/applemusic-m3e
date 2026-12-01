package lol.djungelskog.applemusic.m3e.host

/**
 * Host constants pinned to Apple Music Android 7.0.3 (versionCode 1626),
 * `com.apple.android.music`. Evidence: docs/research/r2-external-control-surface.md,
 * cross-checked against the decompiled host source
 * `com/apple/android/music/playback/MediaSessionConstants.java`.
 *
 * Rule from D1 § bridge apis: these keys are copied as plain string constants;
 * an unknown/absent extra is absent data, never an error.
 */
object AppleMusicHost {
    const val PACKAGE = "com.apple.android.music"
    const val SERVICE_CLASS = "com.apple.android.music.player.MediaPlaybackService"
    const val MAIN_ACTIVITY_CLASS = "com.apple.android.music.common.MainActivity"

    /** Pinned host build this bridge was derived from. */
    const val PINNED_VERSION_NAME = "7.0.3"
    const val PINNED_VERSION_CODE = 1626L

    const val ARTWORK_PROVIDER_AUTHORITY = "com.apple.android.music.provider.ArtworkProvider"
    const val WIDGET_IMAGE_PROVIDER_AUTHORITY = "com.apple.android.music.provider.WidgetImageProvider"

    /** `android.media.action.MEDIA_PLAY_FROM_SEARCH` (MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH). */
    const val ACTION_MEDIA_PLAY_FROM_SEARCH = "android.media.action.MEDIA_PLAY_FROM_SEARCH"

    // NOTE: the raw MediaPlaybackService start-intent actions documented in
    // r2 §4 (ACTION_STOP, ACTION_LOGOUT, KILL_SERVICE, ...) are intentionally
    // NOT declared here. D1 forbids using them: unchecked and destructive.
}

/**
 * Apple session metadata / playback-state extras keys, values copied verbatim
 * from the host's `MediaSessionConstants` (7.0.3). Types noted where the host
 * writer (`player/P.java`) makes them unambiguous; anything not listed as a
 * known type should be read defensively.
 */
object AppleMusicExtras {
    // --- MediaMetadata.extras keys (written per queue item) ---
    /** String: subscription/store (adam) id. */
    const val METADATA_KEY_MEDIA_ID = "com.apple.android.music.playback.metadata.METADATA_KEY_MEDIA_ID"
    /** Long: library persistent id (0/absent when not a library item). */
    const val METADATA_KEY_PERSISTENT_ID = "com.apple.android.music.playback.metadata.PERSISTENT_ID"
    /** String: album store id. */
    const val METADATA_KEY_ALBUM_ID = "com.apple.android.music.playback.metadata.ALBUM_ID"
    /** String: artist store id. */
    const val METADATA_KEY_ARTIST_ID = "com.apple.android.music.playback.metadata.ARTIST_ID"
    /** String: media url, when the host publishes one. */
    const val METADATA_KEY_MEDIA_URI = "com.apple.android.music.playback.metadata.METADATA_KEY_MEDIA_URI"
    /** Int: item type; best available proxy for ArtworkProvider contentType (unverified, see HostBridge). */
    const val METADATA_KEY_MEDIA_ITEM_TYPE = "com.apple.android.music.playback.metadata.MEDIA_ITEM_TYPE"
    /** Long: id of this entry inside the playback queue. */
    const val METADATA_KEY_ITEM_QUEUE_ID = "com.apple.android.music.playback.metadata.ITEM_QUEUE_ID"
    /** Int: like state (host enum ordinal; -1/absent = unknown). */
    const val METADATA_KEY_LIKE_STATE = "com.apple.android.music.playback.metadata.LIKE_STATE"
    /** Int: 1 = in library, 2 = not (host writer); key name in host is IN_LIBRARY. */
    const val METADATA_KEY_IN_LIBRARY = "com.apple.android.music.playback.metadata.IN_LIBRARY"
    /** Boolean. */
    const val METADATA_KEY_IS_LIBRARY_ITEM = "com.apple.android.music.playback.metadata.IS_LIBRARY_ITEM"
    /** Boolean: live radio disables seek/skip in the host capability mask. */
    const val METADATA_KEY_IS_LIVE_RADIO_STATION = "com.apple.android.music.playback.metadata.IS_LIVE_RADIO_STATION"
    /** Boolean (android.media.IS_EXPLICIT). */
    const val METADATA_KEY_IS_EXPLICIT = "android.media.IS_EXPLICIT"
    /** Boolean. */
    const val METADATA_KEY_HAS_LYRICS = "com.apple.android.music.playback.metadata.HAS_LYRICS"
    /** String: JSON array of artwork "joe" colours, for placeholder generation. */
    const val METADATA_KEY_ARTWORK_JOE_COLORS = "com.apple.android.music.playback.metadata.ARTWORK_JOE_COLORS"
    /** Int: artwork background colour. */
    const val METADATA_KEY_ARTWORK_BACKGROUND_COLOR = "com.apple.android.music.playback.metadata.ARTWORK_BACKGROUND_COLOR"
    /** String: current container (album/playlist/station) store id. */
    const val METADATA_KEY_CURRENT_CONTAINER_ID = "com.apple.android.music.playback.metadata.CURRENT_CONTAINER_ID"
    /** Long. */
    const val METADATA_KEY_CURRENT_CONTAINER_PERSISTENT_ID = "com.apple.android.music.playback.metadata.CURRENT_CONTAINER_PERSISTENT_ID"
    /** Int. */
    const val METADATA_KEY_CURRENT_CONTAINER_TYPE = "com.apple.android.music.playback.metadata.CURRENT_CONTAINER_TYPE"
    /** Int. */
    const val METADATA_KEY_CURRENT_CONTAINER_INDEX = "com.apple.android.music.playback.metadata.CURRENT_CONTAINER_INDEX"
    /** String. */
    const val METADATA_KEY_CURRENT_CONTAINER_HASH_ID = "com.apple.android.music.playback.metadata.CURRENT_CONTAINER_HASH_ID"
    /** String: artwork token for the container (ArtworkProvider `token` query param source). */
    const val METADATA_KEY_CONTAINER_ARTWORK_TOKEN = "com.apple.android.music.playback.metadata.CONTAINER_ARTWORK_TOKEN"
    /** Long. */
    const val METADATA_KEY_COLLECTION_PERSISTENT_ID = "com.apple.android.music.playback.metadata.COLLECTION_PERSISTENT_ID"
    /** Long. */
    const val METADATA_KEY_PLAYLIST_ITEM_PERSISTENT_ID = "com.apple.android.music.playback.metadata.PLAYLIST_ITEM_PERSISTENT_ID"

    // --- Playback-state (session-level) extras keys ---
    // Published by the host alongside playback state (r2 §1). A plain
    // MediaController does not expose all of these portably, so the bridge
    // primarily trusts Player.availableCommands; these are kept for probes.
    const val PLAYBACK_STATE_EXTRA_LIVE_STREAM = "com.apple.android.music.playback.playbackstate.EXTRA_LIVE_STREAM"
    const val PLAYBACK_STATE_EXTRA_CAN_EDIT_QUEUE = "com.apple.android.music.playback.playbackstate.EXTRA_CAN_EDIT_QUEUE"
    const val PLAYBACK_STATE_EXTRA_CAN_ADD_TO_QUEUE_SECTION = "com.apple.android.music.playback.playbackstate.EXTRA_CAN_ADD_TO_QUEUE_SECTION"
    const val PLAYBACK_STATE_EXTRA_CAN_SET_RADIO_LIKE_STATE = "com.apple.android.music.playback.playbackstate.EXTRA_CAN_SET_RADIO_LIKE_STATE"
    const val PLAYBACK_STATE_EXTRA_SOURCE_CONTAINER_TITLE = "com.apple.android.music.playback.playbackstate.EXTRA_SOURCE_CONTAINER_TITLE"
}
