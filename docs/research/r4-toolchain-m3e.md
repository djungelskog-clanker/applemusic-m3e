# r4: build toolchain + material 3 expressive availability

date checked: 2026-12-01. web note: `WebSearch`/`WebFetch` tools were not loadable in this session, so verification was done with `curl` against google maven (`dl.google.com/dl/android/maven2`), the androidx release-notes page, and by downloading/inspecting the actual `material3-android` aars. anything not directly verified is marked "unsure".

local machine (verified): fedora 44 server, aarch64, openjdk `25.0.4.1`, 2 cores, 3.8 gb ram (+3.8 gb swap), 4.4 gb disk free. no `gradle`, `kotlin`, `adb`, `sdkmanager`, `apktool`, `apksigner`, `zipalign`, `bundletool` or `d8` installed, and no android sdk present. everything below has to be downloaded.

## 1. material 3 expressive in jetpack compose

### version timeline (verified from aar contents + release notes)

| version | what is actually in it |
|---|---|
| `1.3.0` (stable, 2025) | `MaterialExpressiveTheme` exists as a bare theme entry point, but no `MotionScheme`, no expressive components. not enough. |
| `1.4.0-alpha01` | first version where the full expressive surface appears in the aar: `MotionScheme` (+ `expressive()`/`standard()`), `LoadingIndicator`/`ContainedLoadingIndicator`, `FloatingActionButtonMenu`, `ButtonGroup`, `SplitButton`, wavy progress indicators, all behind `ExperimentalMaterial3ExpressiveApi`. |
| `1.4.0-alpha06` onwards | adds `MediumFlexibleTopAppBar`/`LargeFlexibleTopAppBar`. |
| `1.4.0` (stable, 2025-09-24) | trap: the expressive components were pulled before stable. the 1.4.0 aar only keeps the tokens classes + `MaterialExpressiveTheme` + `MotionScheme` plumbing ("material 3 components are now using the new MotionScheme" per release notes), but `LoadingIndicatorKt`, `FloatingActionButtonMenu`, `ButtonGroup`, the split-button composables and wavy indicators are gone. release notes for `1.4.0-beta01` say it plainly: all `ExperimentalMaterial3ExpressiveApi` apis were removed, "please switch to 1.5.0-alpha to continue enjoying these features". |
| `1.5.0-alpha01` … alphas/betas | expressive surface is back and grows (new `ButtonGroup` implementation, `AppBarRow`/`AppBarColumn`, segmented `ListItem`, etc). |
| `1.5.0` (stable, 2026-11-18) | current stable. this is the one to use. |
| `1.6.0-alpha01` | only newer thing on maven; do not use for this. |

verified latest on google maven as of 2026-12-01: compose bom latest is `2026.11.01`, and its pom maps `androidx.compose.material3:material3` to `1.5.0`. so "latest stable bom" and "material3 1.5.0" are the same recommendation.

### stability status as of late 2026

- library version `1.5.0` is a stable release, and most of the expressive headline apis shipped in it as stable.
- still marked experimental inside 1.5.0 (per the 1.5.0 release notes, so they need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` or similar): `LoadingIndicator`/`ContainedLoadingIndicator`, `MaterialShapes`, `AppBarWithSearch`, the standalone `Sheet`. unsure about the exact opt-in annotation per component — check in the source/ide before relying on one annotation for all of them.
- `MaterialTheme.motionScheme` is the stable access path in 1.5.0 (`LocalMotionScheme` was deprecated in 1.5.0 in favour of it, after being removed once in the 1.6 line — another reason to stay on 1.5.0).

### headline expressive components present in 1.5.0 (verified in aar/release notes)

- theming: `MaterialExpressiveTheme`, `MotionScheme` (`MotionScheme.expressive()`, `.standard()`), expressive colour/typography/shape defaults.
- app bars: `TopAppBar`/`CenterAlignedTopAppBar`/`MediumTopAppBar`/`LargeTopAppBar` (motion-aware), flexible variants came and went across alphas — unsure whether `MediumFlexibleTopAppBar` survived into 1.5.0 under that name; 1.5.0 definitely has the new `AppBarRow`/`AppBarColumn` + `AppBarWithSearch` (experimental). verify the exact flexible-bar name in 1.5.0 before designing around it.
- fab: `FloatingActionButtonMenu` + `FloatingActionButtonMenuItem` (the expressive expanding fab menu), plus the usual fab sizes.
- loading/progress: `LoadingIndicator`, `ContainedLoadingIndicator` (experimental, shape-morphing), `LinearWavyProgressIndicator`/`CircularWavyProgressIndicator` (in 1.5.0 under the `Wavy*` names in the aar; older alphas used different naming), normal linear/circular indicators retuned to the motion scheme.
- buttons: `ButtonGroup` (with `Modifier.animateWidth(...)` overflow/squish behaviour), `SplitButton` (replaces the old `SplitButtonLayout`), `ToggleButton`/`ElevatedToggleButton`/`FilledTonalToggleButton`/`OutlinedToggleButton` with shape morphing and `ButtonSize`.
- sliders: `Slider`/`RangeSlider` exist and got a source-breaking stateful migration in 1.5.0 (`SliderState`/`RangeSliderState`, `onValueChange` now required and moved). plan for the new signatures, do not copy pre-1.5 slider snippets.
- plus: expressive `TextField` styling (`TextFieldDefaults.roundedShape`, `tonalColors()`), shape-morphing chips, `FloatingToolbar`/`HorizontalFloatingToolbar`, segmented `ListItem`, `MaterialShapes` (35 `RoundedPolygon` shapes, experimental), wavy/segmented everything else.

### minimum sdk requirements (verified from aar metadata — this changes the plan)

`material3-android-1.5.0.aar` → `META-INF/com/android/build/gradle/aar-metadata.properties`:

```
minCompileSdk=37
minAndroidGradlePluginVersion=9.1.0
```

`1.5.0-alpha01` still said `minCompileSdk=35` / agp `8.6.0`, but from `1.5.0-beta01` on it is 37 / agp 9.1. consequences:

- compiling against material3 1.5.0 requires compileSdk 37 and agp >= 9.1.0. an android-36-only toolchain cannot build it.
- fallbacks if compileSdk 37 is impossible: (a) material3 `1.5.0-alpha01` (minCompileSdk 35, has the expressive components, but it is an old alpha — not recommended), or (b) material3 `1.4.0` stable (minCompileSdk 35, agp 8.6) which does not have the expressive components. neither is good; go with 37.
- minSdk is our choice: the expressive apis are compose-only and do not need a new os. minSdk 30 is sensible here (also makes v2-only signing fine, see §3); nothing in 1.5.0 forces higher. targetSdk: match the host app / use 36; compileSdk 37 with targetSdk 36 is allowed (expect a lint warning, not an error).

## 2. local build feasibility in this vm

### downloads (sizes verified by `curl -sI` unless marked estimate)

| piece | download | notes |
|---|---|---|
| cmdline-tools (`commandlinetools-linux-13114758_latest.zip`) | 164,760,899 bytes (~157 mib) | verified. unpacks to roughly 250–350 mb (estimate). aarch64 caveat: `sdkmanager` itself is java and fine, but some bundled binaries may be x86_64 — see below. |
| platform android-36 (`platform-36_r01.zip`) | 65,749,783 bytes (~63 mib) | verified. only needed if something pins 36. |
| build-tools 36.x linux | ~64 mb | verified for 36.0/36.1 zips. |
| build-tools 37.0.0 linux | 66,135,704 bytes (~63 mib) | verified; this is the one we want for compileSdk 37. |
| platform android-37 | via `sdkmanager "platforms;android-37"` | the sdk repo xml lists `platforms;android-36` as the newest `platforms;` entry plus `build-tools;37.0.0`, so the exact platform package name/revision for 37 should be confirmed with `sdkmanager --list` at install time (unsure — google sometimes ships it as `platforms;android-37.0`). budget ~65 mb download, ~150–200 mb unpacked (estimate). |
| gradle distribution (via wrapper) | ~120–140 mb (estimate) | plus dependency cache: a compose+material3 module typically pulls 400 mb–1 gb of maven artifacts the first time (estimate). |

total worst case is roughly 1.5–2 gb on disk with caches — fits in the 4.4 gb free, but there is not much slack. mitigations: install the sdk under `~/workspace/applemusic-m3e/toolchain/android-sdk` (there is already a `toolchain/` folder), delete the downloaded zips after unpack, don't install emulator/system images (not needed, and they would not fit), and run `./gradlew clean` between big builds.

### the aarch64 problem (important, partly unsure)

this vm is fedora aarch64. risks:

- `aapt2` shipped in build-tools is historically an x86_64 binary. recent build-tools (36/37) may or may not ship an arm64 `aapt2`. unsure for 37.0.0 — check with `file .../build-tools/37.0.0/aapt2` right after install. if it is x86_64: either run it through qemu-user/box64 (slow, flaky), use the `aapt2` from a maven artifact override (`android.aapt2FromMavenOverride` pointing at a linux-aarch64 build, if one exists for that version), or sidestep agp resource processing for the injected-dex module entirely (§4 route b, no aapt2 needed if we add no resources).
- apktool: pure java + bundled native binaries. `apktool`'s bundled `aapt2` has the same arch question; apktool can be pointed at the sdk `aapt2` (`--aapt`... actually apktool uses its own; it accepts a custom aapt via `apktool b --use-aapt2` with the sdk one in path in some versions — verify at install). if apktool's aapt fails on arm, decode with `--no-res` won't work for a rebuild that changes resources. this is the single biggest local-build risk and should be smoke-tested first with a trivial decode/build round-trip.
- `apksigner`/`zipalign`: `apksigner` is a java jar (fine); `zipalign` is a small native binary — check arch the same way. `uber-apk-signer` is a pure-java jar that bundles apksigner and zipalign-in-java, so it is the arch-safe choice.
- no emulator: irrelevant, we only need to produce an apk, testing happens on a real phone.

### java 25 / agp / gradle compatibility

- the vm only has openjdk 25. gradle only supports running on jvm 25 from gradle 9.1 onwards (unsure of the exact patch version — 9.1 is the safe floor), and agp 9.x requires gradle 9.x. material3 1.5.0 requires agp >= 9.1.0 anyway, so the forced-modern stack is also the java-25-compatible stack. do not try agp 8.x on jdk 25; it will fail or warn-and-misbehave.
- recommended exact versions (stable, verified to exist on google maven / gradle plugin portal on 2026-12-01):
  - agp `9.5.3` (latest stable 9.5.x; `9.6.0-alpha07` exists — avoid). if 9.5.3 demands a newer gradle than the wrapper provides, let the wrapper be generated by it; floor is agp `9.1.0`.
  - gradle: whatever agp 9.5.3 requires (gradle 9.x, >= 9.1). let the wrapper pin it; do not hand-pick.
  - kotlin `2.4.10` (2.4.21 exists in the portal listing; `2.5.0` is only at rc2 — avoid). the compose compiler gradle plugin version tracks the kotlin version.
  - compose bom `2026.11.01` → material3 `1.5.0`, compose ui/foundation `1.12.0`-line (the 1.5.0 module metadata depends on foundation `1.12.0`; the bom is the source of truth, don't pin individual compose versions).
  - compileSdk `37`, build-tools `37.0.0`, targetSdk `36`, minSdk `30`.
  - jdk: build with the system openjdk 25. if agp/gradle complains about 25 in practice, the fallback is installing temurin 21 into `toolchain/` and pointing `org.gradle.java.home` at it — with agp 8.x + material3 1.5.0-alpha01 as the matching downgrade. only go there if the modern stack actually breaks.
- note agp 9 has built-in kotlin support and some plugin ids/defaults changed vs agp 8 (e.g. the kotlin-android plugin is applied differently). unsure of every agp 9 breaking change — expect to adjust the module build file once, using agp 9 docs, rather than copying an agp 8 template.

### ram: 2 cores / 3.8 gb

a compose build is the heaviest thing this vm will do. settings that make it survivable:

```properties
# gradle.properties
org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=512m
org.gradle.daemon=false
org.gradle.parallel=false
org.gradle.workers.max=2
kotlin.incremental=false
```

- always build with `--no-daemon` (daemon would squat ram between builds) and one module at a time.
- kotlin daemon: disable it so it doesn't hold ~1 gb resident — `kotlin.compiler.execution.strategy=in-process` in `gradle.properties` (slower, but fits). 
- skip lint, tests and release shrinking for the injected module: `assembleRelease` with `isMinifyEnabled=false`, no `lint` task in the dependency path (`-x lint`).
- r8/d8: for the dex-only route (§4) we don't even need a full apk build; a plain kotlin/jvm compile + `d8` is an order of magnitude lighter than agp. prefer that.
- swap exists (3.8 gb) so an occasional spike is survivable, just slow. if a build ooms anyway, drop `org.gradle.jvmargs` to `-Xmx1g`.

## 3. producing one installable apk from base + 2 splits

context: we have a base apk + 2 split apks (typical split kinds: abi/config splits like `config.arm64_v8a`, and density/language config splits) and need exactly one signed, installable apk. (the exact split identities of the target app were not re-verified in this task — check with `aapt2 dump badging` / the split filenames before merging.)

### recommended route: apktool merge + rebuild

1. decode the base apk: `apktool d base.apk -o work/base`
2. merge the splits into the decoded tree:
   - native libs: copy `lib/<abi>/...` from the abi split into `work/base/lib/<abi>/`. (decode the split with `apktool d split.apk -o work/split-abi`, or just unzip it — `.so` files are stored plainly.)
   - density/language split: its only real payload is compiled resources. the pragmatic move for a single-device sideload is to not merge it at all if the base already contains usable default resources, or to pick the one density that matches the target phone and merge that split's `res/` + let apktool rebuild `resources.arsc`. merging every density/language split into one arsc is where things break (below).
   - any split dexes (`classes2.dex`, … in a split): copy them into the base tree with non-colliding names.
3. strip the split markers from `work/base/AndroidManifest.xml`: remove `android:requiredSplitTypes` and `android:splitTypes` (and `android:isSplitRequired` if present) from the `<application>`/manifest. if these stay, android will refuse the merged apk or keep demanding the missing splits. also check for `<meta-data>` split declarations and the `com.android.vending.splits` / `com.android.stamp.type` metadata, and drop `android:extractNativeLibs` mismatches: once libs live in `lib/` inside a single apk, `extractNativeLibs` can stay as-is, but libs must be stored uncompressed + page-aligned if `extractNativeLibs=false` (apktool/zipalign handle this if you rebuild rather than hand-zip).
4. rebuild: `apktool b work/base -o merged-unsigned.apk`
5. align + sign (order matters: align first, then sign — signing after aligning, since apksigner v2 signs the exact bytes; `uber-apk-signer` does both in the right order in one step):
   - arch-safe: `java -jar uber-apk-signer.jar --apks merged-unsigned.apk --allowResign` (it zipaligns and signs; pure java, works on aarch64).
   - or sdk tools if their arch checks out: `zipalign -p -f 4 merged-unsigned.apk merged-aligned.apk` then `apksigner sign --ks debug.keystore --v2-signing-enabled true --v1-signing-enabled false merged-aligned.apk`.
   - v2-only signing is sufficient because minSdk is 30 (v2 works from api 24; v1/jar signing is only needed below that). note the resigned apk will not update-install over the original-signed app — it needs a fresh install (or uninstall first), since the signature changes. unavoidable when re-signing someone else's apk.
6. verify: `apksigner verify --verbose out.apk`, then install on device and cold-start it.

### bundletool — not applicable here

bundletool builds an `.apks` set from an `.aab`; it cannot ingest existing apks (there is no apk→aab conversion). so for apk-set merging, bundletool is out and the apktool merge above is the route. (bundletool would only enter the picture if we ever built our own aab, which we don't need to.)

### known pitfalls merging split resources.arsc

- resource id collisions / renumbering: splits are compiled against the base's id space. when apktool decodes base and a resource split separately, each gets its own `public.xml`-less decode and ids can shift on rebuild; resources referenced from the base dex by id can then point at the wrong entry. symptom: wrong icons/strings, or `Resources$NotFoundException` at runtime. mitigation: prefer merging at most the one density split you need, keep the base's `resources.arsc` authoritative, and decode with `apktool d --keep-broken-res` only if you know why.
- duplicate entries: same resource defined in base and split (common for `res/values` in language splits) → aapt2 duplicate-resource errors on rebuild. dedupe by hand, keeping the split's override only where intended.
- `resources.arsc` from a config split is compiled for a specific density/locale bucket set; dropping a foreign arsc wholesale over the base's (binary copy instead of rebuild) breaks the package's resource table (the arsc also encodes the package id and type spec). always let apktool/aapt2 regenerate the arsc from decoded `res/` rather than transplanting a compiled arsc.
- obfuscated/resource-shrunk apps: if the original was built with resource shrinking, decoded resource names are junk (`a.xml`, `b.xml`) and merges get confusing fast; also watch for a `res/raw` / assets payload in splits, not just `res/`.
- manifest split attributes (§3 step 3) and `splitTypes` are the #1 "installs but immediately errors / play core split-install complaints" cause. grep the decoded manifest for `split` before rebuilding.
- native lib alignment: if any `.so` ends up stored compressed while `extractNativeLibs=false`, install fails with `INSTALL_FAILED_INVALID_APK` / "lib not page aligned". rebuild with apktool (it stores libs correctly) instead of zipping by hand.

## 4. injecting a kotlin/compose dex into an existing apk

goal: add our own compose ui (new launcher activity) to the merged apk without touching its native libs.

### viable compile routes for the injected code

route a — standalone gradle (agp) module, extract the dex:
- normal android library/app module with compose + material3 1.5.0, compileSdk 37, minSdk 30 (must be <= host's minSdk).
- build, then take `classes.dex` (and any `classesN.dex`) out of the built apk/aar intermediates. heavier build (aapt2 exposure, ram), and agp may merge our (empty) resources/manifest in ways we then have to undo. workable, but the most machinery.

route b — agp-free kotlin compile + d8 (recommended in this vm):
- compile the kotlin sources with `kotlinc` + the compose compiler plugin (`-P plugin:androidx.compose.compiler.plugins.kotlin:...`) against: `android.jar` from platform 37, plus the compose/material3 aars' `classes.jar`s and the kotlin stdlib on the classpath.
- then dex: `d8 --min-api 30 --output out/ <compiled jars>` (build-tools 37 ships `d8` as a java-driven script — check it runs on aarch64; it's `lib/d8.jar` under the hood, so it should). or `java -cp .../lib/d8.jar com.android.tools.r8.D8 ...` directly, which definitely avoids arch issues.
- ram-friendly, no aapt2, no manifest merger. this is the right size of tool for "one activity + compose ui".

route c — hybrid: route a in a real android studio-grade environment elsewhere, route b here. only if b hits a compose-compiler snag.

### host stubs vs bundling our own libs (the key decision)

- compile-only against host stubs (assuming the host apk already contains compose runtime/material3 classes and just calling into them): do not do this unless we have verified the host actually ships those exact libraries at compatible versions. if the host's compose version differs, we get `NoSuchMethodError`/linkage errors at runtime, and duplicate-class errors at dex-merge time if we also bundle. for a music app host, assuming it bundles compose material3 1.5 with the same apis we use is not safe.
- bundle-our-own-libs (recommended): dex our code together with kotlin stdlib + compose runtime/ui/foundation + material3 into our injected `classesN.dex`. self-contained, version-pinned to what we compiled against.
  - costs: +several mb apk size, and a hard requirement: our dex must not contain classes that already exist in the host's dexes with the same name. kotlin stdlib and androidx compose are the collision risk if the host is itself a kotlin/compose app. android loads the first definition across the dex list, so duplicates usually don't crash the install (multidex tolerates duplicate definitions across dex files at install, first one wins at runtime) — but "first one wins" can silently give us the host's older compose runtime. mitigation: check the host's dexes first (`dexdump`/jadx listing, or unzip and grep the dex strings) for `Landroidx/compose/` and `Lkotlin/`; if the host already has them, prefer matching its versions (compile against its jars, extracted from the host apk) instead of bundling duplicates.
  - if the host has no compose/kotlin at all (native/flutter/react-native host), bundling is clean and safe.
- either way: keep our code in our own package (e.g. `lol.djungelskog.m3e`), no kotlin `object` name clashes, and avoid kotlin metadata/runtime version skew by always shipping the stdlib we compiled with (when bundling).

### manifest editing to add the launcher activity

apktool route (we already decode/rebuild in §3, so this is nearly free):

```xml
<activity
    android:name="lol.djungelskog.m3e.MainActivity"
    android:exported="true"
    android:label="m3e"
    android:theme="@android:style/Theme.Material.NoActionBar">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>
```

- compose `ComponentActivity`: our activity should extend `androidx.activity.ComponentActivity` and call `setContent { ... }` — which means `androidx.activity:activity-compose` + `activity-ktx` must be in our bundled dex too (they're small).
- adding a second launcher activity gives a second launcher icon; the host's original launcher activity is untouched. if instead we want to replace the entry point, that's a bigger change (edit the host's launcher intent-filter out) — not recommended for v1.
- theme: point at a framework theme (`@android:style/...`) as above, not an appcompat/material theme from our resources — we are adding no resources of our own (route b), so any `@style/` reference to our own styles would fail the aapt2 link during apktool rebuild. apktool rebuild does run aapt2 over the host's resources; adding a manifest entry referencing only framework resources and existing host resources is the safe pattern. our compose ui does its own theming in code (`MaterialExpressiveTheme { ... }`), so no xml theme is needed beyond a bare window theme.
- no native libs are touched: we add one `classesN.dex` (next free index — count existing `classes*.dex` in the merged apk and pick max+1) plus the manifest entry. `lib/` stays exactly as merged in §3.
- signing: any manifest/dex change invalidates the signature, so the §3 align+sign step happens after injection, once, at the end.
- runtime risk to test on device: the host's `Application` class and its classloader see our activity fine (same classloader for all dexes in the apk), but if the host does signature checks / integrity attestation, a resigned modified apk may refuse to run — that's a host behaviour question, not a build one; detect it by just running it.

## recommended pipeline (summary)

1. toolchain into `~/workspace/applemusic-m3e/toolchain/`: cmdline-tools → `sdkmanager "platforms;android-37" "build-tools;37.0.0"` (confirm exact 37 platform package name via `sdkmanager --list`), check `file` on `aapt2`/`zipalign` for aarch64, fetch `uber-apk-signer` jar and `apktool` jar, smoke-test an apktool decode/build round-trip on a throwaway apk before touching the real one.
2. merge (§3): decode base, copy in abi split `lib/`, the one needed density split's resources if needed, any split dexes; strip `requiredSplitTypes`/`splitTypes`; rebuild unsigned.
3. inject (§4 route b): `kotlinc` + compose plugin against platform-37 `android.jar` + material3 1.5.0 jars (bom `2026.11.01`, kotlin `2.4.10`), bundle kotlin stdlib + compose + `activity-compose` unless the host already ships them (check host dexes first), `d8 --min-api 30` → next free `classesN.dex`; add the launcher activity to the decoded manifest (framework theme only).
4. `zipalign` (or uber-apk-signer) → `apksigner` v2-only sign → `apksigner verify` → install on the phone and cold-start both the host entry point and our new launcher icon.

open questions / unsure items: exact `platforms;android-37*` package name in the sdk repo; whether build-tools 37.0.0 `aapt2` is arm64; gradle version agp 9.5.3 pairs with (let the wrapper decide); which expressive apis in 1.5.0 are stable vs still `ExperimentalMaterial3ExpressiveApi` (loading indicator confirmed experimental); whether `MediumFlexibleTopAppBar` kept that name in 1.5.0; the target app's actual split kinds and whether its dexes already contain kotlin/compose.
