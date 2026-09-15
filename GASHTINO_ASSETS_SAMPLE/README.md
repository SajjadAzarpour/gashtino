# Gashtino visual asset pack

This folder is an editable visual library derived from `GASHTINO_UI_UX_CONCEPTS.md` and the 36 supplied screen concepts. It does not modify the existing concept screenshots.

## Contents

- `brand/` — editable mountain mark and Persian lockup. The lockup keeps the wordmark as editable SVG text; load the production Persian font in the app.
- `icons/` — `gashtino-icon-sprite.svg`, a currentColor-compatible sprite with 131 symbols for navigation, form controls, statuses, travel categories, media actions, stamps, and rewards. See `icons/icon-catalog.md` for the role map.
- `ornaments/` — postal waves, topographic lines, stamp frames, a postcard template, a locked stamp state, a mountain footer silhouette, and a pomegranate branch.
- `photos/` — six landscape placeholders for destination hero/card crops.
- `illustrations/` — three transparent onboarding illustrations plus large transparent feature art for review/appeal, memory capsule, mission route, saved-empty, passport cover, and rewards.
- `badges/` — transparent stamp/achievement motifs for nature, heritage, return, memory, first step, four seasons, local guide, and responsible travel.
- `tokens.json` — the color, shape, direction, and imagery baseline from the concept specification.
- `asset-index.json` — machine-readable inventory of the pack.

## Important handoff notes

- The six landscape images are intentionally labeled as concept placeholders. Do not present them as documentary photos of real Iranian destinations or as evidence for visit verification.
- The generated feature art and badges are UI illustration assets, not documentary photographs. Keep real destination media and visit evidence separate and source-attributed.
- No Persian UI copy is baked into the raster art. Keep titles, labels, state names, and accessibility text in the app's localized layer.
- Use a real map provider and real licensed/source-attributed media for destination detail and map screens.
- Preserve the supplied `GASHTINO_UI_CONCEPTS/` screenshots as references; these assets are new files in a separate folder.
- Buttons themselves should remain native platform/UI components. Use the sprite symbols inside accessible controls with at least a 48dp touch target; do not flatten button chrome into raster images.

## Suggested first wiring

1. Add `brand/gashtino-mark.svg` to the splash/header shell.
2. Use the photos in a `DestinationCard` with one consistent 3:2 crop.
3. Use the three onboarding illustrations across the three onboarding pages.
4. Use the feature art in the corresponding hero/empty-state cards and the badges in `StampTile`, `AchievementBadge`, passport pages, and postcard export.
5. Use the icon role map to wire the sprite into buttons, toggles, status chips, bottom navigation, and form controls; inherit semantic labels from the surrounding control.
