# d2 — material 3 expressive design spec, personal apple music front-end (android, phone)

status: buildable v1 spec. date: 2026-12-01.
inputs: `docs/research/r2-external-control-surface.md` (reachable data/control), `docs/research/r4-toolchain-m3e.md` (material3 1.5.0 surface), `docs/research/r1-host-compose-inventory.md` (injected-dex constraints), original app ia from `apk-analysis/reports/parts/10-ui-navigation-integrations-native.md` (5 tabs: home / new / radio / library / search).

labels used on every screen and feature:

- `CONFIRMED (r2 §x)` — reachable via plain media3 `MediaController`, custom session command, artwork provider, or deep link, per decompiled code in r2. code-confirmed, not runtime-tested.
- `HANDOFF` — we cannot render or do this ourselves; we fire a deep link / session activity and the original app takes over. the user comes back with the android back button; we get no result back.
- `GATED` — rendered only when the controller actually advertises the command / capability at runtime; otherwise the control is absent (never shown disabled-and-dead, except transport, see §6.3).

hard rule for v1: **no library/catalogue browsing in our ui.** the media-library root is allowlist-locked to android auto / google / system / notification-listeners (r2 §1, §2b) and a normal controller gets error -4. the two inferred leaks in r2 §2b (direct `__AUTO_ROOT__` children, unchecked `onSearch`) are **not** used, not prototyped, not fallen back to. anything that smells like browsing is a `HANDOFF`.

---

## 1. context and assumptions

1. **form factor.** single injected launcher activity (`lol.djungelskog.m3e.MainActivity`, second launcher icon) inside the merged apple music apk, per r1/r4. our compose/material3 1.5.0 is bundled and shaded in our own dex; we never reference the host's obfuscated compose (`w0.*` etc., r1 §1–§4). if this ui is later split out into a standalone companion app, this spec applies unchanged — every data path below is the external-controller path from r2.
2. **one connection.** the whole ui is a remote control for one media3 session: `SessionToken(ComponentName("com.apple.android.music", "com.apple.android.music.player.MediaPlaybackService"))`, plain `MediaController` (r2 §2a). we do **not** connect as a `MediaLibraryController` at all in v1 — that is what keeps us clear of the gated root.
3. **same-package caveat (must verify on device).** because the injected dex runs inside the host package, our controller may be classified as a *self* controller and receive the restricted command set instead of the extended non-self set (r2 §1, `C3891e0.java:673-710`). therefore **no custom-command control is assumed present**: every one is `GATED` on the commands the connected controller actually advertises, and the ui must degrade cleanly if it only ever gets the standard player commands. first on-device checklist item: log advertised player commands + custom/session commands + playback-state extras on connect.
4. **nothing plays until something is queued, unless we start it.** a controller alone has no queue source (r2 §2a caveat). the only ways v1 starts playback are: play-by-search (§5.3), play-by-store-id from a pasted link (§5.4), and station deep links (`HANDOFF`, §5.5). everything else controls an existing queue.
5. **versions.** material3 `1.5.0` via compose bom `2026.11.01`, kotlin `2.4.10`, compileSdk 37, minSdk 30, targetSdk 36 (r4 §1–§2). apis marked experimental in 1.5.0 (notably `LoadingIndicator` / `ContainedLoadingIndicator`, r4 §1) get `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` at the call site; verify the exact opt-in annotation per component in the ide before assuming one annotation covers all (r4 open question).

---

## 2. design language

### 2.1 theme entry point

```kotlin
MaterialExpressiveTheme(
    colorScheme = scheme,                 // §2.2
    typography  = M3eTypography,          // §2.3
    shapes      = M3eShapes,              // §2.4
    motionScheme = MotionScheme.expressive(),  // §2.5
) { /* app */ }
```

`MaterialExpressiveTheme` + `MotionScheme.expressive()` are the 1.5.0 expressive defaults (r4 §1). no xml theme beyond the bare framework window theme on the activity (r4 §4); all theming is in code.

### 2.2 colour

two schemes, one setting (§5.6). **dynamic colour is the default.**

| mode | source | notes |
|---|---|---|
| dynamic (default) | `dynamicLightColorScheme(ctx)` / `dynamicDarkColorScheme(ctx)` on api 31+; seeded fallback (§2.2.1) on api 30 | wallpaper-derived. artwork-adjacent surfaces stay on neutral surface roles so album art keeps its own colour identity. |
| apple red (opt-in) | static schemes seeded from apple music red `#FA243C`, §2.2.1 | the recognisable apple-music identity, for users who want the front-end to look like apple music rather than like their wallpaper. |

rules that apply in both modes:

- `primary` is reserved for: the play/pause affordance, the active scrubber track + thumb, selected navigation destination indicator, favourite-on state. nothing else competes with it.
- artwork placeholder / scrim background: `surfaceContainerHighest` with a `music_note` glyph in `onSurfaceVariant`. the `ARTWORK_JOE_COLORS` / `ARTWORK_BACKGROUND_COLOR` metadata extras (r2 §1) are **not** parsed in v1 — their wire format is not decoded in r2, and guessing it risks garbage colours. revisit only after an on-device extras dump.
- live-radio badge: `tertiaryContainer` / `onTertiaryContainer` (never `primary` — live is a state, not an action).
- destructive actions (remove from queue, clear queue section, remove from library): `error` / `onError` text and icon only inside the confirmation dialog; the menu entry itself stays neutral.
- dark/light follows the system by default; the appearance setting (§5.6) can force light/dark. both schemes must be tested — dynamic colour especially in dark, where wallpaper schemes can go muddy behind artwork.

#### 2.2.1 apple-red seeded schemes (hardcode these; seed = `0xFFFA243C`)

generated from the seed with material color utilities (hct); snapshot the roles below directly so the build does not need the color-utilities library at runtime:

```kotlin
val AppleRedLight = lightColorScheme(
    primary = Color(0xFFC8102E), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDADF), onPrimaryContainer = Color(0xFF41000E),
    secondary = Color(0xFF775659), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFD9DC), onSecondaryContainer = Color(0xFF2C1517),
    tertiary = Color(0xFF755A2B), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDEA6), onTertiaryContainer = Color(0xFF261900),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
    surface = Color(0xFFFFF8F7), onSurface = Color(0xFF22191A),
    surfaceVariant = Color(0xFFF4DDDF), onSurfaceVariant = Color(0xFF524345),
    outline = Color(0xFF857374), outlineVariant = Color(0xFFD7C1C4),
)
val AppleRedDark = darkColorScheme(
    primary = Color(0xFFFFB2B9), onPrimary = Color(0xFF67001A),
    primaryContainer = Color(0xFF92002A), onPrimaryContainer = Color(0xFFFFDADF),
    secondary = Color(0xFFE7BDBF), onSecondary = Color(0xFF44292B),
    secondaryContainer = Color(0xFF5D3F41), onSecondaryContainer = Color(0xFFFFD9DC),
    tertiary = Color(0xFFE5C365), onTertiary = Color(0xFF402D00),
    tertiaryContainer = Color(0xFF5A4400), onTertiaryContainer = Color(0xFFFFDEA6),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
    surface = Color(0xFF191011), onSurface = Color(0xFFF1DEDF),
    surfaceVariant = Color(0xFF524345), onSurfaceVariant = Color(0xFFD7C1C4),
    outline = Color(0xFF9F8C8F), outlineVariant = Color(0xFF524345),
)
```

contrast note: `#FA243C` itself is never used as a text/button background (white on it is ≈3.9:1); light `primary` is darkened to `#C8102E` (≈5.9:1 with white) and the pure seed appears only as the light `primaryContainer`-adjacent accent in the settings swatch.

### 2.3 type scale

stock material3 1.5.0 `Typography` (expressive defaults via `MaterialExpressiveTheme`), system font only (`FontFamily.Default`) — no bundled/downloaded fonts, no external assets. only these roles are used, so the scale stays tight:

| role | used for |
|---|---|
| `headlineMedium` | now-playing track title (full player) |
| `titleLarge` | top-app-bar titles on queue / discover; section headers |
| `titleMedium` | artist line (full player), queue item title, shortcut card title |
| `bodyLarge` | album line, search field input, empty-state body |
| `bodyMedium` | queue item artist, shortcut subtitle, settings rows |
| `labelLarge` | buttons, navigation labels, time labels use `labelMedium` tabular-ish (accept system figures; do not fake tabular with a custom font) |
| `labelSmall` | live badge, explicit badge text fallback |

rules: track/artist/album text is `maxLines` 1 (queue, mini-player) or 2 (full player) with `TextOverflow.Ellipsis`; nothing auto-shrinks. at 200% font scale the full player scrolls (§8) rather than clipping transport controls.

### 2.4 shape family (expressive corner treatment)

```kotlin
val M3eShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small      = RoundedCornerShape(8.dp),
    medium     = RoundedCornerShape(16.dp),
    large      = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
```

expressive treatment, deliberately restrained:

- **artwork is the shape hero.** full-player artwork: `extraLarge` (32dp) corners; mini-player / queue thumbnails: `medium` (16dp) / `small` (8dp) at small sizes. on track change the artwork container briefly scales 0.96 → 1.0 on the spatial spec (§7) — shape stays constant, no corner morphing on content.
- buttons and toggle buttons keep the m3e full-round default and their built-in shape morph on press/check (toggle-button family, §4); do not override their shapes.
- cards (shortcuts, appearance): `large` (24dp). bottom sheet (if used for confirmations on small heights instead of a dialog): `extraLarge` top corners.
- `MaterialShapes` (35 `RoundedPolygon`s, experimental in 1.5.0) is used **only** inside `LoadingIndicator`'s own morphing — we do not hand-place polygon shapes as icon containers in v1 (a11y + visual-noise cost, no payoff yet).

### 2.5 motion

- `MotionScheme.expressive()` everywhere, accessed as `MaterialTheme.motionScheme` (stable path in 1.5.0, r4 §1). no hardcoded durations/easings in feature code — always `motionScheme.defaultSpatialSpec<…>()` / `defaultEffectsSpec<…>()` / `fastSpatialSpec<…>()` so a future switch to `standard()` is one line.
- spatial spec: screen-content crossfade/slide (`AnimatedContent` between destinations), artwork scale on track change, mini-player expand/collapse, fab-menu item stagger (built into the component).
- effects spec: colour/state transitions — favourite fill, shuffle/repeat check morph, live badge appearance, scrubber active-track colour.
- reduced motion: when the system animator duration scale is 0 (or talkback is running, §8), replace spatial specs with the effects spec / instant switch for destination changes, and disable the artwork scale bounce. wavy indicators keep animating only while their state is actually indeterminate (§6.4) — a paused, idle screen is a still screen.

### 2.6 dark / light

follow-system default; explicit light/dark override in appearance (§5.6), persisted locally. status/navigation bars: edge-to-edge with `WindowInsets` handled by `Scaffold`; icon contrast follows the active scheme (no forced dark icons — artwork screens must survive a light scheme).

---

## 3. global chrome and navigation model

### 3.1 destinations (3, phone-first)

the original app has 5 tabs (r10 §1); we deliberately do **not** mirror them 1:1, because four of the five are browse surfaces we cannot render (§0 rule). the 5-tab ia collapses into: what we can control natively (playing, queue) + one launchpad that hands off to the original tabs.

| # | destination | route | icon (material symbols) | label | what it is |
|---|---|---|---|---|---|
| 1 | playing | `playing` | `music_note` (selected: filled variant) | playing | home. full now-playing (§5.1). default start destination. |
| 2 | queue | `queue` | `queue_music` | queue | up-next list from the session timeline (§5.2). |
| 3 | discover | `discover` | `search` | discover | play-by-search + pasted-link play + handoff shortcuts to home / new / radio / library / search / replay (§5.3–§5.6). |

selected vs unselected: filled icon + `secondaryContainer` indicator (navigation-bar default) when selected; outlined icon otherwise. labels always visible (3 items fit comfortably; hiding labels saves nothing).

### 3.2 bar vs rail

| window width (androidx window size class) | chrome | mini-player placement |
|---|---|---|
| compact (< 600dp) — phones portrait, the primary target | `NavigationBar` (material3, 3 destinations) | docked directly above the navigation bar, full width (§6.1) |
| medium (600–839dp) — large phones landscape, small foldables | `NavigationRail` (destinations top, appearance shortcut at rail bottom) | docked at the bottom of the content column, above nothing; rail carries no mini-player |
| expanded (≥ 840dp) — tablets, unfolded | `NavigationRail` | content is width-capped (§8); mini-player docks at content bottom as in medium |

implementation: one `Scaffold`, `bottomBar` slot swaps `NavigationBar` ↔ nothing and a `NavigationRail` is placed in a `Row` when width ≥ 600dp. do not use a second scaffold for the rail layout. mini-player is **not** shown on the `playing` destination (the full player is already on screen) and **is** shown on `queue` and `discover` whenever the connection state has a current item (§5.0).

### 3.3 icon set

material symbols only, via `androidx.compose.material.icons` (icons-extended, bundled/shaded with our dex — r1 §4) or the material symbols font if the build already carries it. **no downloaded svgs, no apple artwork, no custom drawables.** exact symbol names:

playback: `play_arrow`, `pause`, `skip_previous`, `skip_next`, `replay_30`, `forward_30`, `shuffle`, `repeat`, `repeat_one`, `favorite`, `favorite_border`.
queue/list: `queue_music`, `drag_handle`, `playlist_remove`, `close`, `check`.
launch/handoff: `search`, `play_circle`, `open_in_new`, `library_music`, `radio`, `album`, `home`, `explore`, `history` (replay), `link`, `content_paste_go`.
system/state: `music_note` (placeholder + playing destination), `graphic_eq` (playing indicator in queue), `sensors` (live badge alternative — badge is text-first, §6.4), `error`, `cloud_off`, `refresh`, `more_vert`, `settings` (appearance entry on rail/discover).
favourite-in-library: `library_add`, `library_add_check`. create-station: `radio`.

every icon button carries a `contentDescription` (§8); decorative icons (placeholder glyph inside artwork) get `contentDescription = null`.

### 3.4 global elements on every screen

- `Scaffold` + `SnackbarHost`. snackbars are the only transient feedback (command sent, handoff fired, error). no toasts, no custom banners.
- session-activity shortcut: an `open_in_new` icon button in the playing/queue top app bars fires the session's activity pending intent if the controller exposes one (the session activity is the host `MainActivity` with `showfullplayer=true`, r2 §1), else the `apple-music:///home` deep link. label: "open in apple music". this is a `HANDOFF` — it is also the recovery action in half the empty states (§5.0).
- deep links always fired as explicit-ish intents: `Intent(ACTION_VIEW, Uri.parse("apple-music:///...")).setPackage("com.apple.android.music")` so they cannot be hijacked by a browser and cannot resolve back into our own activity. if `resolveActivity` finds nothing (host missing), fall back to the `https://music.apple.com/...` form, then to the missing-app state (§5.0).

---

## 4. component inventory (material3 1.5.0, exact)

only components verified present in 1.5.0 (r4 §1). anything r4 flagged unsure (e.g. `MediumFlexibleTopAppBar` naming) is **not** used.

| component | where | notes |
|---|---|---|
| `MaterialExpressiveTheme`, `MotionScheme.expressive()` | root | §2.1, §2.5 |
| `TopAppBar`, `LargeTopAppBar` | playing (`Large`), queue/discover (`Top`) | stock motion-aware behaviour; no flexible variants |
| `NavigationBar` / `NavigationBarItem`, `NavigationRail` / `NavigationRailItem` | §3.2 | 3 destinations |
| `LoadingIndicator` (experimental, opt-in) | connecting state, play-by-search pending | the expressive shape-morphing indicator; this is its one job |
| `ContainedLoadingIndicator` (experimental, opt-in) | buffering, in place of the play glyph (§6.4) | contained variant inside the 72dp play button footprint |
| `LinearWavyProgressIndicator` | live-radio progress strip, buffering strip in mini-player | indeterminate only; never a fake determinate live bar |
| `Slider` with `SliderState` (1.5 stateful api, r4 §1) | scrubber (§6.2) | `Slider(state = …)`; do not copy pre-1.5 `value/onValueChange` snippets |
| `ButtonGroup` (with `Modifier.animateWidth`) | transport secondary row (shuffle/favourite/repeat toggles), discover search actions | connected, squish-on-overflow behaviour is the expressive tell |
| `ToggleButton` / `FilledTonalToggleButton` | inside those button groups | shape morph on check is built in; checked state from player, never local-only |
| `FloatingActionButtonMenu` + `FloatingActionButtonMenuItem` | now-playing "more actions" (§5.1) | toggle icon `more_vert` → `close`; items are `GATED` individually |
| `SplitButton` (leading button + trailing dropdown button) | discover: play-top-result / open-in-apple-music (§5.3) | leading = native play, menu = handoffs |
| `FilledIconButton` (play/pause, 72dp), `IconButton`, `FilledIconToggleButton` | transport, app bars, queue rows | §6.3 |
| `ListItem` (incl. segmented styling where lists are grouped) | queue rows, shortcut rows, appearance rows | headline/supporting/trailing slots only |
| `Card` / `ElevatedCard` | shortcut grid, appearance card | `large` shape |
| `TextField` (`TextFieldDefaults.roundedShape`, `tonalColors()`) | discover search/link field | expressive rounded tonal field per r4 §1 |
| `SingleChoiceSegmentedButtonRow` + `SegmentedButton` | appearance (colour mode, theme mode) | stock component, not expressive-flagged |
| `AlertDialog` + `TextButton` | destructive/queue-replacing confirms (clear section, remove, create station) | §5.1–§5.2 |
| `SnackbarHost` / `SnackbarHostState` | global feedback | §3.4 |
| `HorizontalDivider`, `Scaffold`, `LazyColumn`, `LazyVerticalGrid` | structure | — |

explicitly **not** used in v1: `SearchBar`/`AppBarWithSearch` (experimental surface, r4 §1 — a plain `TextField` does the job with less risk), `ModalBottomSheet` (no screen needs it; confirms are dialogs), `FloatingToolbar` (transport lives in the player, a floating toolbar would duplicate it), pull-to-refresh (there is nothing to refresh — state is pushed by the controller).

---

## 5. screens

### 5.0 connection model and shared empty states (applies to all screens)

data source: r2 §2a (`CONFIRMED`) — one `MediaController`, its `mediaMetadata`, `playbackState`/player state, timeline, `availableCommands`, position/duration. ui state is a single state machine; every screen renders from it.

| state | trigger (media3) | what every screen shows |
|---|---|---|
| `Missing` | host package unresolvable / session token build fails / deep links unresolvable | §5.0.1 |
| `Connecting` | controller future pending | §5.0.2 |
| `Empty` | connected, timeline empty or no current item (`STATE_IDLE`/`STATE_ENDED`, nothing queued) | §5.0.3 |
| `Active` | connected with a current item (playing, paused, or buffering) | the real screens; buffering is a sub-state (§6.4) |
| `Live` | `Active` + live item (§6.4 detection) | the real screens with live restrictions |
| `Gone` | `onDisconnected` / session released / playback error event | §5.0.4 |

#### 5.0.1 missing

full-screen centred column: `cloud_off` icon (48dp, `onSurfaceVariant`), `titleLarge` "apple music isn't available", `bodyLarge` "the original app could not be found on this device." (in the injected build this means the host service never came up — same screen, it is also the integrity-failure landing, cf. r3), `Button` "try again" (rebuilds token + controller), secondary `TextButton` "open apple music" `HANDOFF` (plain `ACTION_VIEW` on `https://music.apple.com`, only if resolvable). no nav destinations are disabled — queue/discover render this same state in their body so the user is never stuck on a dead tab.

#### 5.0.2 connecting

`LoadingIndicator` (expressive, opt-in) centred, `labelLarge` "connecting to apple music…" below it, navigation bar already visible so the shell feels instant. if still connecting after ~5s, add a `TextButton` "open apple music instead" `HANDOFF` (session activity / home deep link) — the host may need a foreground nudge before its service binds usefully.

#### 5.0.3 connected but nothing playing (`Empty`)

this is the expected cold state: "nothing plays until the app itself has queued something" (r2 §2a).
playing screen body: artwork-shaped placeholder (`extraLarge`, `surfaceContainerHighest`, `music_note` 64dp), `titleLarge` "nothing playing", `bodyLarge` "start something in apple music, or play a search from discover." two actions: `FilledTonalButton` "go to discover" (navigates), `Button` "open apple music" `HANDOFF` (session activity — lands on the host full player/home). mini-player hidden. queue shows its own empty variant (§5.2). discover is fully functional in this state (search-play is precisely how you leave it).

#### 5.0.4 gone / error

`error` icon, "connection to apple music was lost", body carries the player error message when one exists (playback error event, r2 §1 events) else a generic line. `Button` "reconnect" (release + rebuild controller), `TextButton` "open apple music" `HANDOFF`. on reconnect success the ui returns to whatever state the session is actually in — never assume the old queue survived.

metadata contract for `Active` (all `CONFIRMED`, r2 §1): title, artist, album, composer, genre, duration, track/disc numbers from `mediaMetadata`; artwork from `mediaMetadata.artworkUri` (a remote artwork **url**, not bytes); liked state from `mediaMetadata.rating` (heart rating) when present; extras bundle keys (copy the string constants verbatim from `MediaSessionConstants.java` in the host sources — do not retype them): `METADATA_KEY_MEDIA_ID` (store/subscription id), `…_PERSISTENT_ID`, `…_ALBUM_ID`, `…_ARTIST_ID`, `…MEDIA_URI`, `…CURRENT_CONTAINER_ID/TYPE/INDEX/PERSISTENT_ID`, `…ITEM_QUEUE_ID`, `…LIKE_STATE`, `…IN_LIBRARY`, `…IS_EXPLICIT`, `…HAS_LYRICS`, `…IS_LIVE_RADIO_STATION`. playback-state extras similarly: `canEditPlaybackQueue` (`EXTRA_CAN_EDIT_QUEUE`), `canAddToQueueSection`, `isLiveStream`, `canSetRadioLikeState`, `continuousPlayback`, `sourceContainerTitle`. any key may be absent on any given item — every read is nullable and every dependent control is `GATED`.

artwork loading, in priority order:

1. `artworkUri` remote url (primary — always try this). loaded with our bundled image loader (coil3 `AsyncImage`, shaded, r1 §4 — the host has no usable coil by name).
2. artwork provider fallback (opportunistic, `CONFIRMED` r2 §5): `content://com.apple.android.music.provider.ArtworkProvider/library/<contentType>/<persistentId>` using `METADATA_KEY_PERSISTENT_ID` — **only** attempted when the item's content-type int is known from metadata; r2 confirms the uri grammar and that no permission is needed, but the content-type vocabulary is not decoded there, so this path is behind a runtime check and silently skipped when unknown.
3. placeholder (§2.2). the `WidgetImageProvider` url-proxy (r2 §5) is not used — the direct url already works and routing every cover through a resizing proxy adds a failure mode for nothing.

### 5.1 playing (destination 1 — home / full now-playing)

data source: `CONFIRMED` r2 §2a for everything rendered; individual actions `GATED`/custom-command as marked. deep-link elements marked `HANDOFF`.

layout (compact portrait, top → bottom):

1. `LargeTopAppBar`: title "now playing"; subtitle slot = `sourceContainerTitle` playback extra when present (e.g. the album/playlist name), else album name. actions: `open_in_new` icon button ("open in apple music", `HANDOFF`, §3.4). no back button (root destination).
2. artwork block: centred square, min(72vw, 360dp) on compact, `extraLarge` corners, elevation-less `Card` container. scale animation on track change (§2.5). tap artwork → `HANDOFF` session activity (the host full player, for lyrics/video we cannot render). **lyrics are not shown in v1**: `HAS_LYRICS` only tells us they exist; the session has no lyrics text channel for controllers (lyrics-related commands are display flags for cast, r2 §1) — anyone promising synced lyrics here is inventing a source.
3. title block: track title `headlineMedium` (2 lines), artist `titleMedium` (`onSurfaceVariant`), album `bodyLarge` (`onSurfaceVariant`) when different from the app-bar subtitle. `IS_EXPLICIT` renders a small "E" badge (`labelSmall` in an `extraSmall`-shaped `surfaceVariant` box) after the title. live items: tertiary "live" badge instead of the album line (§6.4).
4. scrubber (§6.2) with time labels.
5. transport (§6.3): primary row (`skip_previous`, play/pause, `skip_next`) + secondary row (`replay_30`, `forward_30`) flanking or beneath per width; then a `ButtonGroup` of three connected toggles: shuffle (`ToggleButton`, `shuffle`), favourite (`FilledTonalToggleButton`, `favorite`/`favorite_border`, `GATED` §6.5), repeat (`ToggleButton`, `repeat`/`repeat_one`).
6. `FloatingActionButtonMenu` (bottom-end, above where the mini-player would be): toggle `more_vert`/`close`, "more actions". items, each `GATED` on its own command and hidden when unadvertised:
   - add to library / remove from library (`library_add` / `library_add_check`, reflects `IN_LIBRARY`; remove is destructive → `AlertDialog` confirm). custom commands `…action.ADD_TO_LIBRARY` / `…action.REMOVE_FROM_LIBRARY` (no args; act on current item — host handler `C3891e0.java:520-555`). `CONFIRMED` r2 §1.
   - create station (`radio`). custom command `…action.CREATE_STATION` (no args; host builds a station from the current item and **replaces playback**, `C3891e0.java:578-589`) → `AlertDialog` "start a station from this song? your current queue will be replaced." `CONFIRMED` r2 §1.
   - continuous playback on/off (`graphic_eq`, label reflects state from the `continuousPlayback` extra). custom command `…action.ACTION_ENABLE_CONTINUOUS_PLAYBACK` with boolean arg `…ACTION_ENABLE_CONTINUOUS_PLAYBACK_ARG_ENABLED`. `CONFIRMED` r2 §1. (radio like/dislike state — `COMMAND_SET_RADIO_LIKE_STATE`, gated additionally on `canSetRadioLikeState` — is a v1.1 candidate for live/station items only; the like-state int vocabulary is not decoded in r2, so v1 shows no thumbs on radio. crossfade and vocal attenuation are likewise real (`CONFIRMED` r2 §1) but are settings-grade controls with undecoded arg ranges — out of v1, listed in §9.)
   - open album in apple music / open artist in apple music: `HANDOFF` deep links `/album/{id}` / `/artist/{id}` **only** when the corresponding extras (`ALBUM_ID` / `ARTIST_ID`) are present and look like store ids; r2 §3 confirms the routes open the page (no autoplay). when ids are absent these items are hidden — we never fabricate an id from `PERSISTENT_ID`.
7. states: renders §5.0 states when not `Active`. in `Active`-paused, artwork desaturates slightly (effects-spec alpha/saturation on the image, not a grey overlay div) and the play glyph replaces pause. buffering per §6.4.

data-to-ui binding: a `Player.Listener` (media3) collects `onMediaMetadataChanged`, `onPlaybackStateChanged`, `onIsPlayingChanged`, `onShuffleModeEnabledChanged`, `onRepeatModeChanged`, `onTimelineChanged`, `onAvailableCommandsChanged`, `onPlayerError` into one immutable ui-state snapshot; position is polled (§6.2). no composable talks to the controller directly except through the single player-actions interface (so the gating logic exists exactly once).

### 5.2 queue (destination 2)

data source: `CONFIRMED` r2 §2a — the media3 timeline (`controller.getMediaItemAt(i)` for `0..<mediaItemCount`), each item with the same metadata/extras contract as §5.0. current index from the controller. **not** the gated library browser; this is the playback queue, which is exactly what a plain controller is given.

layout:

1. `TopAppBar` "queue", subtitle = `sourceContainerTitle` extra or item count ("12 songs"). action: `open_in_new` (`HANDOFF`, §3.4).
2. header row (only when `canEditPlaybackQueue` extra is true **and** the clear-section custom command is advertised): a right-aligned `ButtonGroup` containing one `TextButton`-weight action "clear up next" → `AlertDialog` confirm → custom command `…action.ACTION_CLEAR_QUEUE_SECTION` (no args, `C3891e0.java:590-594`, `CONFIRMED` r2 §1). if either gate fails the row does not exist.
3. `LazyColumn` of `ListItem`s, one per timeline item:
   - leading: 48dp artwork thumbnail (`small` corners; §5.0 artwork chain) or placeholder; the **current** item instead shows `graphic_eq` (or a miniature wavy indicator while buffering) in `primary` over the thumbnail.
   - headline: title (`titleMedium`); supporting: artist • album (`bodyMedium`); current item headline/supporting in `primary`/`onSurface`.
   - trailing, per item: duration (`labelMedium`, hidden for live/unknown); explicit badge when `IS_EXPLICIT`; remove button (`playlist_remove`, 48dp target) `GATED` (below); `drag_handle` is **not rendered in v1** (below).
   - tap a row → `seekToDefaultPosition(index)` + play if paused (standard player command, `CONFIRMED` r2 §2a). row content description: "play {title} by {artist}" / "now playing: {title}".
4. empty variants: `Empty` connection state → §5.0.3 copy specialised: "nothing in the queue — play something from discover or in apple music." connected with a single item → list of one, no header row, supporting line "up next is empty."

queue editing — what v1 does and deliberately does not do:

- **remove**: `GATED` on (a) custom command `…command.REMOVE_QUEUE_ITEM` advertised, (b) `canEditPlaybackQueue` true, (c) the row's extras contain `ITEM_QUEUE_ID`. sends `SessionCommand(COMMAND_REMOVE_QUEUE_ITEM, bundleOf(COMMAND_ARGUMENT_PLAYBACK_QUEUE_ID to itemQueueId))` (`C3891e0.java:510-513`, constants §5.0). no confirm (removing from up-next is reversible by re-adding elsewhere; a snackbar with no undo is shown — there is no add-back command available to us, so do not label it "undo").
- **reorder (drag)**: not in v1. `COMMAND_MOVE_QUEUE_ITEM` exists (`CONFIRMED` r2 §1) but its `…ARGUMENT_PLAYBACK_QUEUE_MOVE_TARGET_TYPE` int vocabulary is not decoded in r2; shipping drag handles against a guessed enum would silently corrupt queue order. the list code must key rows by `ITEM_QUEUE_ID`-or-index so drag can be added without restructuring (§9).
- **add to queue**: not offered. `ADD_QUEUE_ITEMS` requires parcelling the host's internal `PlaybackQueueItemProvider` classes (r2 §1/§2c — impractical third-party) and we have no browsable/searchable catalogue to pick from anyway.
- the current item's row cannot be removed (host semantics undefined for removing the playing item via that command; hide the button on the current row).

### 5.3 discover — play by search (destination 3, top half)

data source: play action `CONFIRMED` (code) r2 §2c + §3; the search **page** is `HANDOFF`. there are no native search results in v1 — a results list would need the gated browser (root rule) or the inferred, untested session-search leak (r2 §2b ii), both excluded by §0. discover is a launcher, and is honest about it.

layout:

1. `TopAppBar` "discover".
2. search block: expressive `TextField` (rounded, tonal) with `search` leading icon, label "song, artist or album", ime action = search, single line. below it, a `SplitButton`: leading button (filled, `play_arrow`, "play") and trailing chevron button opening a menu with:
   - "play top result" — same as leading.
   - "open search in apple music" — `HANDOFF` `apple-music:///search` (then the user refines there; the field text is **not** carried — the route table has no query param, r2 §3; do not invent one).
   - "open in apple music (web)" — `HANDOFF` `https://music.apple.com/search` fallback, only when the scheme intent is unresolvable.
3. behaviour of native play (the interesting half). primary path, in our process: `controller.setMediaItem(MediaItem.Builder().setRequestMetadata(RequestMetadata.Builder().setSearchQuery(q).build()).build()); controller.prepare(); controller.play()` — the host's single-item `onSetMediaItems` variant resolves a `searchQuery` into voice-search playback (r2 §2c, `C3891e0.java:629-647`). this replaces the current queue (that is the host's semantics for a fresh set-media-items) → if a queue is currently playing, confirm first with an `AlertDialog` ("play '{q}'? this replaces your current queue." with the split-button menu's non-destructive handoff as the escape). fallback path when the controller rejects it / no timeline appears within a few seconds: explicit intent `android.media.action.MEDIA_PLAY_FROM_SEARCH` to `com.apple.android.music/.common.MainActivity` with the `"query"` extra (plus `android.intent.extra.focus` left unset for a general search) — `CONFIRMED` handling, r2 §3 (`MainActivity.k1`, reads `query` and plays the top result). either way: snackbar "playing top result for '{q}'" once playback state leaves idle, or the §5.0.4 error path if the host reports an error. pending state: `LoadingIndicator` replaces the split button (not a spinner in the field) and the field stays editable but inert.
4. recent queries: **local only** — last 8 submitted strings, stored in our own preferences, rendered as `ListItem`s with `history` icon and a per-row `close` (48dp) to forget one; tap re-submits. these are our strings, not host data; label the section "your recent searches" so nobody mistakes it for the host's recents (the platform-signed `__RECENTS_ROOT__` is not reachable to us, r2 §1). clear-all as a text button in the section header.

### 5.4 discover — play a pasted link / store id

same field, second mode (this is what the `link`/`content_paste_go` affordances are for): if the submitted text matches `music.apple.com` / `applemusic.com` / `itun.es` urls or a bare numeric adam id, extract the trailing content id (for song links, the `?i=` id wins over the album id). then:

- native play (default): `controller.setMediaItem(MediaItem(mediaId = id)); prepare(); play()` — the host resolves a non-auto media id through `StorePlaybackQueueItemProvider` and plays it, given the signed-in account is entitled (r2 §2c, `C3934g0.java:66-105`). same queue-replacement confirm as §5.3. entitlement failure surfaces as a player error → §5.0.4 copy plus a `HANDOFF` button.
- "open instead": `HANDOFF` — refire the original url untouched (opens the album/song page; station urls autoplay on the host side, r2 §3).
- unparseable text falls through to §5.3 search behaviour. never show a raw "invalid link" error for what might just be a search phrase.

### 5.5 discover — shortcuts (`HANDOFF` grid)

`LazyVerticalGrid` (2 columns compact, 3 at ≥600dp) of `ElevatedCard`s, each icon + `titleMedium` label + `bodyMedium` subtitle, whole card tappable (min height 72dp), trailing `open_in_new` glyph at 16dp to signal the handoff. every card fires the deep link (r2 §3 routes) — these mirror the original 5 tabs (r10 §1) plus replay:

| card | icon | deep link fired | route confirmed in r2 §3 |
|---|---|---|---|
| home | `home` | `apple-music:///foryou` (alias `/home`) | tab route |
| new | `explore` | `apple-music:///browse` (alias `/new`) | tab route |
| radio | `radio` | `apple-music:///radio` | tab route |
| library | `library_music` | `apple-music:///library` (alias `/mymusic`) | tab route |
| search | `search` | `apple-music:///search` | tab route |
| replay | `history` | `https://replay.music.apple.com/` (host-restricted route — use the https form, not the scheme) | `/replay[/{id}]` |
| my station (plays) | `play_circle` | `apple-music:///station/me` | **play route** — carries `intent_key_play_content_url`, starts playback host-side (r2 §3). label it "my station — plays in apple music" so the side effect is explicit. |

sub-page shortcuts (library playlists/albums/artists/songs/downloads) are **not** cards: those path segments exist in the android-auto media-id tree (r2 §1), not in the confirmed deep-link route table, and `/library/album/{id}`-style routes need ids we do not have. one exception, rendered only when applicable: on the playing screen's fab menu (§5.1 item 6), open-album/artist for the *current* item. a generic "playlists" card that 404s inside the host would be worse than no card.

### 5.6 discover — appearance (bottom card, not a destination)

one `Card` ("appearance") with two `ListItem`-headed groups, each a `SingleChoiceSegmentedButtonRow`:

- colour: `dynamic` | `apple red` (§2.2). the apple-red option shows a 16dp `#FA243C` swatch dot.
- theme: `system` | `light` | `dark`.

changing either recomposes the theme in place (effects spec); persisted in our preferences (dataStore — note r1: host androidx datastore classes exist but we bundle our own shaded copies like everything else). on the rail layouts (≥600dp) the same card is reachable from a `settings` icon button pinned at the rail bottom, opening discover scrolled to this card — no separate settings destination in v1.

---

## 6. mini-player and full now-playing (shared spec)

the mini-player and §5.1 are two sizes of one component tree driven by the same ui-state (§5.1 binding); keep one `NowPlayingUiState` and two layouts, so behaviour (gating, live rules, scrubber) cannot drift between them.

### 6.1 mini-player

shown on `queue`/`discover` when state is `Active`/`Live` (§3.2). a `surfaceContainer` bar (no card-in-card), height 72dp, `medium` top corners where it meets content is **not** used — it sits flush above the navigation bar with a top `HorizontalDivider`:

- leading: 48dp artwork (`small` corners) + placeholder rule (§5.0).
- middle (weight 1): title `titleMedium` 1 line, artist `bodyMedium` 1 line. content description on the whole row: "now playing: {title} by {artist}. tap to open player."
- trailing: play/pause `IconButton` (48dp target; `FilledIconButton` 48dp when buffering replaced by `ContainedLoadingIndicator` at the same footprint), `skip_next` `IconButton` `GATED` on the next-item command (hidden when unavailable, e.g. some live radio) — no skip-previous in the mini player (width discipline; it exists in the full player).
- top edge: 3dp progress strip — determinate `LinearProgressIndicator` fraction for on-demand, indeterminate `LinearWavyProgressIndicator` for live/buffering (§6.4). the strip is decorative for talkback (`clearAndSetSemantics {}`), progress is conveyed by the full player's slider.
- tap anywhere except the buttons → navigate to `playing` (spatial-spec `AnimatedContent`). no swipe gestures on the mini-player in v1 (swipe-to-skip conflicts with list scroll and is undiscoverable).

### 6.2 scrubber (full player)

- component: material3 1.5 `Slider(state = sliderState)` where `sliderState = remember { SliderState(value = …, steps = 0, valueRange = 0f..durationMs) }` (stateful api, r4 §1 — `onValueChange` moved onto the state in 1.5). thumb/track defaults (expressive-tuned); active track in `primary`.
- position source: media3 controller has no position flow. poll `controller.currentPosition` / `controller.duration` / `controller.isPlaying` from a `LaunchedEffect` loop every 500ms while `Active`, plus immediate refresh on every `Player.Listener` event. duration from the player, falling back to `mediaMetadata.durationMs`-equivalent when the player reports unset.
- **scrubbing discipline (the part that makes it feel broken if skipped):** while the user drags (`sliderState` is being interacted with / local `isScrubbing` flag), the poller must not write into the slider — the slider shows the drag value and the elapsed label follows the drag. on release (`onValueChangeFinished` on the state), if `COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM` (or the seek-in-current-item capability) is available, `controller.seekTo(valueMs)`; then resume following. seek is a standard command, `CONFIRMED` r2 §2a, subject to the dynamic capability mask.
- labels: elapsed left, remaining right (`-m:ss`), tapping either toggles remaining ↔ total-duration display. format `m:ss` (hours only when ≥ 1h). labels are `labelMedium`, not live regions.
- steps/keyboard: slider keeps its default step semantics; talkback/switch-access can increment in 5% steps via the slider's own semantics — set `stateDescription = "seek"` and ensure the value text reads as a duration, not raw ms (§8).
- unavailable cases: duration unknown/unset, live (§6.4), or seek not in `availableCommands` → slider is replaced (not just disabled) by the wavy strip + a short line `bodyMedium` "seeking isn't available for this stream." a permanently greyed slider invites poking; absence with an explanation does not.

### 6.3 transport

all standard player commands, `CONFIRMED` r2 §2a, every one `GATED` on `availableCommands` and re-rendered on `onAvailableCommandsChanged` (the host re-gates by capability — live radio disables seek/skip, r2 §1):

| control | component | command | availability rule |
|---|---|---|---|
| play / pause | `FilledIconButton`, 72dp, `primary` container | `play()` / `pause()` per `isPlaying` | always in `Active`; buffering swaps glyph for `ContainedLoadingIndicator` (same button, description "buffering") |
| skip next / previous | `IconButton` 56dp | `seekToNext()` / `seekToPrevious()` | hidden when the command is absent; **disabled-but-visible** only while buffering (the one exception to §0's no-dead-controls rule — transport must not reflow mid-gesture) |
| ±30s | `IconButton` (`replay_30` / `forward_30`) | `seekTo((pos ∓ 30_000).coerceIn(0, duration))` | only when seek is available and not live. **not** implemented via media3 `seekBack()/seekForward()` (their increment is session-defined, not guaranteed 30s) and **not** via the raw service intents `…ACTION_REWIND_30`/`…ACTION_FAST_FORWARD_30` (r2 §4 — real, but blunt: no result, background-start limits; kept as a documented last-resort fallback, not wired in v1) |
| shuffle | `ToggleButton` in the §5.1 button group, checked = `shuffleModeEnabled` | standard `setShuffleModeEnabled(!current)` when `COMMAND_SET_SHUFFLE_MODE` advertised | state always read back from the player; never optimistic-local |
| repeat | `ToggleButton`, checked = mode ≠ off, icon `repeat` (all) / `repeat_one` (one) | standard `setRepeatMode(next)` cycling off → all → one → off (`COMMAND_SET_REPEAT_MODE`) | content description announces the full mode ("repeat off/all/one"), not just "on" |

shuffle/repeat via the host's *custom* toggle commands (`…action.ACTION_SHUFFLE` / `…action.ACTION_REPEAT`, `C3891e0.java:417-423,606-616` — parameterless toggles) are fallback-only: use them solely if the standard command is missing but the custom one is advertised, and re-read state from the player afterwards; never mix both paths for the same control, or a double-toggle nets to nothing.

### 6.4 live and buffering

- live detection (any true): playback extra `isLiveStream`, metadata extra `IS_LIVE_RADIO_STATION`, player reports live window (`isCurrentMediaItemLive`) / unset duration with a live position. on conflict, player > extras.
- live ui: scrubber → wavy strip (§6.2); ±30s and (when gated off) skip hidden; a tertiary "live" badge (`labelSmall`, text-first, §2.2) replaces the album line; queue still lists (station queues exist) but durations hide. favourite on a station item still applies (host favourite acts on the current item, §6.5) — radio like/dislike does not ship in v1 (§5.1).
- buffering (`STATE_BUFFERING`): play button shows `ContainedLoadingIndicator`; mini-player strip goes wavy-indeterminate; transport otherwise stays put (no layout shift — indicators occupy reserved footprints). if buffering exceeds ~10s with no state change, snackbar "still buffering — open apple music?" with the `HANDOFF` action. no timers that auto-fire intents.

### 6.5 favourite

`CONFIRMED` reachable, with care (r2 §1): the host handles custom command `…action.FAVORITE` (`com.apple.android.music.playback.action.FAVORITE`) with **no args and no caller check** — it toggles favourite on the *current* item (`C3891e0.java:472-475`).

- control: `FilledTonalToggleButton` in the §5.1 button group; checked from `mediaMetadata.rating` heart value when present. when rating is absent, fall back to treating `LIKE_STATE` ≠ 0 as liked **only after** an on-device extras dump confirms the int vocabulary (r2 lists the key, not its values) — until then, absent rating renders unchecked and the toggle still works (the host re-pushes metadata after the toggle, which is our confirmation).
- send: `sendCustomCommand(SessionCommand(ACTION_FAVORITE, Bundle.EMPTY), Bundle.EMPTY)`, `GATED` on that command being advertised to our controller (§1.3 caveat — if the injected build lands in the restricted self set and it is not advertised, the button is hidden, and that is the correct outcome, not a bug to work around).
- feedback: no optimistic flip; the icon fills when the host's next metadata push says so (effects-spec colour transition). failure result → snackbar "couldn't update favourite in apple music."

---

## 7. motion and interaction details

- destination changes: `AnimatedContent` on the nav host, fade + slight horizontal slide on `defaultSpatialSpec`; mini-player appears/disappears with a vertical size+fade on the same spec (it must never jump the queue list — animate the scaffold bottom inset, do not overlay).
- track change: artwork crossfades (effects spec) + 0.96→1.0 scale (spatial spec); title block crossfades; scrubber resets without animating its value (a sliding thumb across a track change reads as a seek).
- fab menu: component-built-in expansion, items stagger on the spatial spec; scrim-less, dismiss on outside tap / back / item tap.
- button group overflow: rely on `animateWidth` squish (r4 §1) — at 200% font scale or narrow widths the favourite toggle may compress; icons never shrink below 24dp glyph / 48dp target because the group is icon-only (§8).
- haptics: none custom in v1 (no `HapticFeedback` calls beyond component defaults). a front-end that buzzes on every skip is showing off.
- pull/back: system back from queue/discover → playing; from playing → leaves the activity (host app keeps playing; our exit never calls stop — there is no "stop" affordance anywhere in v1, deliberately: the raw `ACTION_STOP` service intent (r2 §4) is destructive-adjacent and out of scope).
- configuration change / process death: ui state is rebuilt from the controller on rebind (the session is the source of truth, §5.0); only appearance settings and recent searches persist locally. never persist a copied queue.

## 8. accessibility and adaptive layout

accessibility (checked against every screen above):

- touch targets: everything interactive ≥ 48×48dp (play 72dp, transport secondary 56dp); queue remove and recent-search forget buttons are 48dp hit areas around 24dp glyphs. the scrubber thumb gets the slider's default semantics plus a 48dp-tall touch row.
- content descriptions (exact patterns): play "play", pause "pause", buffering "buffering", next "next track", previous "previous track", back-30 "back 30 seconds", fwd-30 "forward 30 seconds", shuffle toggle "shuffle on/off" with `stateDescription`, repeat "repeat off/all/one", favourite "favourite" / "remove from favourites" `GATED` label per state, queue row "play {title} by {artist}" / "now playing: {title}", shortcut cards "{label}. opens in apple music." (the handoff is announced *before* the tap, not discovered after).
- state announcements: track title/artist block is a polite live region so track changes are announced once; the scrubber and progress strips are explicitly **not** live regions (position spam is the classic failure here). snackbar messages are the error channel and inherit snackbar semantics.
- text scaling: layouts tested at 200%: full player becomes a single scrollable column (artwork shrinks to 56vw before anything truncates), button groups stay icon-only, navigation labels may ellipsise once but icons remain. no fixed-height text containers anywhere.
- contrast: both schemes (§2.2) checked for `onSurface`/`onSurfaceVariant` body text ≥ 4.5:1 on their containers; artwork-adjacent metadata text sits on `surface`, never directly on artwork (no scrim-dependent legibility).
- reduced motion per §2.5; wavy/loading indicators are the only perpetual motion, and only in genuinely indeterminate states.

adaptive summary (details in §3.2): compact = bottom bar + stacked player (the design target; everything above is specified for it first). medium/expanded = rail + player becomes two columns (artwork left column max 420dp, metadata/scrubber/transport right column, both vertically centred, content capped at 840dp wide); queue/discover cap content at 720dp. landscape compact-height: player two-column variant reuses the expanded arrangement at any width when height < 480dp. no separate tablet ui, no foldable posture tricks in v1.

## 9. out of scope / v1.1 candidates (all blocked on named unknowns, not effort)

- queue drag-reorder: needs `ARGUMENT_PLAYBACK_QUEUE_MOVE_TARGET_TYPE` values decoded / device-verified (§5.2).
- radio like/dislike: needs `COMMAND_ARGUMENT_RADIO_LIKE_STATE` + `LIKE_STATE` int vocabularies verified on device (§5.1, §6.5).
- crossfade + vocal-attenuation controls: commands confirmed (r2 §1) but arg ranges/states need a device pass; belong in a small "playback" sheet if added.
- artwork-tinted theming: needs `ARTWORK_JOE_COLORS` format decoded (§2.2).
- lyrics display: no controller-reachable text source (§5.1).
- anything browsable (library, catalogue, charts, recommendations): gated root (r2 §2b); `HANDOFF` forever unless apple ships a public browser allowlist path.

## 10. tokens (drop-in kotlin)

```kotlin
package lol.djungelskog.m3e.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// colour ---------------------------------------------------------------
val AppleMusicRedSeed = Color(0xFFFA243C)   // swatch / seed only, never a bg (§2.2.1)
// AppleRedLight / AppleRedDark: exactly as §2.2.1.

enum class ColourMode { Dynamic, AppleRed }
enum class ThemeMode { System, Light, Dark }

fun colourScheme(ctx: Context, colour: ColourMode, dark: Boolean): ColorScheme = when (colour) {
    ColourMode.AppleRed -> if (dark) AppleRedDark else AppleRedLight
    ColourMode.Dynamic  ->
        if (Build.VERSION.SDK_INT >= 31) {
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        } else if (dark) AppleRedDark else AppleRedLight   // api 30 fallback
}

// colour-role usage (the contract, §2.2): primary = play + active scrubber +
// selected nav + favourite-on. tertiaryContainer = live badge.
// error = destructive confirm text only. surfaces stay neutral so artwork
// keeps its own colours in dynamic mode.

// type -----------------------------------------------------------------
val M3eTypography = Typography()  // stock 1.5.0 scale; role map in §2.3.
                                  // FontFamily.Default only — no bundled fonts.

// shapes ---------------------------------------------------------------
val M3eShapes = Shapes(               // §2.4
    extraSmall = RoundedCornerShape(4.dp),
    small      = RoundedCornerShape(8.dp),
    medium     = RoundedCornerShape(16.dp),
    large      = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

// spacing / sizes (dp) ---------------------------------------------------
object Dimens {
    val screenPadding      = 16.dp   // compact horizontal inset
    val screenPaddingWide  = 24.dp   // >= 600dp
    val sectionGap         = 24.dp
    val itemGap            = 8.dp
    val artworkFull        = 360.dp  // max, compact portrait (§5.1)
    val artworkFullWide    = 420.dp  // two-column player (§8)
    val artworkMini        = 48.dp
    val artworkQueue       = 48.dp
    val playButton         = 72.dp
    val transportSecondary = 56.dp
    val touchMin           = 48.dp   // hard floor, §8
    val miniPlayerHeight   = 72.dp
    val progressStrip      = 3.dp
    val cardMinHeight      = 72.dp   // shortcut cards (§5.5)
    val contentMaxPlaying  = 840.dp
    val contentMaxList     = 720.dp
}

// motion -----------------------------------------------------------------
// no duration/easing constants exist in feature code. always:
//   MaterialTheme.motionScheme.defaultSpatialSpec<Float>()  // layout/artwork
//   MaterialTheme.motionScheme.defaultEffectsSpec<Color>()  // state colour
//   MaterialTheme.motionScheme.fastSpatialSpec<Float>()     // fab menu, bars
// root theme: MaterialExpressiveTheme(motionScheme = MotionScheme.expressive(), …)
//
// polling: position poll 500ms while Active (§6.2) — a ui cadence constant,
// not a motion value; keep it next to the player binding, not here.
```

deep-link table (single source for §3.4/§5.5; all `apple-music://` fired with `setPackage("com.apple.android.music")`):

```kotlin
object Handoffs {
    const val HOME    = "apple-music:///foryou"
    const val NEW     = "apple-music:///browse"
    const val RADIO   = "apple-music:///radio"
    const val LIBRARY = "apple-music:///library"
    const val SEARCH  = "apple-music:///search"
    const val REPLAY  = "https://replay.music.apple.com/"   // host-restricted route
    const val MY_STATION = "apple-music:///station/me"      // play route (autoplays host-side)
    fun album(id: String)  = "apple-music:///album/$id"     // only with a real store id (§5.1)
    fun artist(id: String) = "apple-music:///artist/$id"
}
```

custom-command constants: do **not** copy strings into this table by hand — lift them verbatim from `com/apple/android/music/playback/MediaSessionConstants.java` in the host sources (they are stable string constants in the shipped app; retyping invites silent typos that fail as no-ops). the v1 set is: `ACTION_FAVORITE`, `ACTION_ADD_TO_LIBRARY`, `ACTION_REMOVE_FROM_LIBRARY`, `ACTION_CREATE_STATION`, `ACTION_ENABLE_CONTINUOUS_PLAYBACK` (+ `…_ARG_ENABLED`), `ACTION_CLEAR_QUEUE_SECTION`, `COMMAND_REMOVE_QUEUE_ITEM` (+ `COMMAND_ARGUMENT_PLAYBACK_QUEUE_ID`), and fallback-only `ACTION_SHUFFLE` / `ACTION_REPEAT` (§6.3). every one is sent only when advertised (§1.3).
