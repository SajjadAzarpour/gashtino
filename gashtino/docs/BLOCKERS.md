# Gashtino — Offline Release Gaps

Honest list of inputs that AI cannot supply and that gate production release.
Nothing here is claimed complete anywhere else.

## Content / data

- **B-01 · Nationwide sourced content import (M1, R02).** Requires a licensed/attributed administrative-geography source for all 31 provinces + counties + cities/villages, and sourced destinations with photos, access rules and rights. Current app ships only `provenance="fixture"` sample rows with synthetic coordinates. Needed: a data-license decision (e.g. a permitted gazetteer/OpenStreetMap-derived dataset with attribution compliance), then an importer + coverage report. Until then public-launch coverage is NOT met and the product must not be released publicly.
- **B-02 · Reference photos with rights.** All bundled photos are clearly-labelled sample placeholders. Production needs licensed, source-attributed media per destination.
- **B-03 · Opening hours / access facts.** Must come from verified sources with provenance + last-checked date; app schema supports it; no data invented.

## Offline scope decisions

- **B-04 · Local identity/profile.** Phone verification was removed from the product. The app now uses a local profile name and a stable on-device identity.
- **B-05 · Local review tools.** An on-device queue now lets a reviewer mark place suggestions and visitor updates accepted or rejected. Those decisions only update local status; they do not publish destinations or official visitor facts. Reviewer roles, appeal review, and a sourced catalog publishing workflow remain incomplete.
- **B-06 · Offline navigation.** The bundled schematic map works locally; turn-by-turn routing and live geocoding are intentionally outside the offline scope.
- **B-07 · Local reminders.** Implemented locally with WorkManager, persisted preference, and Android notification permission; it never contacts a network service.
- **B-08 · Optional local vision.** Landmark similarity is not built and must remain optional; it must never be the only rejection authority.

## Product / business

- **B-09 · Real partner campaigns (R14/F08).** Reward capability is implemented end-to-end against a sample partner only. Every real offer needs a signed agreement, business verification and staff accounts.
- **B-10 · Field validation.** Emulator/simulated location tests are labelled `simulated=true`; real-device field tests in Iranian conditions remain human work (spec §13 evidence class).
- **B-11 · Store distribution & signing.** Release AAB requires a keystore + Play/CafeBazaar/DirectAccount credentials — never generated here. Debug APK is unsigned-release-safe only.
- **B-12 · Review staffing / moderation workflow** for appeals and production catalog updates. The new local queue is a single-device tool, not a staffed or synchronized service.

## Known limitations in this offline pass (not blockers, tracked)

- Guest/profile data lives in Room on-device; uninstall or clearing app data = loss.
- Group missions currently show only the local member (self); multi-person collaboration on one device is not complete.
- Companion joint-verification (`travel_companion`), curated collections (architecture/landscapes/home-city/place-checkpoints), narrative story content: rules exist and stay locked until sourced content grants them — never fake-awarded.
- Instrumented androidTest skeleton exists but was NOT run (no connected device) — labeled "not run".
