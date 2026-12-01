package lol.djungelskog.applemusic.m3e.ui.theme

import androidx.compose.ui.unit.dp

/**
 * spacing / size tokens (d2 §10). motion has no constants here on
 * purpose: feature code always reads
 * `MaterialTheme.motionScheme.defaultSpatialSpec` /
 * `defaultEffectsSpec` / `fastSpatialSpec` so switching the root
 * motion scheme stays a one-line change (d2 §2.5).
 */
object Dimens {
    val screenPadding = 16.dp // compact horizontal inset
    val screenPaddingWide = 24.dp // >= 600dp
    val sectionGap = 24.dp
    val itemGap = 8.dp
    val artworkFull = 360.dp // max, compact portrait (d2 §5.1)
    val artworkFullWide = 420.dp // two-column player (d2 §8)
    val artworkMini = 48.dp
    val artworkQueue = 48.dp
    val playButton = 72.dp
    val transportSecondary = 56.dp
    val touchMin = 48.dp // hard floor, d2 §8
    val miniPlayerHeight = 72.dp
    val progressStrip = 3.dp
    val cardMinHeight = 72.dp // shortcut cards, d2 §5.5
    val contentMaxPlaying = 840.dp
    val contentMaxList = 720.dp
}

/**
 * deep-link handoffs into the original app (d2 §10, single source for
 * §3.4/§5.5). all `apple-music://` uris are fired with
 * `setPackage("com.apple.android.music")` so a browser can't intercept
 * them. lives with the theme tokens for now; S3 may move it next to
 * the host bridge when that lands.
 */
object Handoffs {
    const val HOME = "apple-music:///foryou"
    const val NEW = "apple-music:///browse"
    const val RADIO = "apple-music:///radio"
    const val LIBRARY = "apple-music:///library"
    const val SEARCH = "apple-music:///search"

    /** host-restricted route — use the https form, not the scheme. */
    const val REPLAY = "https://replay.music.apple.com/"

    /** play route — autoplays host-side, label it as such in the ui. */
    const val MY_STATION = "apple-music:///station/me"

    /** only call with a real store id from session extras (d2 §5.1). */
    fun album(id: String) = "apple-music:///album/$id"

    /** only call with a real store id from session extras (d2 §5.1). */
    fun artist(id: String) = "apple-music:///artist/$id"
}
