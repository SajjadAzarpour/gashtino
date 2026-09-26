# Gashtino — Implementation Decisions

Format: D-NN · decision · rationale · reversibility.

## Environment & toolchain

**D-01 · Offline-only Android app.** All identity, content, verification, awards, memories and progress are stored and evaluated on the device. No account service or external data service is part of the product scope.

**D-02 · Gradle version matrix: AGP 8.7.3, Kotlin 2.0.21, Compose plugin 2.0.21, KSP 2.0.21-1.0.28, Hilt 2.52, Room 2.6.1 (KSP1), Compose BOM 2024.09.03, WorkManager 2.9.1, CameraX 1.3.4.** The checked-in build uses the local SDK/cache and JDK 17 (Temurin, via JAVA_HOME); the documented wrapper command bypasses the machine's incomplete Maven mirror.

**D-03 · compileSdk 35, targetSdk 35, minSdk 26.** Platforms available: 33/34/35. minSdk 26 keeps Room/WorkManager/CameraX modern APIs and java.time without desugaring. Reversible upward.

**D-04 · No map SDK dependency.** Discovery uses an honest schematic canvas adapter plus a complete list interface that always works without tiles, geocoding or routing services.

**D-05 · Persian UI font: Vazirmatn v33 (SIL OFL 1.1), weights 400/500/600/700/800 bundled.** Licensed for app embedding; satisfies "properly licensed Persian font". Reversible.

**D-06 · App-wide forced RTL via CompositionLocalProvider rather than relying on the device locale.** The product is Persian-first (R01); the phone may be configured in English. Geographic schematic canvas artwork is *not* mirrored (spec §3). Reversible.

**D-07 · On-device deterministic engines + Room ledger.** Verification (geofence/accuracy/freshness/duplicate/mock rules), return-episode grouping (72h + Tehran-day rule), and the versioned award engine are pure Kotlin, unit-tested on the JVM, and persisted in Room with unique idempotency keys. Decisions are audited through an append-only local event table; pending visits never receive fabricated approvals.

**D-08 · Local profile identity.** The entry flow stores an optional display name and uses a stable local UUID. No phone number, code or verification service is required.

**D-09 · Nationwide coverage is a data deliverable, not shipped yet.** The bundled content is a *clearly-labelled development fixture*: 31 province rows are real names (public knowledge), but counties/cities/destinations are synthetic `provenance="fixture"`/`sample=true` rows, every sample card shows the «دادهٔ نمونه» badge, and coordinates are synthetic anchors, not documentary data. Import pipeline (CSV/GeoJSON importer, validation, coverage report) belongs to M1 and is NOT faked here (see BLOCKERS B-01). This pass therefore satisfies the UI/loop requirements, not R02's public-launch coverage gate.

**D-10 · Photos: supplied sample asset pack is used as placeholders with attribution notes** ("تصویر نمونه — جایگزین با رسانهٔ دارای مجوز شود"). Never presented as documentary photos of real places (spec §2). Replacing requires licensed media with source attribution (B-02).

**D-11 · Room as the single source of truth.** Durable visit UUID, draft-before-local-evaluation, resumable WorkManager queue with exponential backoff, and deterministic on-device decisions. The queue stages are honest local states: ذخیره شد / در حال پردازش / در انتظار بررسی.

**D-12 · Rewards: only development sample partners.** One sample campaign, code marked «پیشنهاد نمونه», per-user limit, quota, expiry, atomic one-time redemption (Room UPDATE ... WHERE redeemedAt IS NULL; concurrency-safe). No fictitious real offers (F08).

**D-13 · Groups:** created/joined by code; explicit consent flag; the "everyone completes" rule is enforced from each member's own approved captures only; leaving is recorded with consequences shown, and shared-stop badges require independent approved captures within a 2h window. In production members are separate devices/accounts; locally there is a single user so the UI shows the rule and the member roster with self only, labeled. Not faked multi-user verification.

**D-14 · Privacy defaults:** private by default; exports strip EXIF GPS via androidx.exifinterface before sharing; postcards never draw exact coordinates; notifications/capsule previews never show locked content (lock icon only); permission denials degrade gracefully (mic → note; location → city basis; camera → explained disabled CTA). Account deletion is a visible local wipe job.

**D-15 · String-format + recomposition conventions (emulator pass 2).** Android `%1$s` placeholders everywhere (never Java `{0}`); evidence labels passed to arg-free `stringResource` must be plain text with values rendered separately. Compose lists derive visible collections from the tracked `collectAsState()` value — never from a non-snapshot VM function call inside a lazy content lambda (it never invalidates). All user-visible geography/place/event identifiers resolve to Persian names at the repository/view-model layer (raw ids like `pl_garden_ardabil`/`prov_ardabil` and epoch millis must not reach the UI; audit history uses `PersianDate` + Tehran wall-clock + string-keyed event labels). Reversible.

**D-16 · Local evaluation queue keyed on decision, not queue state (emulator pass 2).** `pendingSync`/counts select rows with `decision='pending'` across local queue states; the worker sets terminal `submitted` after evaluation. The second bounded pass closes the process-restart window.

**D-17 · Emulator-only test affordances are explicitly marked and never trusted as evidence.** «شبیه‌سازی موقعیت (فقط تست)» produces a `simulated=true` sample propagated through the camera route into the draft's evidence. The engine flags it, the UI shows the warning, and the ledger keeps the flag honestly. GPS-only field capture remains the intended device behavior.

**D-18 · Pass-3 audit remediations (all on-device verified).** (a) Local deletion clears Room, app-private media and identity, then re-seeds fixtures on `Dispatchers.IO`. (b) Capsule unlocking follows local date/visit rules. (c) The local queue takes a second bounded pass. (d) Identity refreshes after local profile transitions. (e) Lazy collections derive from tracked state. (f) Unresolvable geography/place values render localized labels and Persian digits.

**D-19 · Juice pass (owner request): all motion funnels through one motion kit gated by the accessibility toggle.** New `ui/Motion.kt` exposes `LocalReducedMotion` (static composition local) + helpers (`pressScale`, `bounceClick`, `stampEntrance`, `riseIn`, `animatedPersianInt`, `parallaxScale`, `rememberWinHaptic`). It is fed **live** from the persisted «کاهش انیمیشن» setting via a new reactive `SettingsDao.valueFlow` Room Flow, so toggling in settings instantly re-gates every animation without a restart. Nav transitions (fade + RTL-aware slide, ease-out curve, ~220–280 ms), button/card press-dip with spring-back, stamp-onto-paper entrance on S15 (oversized+tilt → spring settle) with one-time haptic, count-up Persian digits for XP, staggered rise-in for Home sections, parallax onboarding pager, and sweeping progress rings. Rationale: the spec already promises reduced-motion support (Accessibility); centralizing juice makes it a one-switch concern and keeps durations short (220–700 ms) so nothing feels sluggish. Reversible: delete Motion.kt usage sites.

## Build/verify commands (recorded for reproducibility)

```
JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-17.0.17.10-hotspot" \
./gradlew :app:assembleDebug :app:testDebugUnitTest --no-daemon \
  -PlocalMirror="C:/Users/PC/.gradle/empty-mirror"
```

Debug APK path: `app/build/outputs/apk/debug/app-debug.apk`. Instrumented tests exist as a skeleton (`androidTest` junit dependency) but are NOT run without a connected device; labeled "not run" in STATUS.
