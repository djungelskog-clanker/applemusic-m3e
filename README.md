# applemusic-m3e

a material 3 expressive jetpack compose front-end for apple music on android —
built for version **7.0.3 (versionCode 1626)** of the official app.

it's a **companion app**, not a mod: it installs next to the official,
play-installed apple music app and drives it through android's standard
media session (`MediaController`), its exported artwork providers and its
deep links. the official app is never patched, re-signed or modified, so
your sign-in, subscription, downloads and playback stay exactly as they were.

## what it does (v1)

- **playing** — expressive now-playing screen: large artwork, scrubber,
  play/pause, next/previous, ±30 s, shuffle/repeat, live position
- **queue** — the current queue from the media session, tap a row to jump
- **discover** — play by search, play a pasted `music.apple.com` link or
  store id, and shortcut cards that deep-link into the original app's own
  screens (listen now, browse, radio, library, search, replay)

browsing the catalogue/library *inside* this app isn't possible: apple's
media-browser root is allowlist-gated to android auto/system callers, so
browsing honestly stays in the original app, one tap away. the research
that established this is in `docs/research/r2-external-control-surface.md`.

## what this is, and isn't

this repository contains only code and documentation written for this
project. it contains no apple code, no apple apk, no decompiled apple
sources and no apple assets, and releases never will. the ui talks to the
official app only through public android surfaces (media session, intents,
content providers) that android exposes to any installed app.

you still need your own apple account/subscription and the official app
installed — apple's servers decide what you can play. this is an unofficial
personal project, not affiliated with or endorsed by apple. "apple music"
is a trademark of apple inc. nothing here is legal advice.

## build

```sh
# toolchain (once): android cmdline tools -> sdk in toolchain/sdk (gitignored)
#   platforms;android-37.0  build-tools;37.0.0
cd ui && ./gradlew :app:assembleRelease --no-daemon
# sign with your own locally generated key (never commit keys), e.g.:
#   apksigner sign --ks ~/.secrets/applemusic-m3e/m3e.keystore app/build/outputs/apk/release/app-release-unsigned.apk
```

stack: kotlin 2.4.10 · agp 9.5.3 · compose bom 2026.11.01 (material3 1.5.0)
· compileSdk 37 / targetSdk 36 / minSdk 30 · media3-session · coil 3.
low-ram build notes live in `docs/research/r4-toolchain-m3e.md`.

## layout

```
ui/         the compose app (lol.djungelskog.applemusic.m3e)
docs/
  research/   r1 host compose inventory · r2 external control surface
              r3 re-sign/integrity risks · r4 toolchain & m3e versions
  decisions/  d1 architecture (companion, not patch) · d3 publishing
  design/     d2 material 3 expressive design spec
toolchain/    setup scripts + version pins (sdk itself is gitignored)
patcher/      gated experiment notes only — not the product (see d1)
```

## decisions worth knowing

- **why not patch the apk?** re-signing risks server-side play-integrity
  refusal, wipes the app's data on install, and conflicts with apple's
  other suite apps. the companion gets now-playing, queue, transport and
  play-by-search/id without touching any of that (`docs/decisions/d1-architecture.md`).
- **pinned to 7.0.3.** the external surface is isolated in one `HostBridge`
  module; a future apple music update may need it re-checked, but your
  music can never break — it's never ours.
- versions are tagged `vX.Y.Z+am7.0.3-1626`.

## licence

mit for our code only — see `LICENSE` and `NOTICE`. no rights are granted
in apple music, the apple name/logo, artwork or any apple code.
