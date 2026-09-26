# Gashtino — Image Asset Generation Brief

**For:** an image-generation AI
**Project:** Gashtino (گشتینو) — Persian travel-passport Android app (offline RTL, Material 3)
**Status in app:** every image below is already referenced by working code *or* has a named slot reserved. Drop-in files require **zero code changes**; new art (marked 🆕) will be wired by the dev after delivery.

---

## 1. Brand & style system (apply to every image)

| Token | Hex | Use |
|---|---|---|
| Primary Teal | `#087F83` | dominant accent |
| Teal Dark | `#07545E` | shadows/depth |
| Saffron | `#F39A22` | highlights, secondary |
| Pomegranate | `#C63B4A` | rare accent |
| Paper | `#FFF9EF` | background of illustrations |
| Ink | `#10273A` | linework, silhouettes |
| Muted | `#66727E` | secondary detail |

**Art direction:**
- Modern, warm, slightly graphic-illustrative style: flat shapes with soft gradients, clean edges, generous negative space. Inspired by Persian miniature geometry, tilework motifs and travel-stamp aesthetics — but contemporary and minimal, NOT classical miniatures with fine detail.
- Light mode is the reference (paper backgrounds); art must also read on a dark surface `#0E1B22` (avoid pure-white outer edges; badges/illustrations need transparent backgrounds where noted).
- **No text, letters, numbers or logos inside any image.** All labels are rendered by the app in the Vazirmatn font. This includes stamps and badges — no fake words.
- **No human faces. No recognizable real monuments** (do not depict Persepolis, Naqsh-e Jahan, etc. as documentary photos) — these are sample/illustrative placeholders; generic-but-evocative Iranian landscapes: mud-brick villages, walled Persian gardens with cypress and water channels, salt desert, forest lake with wooden pier, adobe ruins on a hill, palm coast.
- Color discipline: build each image around the palette above; a small amount of desaturated greens/sky blues is allowed for nature scenes but keep the teal–saffron–ink identity dominant.

**Technical:**
- PNG. Photos/hero art: RGB, no alpha. Badges/illustrations/overlays: RGBA transparent background.
- Filenames are lowercase `[a-z0-9_]`, must match EXACTLY (they are Android resource ids).

---

## 2. Group A — Drop-in replacements (already wired, replace the sample art)

These 13 files exist in the app as clearly-labelled sample placeholders (every card shows a «دادهٔ نمونه» badge in UI). Replace them with better art; **keep exact filenames & dimensions**.

### A1. Destination hero photos — style: illustrative, warm, 3:2 landscape, `1536×1024`, RGB
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`

| File | Scene |
|---|---|
| `gas_destination_persian_garden.png` | classic chahar-bagh garden: symmetry, cypress trees, pool reflecting a tiled pavilion, dusk warmth |
| `gas_destination_heritage_ruins.png` | eroded adobe/citadel ruins on a hill, layered walls, big sky |
| `gas_destination_forest_lake.png` | still lake in Hyrcanian forest, mist, green reflections |
| `gas_destination_village_dusk.png` | stepped mud-brick mountain village, warm windows at blue hour |
| `gas_destination_coastal_pier.png` | simple wooden pier over turquoise southern sea, palm silhouettes |
| `gas_destination_desert_badlands.png` | salt flats / kaluts under strong sun, minimal, vast |

### A2. Onboarding illustrations — style: flat illustration on paper bg, square-ish, transparent OR paper bg `#FFF9EF`, `1254×1254`, RGBA
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`

| File | Scene |
|---|---|
| `gas_onboarding_discover.png` | compass/map-pin motif over a stylized schematic land shape — "discover Iran" (used 3×: onboarding p.1, trips empty-state, missions) |
| `gas_onboarding_passport.png` | open travel passport with stamp marks and one saffron star — "collect stamps" |
| `gas_onboarding_memory.png` | photo + microphone + sealed capsule grouped warmly — "keep memories" |

### A3. Achievement/verified-presence badges — flat round emblem, `1254×1254`, RGBA transparent
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`

| File | Motif |
|---|---|
| `gas_badge_heritage.png` | tiled arch / muqarnas dome fragment in teal & saffron ring |
| `gas_badge_nature.png` | cypress + mountain + sun in a ring |
| `gas_badge_return.png` | circular arrow orbiting a small pin (return journeys) |
| `gas_badge_memory.png` | camera aperture merging into a sound wave, inside a ring |

*(Note: badges currently also serve as the only per-rule distinction; keep 4 files, 4 clearly different emblems.)*

---

## 3. Group B — New assets to create 🆕 (dev will wire them in)

### B1. Destination-card tier frames (S20 collectible cards) — overlay rings, square `1254×1254`, RGBA transparent, the center ~70% must be fully transparent (it sits over card content), ornate-but-minimal border ornament with small geometric corner motifs.
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`

| File | Look |
|---|---|
| `frame_tier_base.png` | thin teal single-line border, plain |
| `frame_tier_bronze.png` | double line + small corner tiles, copper-saffron tone |
| `frame_tier_silver.png` | notched pattern border, cool muted silver-teal |
| `frame_tier_gold.png` | richer girih corner knots, saffron/gold dominant |
| `frame_tier_special.png` | full pomegranate + teal ornamental border, most detailed |

### B2. Empty-state illustrations — flat, single-subject, centered, transparent bg, `1254×1254`, RGBA
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`

| File | Scene (used where) |
|---|---|
| `gas_empty_queue.png` | a paper airplane/parcel resting on an outbox tray, calm (local evaluation queue empty) |
| `gas_empty_rewards.png` | a closed gift box with a ribbon, saffron (rewards empty) |
| `gas_empty_search.png` | magnifier over a dotted blank map, teal (search no-results) |

### B3. Reward-campaign art — illustrative voucher header, 3:2 landscape `1536×1024`, RGB (top corners will be overlapped by UI pills, keep corners simple)
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`

| File | Scene |
|---|---|
| `gas_reward_sample_campaign.png` | cozy teahouse still-life: samovar, two glasses of tea, saffron light (sample partner offer) |

### B4. Launcher themed icon (Android 12+ monochrome layer) — pure white `#FFFFFF` silhouette on transparent, simple thick strokes, `430×430` or vector, centered, fits adaptive-icon safe zone (inner 66×66dp of 108dp)
Place in: `gashtino/android/app/src/main/res/drawable/` as **`ic_launcher_monochrome.xml`** (vector) — or deliver a PNG named `ic_launcher_monochrome.png` in `drawable-nodpi/` and the dev will convert.
Motif: the existing app mark — compass star + passport corner (see `drawable/gashtino_mark.xml`), simplified to a single-color glyph.

### B5. Share/postcard default artwork — decorative back for postcard when user has no photo yet, `1536×1024`, RGB, must leave a clear middle band (title/caption are drawn over it by the app)
Place in: `gashtino/android/app/src/main/res/drawable-nodpi/`
| File | Scene |
|---|---|
| `gas_postcard_default.png` | layered abstract Iranian landscape bands (mountain, garden wall, stars), muted, top & bottom third busy, center calm |

## 5. Concept-support header art (added 2026-09-20)

These wide decorative headers close the largest visual gaps between the implemented screens and the concept direction. They are background atmosphere only; all localized copy remains rendered by the app.

| File | Used on | Look |
|---|---|---|
| `gas_passport_header` | Passport overview | Persian garden, mountains, paper routes and stamp cues with quiet center |
| `gas_memory_header` | Memory timeline | Misty valley, lake, pomegranate branch and blank postcard details |
| `gas_profile_header` | Profile | Warm garden terrace, mountain ridge and travel-route motifs |

Masters are kept as RGB PNGs under `docs/generated_assets/2026-09-20/png_masters/`; the Android package uses WebP copies in `drawable-nodpi/`.

The same batch also adds three distinct sample destination shots so the first Home/Discover viewport does not repeat the generic garden photo across provinces:

| File | Sample place cue | Look |
|---|---|---|
| `gas_destination_garden_rain` | Gilan / north | Rain-washed garden, mist and turquoise pool |
| `gas_destination_garden_mountain` | Mazandaran / mountain spring | Blossom garden, cypress and mountain water |
| `gas_destination_garden_desert` | Kerman / desert edge | Pomegranate garden, adobe iwan and desert ridge |

---

## 4. Delivery checklist

- [ ] Exact filenames & extensions as listed (they are Android resource ids — one wrong character = build error).
- [ ] Destination/badges/illustrations at the sizes above (app downscales, never upscales; ±20% is acceptable, aspect ratio is not for squares).
- [ ] Transparency: A2–A3, B1–B3, B5-alpha parts = RGBA; A1 = RGB; B4 = white-only.
- [ ] No embedded text of any kind.
- [ ] License note per file in a `sources.csv` next to the batch (generator name + date) — the project requires documented provenance for embedded media (rule: sample images are labeled «تصویر نمونه» until licensed real media replaces them).
- [ ] Zip the whole set; dev places files and runs `./gradlew :app:assembleDebug` to verify drop-ins, and wires 🆕 items into UI the same day.

**Priority if budget-limited:** A3 badges → A2 onboarding → A1 gardens/ruins/forest (garden art is on most screens) → B2 empty-states → B4 monochrome icon → B1 frames → rest.
