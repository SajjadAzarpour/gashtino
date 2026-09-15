# Gashtino — Blockers & External Dependencies

Honest list of inputs that AI cannot supply and that gate production release.
Nothing here is claimed complete anywhere else.

## Content / data

- **B-01 · Nationwide sourced content import (M1, R02).** Requires a licensed/attributed administrative-geography source for all 31 provinces + counties + cities/villages, and sourced destinations with photos, access rules and rights. Current app ships only `provenance="fixture"` sample rows with synthetic coordinates. Needed: a data-license decision (e.g. a permitted gazetteer/OpenStreetMap-derived dataset with attribution compliance), then an importer + coverage report. Until then public-launch coverage is NOT met and the product must not be released publicly.
- **B-02 · Reference photos with rights.** All bundled photos are clearly-labelled sample placeholders. Production needs licensed, source-attributed media per destination.
- **B-03 · Opening hours / access facts.** Must come from verified sources with provenance + last-checked date; app schema supports it; no data invented.

## Services (replaceable adapters — decision + credentials needed)

- **B-04 · SMS/OTP provider.** Production phone auth requires a provider reachable and licensed for Iranian mobile networks. Local dev adapter accepts any 4-digit code and says so in Persian.
- **B-05 · Backend host, database, object storage.** A server (PostgreSQL/PostGIS + S3-compatible) per the build plan is still unbuilt; local engines stand in (D-07). Server-side award ledger, admin review queue, appeals-by-human, partner redemption service and account-deletion jobs require deployment. Cloud account deletion (B-07 data) is unimplemented server-side.
- **B-06 · Map / geocoding / routing provider.** Must be evaluated for Iran accessibility, quota, licensing and offline-pack rights before binding to `MapService`/routing adapters. Until then the map is a labelled schematic + full list.
- **B-07 · Push notifications.** Google FCM is unreliable in Iranian networks; the app already shows in-app status (S14) so pending sync never depends on push.
- **B-08 · Optional vision service** (landmark similarity / review prioritization) — explicitly optional; not built; must never be sole rejection authority.

## Product / business

- **B-09 · Real partner campaigns (R14/F08).** Reward capability is implemented end-to-end against a sample partner only. Every real offer needs a signed agreement, business verification and staff accounts.
- **B-10 · Field validation.** Emulator/simulated location tests are labelled `simulated=true`; real-device and real-network field tests in Iranian conditions remain human work (spec §13 evidence class).
- **B-11 · Store distribution & signing.** Release AAB requires a keystore + Play/CafeBazaar/DirectAccount credentials — never generated here. Debug APK is unsigned-release-safe only.
- **B-12 · Review staffing / moderation workflow** for appeals, contributions and visitor updates.

## Known limitations in this offline pass (not blockers, tracked)

- Guest data lives in Room on-device; uninstall = loss (no server yet).
- Group missions show only the local member (self); multi-device semantics are spec'd but only unit-tested in engine form.
- Companion joint-verification (`travel_companion`), curated collections (architecture/landscapes/home-city/place-checkpoints), narrative story content: rules exist and stay locked until sourced content grants them — never fake-awarded.
- Instrumented androidTest skeleton exists but was NOT run (no connected device) — labeled "not run".
