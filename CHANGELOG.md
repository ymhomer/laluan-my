# Changelog

## 0.9.0-alpha.1 — 2026-12-21

First public alpha preparation.

- Restore the following-maneuver preview in compact and landscape guidance; adapt its preview horizon to driving speed.
- Narrow landscape maneuver and arrival cards, with a compact right-side control layout.
- Add same-side entrance countdowns, a fixed roundabout exit number and an independent remaining-turn indicator. The latter transitions to an amber pulsing state inside explicitly mapped roundabouts. Suppress unreliable counts on weak GPS or incomplete intersection data.
- Restrict custom traffic-signal markers to route node IDs confirmed by OSRM, and add upcoming turn and roundabout markers along the remaining path.
- Retain split-screen trip recovery, Malaysian address search and share imports, Nearby fallbacks, stopovers, voice navigation and local saved places.
- Credit Alan Tan, ChatGPT and OpenAI Codex. Prepare the public source under Apache-2.0.

Validation: release build and vital lint passed, signature and alignment verified, synthetic junction countdown tests passed. Device layout, actual GPS tracking, road topology and live provider behavior require further field testing.
