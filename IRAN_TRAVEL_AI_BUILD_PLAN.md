# Iran Travel Passport — AI Implementation Specification

Version: 1.0  
Document language: English  
Primary application language: Persian (fa-IR)  
Target: Native Android application, backend, and web administration/partner portal

## 0. Instructions to the AI building this product

You are the implementation engineer responsible for building this entire product, not merely describing it. Use this document as the product specification and execution contract. Deliver working source code, migrations, content tooling, tests, documentation, and installable Android builds.

The owner expects AI to perform the programming, interface implementation, asset preparation, integration work, and automated verification. Do not turn ordinary engineering decisions into tasks for the owner. Make reasonable, reversible decisions and record them. AI-built does NOT mean every runtime feature must use an LLM. Use deterministic code for scoring, permissions, authentication, rewards, and verification state transitions.

This specification is self-contained. Earlier conversations are not required. If implementing in an existing repository, inspect its instructions and architecture first; preserve useful existing work. For a new repository, use the default architecture below.

Execution rules:

1. Create an ordered backlog mapped to requirement IDs in this document.
2. Build in working vertical slices. Do not stop after scaffolding, mock screens, the first milestone, or a reduced regional MVP.
3. Maintain `docs/STATUS.md`, `docs/DECISIONS.md`, `docs/REQUIREMENTS_MATRIX.md`, and `docs/BLOCKERS.md` throughout implementation. Record completed behavior, exact verification performed, remaining work, and the next executable task.
4. After a context reset, read those files and continue from the last verified checkpoint.
5. Verify current official documentation and compatibility before selecting dependency versions, SDK targets, map services, notification services, or distribution requirements. Pin versions and commit lockfiles. Do not assume a service works in Iran.
6. Never invent credentials, geographic facts, opening hours, partner agreements, successful tests, or production readiness.
7. Missing external credentials must not halt unrelated implementation. Provide clearly separated development adapters and integration instructions. Development fixtures are not production integrations.
8. Ask only for truly blocking owner choices, secrets, licenses, or external permissions. Do not purchase services, contact partners, publish to stores, or deploy publicly without applicable authorization. Prepare everything reviewable first.
9. Every visible control must perform a real action or explain its unavailable state in Persian. No placeholder success responses in production.
10. Distinguish code complete, integration verified, content ready, field tested, and production ready. Human field testing, content review, and business partnerships remain external operational dependencies; AI must not claim to have performed them without evidence.

Product name: «گشتینو» (Gashtino). Treat this as the selected public-facing product name while keeping it configurable in code and localized resources.

## 1. Product objective and fixed scope

Encourage people to visit Iranian cities, villages, landmarks, cultural sites, and natural attractions, then collect meaningful proof-of-visit stamps and travel memories.

Three equal progress pillars:

- Discover new places.
- Return to favorite places.
- Create personal memories.

The core loop is: discover → save/plan → visit → capture a photo → submit verification → receive a stamp/progress → remember/share → discover the next destination.

### Non-negotiable requirements

- **R01:** Persian-first Android UI, correct RTL, Persian copy, accessible interactions.
- **R02:** Nationwide coverage at public launch. Never ship a public product restricted to one or two provinces.
- **R03:** Destination discovery, map/list search, details, favorites, nearby suggestions.
- **R04:** Camera-based visits, foreground location evidence, server verification, appeal flow.
- **R05:** Offline destination access, offline visit capture, resumable synchronization.
- **R06:** Personal passport with distinctive destination stamps and collectible destination cards.
- **R07:** Repeat-visit upgrades, independent trips, seasonal and compound achievements.
- **R08:** Personal Iran map showing visited places and regional progress.
- **R09:** Thematic routes and narrative missions.
- **R10:** Automatic shareable postcards and trip summaries.
- **R11:** Group missions with independently verified participant progress.
- **R12:** Private voice memories attached to visits.
- **R13:** Recommendations by location, interests, available time, and route.
- **R14:** Real local-business reward capability with partner administration and redemption.
- **R15:** Content administration, nationwide import/quality tools, moderation, appeals, and coverage reporting.
- **R16:** Privacy controls, deletion, safe sharing, authorization, and operational security.
- **R17:** Same-angle return photos, memory capsules, practical visitor updates, and travel memory features detailed below.
- **R18:** Reproducible builds, automated tests, observability, documentation, and release evidence.

All these requirements belong to the requested product. Milestones control implementation order, not silent scope removal. Avoid unrelated additions such as public chat, hotel booking, a general social feed, or a marketplace.

## 2. Nationwide content and launch coverage

Coverage is a data deliverable, not a map zoom setting.

Import a current, sourced hierarchy for all Iranian provinces, counties, cities, and relevant villages. Use stable internal IDs, source IDs, alternate names, source dates, and administrative versioning. Do not hard-code administrative counts or fabricate a complete directory from model memory.

Public-launch minimum:

- Every current province and county is represented in the hierarchy and browsable.
- Every county has at least one verified, publicly accessible destination; target at least three where suitable sourced destinations exist.
- All cities in the sourced directory support search and sensible nearby results, even when they lack a destination inside city boundaries.
- Include famous cities, villages, and landmarks nationwide plus local destinations useful to residents.
- Surface sparse areas honestly with nearest verified results, distance, and place-suggestion entry points. This fallback does not count as satisfying missing county coverage.
- Publish a coverage report with county coverage, verified destination counts, category distribution, source age, and sampled distance-to-nearest-destination. Do not claim every person has a nearby attraction.

A small fixture dataset is acceptable during development only. Nationwide content readiness is a separate release gate that cannot be passed with synthetic records.

### Destination schema and content pipeline

Each destination requires Persian name, aliases, category, province/county/city or village reference, point/geometry, accessible check-in zones, short introduction, reference photo rights, access status, photographic restrictions if known, source URL/reference, source license, last verification date, and review status.

Optional fields: typical visit duration, opening hours with provenance, best season, access notes, accessibility information, parking/public transport notes, entrance cost with date/currency, child-friendly notes, and related destinations. Unknown values must remain unknown. Never invent current access or prices.

Implement import commands for licensed CSV/GeoJSON/JSON, staging, validation, Persian name normalization, duplicate candidates, human-review queues, source attribution, repeatable upserts, import rollback, and coverage reports. Honor provider licenses and attribution; do not scrape restricted sources or assume public map tiles permit bulk offline downloading.

Destination suggestions: draft → submitted → duplicate check → reviewed → accepted/merged/rejected. Corrections retain history. Closing, merging, or moving a place must preserve legitimate historic visit identity and avoid orphaning stamps.

Users can save a memory at an unlisted location and suggest a destination. It grants no verified destination award until the place and evidence are accepted.

## 3. Persian-first interface and localization

All production user-facing text must be Persian by default, including errors, onboarding, notifications, empty states, accessibility descriptions, admin UI, and partner portal. Code and technical docs may be English.

- Use Android localized resources; no hard-coded interface strings.
- Correct RTL layouts, directional icons, mixed Persian/Latin text, input fields, and map controls. Geographic maps and compass directions must not be mirrored as artwork.
- Persian numerals for display where appropriate; normalize Persian, Arabic, and Latin digits for input. Normalize Arabic/Persian variants of ی and ک for search without altering original display text.
- Show Solar Hijri dates to users. Store timestamps in UTC and evaluate visit dates using `Asia/Tehran`, not a fixed offset or device timezone.
- Spring/summer/autumn/winter achievements use Solar Hijri months 1–3, 4–6, 7–9, 10–12.
- Use a properly licensed Persian font, readable typography, large touch targets, TalkBack labels, scalable text, and reduced-motion settings.
- Build light and dark themes. Keep the interface uncluttered and avoid excessive gamification popups.
- Visual identity: travel passport, destination illustrations, stamps, postcards, and a gradually filled Iran map.
- AI-generated illustrations may decorate stamps/cards; never pass them off as documentary reference photographs of real destinations.

Suggested Persian labels: «کشف»، «سفرهای من»، «پاسپورت من»، «مأموریت‌ها»، «ثبت بازدید»، «در انتظار ارسال»، «در حال بررسی»، «تأیید شد»، «نیاز به بررسی دوباره».

## 4. User flows and screens

### Onboarding and access

Let guests browse nationwide destinations and choose a starting city without location permission. Explain location/camera permissions when the relevant action begins. Ask users to sign in before submitting account-bound verified visits. Preserve guest favorites and local draft memories during account creation. Use phone OTP through a replaceable provider, with a strictly development-only local OTP adapter; implement rate limits and secure session rotation.

### Primary navigation

- Home: next mission, nearby suggestions, saved destinations, latest stamp, and a gentle monthly/seasonal goal.
- Discover: synchronized map/list, search, filters, province/county/city navigation, and no-location fallback.
- Destination: real reference imagery, concise facts, attribution, access notes, visit zone, save, directions, stamp progress, and capture button.
- Visit capture: location quality, camera, preview, optional note/voice, upload state, decision, and appeal.
- Passport: province pages, destination cards, stamps, repeat levels, memories, and pinned achievements.
- Missions: personal, thematic, seasonal, narrative, and group missions.
- Trips: itinerary, optional travel companions, route stops, memories, and trip summary.
- Settings/profile: privacy, notifications, downloads, account export/deletion, and accessibility.

Show explicit loading, empty, offline, denied-permission, retry, and error states. Basic browsing must survive map/provider failure through the list interface.

## 5. Visits, trips, and verification semantics

A photo and GPS evidence reduce casual fraud but are not conclusive proof. Do not advertise foolproof verification.

### Distinct concepts

- `Visit`: one capture/submission associated with a destination.
- `Visit day`: an approved eligible visit on a distinct Asia/Tehran calendar date; at most one per user/destination/date contributes to day-based achievements.
- `Trip`: a user-organized itinerary/memory container. Users creating multiple trip containers do not create multiple reward-eligible return journeys.
- `Return episode`: a server-derived group of visits to the same destination used for repeat-trip achievements.

Default return-episode rule: after sorting eligible approved captures for a user/place, visits remain in the same episode until at least 72 hours have elapsed since the last eligible visit. A new episode also requires a different local date. This configurable heuristic limits trivial repeat farming but cannot prove departure without tracking. A five-day continuous stay must not count as five trips. Do not add background tracking to establish episodes.

Late offline approvals must deterministically recompute episode grouping from accepted capture times; keep an auditable correction ledger. User-edited trip dates are never verification evidence.

### Capture and verification

1. User explicitly starts a visit at a destination.
2. Obtain fresh foreground location samples with accuracy, timestamps, and provenance. Request precise permission only when needed. Approximate permission still supports discovery.
3. Use per-destination check-in geometry and accessible zones. Proposed defaults: location sample age under 60 seconds, target accuracy within 100 meters, configurable per destination. Poor accuracy produces retry or review, not an automatic accusation.
4. Capture through CameraX. A clear landmark photo is sufficient; a face or selfie is not mandatory. Gallery photos may be memories but cannot alone establish a verified visit.
5. Store a durable local UUID, destination version, photo checksum, capture metadata, location evidence, and optional online challenge/session reference.
6. Upload through a retryable flow. The server independently evaluates evidence and destination access rules. Ignore client-provided score or approval flags.
7. Use automatic approval for sufficiently consistent low-risk evidence, review for uncertain evidence, and reasoned rejection for demonstrated invalid submissions. Account for location uncertainty at zone boundaries.
8. Provide a Persian explanation and appeal option. Administrators use least-privilege review access with audit logs.

Signals can include fresh location, geofence consistency, capture origin, photo reuse, impossible travel patterns, reported mock-location state, and device integrity when available. Any single weak signal, including device-integrity failure, must not automatically disqualify an otherwise valid user. Offline wall-clock time is untrusted: store server receipt time and available trusted time anchors; uncertain dates go to review before date-specific awards.

Optional runtime vision: replaceable service to assist landmark similarity, duplicate detection, or review prioritization. It must not be required for basic offline capture or be the sole rejection authority. Record model/version, uncertainty, and review outcome. Avoid face recognition.

### State machines

Local sync: `draft → queued → uploading → submitted`; interruptions transition to `retryable_error`, with resumable retry or cancellation before submission.

Server decision: `pending → approved | needs_review | rejected`; review can resolve to approved/rejected; appeal opens a review record; later revocation is a separate audited event.

Pending visits display pending progress only. Rewards are granted exclusively from approved events. Revocation removes dependent progress and unredeemed entitlement through compensating events, not silent ledger edits.

## 6. Achievement and scoring engine

Implement a versioned, server-side, data-driven rule engine. Do not hard-code dozens of unrelated UI conditions or execute administrator-provided arbitrary code. Use a typed rule schema with allowlisted operators, preview, validation, and dry-run tools.

### Destination repeat tiers

Default tiers use approved return episodes, not raw photo count:

| Episodes | Persian title | Visual |
| --- | --- | --- |
| 1 | آشنای اینجا | Base destination illustration |
| 3 | مهمان همیشگی | Bronze frame |
| 5 | رفیق اینجا | Silver frame |
| 10 | دل‌بستهٔ اینجا | Gold frame and subtle animation |
| 20 | یک تکه از اینجا | Special collectible frame |

Titles, thresholds, artwork, and applicability are configurable per destination family. The same destination card upgrades while keeping its history. Show exact current progress and the next unlock requirement.

### Seed achievement catalog

| ID | Persian title | Initial rule |
| --- | --- | --- |
| first_visit | اولین قدم | First approved destination |
| nearby_5 | همسایه‌گرد | Five distinct places within 30 km of chosen starting-city center |
| home_collection | شهر خودم را می‌شناسم | Complete curated home-city collection |
| category_mix | هر سفر، یک حال‌وهوا | Historical, natural, village, and cultural categories |
| villages | مهمان روستاها | 5 / 15 / 30 distinct villages with eligible visits |
| county_explorer | قصه‌های یک استان | 3 / 5 / 10 counties inside one province, where applicable |
| province_explorer | ردپا در ایران | 3 / 10 / 20 / all provinces in versioned geography snapshot |
| architecture | رد معماری | Complete a sourced style/period collection |
| landscapes | از جنگل تا کویر | Complete curated landscape categories |
| local_story | قصه‌شنو | Listen/read destination narrative and complete its short question |
| written_memories | دفتر سفر | Notes attached to 10 distinct visits |
| voice_memories | صدای سفر | Voice memories at five destinations |
| travel_companion | هم‌سفر | Three distinct jointly verified destinations with same consenting companion |
| group_collection | جمع جهان‌گرد | Complete a group mission under its declared rules |
| contributor | راه‌بلد محلی | 3 / 10 / 25 accepted nonduplicate contributions |
| photo_collection | قاب‌های ایران | Memory-photo collection across 10 distinct destinations |
| seasonal_traveler | فصل‌های سفر | At least one eligible visit in each season of a Solar Hijri year |
| same_place_seasons | چهار فصل اینجا | Same place in all four seasons, across years allowed |
| annual_return | بازگشت سالانه | Same place in 2 / 3 / 5 distinct Solar Hijri years |
| one_year_later | یک سال بعد | Return at least one Solar Hijri calendar year after first eligible visit |
| recreated_photo | خاطرهٔ تکرارشده | Same-angle photo pair from distinct return episodes |
| place_checkpoints | اینجا را خوب می‌شناسم | All required accessible checkpoints in a place collection |
| different_experiences | چهره‌های مختلف یک مکان | Complete curated destination-specific experiences |
| new_companion | همراه تازه | Repeat visit with consenting companion on their first eligible visit there |
| destination_master | نشان استادی مقصد | Five episodes + two seasons + required checkpoints |
| place_collection | مجموعهٔ کامل مقصد | Complete a configured bundle of place achievements |

Community/content/memory badges are visibly separate from verified-presence badges. A user's chosen starting city is not proof of residence. Constrain home-city collection resets to avoid duplicate awards. For geographically inapplicable thresholds, configure meaningful local collections instead of impossible missions.

Suggested economy: first verified destination = 100 exploration XP; new repeat tier = 25 loyalty XP; unique completed mission = its configured award. Ordinary repeated visit days add no unlimited XP. Each rule/version/reward key grants once. XP does not buy verified stamps and has no cash value. Track discovery, loyalty, and memories separately rather than rewarding only frequent or expensive travel. No daily streak penalties. Monthly/seasonal goals are preferable.

Rule example:

```json
{
  "id": "destination_master",
  "version": 1,
  "scope": "user_place",
  "title_fa": "نشان استادی مقصد",
  "all": [
    {"metric": "approved_return_episodes", "gte": 5},
    {"metric": "distinct_persian_seasons", "gte": 2},
    {"metric": "required_checkpoint_completion", "eq": 1.0}
  ],
  "grant_once": true,
  "reward": {"loyalty_xp": 25}
}
```

Award idempotency must survive duplicate events, parallel workers, appeals, offline replay, and rule recalculation. Unique database constraints plus transactions enforce this; UI checks do not. Version collections so later content additions do not silently invalidate a legitimately completed historical collection. Record explicit retroactive-award policy per rule version.

No achievement may require unsafe routes, prohibited access, unlawful photography, speeding, or out-of-hours visits. Paid rewards must never influence verification outcomes.

## 7. Complete experience feature set

### F01 — Living passport and collectible cards

A page for every province with stamps, selected photos, first-visit date, repeat tier, regional collection progress, and pinned achievements. Region fill means defined visited progress, not a misleading claim of fully exploring a province. Each destination card has unique art, front/back views, visit history, and privacy-safe export.

### F02 — Nearby discovery and personal Iran map

Nearby suggestions use optional foreground location or selected city. Show travel-distance estimates only when backed by routing; label straight-line distance accurately. Personal map distinguishes visited, saved, and unexplored destinations. Explain recommendation reasons in Persian.

### F03 — Thematic routes and narrative missions

Support curated historical, architectural, village, nature, and cultural collections. Narrative missions unlock sourced story segments at each stop; each stop remains useful independently. Mission definitions specify any/all steps, order if needed, availability windows, required verification, duration, and reward. Never invent historical stories as fact; fictional narration is labeled.

### F04 — Postcards and trip summaries

Generate a shareable image from selected photo, destination name, date, and stamp. Completed-trip summary includes selected stops, earned stamps, chosen photos, and optional voice playback inside the app. Implement image exports first and a short slideshow export for trip memories. Use platform share sheets and explicit selection; never auto-post. Remove file metadata and default to hiding precise coordinates and sensitive dates.

### F05 — Group missions

Create/join by invite link or code; users explicitly consent. Default group completion requires every enrolled participant to complete every required stop; support explicitly labeled collaborative missions with union-of-member progress. Show the rule before joining. Snapshot membership when mission starts; leaving has documented consequences, not silent reward inflation. One user's evidence never verifies another user's presence. Shared-stop badges require independent approved captures within a configured two-hour window plus consent. No public live tracking.

### F06 — Voice memories

Optional microphone permission only on record. Record, preview, attach, delete, download, and sync. Default maximum 60 seconds per clip, configurable. Private by default. Transcription is optional and must not block storage/playback. Handle interruption, permission denial, and upload failure.

### F07 — Time/interest/route recommendations

Ask for available time, interests, starting point, optional end point, and maximum detour. Use deterministic filtering/ranking first: access status, trusted opening times if available, estimated visit duration, route duration, interest, novelty, and return opportunities. Distinguish unknown hours and estimates. In-route stops require an actual routing adapter; do not pretend straight-line calculations are drivable itineraries. Include an occasional explainable different-category suggestion. An LLM may summarize supplied facts, not invent them.

### F08 — Local-business rewards

Build partner roles, verified business records, campaign eligibility, dates, quotas, per-user limits, terms, entitlements, one-time redemption code/QR, expiry, redemption audit, and support states. Staff authenticate and redeem online in a transaction; screenshot reuse and concurrent scans cannot redeem twice. Development sample partners must never appear as real public offers. Real activation requires actual partner authorization and terms. The feature is required even when production partner inventory is not yet available; report that dependency honestly.

### F09 — Same-angle return photography

Overlay a user-selected previous photo with adjustable opacity on the live camera. Save a new capture without destructive editing of the old photo. Create a then/now comparison. No automatic claim that two similar photos prove repeat presence; verification follows normal rules.

### F10 — Memory capsules

Attach a private message/photo/voice memory with unlock on a chosen date or next approved return episode. Resolve date triggers server-side and sync unlocks. Notifications are opt-in. Clearly state that this is an app-level reveal experience, not cryptographic secrecy from the owner. Do not leak locked content in notification previews.

### F11 — Practical visitor updates

After an approved visit, optionally ask one concise question about access, signage, facilities, or photography restrictions. Store answer time, source visit, moderation status, and confidence. Conflicting reports do not automatically overwrite official content. Show freshness and provenance; accepted useful contributions advance contributor badges.

### F12 — Trip planning and memories

Trip containers support selected places, optional dates, companions, notes, trip closure, and summary generation. Changing a trip itinerary does not modify approved visit evidence. Personal memories remain available even when a submitted visit is rejected, subject to user deletion.

## 8. Technical implementation defaults

Use a modular monolith and a monorepo, not premature microservices.

- Android: Kotlin, Jetpack Compose, Material 3, ViewModel, coroutines/Flow, Room, WorkManager, CameraX, dependency injection, typed networking.
- Backend: TypeScript with NestJS, OpenAPI, PostgreSQL/PostGIS, migrations, transactional outbox and background worker.
- Web admin/partner portal: React + TypeScript with role-specific routes and Persian RTL.
- Media: S3-compatible private object storage; local development service via containers.
- Local infrastructure: Docker Compose for database, object storage, API, and workers. Never require a paid service for local development.
- Map/rendering, tiles, geocoding, routing, SMS, notifications, storage, and optional vision use replaceable adapters. Evaluate Iran accessibility, licensing, quota, attribution, cost, and offline rights before selecting production providers.
- Keep Android core functionality independent of any mandatory Google login or Google-only device integrity requirement. Provide in-app status even if push is unavailable.

Suggested repository:

```text
/android
/backend
/admin
/contracts
/content/importers
/content/fixtures
/infra
/docs
/scripts
```

Android layers: Compose UI → ViewModel/use cases → repositories → Room/network. Local data powers the interface; the server remains authoritative for awards and verification. Use feature boundaries for discovery, visits, passport, missions, trips, memories, rewards, and settings.

### Core entities

User, Session, UserPreferences, GeographyUnit, GeographyVersion, Place, PlaceAlias, PlaceZone, PlaceSource, MediaAsset, Trip, TripStop, Visit, VisitEvidence, Review, Appeal, ReturnEpisode, AchievementDefinition, AchievementGrant, ProgressProjection, RewardLedger, MissionDefinition, MissionEnrollment, MissionStep, Group, GroupMembership, GroupMissionEnrollment, Memory, MemoryCapsule, Partner, Campaign, Entitlement, Redemption, Contribution, NotificationPreference, AuditEvent, OutboxEvent.

Use UUID identifiers, foreign keys, ownership constraints, timestamps, soft deletion only where justified, and explicit retention policies. Add PostGIS indexes for geographic queries, pagination indexes, and unique constraints for idempotency/award/redemption keys. Original evidence is immutable; review decisions and corrections are append-only events.

### API contracts

Implement versioned `/v1` routes and generated OpenAPI schemas for:

- Auth: OTP request/verify, session refresh, logout.
- Geography/places: search, viewport, nearby, details, collections, incremental content sync.
- Visits: create upload session, complete upload, submit, get status, appeal.
- Passport: stamps, achievement progress, map aggregates.
- Trips/memories: CRUD, media upload, capsule rules, summaries.
- Missions/groups: enroll, create/join/leave, consent, progress.
- Rewards: offers, entitlements, authenticated partner redemption.
- Contributions and reports.
- Account export/deletion and privacy preferences.
- Admin imports, reviews, place edits, rule previews, campaigns, and coverage reports.

Server-issued signed uploads are scoped to user, object, content type, size, and expiry. Completion verifies ownership and content before a visit references it. Use a UUID idempotency key on visit submission and redemption. Store/return the original outcome for identical retries; reject key reuse with different payloads.

## 9. Offline behavior and synchronization

Users can download destination metadata, thumbnails, and missions by region. Offline map packs are offered only if the provider license permits them; offline lists/details and visit capture must work regardless.

Durably save draft evidence before upload. Keep files in app-private storage; checksum media; use persistent upload sessions and retry with exponential backoff. Process death or restart must not discard drafts. Show pending item count, storage usage, retry, and cancellation controls. Wi-Fi-only media synchronization is optional.

After server receipt, merge by stable IDs and server revision. Never use last-write-wins on approval or reward records. User note edits may use optimistic versions with visible conflict handling. Support media-first submission finalization and cleanup of abandoned uploads. Mark cached content age and closed-destination updates visibly.

## 10. Privacy, security, and responsible operations

Photos, voice clips, travel history, and location are private by default. Public profiles and live location are not required. Store only capture-related location evidence; no continuous background location collection.

- Enforce object-level authorization on every private resource, including thumbnails, exports, and admin endpoints.
- Use TLS, secure token storage, session rotation, OTP throttling, least-privilege roles, secret isolation, encrypted storage where supported, and redacted logs.
- Strip EXIF GPS from shared images. Never place exact locations, phone numbers, or raw photos in analytics logs.
- Moderators access evidence only for assigned purposes; log access and decisions.
- Define export, account deletion, media cleanup, backup expiration, and minimal fraud/audit retention explicitly. Implement deletion jobs and completion status; do not promise deletion before it occurs.
- Limit file types/sizes, inspect actual media format, and protect rendering pipelines from malformed files.
- Users control notifications and can remove companions, revoke sharing, report content, and appeal decisions.
- Declining location, camera, or microphone must not crash or lock users out of unrelated functions.
- Avoid route recommendations to closed/restricted places. Unknown accessibility must be labeled unknown.

## 11. Admin and operations

Roles: owner/admin, content editor, visit reviewer, support reviewer, and partner staff. Restrict business staff to their own offers/redemptions.

Required administration:

- Geography/content import, duplicate merge preview, revisions, place closure, source/license tracking.
- Map of sparse coverage and per-county readiness report.
- Verification queues, evidence views, review reasons, appeals, and review turnaround metrics.
- Achievement/mission editor with validation, rule-version preview, and controlled publication.
- Campaign inventory, partner permissions, reward redemption history.
- Contribution moderation and conflicting visitor reports.
- Feature configuration, notification templates, service health, and audit search.

Provide structured logs with request IDs, crash reporting without private payloads, queue depth, upload failure rate, review backlog, provider health, database backup/restore scripts, media lifecycle cleanup, and operational runbooks.

Product metrics: first verified visit conversion, second verified visit conversion, unique active explorers, saved-to-visited conversion, meaningful return episodes, mission completion, repeat visits by place, upload success, false rejection overturned on appeal, and content coverage. Use privacy-minimizing event payloads and documented definitions.

## 12. Implementation milestones — all required

### M0: Foundation and decisions

Inspect environment/repository; establish monorepo, pinned dependencies, CI, development containers, Persian design tokens, API conventions, threat model, provider interfaces, and requirement matrix. Create a running Android shell and backend health endpoint.

Exit: documented one-command local backend setup; Android build succeeds; RTL screen renders; no production credentials required.

### M1: Nationwide data and discovery

Implement import pipeline, current administrative hierarchy, provenance, validation, county coverage reporting, admin place editor, search normalization, map/list, details, saved destinations, and selected-city fallback. Start nationwide ingestion here and keep it progressing throughout later milestones.

Exit: import tests pass; sourced records across the country are queryable; public-launch coverage gaps are explicit, not hidden by fixtures.

### M2: First complete visit loop

Implement auth, camera/location permissions, durable capture, private media upload, server verification, admin review/appeal, status UI, offline retries, and the first stamp.

Exit: a physical-device or emulator test demonstrates capture → submission → real backend decision → stamp. Simulated location tests are marked as simulation; actual field validation remains tracked.

### M3: Passport and full achievements

Implement all seeded achievement families, repeat episodes, seasonal rules, versioned collections, server ledger, revocation/recalculation, collectible cards, province passport pages, and personal Iran map.

Exit: automated date/repeat/idempotency tests pass; users can see exact progress and higher destination tiers.

### M4: Missions, groups, routes, recommendations

Implement thematic/narrative missions, group consent/membership semantics, independent evidence, itinerary planning, time/interest suggestions, nearby discovery, and in-route stops through routing adapters.

Exit: groups cannot impersonate visits; route estimates are honest; recommendations handle sparse data and unknown hours.

### M5: Complete memory experience

Implement written/voice memories, same-angle camera overlay, before/after comparison, capsules, postcards, slideshow summaries, sharing, trip closure, and practical visitor updates.

Exit: media features work offline where applicable and private data does not leak in exports/previews.

### M6: Partner reward capability

Implement authenticated partner portal, campaigns, eligibility, inventory, entitlement issuance, redemption, expiry, concurrency protection, and support audit.

Exit: full redemption lifecycle verified against development partners; production partnership/credential dependencies explicitly reported. No fictitious real offers.

### M7: Nationwide release preparation

Close coverage gaps, run full regression, inspect Persian UI on devices, measure performance, verify access from Iranian networks/devices when available, exercise backups/restores and deletion, package APK/AAB, write release notes and operations documentation.

Exit: every required feature mapped to implementation and evidence; all production gates below satisfied or explicitly blocked. Do not call the full product complete merely because its core loop works.

## 13. Required tests and acceptance evidence

Prioritize meaningful behavior tests rather than snapshots that mirror implementation.

| Area | Required scenarios |
| --- | --- |
| Repeat visits | Same day duplicates; rapid re-entry; five-day stay; 72-hour boundary; separate trip containers; out-of-order offline approvals |
| Persian time | Midnight Tehran; Solar Hijri new year; season boundary; leap date; user changes timezone or wall clock |
| Awards | Duplicate/reordered events; simultaneous workers; revoked approval; restored appeal; new rule version; merged places |
| Location | Approximate only; permission denied; stale sample; poor accuracy; geometry boundary; closed destination |
| Capture/sync | Offline capture; killed process; restarted device; partial upload; expired upload URL; checksum mismatch; duplicate submit |
| Security | Another user's visit/media; unauthorized reviewer; cross-partner access; expired token; oversized/malformed file |
| Groups | Independent verification; late join; departure; consent revocation; collaborative vs everyone-completes rules |
| Rewards | Double scan; concurrent last inventory item; expiry; revoked eligibility; retries after timeout |
| Memories | Microphone denial; interrupted recording; locked capsule preview; removed EXIF; share selection; deletion |
| Content | Duplicate imports; missing province/county; invalid coordinates; unsourced facts; aliases; stale access reports |
| Persian UI | RTL, mixed digits, long titles, font scaling, TalkBack, dark theme, keyboard, zero-result/error states |
| Recovery | Database restore; failed background job; provider outage; incremental sync after content merge |

Initial performance budgets to measure, not claim without testing: cached discovery usable within 1 second on a documented mid-range test device; cold start usable within 3 seconds; paginated place search p95 below 700 ms on a documented staging dataset/load; no full-country marker rendering at once; no full-resolution image decoding on list screens. Use viewport queries, clustering, thumbnails, and background media processing. Record device, dataset size, network, concurrency, and profiler results; adjust budgets only with explanation.

Required evidence: actual build/test commands and exit codes, Android screenshots for primary flows, API integration results, coverage report, provider status, field-test checklist, unresolved defects, and a requirement-by-requirement completion matrix. Tests not run are labeled not run.

## 14. Delivery and release gates

Deliver:

- Complete monorepo and reproducible setup instructions.
- Android debug APK; release-ready AAB build instructions and artifact when signing access exists. Never expose signing secrets.
- Backend/admin source, migration scripts, OpenAPI, generated client contracts, container configuration, and environment template without secrets.
- Content importer, licensed/provenanced datasets or acquisition instructions where redistribution is restricted, source attribution, and nationwide coverage report.
- Seed achievement/mission definitions and editable artwork assets with license notes.
- Tests, verification results, Persian UI screenshots, operational runbooks, privacy/deletion behavior, and requirement matrix.
- A clear list of remaining external inputs: map/routing/SMS credentials, production infrastructure, signing/store accounts, data licenses, human field validation, partner agreements, or review staffing where applicable.

Public release must not pass if nationwide county coverage is incomplete, content is fabricated, required capabilities are stubbed, critical authorization/idempotency defects remain, or local fixtures masquerade as production services.

Do not reuse the earlier 10–13 week estimate for this expanded scope. Estimate effort only after repository/environment inspection and decomposition; report progress by verified milestones rather than promising AI will remove external data, business, or field-testing dependencies.

## 15. Start now

Begin with M0, then implement M1–M7 in order while progressing nationwide content ingestion alongside feature work. Your first report should identify the environment, selected compatible versions, initial file structure, and first vertical slice. Then write and test the software. Continue until the requested scope is implemented, or report a precise external blocker while completing all other unblocked work.

Official Android reference starting points (verify current guidance at implementation time):

- https://developer.android.com/topic/architecture/recommendations
- https://developer.android.com/topic/architecture/data-layer/offline-first
- https://developer.android.com/develop/sensors-and-location/location/permissions/runtime
