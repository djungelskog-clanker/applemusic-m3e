# d3 — publishing, legality posture and release engineering

date: 2026-12-01. status: decided. depends on: r3 (re-sign/integrity), r4 (toolchain/m3e).
model (given, not re-decided here): patch-only distribution. the user supplies their own
apple music 7.0.3 apk set; this project publishes only code written for this project.
no patched apple apk is ever published.

## 1. repo plan

- host/name: `github.com/djungelskog-clanker/applemusic-m3e`, **public**.
  (same account as the public slackbot repo; rename later is cheap, code is the asset.)
- licence for our own code: **MIT** (`LICENSE`, copyright djungelskog-clanker contributors),
  covering `ui/`, `patcher/`, scripts and docs in this repo. MIT is chosen over apache-2.0/gpl
  because this is a small personal interoperability/ui project: no patent posture to defend,
  no copyleft leverage worth the friction, and bundled compose/kotlin deps are apache-2.0
  anyway (their notices ship in `NOTICE` / dependency licences, MIT does not conflict).
  the licence covers only our code. it grants no rights in apple music, the apple name/logo,
  artwork, or any apple code — say so in `NOTICE`: "apple music is a trademark of apple inc.
  this project is not affiliated with or endorsed by apple."
- what must **never** be committed (not in history, not in releases, not in issues/prs):
  - apple apks/aabs, the input zip, extracted or merged apks, any patched output apk
  - decompiled output: jadx/apktool trees, `.dex`, smali, apple resources/assets,
    `resources.arsc`, apple `.so` native libs, extracted `classes.jar` from the host
  - the local analysis tree (`~/workspace/apk-analysis/`) — research docs may quote
    file paths, class names and short findings (r1–r4 already do), never copied sources
  - signing material: keystores (`.jks`/`.keystore`/`.p12`/`.pem`/`.key`), passwords,
    `keystore.properties`, apksigner configs with real paths to keys
  - tokens/secrets: apple id credentials, session/auth tokens, integrity tokens,
    dsid/adi data, cookies, `.env`, slack/google/apple credentials, device ids
  - build outputs containing the above: `dist/`, `work/`, merged/unsigned/aligned apks,
    crashlytics/`google-services` material copied out of the host apk
- `.gitignore` (repo root, committed on day one, before any build runs):

  ```gitignore
  # apple inputs & anything derived from them — never commit
  *.apk
  *.aab
  *.apks
  *.xapk
  *.dex
  *.so
  input/
  work/
  dist/
  out/
  apk-analysis/
  decompiled/
  # signing — keys live outside the repo (see §4)
  *.jks
  *.keystore
  *.p12
  *.pem
  *.key
  keystore.properties
  # secrets / local config
  .env
  .env.*
  !.env.example
  *.token
  # toolchain & build caches (toolchain/ holds scripts + notes only)
  toolchain/sdk/
  toolchain/*.zip
  toolchain/*.jar
  .gradle/
  build/
  local.properties
  ```

  notes: `*.jar` is **not** ignored globally — `uber-apk-signer`/apktool jars are downloaded
  by a toolchain script, not vendored; if a jar is ever deliberately vendored it gets a
  `!path` exception plus a licence note. belt-and-braces: enable github secret scanning +
  push protection on the repo, and run `gitleaks` in ci (§6). if apple-derived material is
  ever committed by accident: stop, purge history (repo is small/public = delete + recreate
  is acceptable), rotate anything secret, do not just delete-in-next-commit.

## 2. repo layout

```
applemusic-m3e/
  README.md            # legality posture (§3) + build instructions + pinned inputs (§5)
  LICENSE  NOTICE
  .gitignore           # §1
  ui/                  # our compose material 3 expressive code only (lol.djungelskog.m3e)
  patcher/             # merge/strip/inject/sign scripts; verify-inputs hash check (§5)
  docs/
    research/          # r1..r4 (findings, no apple sources)
    decisions/         # d1..d3, this file
    design/
  toolchain/           # setup scripts + version pins only; sdk itself gitignored
  .github/workflows/   # ci (§6)
```

build instructions (in README, following r4): toolchain into `toolchain/` (cmdline-tools,
`platforms;android-37`, `build-tools;37.0.0`, kotlin 2.4.10, compose bom 2026.11.01 /
material3 1.5.0, compileSdk 37, targetSdk 36, minSdk 30); user copies their own apk set
into `input/` (gitignored); `patcher/` verifies hashes (§5), merges base + splits,
strips split/stamp markers and `sharedUserId` (§4), injects our dex as the next free
`classesN.dex`, adds our launcher activity, aligns, signs with the local key (§4),
verifies with `apksigner verify`, writes the result to `dist/` (gitignored).

## 3. legality posture (README text)

use this text verbatim (or better, but do not strengthen it):

> ## what this is, and isn't
>
> this is a patcher, not a copy of apple music. this repository contains only code and
> documentation written for this project. it contains no apple code, no apple apk, no
> decompiled apple sources, and no apple assets, and releases of this project never will.
>
> to use it you must supply your own legally obtained copy of apple music for android
> 7.0.3 (versionCode 1626). the patcher checks the sha-256 of your files and refuses
> anything else. it merges your split apks into one apk, adds an alternative material 3
> expressive ui (a separate launcher entry point), and re-signs the result with a key
> you generate locally.
>
> what the patch does not do: it does not modify or circumvent drm, licence/key
> exchange, authentication, subscription/entitlement checks, or playback protection,
> and it does not touch the app's native libraries or account/auth code paths. the
> changes are limited to apk packaging (split merge, removing split/shared-user
> install markers), re-signing, and adding our own ui code alongside the original app.
> you still need your own apple account and subscription, and apple's servers still
> decide what you can play.
>
> warnings, plainly stated:
>
> - modifying and re-signing an app you obtained may breach apple's terms of service
>   and/or the google play terms, even where you own a subscription. your account could
>   be limited or terminated. that risk is yours.
> - a re-signed build cannot receive play store updates, cannot update in place over
>   the play-installed app (uninstall first; local app data is wiped), and may not
>   coexist with other apple apps that share `sharedUserId="com.apple.android"`
>   (see `docs/research/r3-resign-integrity-risks.md`).
> - apple's servers may refuse some services to a re-signed, non-play-installed build
>   (play integrity verdicts are checked server-side; whether and where apple enforces
>   this is documented as an open question in the research notes). this may stop working
>   at any time.
> - interoperability / reverse-engineering exceptions, where they exist, vary by
>   country and are fact-specific. nothing here is legal advice, and this text does not
>   claim the patch is lawful in your jurisdiction — it only describes what is and is
>   not distributed and what the code does.
>
> apple music is a trademark of apple inc. this is an unofficial personal project, not
> affiliated with or endorsed by apple.

care notes (not in README): every sentence above is factual per r3/r4 — the "ui only,
native/auth/drm untouched" claim must stay true in code; if a future change touches
auth/entitlement/drm-adjacent code, this text and this decision must be revised first,
and the default answer is don't. do not add "for educational purposes" — it does no
legal work and reads as a disclaimer of intent we don't need.

## 4. signing strategy

- one **personal keystore generated locally**, stored **outside the repo**, e.g.
  `~/.secrets/applemusic-m3e/patch.keystore` (never copied in, path/alias only in an
  untracked local config or env var; password via secret store/prompt, never in a file
  in the repo). generate once:

  ```sh
  keytool -genkeypair -v -keystore ~/.secrets/applemusic-m3e/patch.keystore \
    -alias m3e-patch -keyalg RSA -keysize 4096 -validity 10000
  ```

  4096-bit rsa, long validity (no play requirement, avoids expiry surprises). back it up
  with the rest of `~/.secrets`; losing it only costs a reinstall (data wipe), not data
  on any server — still, losing it means every future rebuild must uninstall first.
- sign with `apksigner`: **v2 + v3 enabled, v1 disabled** (`--v1-signing-enabled false`;
  minSdk 30 makes jar signing unnecessary, per r4 §3). align before signing (or use
  uber-apk-signer, which orders it correctly and is the aarch64-safe route in r4).
  verify with `apksigner verify --verbose` in the patcher; fail the build otherwise.
  never use a debug key for the installed build, never put a key or password in ci.
- manifest consequence decided here: the patcher **strips `sharedUserId`** (r3 #9/#20).
  keeping it makes install fail next to apple-signed apple tv/classical
  (`INSTALL_FAILED_SHARED_USER_INCOMPATIBLE`), while removing it loses nothing real —
  cross-app signature trust with the suite is already broken by the different signer.
  suite interop (stable-id sharing etc.) is therefore explicitly unsupported.
- what alice loses (document in README, §3 covers most): play store updates and play
  protect provenance (r3 #19), in-place updates (uninstall → app data, offline
  downloads and provisioning wiped, fresh sign-in required, r3 #11), coexistence with
  apple-signed suite apps under the shared uid (mitigated by stripping it, above),
  and possibly server-gated features if apple enforces integrity verdicts (r3 #1–4,
  unresolved until the r3 device experiment runs). the same local key must be reused
  for any rebuild so rebuilds can update in place over earlier patched builds.

## 5. versioning + pinned inputs ("updates are unneeded" stance)

- host pin, exact and enforced: apple music `7.0.3`, `versionCode 1626`,
  package `com.apple.android.music`, the 3-file set below. the patcher verifies
  sha-256 of every input **before** decoding and refuses (non-zero exit, no partial
  output) on any mismatch, missing file, or extra split. hashes are of the user's
  supplied files as verified locally on 2026-12-01:

  | input | sha-256 |
  |---|---|
  | `base.apk` | `d56b8cfbda542474e77bdc3d7f7a037714e143a27107123fda824ab352541518` |
  | `split_config.arm64_v8a.apk` | `ca704a7049fbb0410f392500608350cd2e7fac1417b409974b6cbc3d0e5d01dd` |
  | `split_config.xxhdpi.apk` | `4f81c5d81131e99caadf92da1ff647fb78432c44fd2eabf31eb05a462ad9897e` |

  hashes (not filenames) are the identity; the patcher also sanity-checks package name
  and versionCode from badging. this build is arm64-v8a + xxhdpi only, like the source
  splits (r3 #18) — other devices/abis are unsupported, not "untested".
- our versioning: semver for our code plus the host pin, e.g. `v0.1.0+am7.0.3-1626`.
  the `+am…` suffix is part of the release identity; a release without it is invalid.
- stance: **pinned forever until re-researched.** no auto-updater, no "supports latest
  apple music" claim, no chasing play releases. a new apple version means new research
  (integrity surface, splits, shared uid, compose inventory), new hashes, and a new
  decision note — not a hash bump. staying on 7.0.3 is a deliberate trade: it will age,
  may lose server support, and gets no security fixes from apple; README states this
  rather than hiding it. updates being "unneeded" is a scope choice for a personal ui
  project, not a claim that old versions are safe or supported.

## 6. release flow + ci

release flow (confirmed, with one tightening):

- github holds source + patcher + docs only. releases are **source-only**: the
  auto-generated source archive for tag `vX.Y.Z+am7.0.3-1626`, plus a changelog and the
  §5 input-hash table in the release notes. **no release assets**: no patched apk, no
  merged apk, no "prebuilt dex pack" derived from a run against apple inputs. (a dex
  built purely from `ui/` sources is our code, but attaching binaries invites the repo
  to be treated as an apk mirror; source-only keeps the line bright and builds are
  one local command.)
- the apk alice installs is built locally by the patcher into `dist/` (gitignored),
  delivered to her in slack, and kept out of git, github releases, and any other
  hosting. if it is ever shared beyond that, this decision is void and gets revisited.
- release checklist (manual, in the tag pr): hashes unchanged or re-researched,
  `apksigner verify` passed on the local build, r3 device experiment result linked,
  README posture (§3) still accurate for the diff, `gitleaks` clean.

ci — **yes, but narrow**:

- worth it for exactly one thing: proving `ui/` compiles (kotlin/compose material3
  1.5.0, bom 2026.11.01, per r4) and the patcher scripts pass their own tests
  (hash-check accept/refuse against synthetic dummy files, manifest-strip unit tests)
  on every push/pr. that catches dependency drift early and documents that the repo
  builds without any apple input.
- hard limits: no apple apks or derived material in ci (no secrets/variables carrying
  them, no caching of `input/`/`work/`/`dist/`), no signing keys in ci, no apk built
  or uploaded as an artifact. runner is github-hosted (x86_64 — which also sidesteps
  r4's aarch64/aapt2 risk for the compile check, while local builds stay route-b/d8).
  pin actions by full sha, least-permission `GITHUB_TOKEN` (`contents: read`).
- not worth it: release automation, device/emulator tests, anything needing the host
  apk. releases stay a manual tag (§above); the user base is one phone.

## 7. consequences / open gates

- public repo is publishable now on the §3 posture; the **install** decision still
  waits on r3's device experiment (sign-in → stream → commerce → offline download on
  a device without apple-signed suite apps). publish source freely; describe the
  patched build as experimental until that run passes.
- server-side integrity enforcement (r3 #1–4) can change at any time via apple's bag
  config; neither the README nor any release may promise playback/sign-in keeps working.
- if apple code, a key, or a patched apk is ever found in repo history: treat as an
  incident (§1 purge + rotate), not a cleanup commit.
