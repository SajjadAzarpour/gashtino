# Gashtino — Requirement Completion Matrix

Per spec §0.3 and §13. Statuses: **code-complete+tested** (JVM/engine tests green) · **implemented-local** (works offline dev adapter; production seam remains) · **partial** (some sub-behaviors deferred, listed) · **not-done** (external, see BLOCKERS).

| ID | Requirement | Status | Evidence / gap |
|---|---|---|---|
| R01 | Persian-first RTL UI, accessible | implemented-local | Compose RTL (forced `LayoutDirection.Rtl`), strings only in resources, Vazirmatn font, 48dp targets, TalkBack labels on components; **200% font/long-title/RTL visual QA on device not done** |
| R02 | Nationwide coverage at public launch | not-done (B-01) | Fixture content only, all badged «دادهٔ نمونه»; importer/coverage report = M1 data gate |
| R03 | Discovery, map/list search, details, favorites, nearby | code-complete+tested (search normalization)/implemented-local | `PlaceRepository` search w/ Persian normalization + nearest fallback; schematic map adapter + list always works; detail S08 w/ states; saved + nearby via geo distance |
| R04 | Camera visits, foreground location, server verification, appeal | implemented-local | CameraX capture, `VerificationEngine` (12 tests green incl. boundary/mock rules), appeal re-evaluates w/ audit; **end-to-end on emulator with real GPS fix (inside-zone → approved → stamp/XP; outside+stale → rejected → reasons shown → appeal accepted, Persian audit history)**; *server* verification = B-05 |
| R05 | Offline destination data, offline capture, resumable sync | implemented-local | Room-first reads, draft-before-upload, WorkManager retry w/ backoff, cancel/pause, wifi-only setting; decision-pending queue fixed & verified on device (S14 shows stage transitions + outcomes); process-death durability by design (Room), **not yet tested on device** |
| R06 | Passport w/ distinctive stamps, collectible cards | implemented-local | S17–S20 screens; card flip, frames per tier; art uses sample badges (B-02 art licensing) |
| R07 | Repeat upgrades, trips, seasonal+compound achievements | code-complete+tested | `EpisodeEngine` (8 tests), `AwardEngine` seed catalog (7 tests), tiers/seasons per Solar Hijri |
| R08 | Personal Iran map | implemented-local | S18 provinces/destinations, legend + list equivalent; geography fixture (real province names) |
| R09 | Thematic routes, narrative missions | implemented-local | Mission hub/detail, ordered/all/any steps, fictional narration labelled, story unlock on approval |
| R10 | Postcards, trip summaries | implemented-local | S31 export strips EXIF GPS, hides coords, share sheet; trip close → summary; **slideshow export not done (M5 remainder)** |
| R11 | Group missions, independent verification | implemented-local (dev single-user) | Codes/consent/rule-before-join/independent progress; shared-stop 2h-window logic in repo; multi-device = backend |
| R12 | Private voice memories | implemented-local | MediaRecorder 60s cap, pause/stop/interruption keeps file, mic-only-at-record; sync = local now |
| R13 | Recommendations by location/interest/time/route | code-complete+tested | `RecommendEngine` deterministic ranker + novelty nudge + honest routing notice; **in-route stops need routing adapter (B-06)** |
| R14 | Local-business reward capability | implemented-local | Campaigns/entitlements/one-time code/atomic redemption/quota/expiry; real partners = B-09 |
| R15 | Content admin, import, moderation, coverage | partial | Contributions queue + suggestion flow + admin status transitions exist in data layer; **admin web portal = deferred pass (B-05)** |
| R16 | Privacy controls, deletion, safe sharing | implemented-local | Defaults private, permission-denied paths, **account deletion verified end-to-end on device (DB wipe + media delete + re-seed; local wipe confirmed empty via sqlite3 pull)**, export/share EXIF-stripped; **server-side deletion jobs = B-05** |
| R17 | Same-angle, capsules, visitor updates | implemented-local | S29 overlay+comparison wired into the camera route; **S30 capsule lock enforced (date sweep at app start + next-approved-visit unlock hook, verified in device DB; locked content never rendered)**; S33 yes/no/unsure w/ provenance |
| R18 | Reproducible builds, tests, docs, release evidence | partial | Wrapper + pinned versions + schema export + 34 JVM tests green + this matrix; **emulator device pass done (full visit loop + screenshots 01–13)**; CI config + instrumentation suite = next pass; debug APK built |

## UI/UX spec (36 screens) coverage
S01–S36: all implemented as Compose screens wired into `GashtinoNavHost` with deep-linkable routes (place, mission, group, approved visit, reward, capsule). Component library §7 built (`GashtinoTopBar`, `DestinationCard`, `StampTile`, `AchievementBadge`, `ProgressRing`, `EvidenceStatus`, `SyncQueueCard`, `ReviewReasonCard`, `MissionCard`, `RouteStop`, `GroupProgressRow`, `MemoryCard`, `VoicePlayer`, `CapsuleCard`, `Postcard` editor, `RewardCard`, `ContributionPrompt`, `EmptyState`, `OfflineBanner`, `InlineError`, `PermissionPrimer`, `SourceFreshness`, …). States per §5 present (loading skeleton/empty/offline/partial/retry/permission/session/archived). Motion: stamp tile scale w/ reduced-motion toggle in settings.

## Next executable tasks (in order)
1. ~~Connect a device/emulator → capture screenshots for the primary flows~~ **done (pass 2): discovery, visit→stamp, passport, queue/review/appeal captured (screenshots 01–13)**. Remaining device QA: 200% font, dark-mode sweep, RTL keyboard input, process-death resume of the queue.
2. M1: CSV/GeoJSON importer + validation + county coverage report; replace fixtures with sourced data as it arrives.
3. Backend `/v1` (NestJS + PostGIS) implementing the same `VerificationEngine`/`AwardEngine`/`EpisodeEngine` (already pure Kotlin; port as TS or expose via a Rust/Go service per owner choice) → then swap `VisitRepository.submit`.
4. OTP provider adapter; map adapter; push adapter (all replaceable seams in place).
5. Instrumented test suite + CI (build/test/APK artifact on push).
