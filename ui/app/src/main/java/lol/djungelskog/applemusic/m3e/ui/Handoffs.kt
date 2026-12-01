package lol.djungelskog.applemusic.m3e.ui

/**
 * deep-link table, single source (d2 §10 / d1 § mvp 4).
 * all `apple-music://` links are fired by the host bridge with the host
 * package set explicitly; screens never build intents themselves.
 */
object Handoffs {
    const val HOME = "apple-music:///foryou" // listen now
    const val NEW = "apple-music:///browse" // browse / new
    const val RADIO = "apple-music:///radio"
    const val LIBRARY = "apple-music:///library"
    const val SEARCH = "apple-music:///search"
    const val REPLAY = "https://replay.music.apple.com/" // host-restricted route: https form
    const val MY_STATION = "apple-music:///station/me" // play route, autoplays host-side
    const val APPLE_MUSIC_WEB = "https://music.apple.com"

    fun album(id: String) = "apple-music:///album/$id" // only with a real store id (d2 §5.1)
    fun artist(id: String) = "apple-music:///artist/$id"
}
