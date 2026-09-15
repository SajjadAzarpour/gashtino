# Gashtino (گشتینو) — Complete Mobile UI/UX Concept Specification

Version: 1.0  
Primary product language: Persian (`fa-IR`)  
Layout direction: RTL  
Platform: Native Android  
Companion product specification: `IRAN_TRAVEL_AI_BUILD_PLAN.md`

## 1. Purpose

This document converts the Gashtino product requirements into a complete mobile experience. It is the implementation source of truth for navigation, screen hierarchy, behavior, states, and Persian copy. The generated concept images establish the visual direction; production UI must use exact localized strings, real licensed content, real map data, accessible components, and responsive layouts.

Gashtino helps users discover places throughout Iran, verify visits, collect stamps and achievements, revisit favorite destinations, plan trips, and preserve private memories.

Core emotional sequence:

1. Curiosity: “What can I discover nearby?”
2. Anticipation: “I want to save or plan this place.”
3. Presence: “I am here and can record the moment.”
4. Reward: “My visit became part of my passport.”
5. Memory: “I can return to this story later.”
6. Momentum: “What should I discover next?”

## 2. Visual direction

### Brand character

- Warm, adventurous, trustworthy, distinctly Iranian, contemporary.
- Avoid crowded ornamental surfaces and generic tourism clichés.
- Use regional motifs as quiet supporting details: stamp edges, postal waves, topographic lines, postcard paper, local plants, landscape silhouettes.
- Never use AI illustrations as documentary photos of a real destination.

### Color roles

| Token | Suggested value | Usage |
| --- | --- | --- |
| `brand.primary` | `#087F83` | Main actions, active navigation, verified states |
| `brand.primaryDark` | `#07545E` | Headlines, emphasis, dark theme surfaces |
| `brand.saffron` | `#F39A22` | Discovery, highlights, seasonal goals |
| `brand.pomegranate` | `#C63B4A` | Memories, important alerts, destructive actions |
| `surface.paper` | `#FFF9EF` | Main light background |
| `surface.card` | `#FFFFFF` | Cards and bottom sheets |
| `text.ink` | `#10273A` | Primary text |
| `text.muted` | `#66727E` | Supporting text |
| `state.success` | `#178B67` | Approved visits and completed steps |
| `state.warning` | `#C77A13` | Review, uncertainty, stale information |
| `state.error` | `#BA3541` | Confirmed errors and destructive actions |

Do not rely on color alone. Every state also needs an icon and readable label.

### Typography and shape

- Use a licensed Persian UI font with multiple weights.
- Display heading: 28–32sp; screen title: 22–26sp; card title: 17–20sp; body: 14–17sp; labels: 12–14sp.
- Minimum body size 14sp and minimum touch target 48dp.
- Cards use 16–24dp corners; controls use 12–18dp corners; primary actions may use pill geometry.
- Keep decorative handwriting out of functional controls.
- All layouts must survive 200% font scaling and long Persian place names.

### Imagery

- Destination photos should remain the hero content.
- Use 3:2 or 4:3 thumbnails and one consistent crop per component.
- Show source/rights attribution in destination media viewer.
- Use original user photos in memories. Never replace them automatically.
- Stamps and achievements use illustration, not photographic evidence.

## 3. Navigation model

Primary bottom navigation has five destinations:

| Persian label | Purpose |
| --- | --- |
| `خانه` | Personalized starting point |
| `کشف` | Search, map, provinces, and nearby places |
| `ثبت بازدید` | Contextual central action; opens place selection if no destination is active |
| `پاسپورت` | Stamps, achievements, map, and memories |
| `من` | Profile, saved items, settings, and account controls |

`سفرها` and `مأموریت‌ها` are prominent sections linked from Home and Passport. If product testing shows frequent use, replace the central `ثبت بازدید` destination with `سفرها` and expose capture as a floating action. Do not maintain conflicting bottom-navigation labels across screens.

Rules:

- Bottom navigation appears only on top-level destinations.
- Detail and task flows use a top app bar and preserve back-stack state.
- Back always returns to the user's previous state, filters, and scroll position.
- Use bottom sheets for lightweight selection; use full screens for camera, multi-step forms, privacy decisions, and dense details.
- Deep links support place, mission, group invitation, approved visit, reward, and memory capsule.

## 4. Screen inventory and concepts

The following 36 screens cover the complete mobile concept set.

### A. Entry and identity

#### S01 — Splash

Persian title: `گشتینو`  
Purpose: instant brand recognition while local state initializes.  
Content: logo, `هر سفر، یک نشان`, subtle topographic background.  
Behavior: route to onboarding, guest home, or signed-in home; never wait on remote content longer than necessary.  
States: normal, slow local recovery with small progress indicator, unrecoverable local-data error with retry.

#### S02 — Onboarding

Purpose: communicate discovery, verified stamps, and private memories in no more than three pages.  
Primary copy: `ایران رو کشف کن` / `از نزدیک‌ترین دیدنی‌ها شروع کن`.  
Actions: `شروع کنیم`, `رد کردن`.  
UX: do not request permissions during onboarding. Ask for selected starting city only after explaining its benefit.

#### S03 — Sign in / phone verification

Title: `ورود به گشتینو`.  
Actions: `دریافت کد`, `فعلاً مهمان می‌مونم`.  
Behavior: validate and normalize Persian/Arabic/Latin digits; preserve guest favorites and drafts after login. OTP screen supports resend timer, number edit, paste, rate-limit explanation, and failure recovery.

### B. Home and discovery

#### S04 — Home

Title: contextual greeting such as `آماده‌ای راه بیفتی؟`.  
Priority order: nearby recommendation, active trip/mission, pending visit, latest stamp, saved places, seasonal goal.  
Behavior: if location is unavailable, use selected city and explain the basis of recommendations. Do not show an empty home for new users.

#### S05 — Discover map

Title/action: search field `کجا می‌خوای بری؟`.  
Components: viewport map, clustering, category chips, current-location control, synchronized result sheet.  
Behavior: list fallback remains usable during map-provider failure. Never render all nationwide markers simultaneously.

#### S06 — Search and result list

Components: search, recent searches, normalized Persian matching, filter, sort, result cards, map toggle.  
Filters: province, county, category, access status, duration, distance, saved, unvisited.  
State copy: `نتیجه‌ای پیدا نشد` with suggestions to remove filters or propose a place.

#### S07 — Province browser

Title: `استان‌ها`.  
Components: accurate interactive Iran map, searchable province list, user progress legend.  
Meaning: visited color means at least one approved destination visit; it must not imply complete exploration.

#### S08 — Destination detail

Content order: photo, name/location, category and access chips, concise description, reliable access information, map/check-in zone, stamp progress, related missions, source/last update, CTA `ثبت بازدید`.  
States: open, temporarily closed, access unknown, photography restricted, archived. Disable or explain capture when appropriate.

#### S09 — Saved destinations

Title: `ذخیره‌شده‌ها`.  
Functions: filter, offline status, remove/undo, bulk add to trip.  
Empty state: attractive illustration plus `جاهایی که دوست داری بعداً ببینی، اینجا می‌مونن`.

### C. Verified visit flow

#### S10 — Permission explanation

Title: `برای ثبت بازدید، موقعیتت لازمه`.  
Explain current-use only, no live/background tracking, and why precise location helps.  
Actions: `ادامه`, `فعلاً نه`, `چرا این دسترسی لازمه؟`.  
System permission follows only after the user continues.

#### S11 — Check-in readiness

Title: `ثبت بازدید از {place}`.  
Components: GPS accuracy, inside/outside zone, camera status, optional internet status.  
Primary action: `باز کردن دوربین`.  
Outside-zone behavior: show measured uncertainty and directions; never accuse the user.

#### S12 — Camera

One task only: capture a clear landmark photo.  
Controls: close, flash, help, shutter, optional previous-photo overlay.  
Copy: `نشانه اصلی مکان رو داخل کادر قرار بده`.  
No mandatory selfie and no face-detection boxes.

#### S13 — Photo preview

Title: `عکس خوبه؟`.  
Actions: `ثبت بازدید`, `دوباره بگیر`, optional `یادداشت اضافه کن`, `خاطره صوتی ضبط کن`.  
Show a privacy summary and compact evidence status. Save the draft before starting upload.

#### S14 — Upload and sync

Title: `بازدیدهای در انتظار`.  
Stages: `ذخیره شد`, `در حال ارسال`, `در انتظار بررسی`.  
Controls: retry, pause, cancel before submission, Wi-Fi-only setting.  
The screen must survive process death and clearly distinguish local draft, uploaded evidence, and submitted review.

#### S15 — Approved visit

Title: `بازدیدت تأیید شد!`.  
Show stamp, reward ledger entry, destination-tier progress, and actions `دیدن در پاسپورت` and `ساخت کارت‌پستال`.  
Use one short celebration and respect reduced-motion settings.

#### S16 — Needs review / appeal

Title: `نیاز به بررسی دوباره`.  
Show reason, evidence summary, status, estimated response window when known, and actions `ارسال برای بررسی` or `ثبت بازدید تازه`.  
Rejected state shows an exact reason and appeal history. Never use hostile fraud language.

### D. Passport and achievements

#### S17 — Passport overview

Title: `پاسپورت من`.  
Components: traveler level, total stamps, three progress dimensions `کشف`, `بازگشت`, `خاطره`, recent stamps, province pages, pinned achievements.  
The passport is collectible but remains easy to scan.

#### S18 — Personal Iran map

Title: `نقشه من`.  
Toggle: `استان‌ها` / `مقصدها`.  
Legend: `بازدید شده`, `ذخیره شده`, `کشف نشده`.  
Offer accessible list equivalents to every visual map state.

#### S19 — Province passport

Example: `گیلان`.  
Components: curated-destination progress, unlocked stamps, locked silhouettes, county progress, CTA `ادامه کشف گیلان`.  
Locked content may show discoverable requirements without hiding essential place information.

#### S20 — Destination collectible card

Front: artwork, place name, first visit, approved return count, loyalty frame.  
Back: timeline, selected memories, next upgrade, privacy controls.  
Action: pin to profile or export a privacy-safe version.

#### S21 — Achievement gallery

Title: `نشان‌های من`.  
Filters: `همه`, `کشف`, `بازگشت`, `خاطره`, `مشارکت`.  
Each locked item shows progress and a concrete rule. Separate verified-presence achievements visually from contribution/memory achievements.

#### S22 — Achievement detail

Example: `دل‌بستهٔ اینجا` / `۷ از ۱۰ سفر مستقل`.  
Content: progress, eligible return-episode timeline, seasonal requirements, next reward, rule explanation, version and correction status where relevant.

### E. Missions, trips, and groups

#### S23 — Mission hub

Title: `مأموریت‌ها`.  
Sections: featured narrative, nearby, thematic, seasonal, group.  
Cards show stops, estimated effort, verification requirements, availability, and reward before enrollment.

#### S24 — Smart trip planner

Title: `برنامه سفر`.  
Inputs: start/end, available time, interests, maximum detour, transport mode.  
Output: ordered stops, routing-backed travel time, visit time, unknown hours warnings, map preview, `ساخت سفر`.

#### S25 — Group mission

Title: `سفر گروهی`.  
Content: explicit completion rule, consenting members, individual progress, invite, activity history, and privacy notice `موقعیت زنده نمایش داده نمی‌شود`.

#### S26 — Active trip detail

Content: date range, route, stops, planned time, navigation action, approved visit state, offline readiness, companions, notes.  
Primary completion action: `بستن سفر و ساخت یادگاری`. Editing the itinerary never changes verified evidence.

### F. Memories and sharing

#### S27 — Memory timeline

Title: `خاطرات من`.  
Filters: photo, voice, note, capsule.  
Cards show destination/date and private status. Sorting uses the user's chosen trip chronology while verified badges use evidence timestamps.

#### S28 — Voice memory

Title: `صدای این لحظه رو نگه دار`.  
Controls: record/pause/stop, waveform, 60-second default maximum, preview, title, delete, `ذخیره خاطره صوتی`.  
Handle calls, interruptions, permission denial, and failed sync without data loss.

#### S29 — Same-angle return camera

Show a user-selected previous photo at adjustable opacity over the live view.  
Controls: overlay toggle, opacity, help, shutter.  
Result offers side-by-side and slider comparison. This feature does not replace visit verification.

#### S30 — Memory capsule

Title: `کپسول خاطره`.  
Inputs: photo/voice/message, destination, unlock by date or next approved return, optional notification.  
Locked views never reveal content in notification or thumbnail previews.

#### S31 — Postcard and trip summary

Title: `کارت‌پستال سفر`.  
Editor: choose photo, selected stamps, date visibility, short caption. Exact coordinates are hidden.  
Actions: `اشتراک‌گذاری`, `ذخیره تصویر`. Use the Android share sheet; never auto-post.

### G. Rewards and contributions

#### S32 — Rewards wallet

Title: `پاداش‌های من`.  
Tabs: active, used, expired.  
Entitlement shows terms, expiry, business location, one-time reveal, and status. Development offers must say `پیشنهاد نمونه`.

#### S33 — Practical visitor update

Title: `یه سؤال کوتاه`.  
Ask one concise question with `بله`, `نه`, `مطمئن نیستم`; allow skip.  
Explain review/freshness. Do not overwrite official content directly from one answer.

#### S34 — Suggest a place

Title: `پیشنهاد مکان تازه`.  
Inputs: map pin, Persian name, category, province/county, optional photo/source.  
Run duplicate suggestions before submit. Clearly state that a stamp is available only after place and visit approval.

### H. Profile and settings

#### S35 — Profile

Title: `پروفایل من`.  
Content: name/avatar, traveler level, pinned place/achievement, verified-destination count, return episodes, memory count.  
Links: saved, offline downloads, notifications, privacy, help.

#### S36 — Settings and privacy

Title: `تنظیمات و حریم خصوصی`.  
Groups: notifications, sharing defaults, offline sync, permissions, accessibility, data export, media management, logout, account deletion.  
Account deletion uses a separate confirmation page, explains consequences, requests fresh authentication, and shows job progress.

## 5. Supporting states required for every feature

Each applicable screen must include these composable states:

- Loading with stable skeletons rather than layout jumps.
- Empty with a meaningful next action.
- Offline using cached content and a visible age indicator.
- Partial data when maps, routing, media, or opening hours are unavailable.
- Retryable error with preservation of user input.
- Permission denied and permanently denied with Settings route.
- Session expired with safe restoration after authentication.
- Archived/merged place while preserving the user's historic stamp.
- Reduced motion, dark theme, large font, and TalkBack semantics.

## 6. Critical interaction rules

1. Never request background location.
2. Never require a face in a visit photo.
3. Never grant a final stamp before server approval.
4. Never lose captured evidence because internet access is unavailable.
5. Never treat a raw photo count as independent return trips.
6. Never show exact private coordinates in exported images.
7. Never let group members verify one another's visits.
8. Never imply that a whole province is completed after one destination.
9. Never hide uncertainty in opening hours, routing, access, or verification.
10. Never make a commercial reward affect visit approval.

## 7. Component library

Build reusable components before polishing individual screens:

- `GashtinoTopBar`, `GashtinoBottomNav`, `PrimaryAction`, `SecondaryAction`.
- `DestinationHero`, `DestinationCard`, `CompactPlaceRow`, `PlaceStatusChip`.
- `StampTile`, `AchievementBadge`, `ProgressRing`, `PassportPage`.
- `EvidenceStatus`, `VisitTimeline`, `SyncQueueCard`, `ReviewReasonCard`.
- `MissionCard`, `RouteStop`, `GroupProgressRow`, `TripSummaryCard`.
- `MemoryCard`, `VoicePlayer`, `CapsuleCard`, `PostcardEditor`.
- `RewardCard`, `RedemptionState`, `ContributionPrompt`.
- `EmptyState`, `OfflineBanner`, `InlineError`, `PermissionPrimer`, `SourceFreshness`.

Every component exposes RTL-safe icon placement, loading, disabled, error, pressed, selected, focus, and TalkBack states.

## 8. Motion and feedback

- Stamp approval: 600–900ms press/ink animation plus light haptic.
- Achievement unlock: short scale/fade and optional confetti, shown once.
- Map/list switch: preserve viewport and animate shared state gently.
- Upload: determinate progress when known; do not display fake progress.
- Bottom sheets: standard platform motion; avoid stacked modal sheets.
- Reduced-motion mode replaces celebration and parallax with fades.

## 9. UX analytics events

Use privacy-minimizing product events:

- `home_recommendation_opened`
- `destination_saved`
- `visit_capture_started`
- `visit_draft_saved`
- `visit_submitted`
- `visit_decision_viewed`
- `visit_appeal_started`
- `stamp_opened`
- `achievement_progress_viewed`
- `mission_enrolled`
- `trip_created`
- `memory_created`
- `postcard_exported`
- `reward_redemption_started`

Do not include raw coordinates, phone numbers, notes, voice content, image URLs, or private captions in analytics.

## 10. Implementation order

1. Design tokens, RTL shell, navigation, reusable place cards.
2. Entry, home, discovery, destination detail.
3. Permission primer, capture, preview, sync, decision, appeal.
4. Passport, stamps, achievements, personal map.
5. Missions, planner, trips, and groups.
6. Memories, same-angle return, capsule, postcard.
7. Rewards, visitor updates, place suggestions.
8. Profile, downloads, settings, privacy, deletion.
9. Full accessibility, offline, localization, device, and state review.

Each phase must be connected to real repository/data behavior before the next visual layer is treated as complete.
