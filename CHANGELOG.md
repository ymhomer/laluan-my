# Changelog

## 0.9.0-alpha.3 — 2026-12-21

- Move upcoming-turn previews out of the primary maneuver card. Each preview is an independent content-sized dark-teal pill, ordered by route progress, with distance and a maneuver icon. The pills wrap on narrow screens and retain the existing one-kilometre/four-turn limit.
- Remove the full-height opaque landscape guidance background. Keep floating instructions and ETA controls with the map visible in between, reserving the measured ETA height.
- Make the landscape route-preview header, scrollable route details and fixed Start navigation footer share one bounded panel. Keep Start and Pause accessible even when alternative routes are present. The portrait route preview also uses a fixed action footer.

Validation: release build, vital lint, signature and alignment. Existing routing, junction and arrival checks retained. Actual screen rendering and road navigation require device verification.

## 0.9.0-alpha.2 — 2026-12-21

- Reuse the main Android task for launcher, shared locations and active-navigation notification actions. Preserve the active trip when receiving a shared place.
- Create a dedicated landscape panel containing guidance and ETA, with independent speed and map controls and an adjusted driving viewport. Retain portrait and compact window layouts.
- Position the dynamic junction countdown next to the maneuver text, independently of the fixed roundabout exit badge.
- Show up to four upcoming meaningful turns within 1 km, with distance since the previous maneuver; omit duplicate roundabout exit steps.
- Show available mapped lane indications, road references, highway exit labels, sign destinations and an inferred destination side when the approach geometry is clear. Hide unsupported information.
- Replace the arrival dialog with a Material 3 trip summary card containing destination, elapsed time, tracked distance and arrival time. Enable optional per-place automatic trip completion for Home, Work and favorites after multiple precise, slow fixes near the final destination. Automatically completed summaries close after eight seconds.

Validation: release build and vital lint, signature and alignment, and synthetic preview-distance, arrival-dwell and destination-side checks. Android device task behavior, UI layouts, lane coverage and on-road guidance require further field testing.

## 0.9.0-alpha.1 — 2026-12-21

First public alpha preparation.

- Restore the following-maneuver preview in compact and landscape guidance; adapt its preview horizon to driving speed.
- Narrow landscape maneuver and arrival cards, with a compact right-side control layout.
- Add same-side entrance countdowns, a fixed roundabout exit number and an independent remaining-turn indicator. The latter transitions to an amber pulsing state inside explicitly mapped roundabouts. Suppress unreliable counts on weak GPS or incomplete intersection data.
- Restrict custom traffic-signal markers to route node IDs confirmed by OSRM, and add upcoming turn and roundabout markers along the remaining path.
- Retain split-screen trip recovery, Malaysian address search and share imports, Nearby fallbacks, stopovers, voice navigation and local saved places.
- Credit Alan Tan, ChatGPT and OpenAI Codex. Prepare the public source under Apache-2.0.

Validation: release build and vital lint passed, signature and alignment verified, synthetic junction countdown tests passed. Device layout, actual GPS tracking, road topology and live provider behavior require further field testing.
