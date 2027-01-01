# Laluan MY device acceptance plan

Build 39 is an alpha. This document lists checks to run on Android. All rows begin unverified. Use a parked car, a passenger, an emulator or a controlled GPS replay for interactions. Record Android version, device, app version, locale, display size and provider status with each result. Avoid real home or work locations in shared test evidence.

## Build 39 checks

- Upgrade from 38 with the same signer, verify settings and parking retention, fallback to full APK and no self-update.
- Test the menu on phones and landscape with large text, both themes, all five languages and three-key navigation. Open each tile and return. Verify the saved car pin and roadside assistance. Try the menu during navigation and after arrival.
- Check the weekly summary against MOF. Test manual refresh, offline startup, rollover at midnight MYT, missing rates, optional weekly reminders, fuel selection and both diesel regions.
- Verify money and litre inputs, unsaved versus saved consumption, partial toll estimates, preview distance, explicit station selection and reminder drill-downs. Test a trip without a subsidy.
- Verify that fuel downloads follow the feed settings and the BUDI portal opens without passing identity or coordinates.

## Build 38 checks

- Verify 320 dp portrait and landscape, large fonts and all five languages. Test the forecast at 05:59, 06:00 and across midnight MYT. Compare the daily range and fetched time with Sources.
- Test a failed manual refresh, cached restart, stale GPS and a route change. Confirm retired alerts disappear, other warning types remain and no water reading becomes a road closure.
- Replay a parallel ramp, a repeated leg boundary and an unmapped camera. Compare alerts with posted limits and actual vehicle-class toll rules using a passenger.
- Upgrade 37 with P001 to 38. Verify the teal card and narrower thresholds persist as defaults, a patch failure is distinct from an APK failure and the first check is independent of Build 37.

## Retained Build 37 checks

- Install over 36. Check that a second manual check shows no APK offer. Verify P001, its history, the teal card and rollback. Check Wi-Fi only and automatic checks off separately. Confirm no activation during a trip, countdown, preview or background session.
- Inspect the Settings dot at normal and large text sizes. Check the web overlay, back, share, external action, network failure, blocked links and return to the map.
- Verify MET timestamps immediately after refresh and after expiry. Expand rates, settings and sources. Test absent districts and stale data.
- Test a short first turn, interrupted speech and a commute countdown. Skip the briefing. Replay a parallel road, wrong direction, plaza passage, reroute, speed camera and a paid segment without a booth.
- Review a trip report. Cancel without sharing. Verify only selected evidence appears and clearing history removes the local copy.

## Build 36 regression checks

- Upgrade from 35 and confirm saved places and preferences. Check cold launch, background return, no GPS and no network. Keep the attribution visible and the map responsive in both orientations.
- Check fresh, cached, expired and failed sources. Compare the forecast period and local time at midnight. Check station age, district ambiguity, flood expiry and a missing rate. Confirm no false road closure and no overlapping speech.
- Search for a slash street, wrong state, missing house, postcode conflict and repeated street names. Verify explicit deep search, estimate confirmation, pin persistence and deletion. Zoom across 17 and disable numbers.
- Simulate simultaneous GPS loss, toll, weather and high water. Check overflow, quick tools, Android system bars, large fonts and parking after arrival. Verify each switch and device language.

## Build 35 road and arrival checks

| Scenario | Expected result |
| --- | --- |
| Upgrade from 34, then recheck | Matching signer, saved places retained and no self-update. |
| Day, night, narrow landscape, large text, Tamil and Chinese | Distance above turn, smaller road label, 181 shield separate from exit and lanes. No clipped controls. |
| Flyover above a forecourt, parallel road, median and missed entrance | No false countdown to a station centre. A verified branch has a left or right chevron and disappears after passing. |
| Temporary heading drift, complex junction and forward reroute | Brief noise does not force a U-turn. A comparable forward option is preferred. |
| Paid, avoided, unavailable and mixed route | Compare options, purple known stretches only, unverified state preserved, amount limited to a supported plaza. Check recalculation and passing the plaza. |
| Opposite camera direction, unknown limit, limit change, signal-only fallback | Hide uncertain warnings. Test suppression near turns and speed alert cooldown. |
| R&R and district warnings | Confirm route access, off switch, expiry in Malaysia time, unavailable service and foreground recovery. |
| Arrive near multiple lots, tap cluster then entrance | Zoom and navigate to chosen pin. Retain original arrival, reject stale results, prevent duplicate summaries. |
| Confirm while moving, GPS loss, two parked visits, rotation | Require stopped fresh fix, remember a verified entrance only with learning enabled, test clearing and trip recovery. |
| Offline or slow providers | Guidance stays interactive, no invented availability or toll-free claims. Test external directory links on a connected device. |

## Build 34 commute and update checks

| Scenario | Expected result |
| --- | --- |
| Upgrade from signed Build 33 and visit Settings | Home, Work, trips and preferences survive. About shows 0.9.2-alpha.2 and Build 34. Only About opens App updates. Back returns to About. |
| Check repeatedly with a current catalogue, then simulate timeout, rate limiting and interrupted cleanup | The current build shows Up to date. Unverified responses preserve the last successful timestamp. Cleanup cannot replace a successful result. |
| Start at 17:06 on a workday 200 m from Work with ±100 m accuracy and Home several kilometres away | The preview counts down for five seconds. The screen stays awake without turn instructions. Improve to ±30 m after 25 seconds. Recalculate from the better position without a second countdown. |
| Keep the idle map open at 15:59 through 16:00. Repeat in the morning, with the app paused, on a weekend and with Skip today | Check the correct destination. No automatic trip on a disabled day or while the app is hidden. |
| Replay precision changes at 40, 50, 150, 500 and 1,000 m, then repeat on both sides of each boundary | Compare with the README. Require precise GPS for spoken turns. A stale fix cannot complete the countdown. |
| Approach the 1.5 km departure boundary. Repeat near the destination | Check manual confirmation at uncertain boundaries. Suppress the offer within 300 m of the destination. |
| Cancel, retry in Settings, defer ten minutes, pause mid-countdown, find the car and select a different destination | No unintended start. Other trips, unavailable routes and weak GPS do not consume the time slot. |
| Walk to the car, move away and stop again | No repeated rerouting at the parked position. Normal route matching resumes as movement becomes clear. |
| Save three matching completed trips. Toggle usual routes and edit the schedule | A local median appears for eligible trips. The suggestion does not edit either departure time. |
| Use a small landscape display and large text in each language | Verify status, countdown, later, cancel and parking actions stay readable and reachable. |

## Build 33 smart driving (regression reference)

| Check | Expected outcome |
| --- | --- |
| Upgrade from Build 32 with an unfinished trip and saved places | Keep the trip and places. Commute, reminders, turn learning and parking start disabled. |
| Enable commute with both places, then cold-start at 08:00 on a weekday while stationary | A fresh precise fix away from Work allows the route preview. Cancel within five seconds. Reopen the app and check the same slot stays quiet. |
| Change times and workdays, skip a day, open at 17:00, test near-only and distant origins | Check direction and daily suppression. Try an overnight schedule. Overlapping time windows must be rejected. |
| Open a shared location, touch the map while GPS is pending, lose focus while routing or switch apps during countdown | No surprise auto-start or replacement of the shared location. Check manual navigation remains available. |
| Allow or decline system notifications. Change the phone clock, reboot and test a reminder during guidance | Notifications remain optional, never start GPS or navigation, and stay quiet during an active trip. |
| Follow consecutive turns, a roundabout and a signed exit in portrait, landscape and split screen | Check direction and distance, road labels, lane visibility and marker placement. Only real exit numbers appear. Check the primary marker and vehicle remain in frame. |
| Stop for five seconds within 10–80 m of a turn, then accelerate. Repeat on the same approach with poor GPS, muted speech and a call | At most one restart reminder per turn, only with reliable samples. Check the standard audio rules. |
| Turn learning on, leave the same approach on two trips, return, then clear history | Check the warning, opposite-direction isolation and removal. Manual itinerary changes alone never train a warning. |
| Wait at a stop before arrival, pass the destination, stop a minute, move again and finish while parked | No intermediate stop pin. Keep navigation live after arrival. Check the provisional pin, departure clearing and the final parked position. |
| Reopen during commute, choose Find my car, adjust the pin, save a level, relaunch and remove it | The countdown stops. Verify persistence, manual continuation and deletion. Try weak GPS in a covered parking area. |

## Build 32 foreground recovery

Test on a three-button phone and a gesture-navigation phone. Cover Android 15 or later and an older supported release. If a check fails, record the screen, navigation mode and whether the map, app buttons and Android Back each respond. Distinguish a blank map from a frozen app.

| Scenario | Expected result |
| --- | --- |
| Install signed Build 32 over signed Build 31 | About and Settings show Alpha 4 and Build 32. Places, preferences and history survive. |
| Switch between Home, Recents and the app 20 times, then lock and unlock | The search bar, route actions and end button remain visible and tappable above the system bar. The map pans and zooms. |
| Rotate while away, return in both landscape directions, then rotate back | No overlap with side navigation buttons, display cutouts or the bottom bar. No accumulated blank margin. |
| Enter search with the keyboard open, leave, return, then dismiss the keyboard | Search and the last result remain reachable without a second bottom gap. |
| Open and dismiss a system permission prompt, notification shade or split-screen pane | The map and overlay controls respond even after losing focus without a full stop. |
| Return to active guidance with and without background guidance enabled | Check destination, remaining stops, follow mode, tool visibility and refreshed location. Expect one voice prompt per event and one trip record. |
| Restore an unfinished trip after Android reclaims the process | The trip resumes only in the foreground. Close the restore dialog using Back or Back to map. Verify the saved trip is still offered. |
| In a test build, delay a trip read beyond eight seconds, retry and allow the old result to finish | The retry remains active. The earlier result cannot replace the route or reopen guidance after cancellation. |
| Start with an unreachable map style, then reconnect | A retry becomes available on failure or after 15 foreground seconds. Retry loads the map and retains route controls. |

## Build 31 upgrade and navigation (regression reference)

| Scenario | Expected result |
| --- | --- |
| Install over signed Build 30 | Preserve preferences, history and places. Verify Alpha 3 and Build 31 in About and Settings. |
| Check an Alpha-only feed, then a feed with newer Beta and stable releases | Accept the next Alpha, prefer stable when available and exclude lower channels after promotion. Verify a newer version code is mandatory. |
| Trigger repeated checks, defer, skip and check manually | Check on the home map. Confirm six-hour successful check interval, 24-hour defer, skipped badge and manual access. |
| Interrupt Wi-Fi, restart the app and resume a partial download | Respect a user pause. Verify a full restart for HTTP 200 and correct range for HTTP 206. Confirm a wrong digest or different signing key blocks installation. |
| Start guidance during download or before installation | Download pauses. The installer stays closed. End guidance, resume, check Android permission denial and successful confirmation separately. |
| View the home map, preview, pin, search and guidance in both orientations | Check spacing at large text sizes. Select the attribution row or guidance info control. Open licences and history offline. Back returns to the prior page. |
| Begin with A → B and select C | Add stop gives C → A → B. Add after destination gives A → B → C. Change destination gives A → C. Review, apply, undo within eight seconds and verify A → B. |
| Arrive at a stop or end navigation during the Undo window | Old actions cannot restore an obsolete trip. Check that a failed recalculation preserves the active route. |

## Build 31 priority checks

| Scenario | Expected result |
| --- | --- |
| Upgrade the signed Build 29 with legacy Mute guidance and voice enabled | Silent appears. Unmute restores Full guidance and the media policy can be changed during guidance. |
| Open + with no stops, one stop, two stops and five stops | The editor appears with one or more stops. Move the destination earlier. The final place takes its role. A sixth intermediate stop is blocked. |
| Edit multiple stops, use the handle and the arrow buttons, remove and replace | Preview once. Check per-leg estimates against the displayed stop order. No change before Apply. |
| Cancel from a review or close while the request is in flight | No late response replaces the route. Back returns one step, close dismisses the panel, the red × ends the trip. |
| Leave a review for over two minutes or move 250 m before Apply | Reject the old review. Calculate a new one with a recent fix. |
| Disconnect during route preview, then reconnect | The original itinerary remains. Retry the proposal. Undo a stop edit before the eight-second timeout. |
| Switch apps while a review is pending, interrupt audio with a call, then reopen | Keep the committed route and discard pending requests. Check media recovery and instruction timing with speakers and Bluetooth. |
| Reclaim the process after a checkpoint with two stops and an arrival marker | Resume the last committed plan, preserve gaps and recalculate with fresh GPS and network. Do not apply an unsaved draft. |
| Choose each facility, filter and result, then rotate and go back | Inspect the pin, access label, list position, follow mode and action choices. Check the scope after arrival. |
| Open the audio panel in landscape and Trip actions in portrait, including Tamil and 150% text | Check clipping, camera visibility, touch targets and keyboard behavior. |
| Play media while testing audio | Try lower volume, pause and mix. Verify silent, alerts, effect toggles and voice priority separately. |

## First session

| Scenario | Expected result |
| --- | --- |
| Update the installed Build 28 test APK without uninstalling | The installation succeeds. Saved places, preferences and history remain. Older history entries without an original target omit Route again. |
| Start with location denied, approximate only, then precise | The map and search remain usable. Guidance waits for precise permission. Denying permission during recovery returns to the map with a resumable trip. |
| Select the phone language and switch among all five UI languages | Core controls change immediately. Road names and saved places remain unmodified. Try a second supported locale behind an unsupported primary one. |
| Open Settings and try an installed offline voice, then a missing language | The sample uses the selected voice. The missing voice shows an availability message. Mixed audio, lowered volume, pause and mute respect the chosen mode. |

## Route and guidance

| Scenario | Expected result |
| --- | --- |
| Search a business, postcode, full street address, coordinates, Plus Code and supported map share | Verify the result pin visually. Nearby ranking is distinct from a confirmed driving time. A malformed URL is never searched as general text. |
| Pick an address with alternative routes | Every option fits the overview. The active line is blue by day and cyan by night. Purple branches are selectable. A branch or chip change pauses auto-start and updates the time, distance and turns. |
| Try a single route, avoidance preferences and a shared starting point | A single route has no stale purple line. A shared start does not silently replace the real GPS start. A failed request shows a retry path. |
| Drive through a roundabout, ramp and parallel service road | The exit number is separate from the glyph. Lane hints disappear when position becomes uncertain. A single bad fix does not switch roads. Compare spoken and visible turns. |
| Lose GPS for 20 seconds and restore it, then simulate a network outage during rerouting | The route becomes uncertain and stale lane hints disappear. Rejoining the original geometry can resume matching. A network recovery can request a fresh route. |
| Rotate and resize during guidance and at a stop | The next instruction, current speed, red × and time remain reachable. No duplicate arrival or skipped stop. Check 320 dp width, 568 × 320 dp landscape, large text and a cutout. |
| Tap Nearby, choose a map pin and close the panel | Matching row and marker are highlighted. Selecting a row focuses its location. Follow returns if it was active before inspection. |
| Add, reorder, skip or remove a stop, then change the destination | Exercise one through five stops. A sixth and a duplicate are rejected. With the network disabled, a failed change leaves the previous itinerary intact. |
| Receive a phone call, switch apps and lock the screen | Check notification visibility, call audio and the return to guidance. If the foreground service cannot run, confirm the paused and resume path. |
| Navigate for at least one hour, including a theme transition | Compare battery, memory and frame pacing with Build 28 on the same phone. Confirm the full overview, route and markers survive style reload. |

## Arrival and data

1. Pass the destination slowly without touching the screen. Verify the flag and continued guidance. Open the live summary and close it. The original destination and guidance remain active.
2. Route to parking or a second destination. Confirm a new ETA, the original arrival time and an accurate finish position. Use the red × to finish. Confirm exactly one history entry.
3. End a different trip early after driving some distance. Compare its status, recorded distance and end time. Verify a stationary cancellation creates no empty trip.
4. After a checkpoint, put the app in the background and simulate process reclamation. Resume from the planner if needed. Confirm trace segments, stops, elapsed time and the original arrival survive. Confirm a fresh fix and road request before following. Check a second restart after discarding the saved trip.
5. Filter history by destination, open a record, collapse the sheet to inspect the whole path, then export GPX. Cancel once and save once. Open the file in a GPX viewer and confirm the GPS gap is split. Delete the local trip and verify the separately exported copy remains.
6. Repeat with a clock-format change and an overnight trip. Confirm start and end dates are clear. Check settings, history, route selection and the arrival controls with TalkBack.

## Beta decision

Keep alpha status while device results are missing. Prioritize incorrect guidance, lost or duplicated trips, permission or lifecycle crashes, unreadable controls and voice interruptions. Document provider failures separately from app failures. Repeat relevant checks after each fix.
