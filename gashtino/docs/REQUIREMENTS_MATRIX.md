# Gashtino — Requirement Completion Matrix

Per spec §0.3 and §13. Statuses: **code-complete+tested** (JVM/engine tests green) · **implemented-local** (works entirely on-device) · **partial** (some sub-behaviors deferred, listed) · **not-done** (product/data work remains).

| ID | Requirement | Status | Evidence / gap |
|---|---|---|---|
| R01 | Persian-first RTL UI, accessible | implemented-local | Compose RTL (forced `LayoutDirection.Rtl`), strings only in resources, Vazirmatn font, 48dp targets, TalkBack labels on components; **200% font/long-title/RTL visual QA on device not done** |
| R02 | Nationwide coverage at public launch | not-done (B-01) | Fixture content only, all badged «دادهٔ نمونه»; importer/coverage report = M1 data gate |
| R03 | Discovery, map/list search, details, favorites, nearby | code-complete+tested (search normalization)/implemented-local | `PlaceRepository` search w/ Persian normalization + nearest fallback; schematic map adapter + list always works; detail S08 w/ states; saved + nearby via geo distance |
| R04 | Camera visits, foreground GPS verification, appeal | implemented-local | CameraX capture, `VerificationEngine` (12 tests green incl. boundary/mock rules), local appeal re-evaluates with audit; **end-to-end emulator GPS loop verified** |
| R05 | Offline destination data, offline capture, resumable local evaluation | implemented-local | Room-first reads, draft-before-evaluation, WorkManager retry with backoff, cancel/pause; local decision queue is keyed by pending decision; process-death durability by design (Room), **not yet tested on device** |
| R06 | Passport w/ distinctive stamps, collectible cards | implemented-local | S17–S20 screens; card flip, frames per tier; art uses sample badges (B-02 art licensing) |
| R07 | Repeat upgrades, trips, seasonal+compound achievements | code-complete+tested | `EpisodeEngine` (8 tests), `AwardEngine` seed catalog (7 tests), tiers/seasons per Solar Hijri |
| R08 | Personal Iran map | implemented-local | S18 provinces/destinations, legend + list equivalent; geography fixture (real province names) |
| R09 | Thematic routes, narrative missions | implemented-local | Mission hub/detail, ordered/all/any steps, fictional narration labelled, story unlock on approval |
| R10 | Postcards, trip summaries | implemented-local | S31 export strips EXIF GPS, hides coords, share sheet; trip close → summary; **slideshow export not done (M5 remainder)** |
| R11 | Group missions, independent verification | implemented-local (single-device) | Codes/consent/rule-before-join/independent progress; shared-stop 2h-window logic in repo; multi-person same-device flow remains partial |
| R12 | Private voice memories | implemented-local | MediaRecorder 60s cap, pause/stop/interruption keeps file, mic-only-at-record; media stays local |
| R13 | Recommendations by location/interest/time/route | code-complete+tested | `RecommendEngine` deterministic ranker + novelty nudge + honest schematic-routing notice; turn-by-turn routing is outside offline scope |
| R14 | Local-business reward capability | implemented-local | Campaigns/entitlements/one-time code/atomic redemption/quota/expiry; real partners = B-09 |
| R15 | Content import, local moderation, coverage | partial | On-device review queue supports explicit accept/reject decisions for suggestions and visitor updates; decisions change local status only. Reviewer roles, publishing workflow, nationwide importer and coverage remain incomplete |
| R16 | Privacy controls, deletion, safe sharing | implemented-local | Defaults private, permission-denied paths, **local account deletion verified end-to-end on device**, export/share EXIF-stripped; uninstall-loss warning remains |
| R17 | Same-angle, capsules, visitor updates | implemented-local | S29 overlay+comparison wired into the camera route; **S30 capsule lock enforced (date sweep at app start + next-approved-visit unlock hook, verified in device DB; locked content never rendered)**; S33 yes/no/unsure w/ provenance |
| R18 | Reproducible builds, tests, docs, release evidence | partial | Wrapper + pinned versions + schema export + 34 JVM tests green + this matrix; **emulator device pass done (full visit loop + screenshots 01–13)**; CI config + instrumentation suite = next pass; debug APK built |

## UI/UX spec (36 screens) coverage
S01–S36: all implemented as Compose screens wired into `GashtinoNavHost` with deep-linkable routes (place, mission, group, approved visit, reward, capsule). Component library §7 built (`GashtinoTopBar`, `DestinationCard`, `StampTile`, `AchievementBadge`, `ProgressRing`, `EvidenceStatus`, `SyncQueueCard`, `ReviewReasonCard`, `MissionCard`, `RouteStop`, `GroupProgressRow`, `MemoryCard`, `VoicePlayer`, `CapsuleCard`, `Postcard` editor, `RewardCard`, `ContributionPrompt`, `EmptyState`, `OfflineBanner`, `InlineError`, `PermissionPrimer`, `SourceFreshness`, …). States per §5 present (loading skeleton/empty/offline/partial/retry/permission/session/archived). Motion: stamp tile scale w/ reduced-motion toggle in settings.

## Next executable tasks (in order)
1. ~~Connect a device/emulator → capture screenshots for the primary flows~~ **done (pass 2): discovery, visit→stamp, passport, queue/review/appeal captured (screenshots 01–13)**. Remaining device QA: 200% font, dark-mode sweep, RTL keyboard input, process-death resume of the queue.
2. M1: CSV/GeoJSON importer + validation + county coverage report; replace fixtures with sourced data as it arrives.
3. Nationwide content importer, provenance validator, and coverage report for the bundled offline catalog.
4. Instrumented test suite + CI (build/test/APK artifact on push).
