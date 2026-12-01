# d1 — architecture for the material 3 expressive ui

status: accepted, 2026-12-01. pinned to apple music android `7.0.3` (`versionCode 1626`, `com.apple.android.music`). user-supplied-copy patch model: the user lawfully supplies their own apk copies; nothing apple-signed is redistributed.

evidence: `docs/research/r1-host-compose-inventory.md`, `r2-external-control-surface.md`, `r3-resign-integrity-risks.md`, `r4-toolchain-m3e.md`, and `../../apk-analysis/reports/REVIEW.md`.

## decision

**primary route: b — a standalone companion apk.** one new app, own package (`lol.djungelskog.applemusic.m3e`), own signature, built in jetpack compose with material 3 expressive. it drives the *unmodified, play-installed* apple music app from outside, via the media3 session, deep links and exported providers documented in r2. it never patches, re-signs, replaces or injects into the host.

the host patch line (routes a and c) is not the product. it survives only as one gated, throwaway experiment (§ test plan) whose result may — may — justify revisiting a later. v1 ships and is fully useful whether that experiment passes or never runs. this ordering is the whole point of the decision: the thing alice installs first does not depend on the one unknown (server-side integrity enforcement, r3) that static analysis cannot settle.

## why b wins on the stated criteria

- installability: one small apk, installed *next to* the store app. no uninstall, no signature conflict, no split merging. routes a/c all force uninstall-first (r3 #11), wiping accounts, adi provisioning and offline licences, and then a merged universal apk.
- auth/playback survival: untouched by construction. sign-in, fairplay spc→ckc, downloads and subscriptions stay inside apple's signed, play-installed build, so play integrity verdicts (r3 rows 1–4) keep passing. a and c bet the entire product on apple not enforcing those tokens server-side.
- implementation risk/time: b needs no smali, no dex injection, no reflection into obfuscated `w0/p1/z0` classes (r1), no shaded-compose surgery. it is a normal compose app, buildable with the r4 toolchain (agp `9.5.3` / gradle `9.x`, kotlin `2.4.10`, compose bom `2026.11.01` → material3 `1.5.0`, `compileSdk 37`, `targetSdk 36`, `minSdk 30`).
- maintainability pinned to 7.0.3: b couples only to the host's *external* surface — a service component name, intent schemes, provider authorities and documented-ish session extras (r2). that surface is versioned in one `HostBridge` module with runtime capability checks. a couples to obfuscated internal class names that change every release (r1 §1.2, §2) and would need re-deriving per version; even pinned to 7.0.3 it is the most fragile option in the room.
- what it unlocks: everything a now-playing-centred expressive ui actually needs (r2 §2a, §2c, §3, §5 — detailed in the mvp below). what it cannot do — sanctioned library/catalogue browsing — a in-process ui cannot reliably do either without reverse-engineering obfuscated internal apis, so a buys little real feature for its risk. browse therefore becomes deep links into the original app's own screens (§ mvp).

## rejected alternatives

### a — patched universal apk + injected `classes5.dex` compose launcher in-process

rejected as the product, for stacked independent reasons (any one would suffice):

- r1: the host's compose/material3 exists only under r8-renamed packages (`w0`, `p1`, `z0`, …). injected code cannot reference host material3 by name and must bundle *and relocate/shade* its own compose, lifecycle and activity-compose, dodging the kept-name `androidx/compose/ui/platform/*` stub in `classes.dex` that would otherwise shadow-bind (r1 §3–§4). doable, but it is the fiddliest build in the project on a 2-core / 3.8 gb aarch64 vm (r4 §2, §4).
- the in-process bridge is the weak part, not the ui: internal player/library classes are obfuscated, so "bridging to internal player/library" means reflective calls into renamed classes found by metadata archaeology — brittle, slow to build, and exactly the part that rots. the honest subset of a (injected ui limited to launching original activities + controlling its own media session) is functionally *less* than b, because b already gets that session from outside (r2 §2a).
- r3: re-signing puts sign-in, commerce and possibly playback behind an unenforceable-from-static-analysis integrity question (rows 1–4), plus `INSTALL_FAILED_SHARED_USER_INCOMPATIBLE` if any apple-signed suite app is present (#9), plus total local-data wipe on install (#11). the product would be one server-side bag change (`externalAppIntegrity.paths`, r3 § the play integrity question) away from breaking after shipping.
- update story: a patched build can never take a play update; every host update restarts the merge/shade/patch pipeline.

### c — manifest/icon/name-only patched apk + companion app

rejected. it pays *all* of a's platform costs — merge the splits, strip split/stamp meta-data (r3 #17–#19), re-sign, uninstall-first data wipe, integrity exposure, shared-uid conflict — and the only thing it buys over b is cosmetic (icon/name). the companion in c would use the identical external bridge as b, so the functional delta over b is exactly zero. if the re-sign experiment (§ test plan) ever passes and a rebranded single icon becomes desirable, c can be revisited then as a packaging flourish; it is never a reason to re-sign.

## mvp feature scope

### v1 must-build

1. **now playing (the home screen).** expressive layout: large artwork, title/artist/album, wavy progress with seek, play/pause, next/previous, seek ±30 s, shuffle and repeat toggles, like state from metadata rating, live-radio state handled (seek/skip disabled when the host's capability mask says so, r2 §1). transport state comes from the media session, so it stays correct when playback is started from the original app, a widget or android auto.
2. **queue (read + play).** list the session timeline/queue with the full apple extras (r2 §1 queue/metadata), highlight the current item, tap an item to jump to it. artwork per row.
3. **play something now, two ways.** (a) "play by id/link": paste or share a `music.apple.com` link or a store (adam) id → play it via `setMediaItem` with that id (r2 §2c). (b) "play by search": type a query → fire the host's `MEDIA_PLAY_FROM_SEARCH` handling so the host searches and plays the top hit (r2 §3). both end in the now-playing screen.
4. **jump-off grid (browse replacement).** expressive shortcut cards that deep-link into the original app's own screens: home/listen now, browse/new, radio, library, search, replay (r2 §3 route table, `music.apple.com` https and `apple-music://` forms). the original app remains the browser; the companion is the remote + launcher. this is a feature, not an apology: those screens are native, signed-in and complete.
5. **artwork everywhere**, from the layered sources in § bridge apis.
6. **connection honesty.** detect: host not installed, host installed but nothing queued (media session exists, timeline empty), host playing. each state gets a real screen (e.g. "open apple music / pick something" deep-link button), never a spinner forever. host-version check surfaces a "built for 7.0.3, host is x — things may differ" notice instead of silent weirdness.
7. **expressive design system.** `MaterialExpressiveTheme` with `MotionScheme.expressive()`, dynamic colour seeded from current artwork, expressive components where they are stable in material3 `1.5.0` (r4 §1): `FloatingActionButtonMenu` or floating toolbar for primary actions, `LoadingIndicator`, toggle/button groups for shuffle/repeat/mode, wavy progress for playback position. one-handed, large-touch-target layout is the brief's reason to exist.

### explicitly cut from v1

- **library/catalogue browsing inside the companion** (playlists/albums/artists/songs trees, search result lists). root cause: `onGetLibraryRoot` is allowlist-gated to android auto / google / system / notification-listener callers (r2 §1–§2b); a normal third-party app gets error `-4`. the two inferred side-channels (requesting `__AUTO_ROOT__` children without a root, and the ungated session search in r2 §2b) are *probes*, not dependencies: v1 may try them behind a capability flag and must degrade silently to the deep-link grid when they fail (see § fallback). no v1 screen may require them.
- queue mutation (add/remove/move/clear) and favourite/create-station/crossfade/vocal-attenuation custom commands — the commands exist and are advertised to non-self controllers (r2 §1), but their argument bundles must be confirmed on-device first. v1.1 candidates, gated on that probe, not v1 promises.
- lyrics, downloads/offline management, account/subscription flows, cast/shareplay controls, equalizer, settings of the host. all remain one deep link away in the original app.
- widgets, notifications and any background service of our own beyond keeping the controller connection while the ui is open. in particular the raw service intents in r2 §4 (`ACTION_LOGOUT`, `KILL_SERVICE`, …) are **not** used: they are unchecked and destructive, and a companion has no business firing them.
- replacing/hiding the original app or its icon; any host modification. (that was route c.)

## exact bridge apis used

all in one module, `lol.djungelskog.applemusic.m3e:hostbridge`, so a host update touches one place. package/component constants are pinned to 7.0.3 and re-verified at runtime.

- **session connection (primary).** plain media3 `MediaController` (not `MediaLibraryController` — no library root is requested, avoiding the allowlist entirely) built against `SessionToken(ComponentName("com.apple.android.music", "com.apple.android.music.player.MediaPlaybackService"))`, via `MediaController.Builder(context, token).buildAsync()` (guava `ListenableFuture` release pattern). r2 §1: `onGetSession` returns the session to every caller; non-self controllers receive the extended command set. our own package/signature is irrelevant to the host here — that is the point.
- **transport + state.** standard `Player` api on the controller: `play/pause`, `seekToDefaultPosition(index)` for queue taps, `seekTo(positionMs)`, `seekForward/seekBack` (and ±30 s via explicit `seekTo` offsets mirroring the host's own 30 s actions), `setShuffleModeEnabled`, `setRepeatMode`, plus listeners on `onMediaMetadataChanged`, `onPlaybackStateChanged`, `onTimelineChanged`, `onAvailableCommandsChanged`. available commands are always read from the player, never assumed — the host gates seek/skip/shuffle by live-radio and stream capability (r2 §1).
- **now playing + queue data.** `player.currentMediaItem` / `player.getMediaItemAt(i)` over the whole timeline; read `MediaMetadata` title/artist/album/duration/track numbers and the apple extras bundle keys from `MediaSessionConstants` as catalogued in r2 §1 (`METADATA_KEY_MEDIA_ID`, `…_PERSISTENT_ID`, `…_ALBUM_ID/ARTIST_ID`, `…_ITEM_QUEUE_ID`, `…_LIKE_STATE`, `…_IN_LIBRARY`, `…_IS_LIVE_RADIO_STATION`, container id/type, joe colours, …). keys are copied as string constants into `HostBridge` with the 7.0.3 values; unknown/absent extras are treated as absent data, not errors.
- **play by store id.** `controller.setMediaItem(MediaItem.Builder().setMediaId(<adamId>).build())` then `prepare()` + `play()`. r2 §2c: non-auto media ids fall through to `StorePlaybackQueueItemProvider`, so a song/album/playlist/station store id plays if the signed-in account is entitled. link input is normalised first: `music.apple.com/…/album/{id}`, `/song/{id}`, `/playlist/{id}`, `/station/{id}` (and `apple-music://` forms) → trailing id extraction; anything unparseable is offered as a deep link instead (below) rather than failing.
- **play by search query.** explicit intent to the host's exported `MainActivity`: action `android.media.action.MEDIA_PLAY_FROM_SEARCH` with extra `query` (plus `android.intent.extra.focus`/artist/title extras when the ui has them), component `com.apple.android.music/.common.MainActivity` (r2 §3, confirmed handler `MainActivity.k1()`). fallback if that intent ever stops resolving: session `setMediaItem` with `RequestMetadata.searchQuery` set (r2 §2c voice-search path).
- **deep links (browse replacement + content pages).** `ACTION_VIEW` on `https://music.apple.com/...` and `apple-music:///...` routes from r2 §3: `/foryou`, `/browse`, `/radio`, `/library`, `/search`, `/album/{id}`, `/song/{id}`, `/artist/{id}`, `/playlist/{id}`, `/station/{id}`, `/replay`. fired with the host package set explicitly so a browser never intercepts them. station links autoplay in the host (r2 §3) — the ui labels them "plays in apple music".
- **artwork, in priority order.** (1) `MediaMetadata.artworkUri` from the session (remote url, r2 §1) loaded with coil. (2) `ArtworkContentProvider`: `content://com.apple.android.music.provider.ArtworkProvider/library/<contentType>/<persistentId>` with `?token=…&trackPid=…` when the session extras supplied a persistent id (r2 §5, exported, no permission, mode `"r"`). (3) `WidgetImageProvider`: `content://com.apple.android.music.provider.WidgetImageProvider/image?url=<encoded remote url>&size=<dp>` as a resize/round proxy fallback (r2 §5). (4) local placeholder generated from joe colours in the metadata extras. no artwork path requires any permission or host cooperation beyond what r2 confirmed.
- **session search / auto-tree probe (experimental, hidden by default).** a `MediaLibraryController` connection attempting `getLibraryRoot` (expect error `-4`), children of `__AUTO_ROOT__`, and `search`/`getSearchResult` (r2 §2b inferred leaks). result only flips an internal capability flag that may enable a v1.1 browse surface; v1 ui does not render anything from it.
- **not used:** `PLAY_PROVIDER` custom command (requires parcelling host-internal `PlaybackQueueItemProvider` classes, r2 §2c — impractical and fragile from outside), raw `MediaPlaybackService` start intents (r2 §4), widget/notification surfaces (none exist externally, r2 §4), the `AMSStableIdentifier` provider and sdk-auth activities (peer/auth surfaces, not playback).

dependencies this implies: `androidx.media3:media3-session` (+ `media3-common`), compose bom `2026.11.01` / material3 `1.5.0`, coil 3 for artwork, guava listenable-future plumbing that media3-session already brings. no host classes, no reflection, no hidden apis.

## patch pipeline steps

the product has **no host patch pipeline** — that is the decision. two pipelines exist instead:

### product pipeline (companion, the thing that ships)

1. toolchain per r4 §2/§5, under `~/workspace/applemusic-m3e/toolchain/`: cmdline-tools → `sdkmanager "platforms;android-37" "build-tools;37.0.0"` (confirm the exact 37 platform package name with `sdkmanager --list`), check `file` on `aapt2`/`zipalign` for aarch64, fall back to uber-apk-signer (pure java) if native tools are x86_64. on this vm: gradle with `org.gradle.daemon=false`, `-Xmx1536m`, in-process kotlin compile (r4 §2 ram settings).
2. build the companion as a normal agp module (agp `9.5.3`, kotlin `2.4.10`, compose compiler plugin, bom `2026.11.01`), `assembleRelease` with `isMinifyEnabled=false` for v1 (keep the build simple; shrink later if size matters).
3. sign (§ signing plan), `apksigner verify --verbose`, done. output: one `applemusic-m3e-<version>.apk`.

### gated probe pipeline (throwaway, only to run § test plan; never shipped)

this exists to settle r3's open question with the cheapest possible artefact — a re-signed but otherwise *code-unmodified* universal build. if this fails, no patched-ui work of any kind is ever started.

1. obtain the three user-supplied apks for 7.0.3: `base.apk`, `split_config.arm64_v8a.apk`, `split_config.xxhdpi.apk` (review.md header). confirm hashes against the teardown record.
2. merge (r3 § universal-apk merge checklist, r4 §3): `apktool d base.apk`; copy `lib/arm64-v8a/*.so` from the abi split into the decoded tree; merge the xxhdpi split's resources via apktool rebuild (never transplant a compiled `resources.arsc`); keep `versionCode 1626`.
3. strip from the manifest/meta-data: `android:requiredSplitTypes`, `com.android.vending.splits.required`, `com.android.vending.splits`, `com.android.vending.derived.apk.id`, and the play stamp (`com.android.stamp.*`, `stamp-cert-sha256`). do **not** inject any dex, activity or code — the probe must isolate "re-signed" as the only variable. leave `sharedUserId="com.apple.android"` in place for the probe only if the test device has no other apple suite app (see § test plan device prep); record which choice was made.
4. rebuild: `apktool b` → align (uber-apk-signer or sdk `zipalign`) → sign v2-only with the dedicated probe key (§ signing plan) → `apksigner verify`.
5. this artefact is deleted or archived after the experiment. it is not distributed, not installed on alice's daily phone, and not a fallback product.

## signing plan

- **companion (product):** one self-generated keystore, created once for this project and kept for the project's life (`keytool -genkeypair -keystore signing/m3e-release.jks -alias m3e -keyalg RSA -keysize 4096 -validity 10000`), stored outside the repo with its password in the secrets store, never in git or chat. every companion release is signed with this same key (`apksigner sign --v2-signing-enabled true --v1-signing-enabled false`, valid because `minSdk 30`), so companion updates install in place forever. the key's identity means nothing to the host (r2: session connection is not signature-gated for plain controllers) — it exists purely for android's update continuity of our own app.
- **probe build:** a separate, clearly-named throwaway key (`probe-7.0.3.jks`). never reuse the companion key for a re-signed host build, and never sign anything intended for alice's phone with the probe key. if a patched line were ever (against this decision) productised, it would get its own third key and its own documented rotation story, because its updates can never come from play.
- hygiene: `apksigner verify --print-certs` output recorded for each artefact so "which key signed this file on the phone" is always answerable.

## install plan

companion (normal case, both routes deliver the same artefact):

- **via adb** (development, from this vm once `adb` from the r4 toolchain exists and the phone is paired/authorised): `adb install applemusic-m3e-<version>.apk` for first install, `adb install -r …` for updates. confirm with `adb shell pm list packages | grep djungelskog` and launch: `adb shell am start -n lol.djungelskog.applemusic.m3e/.MainActivity`. the original app is not touched; no uninstall of anything, ever, for the companion.
- **on-device installer** (alice's normal path): send her the single signed apk file; she opens it, android's package installer shows "install" (one-time "allow installs from this app" prompt for the sending app if not already granted), done. it appears as its own launcher icon next to apple music. updates are the same flow with a newer file — android offers "update" because package + signing key match.
- requirements surfaced in-app on first run: original apple music installed and signed in (deep link to its store page / launcher if missing). no permissions beyond network (artwork) are requested; there is nothing to grant, enable or root.

probe build (only on the designated test device, § test plan): backup warning first — installing it requires `adb uninstall com.apple.android.music` (signature mismatch, r3 #11), which deletes the account store, adi provisioning and all offline downloads on that device. install with `adb install merged-probe.apk`, run the experiment, then restore the real app from play and sign in again. never side-by-side "keep data" tricks; a dirty result settles nothing.

## test plan — the one device test that settles auth

question (r3 § what would settle the inferred rows): does a re-signed, non-play-installed 7.0.3 still authenticate and play, or does apple enforce the play integrity verdict server-side?

device prep: a spare/test device (or alice's phone only with explicit ok, scheduled, after warning). no apple-signed suite apps installed (removes the shared-uid blocker, r3 #9, so it cannot mask the result). play-installed apple music present and signed in first, to prove the baseline works on this device/account. play services available (integrity minting is gated on it, r3 row 1).

run, strictly in this order, recording pass/fail at each step (stop conditions in brackets):

1. baseline: stream one catalogue track in the play build. (if this fails, the account/device is the problem — fix before touching the probe.)
2. `adb uninstall com.apple.android.music`; install the probe build (§ gated probe pipeline, code-unmodified, only re-signed/merged). confirm it cold-starts to the signed-out shell without a crash loop.
3. silent auth / bag load: leave it on wifi 60 s — does it reach a signed-out-but-browsing state (bag-dependent content loads)?
4. **interactive sign-in** with the test apple id, including 2fa. [fail here = integrity (or amskit-native integrity, r3 row 4) enforced on account flows → verdict: patched line dead for auth, regardless of playback.]
5. **stream one catalogue track** end-to-end (fps spc→ckc happens invisibly; just: does it play past 30 s?). also one radio/station start. [fail here with sign-in passed = integrity/fpdi attached more deeply than the java layer shows, r3 rows 4/12 upgraded → patched line dead for playback.]
6. open a commerce surface (subscribe/account page in the webview). [fail only here = enforcement scoped to commerce → patched ui could theoretically browse/play but never convert or manage a subscription; still a no for a primary product, note it.]
7. offline: download one track, airplane mode, play it. (proves fresh adi/fairplay provisioning post-wipe works under the new signature, r3 rows 12–13.)
8. leave it 24 h / one cold restart and repeat step 5 once (tokens are re-minted at cold start, r3 row 1; a pass that decays is a fail).

verdict mapping, decided in advance: all steps pass → apple is (today) collecting integrity tokens without enforcing them on these flows; a/c become *possible*, not chosen (r3 notes the bag can widen enforcement server-side at any time, so even then b stays primary and any patched variant is a labelled toy). any failure at 4–5 → patched line permanently closed. failure only at 6–7 → patched line closed for anything account- or download-shaped, which is to say closed.

the companion needs its own, much duller acceptance pass on the same day: install next to the play build; start playback in the original app; confirm the companion shows correct now playing/artwork/progress and that pause/next/seek/shuffle/repeat act on the host; tap a queue item; play one pasted store id and one typed search query; open each deep-link card; kill and reopen the companion mid-playback and confirm it reconnects to the live session.

## fallback if re-signed playback fails

it already shipped. b does not touch the host signature, so the failure mode r3 describes cannot occur in the product: the play-installed app keeps passing integrity, keeps its data, keeps updating from play. concretely:

- the probe artefact is discarded, routes a/c are closed (not "paused"), and no further time goes into shading, smali or merge tooling beyond archiving this adr's reasoning.
- v1 scope is unaffected except that the experimental browse probe (r2 §2b side-channels) is *also* re-checked in the same session: if `getLibraryRoot` errors and the `__AUTO_ROOT__`/search leaks do not respond, the deep-link grid is simply the browse story, permanently, for 7.0.3.
- the only residual host-coupling risk in b is a future host update changing the external surface (extras keys, session behaviour, deep-link routes). mitigation, already in the design: `HostBridge` isolates every constant, state handling keys off `availableCommands`/metadata presence rather than assumptions, and the pinned-to-7.0.3 notice (§ mvp 6) tells the user instead of misbehaving. worst case after a host update, the companion degrades to a deep-link launcher until `HostBridge` is re-derived from the new apk — the user's music never breaks, because their music was never ours.

## consequences and open items

- alice ends up with two icons: apple music (the browser/account/download home) and the m3e app (the expressive remote). this adr accepts that as the honest shape of the external surface; merging them into one icon is precisely what routes a/c could not safely deliver.
- v1.1 queue-mutation/favourite/custom-command support and any browse surface depend on the on-device probes listed above; they are scheduled experiments, not backlog commitments.
- revisit triggers for this decision, exhaustively: (a) the § test plan probe passes all steps *and* alice explicitly asks for a single-icon build knowing it can break server-side at any time; (b) apple ships an official external browse/search api or widens the media-browser allowlist; (c) host moves past 7.0.3 and the external surface is re-audited (r2 must be re-run, at least in part). absent one of those, b stands.
