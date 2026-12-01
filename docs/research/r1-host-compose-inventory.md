# R1 — host Compose inventory: Apple Music Android 7.0.3 (`com.apple.android.music`)

Host: `versionCode 1626 / versionName 7.0.3`, `targetSdkVersion 36` —
`/home/djungelskog/workspace/apk-analysis/decompiled/apktool-base/apktool.yml:10-13`.
Trees: jadx `…/jadx-base/sources/`, apktool `…/apktool-base/` (`smali`=classes.dex, `smali_classes2/3/4`=classes2/3/4.dex).

## verdict up front

**no — injected code cannot use host material3 (or host compose ui/foundation/runtime) by name.**
the full compose stack *is* in the host, incl. material3 **expressive**, but r8 renamed almost
every compose class. only a 15-file kept-name stub of `androidx.compose.ui` survives. an injected
`classes5.dex` referencing `androidx.compose.material3.*`, `androidx.compose.foundation.*`,
`androidx.compose.runtime.*`, `androidx.compose.ui.Modifier`, `androidx.activity.compose.setContent`,
`androidx.navigation.compose.*`, `coil.compose.*` or `androidx.media3.ui.compose.*` by their real
names will fail linkage (`NoClassDefFoundError`) at first reference. it must bundle (and ideally
shade/relocate) its own compose, or restrict itself to framework + kept-name host classes.

## 1. compose in the host dex

### 1.1 what survives under its real name

only `androidx/compose/ui/{platform,input/pointer,tooling}` — 15 jadx files / 57 smali files, all in
classes.dex, nothing in classes2–4:

- `androidx/compose/ui/platform/ComposeView.java:1` (`public final class ComposeView extends AbstractC5643a`, `:setContent` kept)
- `androidx/compose/ui/platform/AndroidCompositionLocals_androidKt.java`, `LifecycleRetainedValuesStoreOwner.java`, `a.java`–`j.java`
- `androidx/compose/ui/input/pointer/PointerInputEventHandler.java`
- `androidx/compose/ui/tooling/PreviewActivity.java`
- apktool: `smali/androidx/compose/ui/…` = 57 files; `smali_classes2/3/4`: no `androidx/compose` at all

no `androidx/compose/{runtime,foundation,material,material3,animation}` directory exists under its
real name in either tree.

### 1.2 the rest is present but obfuscated (proof via kotlin metadata / `@e` source markers)

r8 renamed the libraries; jadx recovers the original names from `@Metadata(d2=…)` and
coroutine `@e(c="androidx.compose.…")` markers left in the bytecode:

| library | obfuscated pkg (all classes.dex) | files | evidence |
|---|---|---|---|
| compose runtime | `p506z0` (`z0`) | 133 | `ComposeView.java` imports `p506z0.InterfaceC6988n` (Composer), `p506z0.C6994q`, `p506z0.S0` |
| compose ui | `p312p1` (`p1`) | 129 | `p312p1/AbstractC5643a.java:34` = `AbstractComposeView extends ViewGroup`; `ComposeView extends AbstractC5643a` |
| compose material3 | `p446w0` (`w0`) | 258 | `p446w0/A2.java:15` `@e(c="androidx.compose.material3.ModalBottomSheetKt$ModalBottomSheet$3$1$3", f="ModalBottomSheet.kt" …)` |
| compose foundation | (metadata refs) | 246 refs | string census `androidx.compose.foundation` ×246 across jadx |
| compose material (m2) | `p331q0` (`q0`) | 83 | metadata census `androidx.compose.material` ×24 |
| compose animation | (metadata refs) | 19 refs | `androidx.compose.animation.core.FiniteAnimationSpec<…>` in `p446w0/T2.java:38` |

string census over jadx (original names in metadata): `ui` ×410, `foundation` ×246, `material3` ×65,
`runtime` ×62, `material` ×24, `animation` ×19. so **material3 is functionally present** — as
`w0.*`, unusable by name from another dex.

androidx side, kept-name and in classes.dex only (`smali/androidx/…`; `smali_classes2/3/4` have no
`androidx/` dir at all): appcompat, fragment, lifecycle (74), navigation (9: fragment + 1 compose
file, see §3), media3 (41, view-based `ui` only), room, work, glance/appwidget (85 — glance is
compose-for-widgets, runtime shared), paging, recyclerview, etc.

### 1.3 version inference

- kotlin: `@Metadata(mv={2,0,0})` on compose classes (`ComposeView.java`, `AbstractC5643a.java:33`)
  and `mv={2,1,0}` on app code (`MainActivity.java:75` `@Metadata(…, mv={2,1,0})`) → kotlin 2.0–2.1.
- modern node api present: `ModifierNodeElement` referenced in
  `androidx/compose/ui/platform/a.java` and `p291o1/C5571k.java` → compose ≥1.5 (node api era).
- `AbstractComposeView.getAutoClearFocusBehavior-4UtRPd4` / `setAutoClearFocusBehavior-17tfJxM`
  (`AbstractC5643a.java:33` metadata, `:166-167`) → compose-ui ≥1.7-era api surface.
- `MotionScheme` present (next section) → material3 ≥1.4.0-alpha.
- target/compile sdk 36 (android 16), app 7.0.3 (late 2025).

**best guess: compose bom ≈ 2025.09–2025.11 line — compose-ui/foundation/runtime ≈ 1.9.x,
material3 ≈ 1.4.0, kotlin 2.1, compose compiler (kotlin-2 k2 compose plugin).** no literal version
string survives r8 (no `BuildConfig`, no `1.9.` strings in `smali/androidx/compose/**`), so this is
api-marker inference, not a read-off version.

### 1.4 `androidx.activity.compose` / expressive

- `androidx.activity.compose`: **absent.** 0 hits for `androidx.activity.compose` and
  `activity-compose` in jadx; no `androidx/activity/` dir. `ComponentActivity` itself survives only
  obfuscated as `p089e/i.java:72` (`public class i extends p215k2.f …` with the stock
  "getLifecycle() returned null in ComponentActivity's constructor" string at `:423`).
  → no `ComponentActivity.setContent {}` extension available to anyone, host included.
- material3 **expressive: yes (partially).** `MotionScheme` exists:
  `p446w0/T2.java:9` `public interface T2`, `:38-73` casts to
  `androidx.compose.material3.MotionScheme.StandardMotionSchemeImpl.fastSpatialSpec/defaultEffectsSpec/slowSpatialSpec/…`
  (standard motion scheme impl, spring specs `0.9f/700.0f` etc.).
  not found by name: `MaterialExpressiveTheme`, `ExpressiveMotionSchemeImpl`,
  `expressiveLightColorScheme`, `WavyLinearProgressIndicator`, `FloatingToolbar`, `SplitButton`,
  `FlexibleBottomAppBar` (0 hits each) — either tree-shaken out or fully renamed with no retained
  string; treat expressive *theme* entry point as not proven, motion scheme as proven.

## 2. MainActivity & compose islands

- `com/apple/android/music/common/MainActivity.java:75`:
  `public final class MainActivity extends TopNavigationActivity implements MLIViewModel.a`
  (`loaded from: classes2.dex`).
- chain: `MainActivity` → `TopNavigationActivity.java:82 extends BaseActivity` →
  `common/activity/BaseActivity.java:136 extends StoreBaseActivity` →
  `commerce/activities/StoreBaseActivity.java:55 extends p` →
  `commerce/activities/p.java:47 extends p212k.d` →
  `p212k/d.java:36 extends androidx.fragment.app.ActivityC2871t implements …` = **AppCompatActivity**
  (obfuscated) → FragmentActivity → ComponentActivity (`p089e/i`) → `android.app.Activity`.
  so: appcompat activity, **not** a compose activity; no `setContent` activity api anywhere.
- embedding pattern: view-based. layout-inflated `ComposeView`s (20 layout xmls reference
  `ComposeView`, e.g. `res/layout/grouping_view_fragment.xml`, `fragment_listen_now.xml`,
  `fragment_landing_search.xml`) grabbed from view-binding and fed
  `composeView.setContent(new H0.h(<key>, new <lambda>, true))` (obfuscated `ComposableLambda`).
  25 `.setContent(` call sites in `com/apple/**`, 27 files reference `ComposeView`.
- MainActivity's own islands (`MainActivity.java:1111-1139`): a dialogs host
  (`ComposeView dialogsHost = s10.f71048Y; … commerce.activities.p.T(dialogsHost)` →
  `p.java:314-317 composeView.setContent(b.f39983b)`) and the main chrome island
  (`composeView.setViewCompositionStrategy(…); composeView.setContent(D.f40432b)` at `:1137-1139`).
- screens already compose (islands inside otherwise view/epoxy screens): ListenNow
  (`listennow/ListenNowFragment.java:1115`), Album/Playlist/Collaborators
  (`AlbumFragment.java:1121`, `PlaylistFragment.java:2514`, `CollaboratorsFragment.java:168`,
  `PlaylistPageController.java:3397`, `NewPlaylistPageController.java:214`), library details/shows
  (`LibraryDetailsPageFragment.java:1719`, `LibraryShowsDetailBaseFragment.java:111`), search landing
  (`SearchLandingFragment.java:402`), top charts (`TopChartsFragment.java:281`), rooms
  (`BaseRoomFragment.java:394`, `BaseMediaApiRoomFragment.java:307`, `MultiRoomFragment.java:237`),
  social (`SocialProfileFollowRequestsFragment.java:160`, `SocialUpsellFragment.java:76`), lyrics
  (`StaticLyricsFragment`), editorial groupings (`EditorialGroupingViewFragment.java:439`),
  full-screen video (`player2/FullScreenVideoActivity.java:689`), generic content/dialog hosts
  (`MusicContentFragment.java:2047,2209`). pattern is uniform: fragment/controller + epoxy/recyclerview
  for lists, compose for chrome, headers, sheets and empty/upsell states.

## 3. injected `classes5.dex` with only our own code — what resolves at runtime

class loading is by fully-qualified name from the host classloader, so only names that exist
*verbatim* in classes.dex–4 resolve:

**can rely on (present under real names):**
- android framework, `android.*` / `java.*` (bootclasspath)
- our own classes in classes5.dex, plus anything we bundle there
- kept-name androidx stubs: `androidx.compose.ui.platform.ComposeView` (+ `setContent(Function2)`,
  `ComposeView.java`), `AndroidCompositionLocals_androidKt`, `androidx.lifecycle.*` (74 files,
  incl. `ViewModel`/owners used by `AbstractComposeView`), `androidx.fragment.app.*`,
  `androidx.navigation.fragment.NavHostFragment`, `androidx.media3.ui.*` (view ui: `PlayerView` etc.,
  6 files), `androidx.appcompat.*`, `androidx.recyclerview.*`, room/work/paging apis — all classes.dex
- kotlin stdlib kept names used by host signatures (`kotlin.Unit`, `kotlin.jvm.internal.*`,
  `kotlin.Metadata` present; `oi.p` = `kotlin.Function2` is *renamed*, see below — care)

**missing by name (present only obfuscated, or absent):**
- `androidx.compose.material3.*` — **missing by name** (host = `w0.*`, classes.dex)
- `androidx.compose.runtime.*`, `foundation.*`, `animation.*`, `material.*`, most of `ui.*`
  (Modifier, layout, graphics…) — **missing by name** (host = `z0/p1/q0/…`); even
  `ComposeView.setContent`'s parameter type is renamed `oi.p<z0.n, Integer, Unit>`, so calling it
  from normally-compiled kotlin/compose code will not link without shims
- `androidx.activity.compose.*` (`setContent`) — **absent entirely**
- `androidx.navigation.compose.*` — effectively absent: exactly 1 kept file
  (`androidx/navigation/compose/BackStackEntryIdViewModel.java`, module `navigation-compose_release`);
  `NavHost`/`rememberNavController` are renamed/absent → cannot use nav-compose against host
- `coil-compose` (`io.coil*`/`coil3.*`, `AsyncImage`) — **absent**: no coil lib in any dex; host has
  only its own wrapper `com/apple/android/music/common/coil/ImageUtilKt.java` (12 files, glide-era
  image utils, not coil-compose api)
- `media3-ui-compose` (`androidx.media3.ui.compose.*`, `PlayerSurface`) — **absent**: host media3
  ui is the view-based module only (`androidx/media3/ui/{PlayerView…,SubtitleView,TrackSelectionView}`)
- also renamed, so not linkable by name: `androidx.activity.ComponentActivity` (=`e.i`),
  `androidx.appcompat.app.AppCompatActivity` (=`k.d`) — an injected activity should extend
  `android.app.Activity` / `android.app.ActivityGroup`-free plain framework classes, or a bundled base

practical consequence: a self-contained activity must either (a) be plain views/framework, or
(b) bundle its own compose runtime+ui+foundation+material3 (see §4 for the collision rules).

## 4. duplicate-class risk if we bundle our own compose

dex membership today (apktool): **all** kept-name `androidx/**` lives in `smali/` (classes.dex);
`smali_classes2/`, `smali_classes3/`, `smali_classes4/` contain **no** `androidx/` directory —
they hold obfuscated app+library code (top-level `A7/`, `Aa/`, `Ae/` … single/double-letter pkgs)
plus `com/apple/**` (e.g. MainActivity in classes2.dex). kotlin/compose bulk sits in classes.dex
under renamed pkgs (`w0`=material3 258, `p1`=ui 129, `z0`=runtime 133, `q0`=material 83).

collision analysis for a bundled classes5.dex:

- **no duplicate-class conflict with host compose**: host compose classes are named `w0.*`, `p1.*`,
  `z0.*`…, ours would be `androidx.compose.material3.*` etc. — disjoint names, dex merger and the
  runtime both accept them. the only verbatim overlap is the 57-file kept stub
  `androidx/compose/ui/{platform,input,tooling}` in classes.dex: if we bundle compose-ui, our
  `androidx.compose.ui.platform.ComposeView/AbstractComposeView/…` **will duplicate** host classes.
  in a merged multidex apk the first dex wins (classes.dex before classes5.dex) → our code would
  silently bind to the *host's* ComposeView/AbstractComposeView while using *our* runtime —
  version-skew / `NoSuchMethodError` risk (e.g. host `AbstractComposeView` is `p1.a`, ours expects
  `androidx.compose.ui.platform.AbstractComposeView`).
- same trap, smaller: `androidx/navigation/compose/BackStackEntryIdViewModel` (1 class),
  `androidx/lifecycle/*`, `androidx/activity/*` are kept/renamed inconsistently — bundling
  lifecycle/activity/nav libraries risks partial shadowing of host copies.
- safe recipe: bundle compose (bom-aligned, §1.3 versions) with **relocated/shaded package names**
  (or at minimum exclude our copies of `androidx.compose.ui.platform.ComposeView`,
  `AbstractComposeView`, `AndroidCompositionLocals*`, `PointerInputEventHandler`, `PreviewActivity`
  and let those 5 bind to host — not recommended), dedupe against classes.dex kept-names, and do
  not re-bundle `androidx.lifecycle/fragment/appcompat` — reference host's kept-name lifecycle or
  shade everything androidx. verify with a duplicate-class scan (`smali*` vs classes5) before merge.

## key evidence index

- `apktool-base/apktool.yml:10-13` — 7.0.3 / sdk 36
- `jadx-base/sources/androidx/compose/ui/platform/ComposeView.java:1,33` — kept ComposeView, kotlin 2.0
- `jadx-base/sources/p312p1/AbstractC5643a.java:33-34,166` — obfuscated AbstractComposeView + focus api
- `jadx-base/sources/p446w0/A2.java:15`, `p446w0/T2.java:9,38-73` — material3 + MotionScheme (expressive)
- `jadx-base/sources/com/apple/android/music/common/MainActivity.java:75,1111,1137-1139` — activity + islands
- `jadx-base/sources/com/apple/android/music/commerce/activities/p.java:47`, `p212k/d.java:36` — AppCompatActivity chain
- `jadx-base/sources/androidx/navigation/compose/BackStackEntryIdViewModel.java:14` — lone nav-compose survivor
- `apktool-base/smali/androidx/compose/ui/**` (57) vs `smali_classes2-4` (no `androidx/`) — dex membership
