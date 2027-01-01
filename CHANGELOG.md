# Changelog

## 0.9.4-alpha.1 · Build 39 — 2027-01-01

### Drive Hub

- Open the map menu for a weather summary, fuel prices, toll reference, road information, cameras, rest areas and your last saved parking location. During guidance the menu prioritises fuel, parking, assistance and route alerts. Weather, water and toll reminders open their own details.
- Check weekly Ministry of Finance retail and subsidy prices, regional diesel, recent history and weekly changes. Retail is the default. Selecting a scheme does not confirm eligibility, remaining allowance, station acceptance or stock.
- Estimate litres, spending and potential savings. Set consumption in L/100 km and review fuel cost from a route preview. Only explicitly entered tolls are added. Optional in-app price reminders appear on the idle map.
- The app checks effective dates in Malaysia and excludes weekly change rows from prices. Estimates are unavailable when the current price is missing. Official data may change.

## 0.9.3-alpha.3 · Build 38 — 2026-12-31

### Forecasts and alerts

- Separate district forecast periods, daily temperature range and retrieval age. Keep rain coverage and display each period in a full-width row. Before 06:00 MYT, show the daily forecast without selecting tonight.
- Match numbered MET warnings to their own expiration, keep marine bulletins in the national directory and check district ambiguity across all nearby stations. Display concurrent warning types and honor withdrawals when their timestamps tie an active flood bulletin.
- Keep station coordinates for district lookup for up to a day on cold starts. Exclude test stations and missing measurements. Estimate midpoint arrival from route step times.

### Route evidence and updates

- Treat route toll flags as possible charges. Check vehicle exemptions, direction, repeated nodes and road proximity. Require a mapped device for a camera distance. Avoid announcing a speed change across a gap.
- Filter same-name street fallbacks against requested localities. Keep the Build 37 P001 defaults in the APK and distinguish patch verification failures from APK catalogue results.

## 0.9.3-alpha.2 · Build 37 — 2026-12-30

### Live information and guidance

- See the local forecast by period. Expand sources, timestamps, LATAR rates or preferences when needed. Refreshes use the current clock to avoid false expiry immediately after a response. District matches and water alerts remain approximate.
- Trip briefing shows available conditions for up to five seconds without delaying navigation. Skip it, or adjust it in Navigation alerts. Smart commute shares its countdown. Optional spoken briefings yield to guidance.
- The ETA toll indicator now requires a nearby mapped plaza or gantry on the route. Paid road markings remain in preview. Camera distances use a matched device or the directed enforcement endpoint. Map coverage varies. Check posted signs.
- Review incorrect information from a saved trip. Only the previewed category, build and relevant map identifiers are offered to the share sheet. Map identifiers can reveal individual locations.

### Updates and links

- Open **Settings → About → App updates** for APKs, cumulative signed data patches and advanced service settings. The Settings badge is inset. Supported web links open inside the app with back, share, retry and external browser actions.
- Install Build 37 as a complete APK. It can then apply **P001** from this release. The patch narrows road matching to 10 m, uses lead distances of 750 m for toll plazas and 500 m for mapped cameras, and uses a teal forecast card. Guidance can run without the patch.
- Future supported upgrades can reconstruct a verified APK from a smaller signed difference file. Android installation still requires user action. Patches cannot execute code.

## 0.9.3-alpha.1 · Build 36 — 2026-12-30

### Addresses and local conditions

- Try **Deep search** after a house-number search. Check the mapped entrance or house, confirm an estimated pin, or move it yourself. At zoom 17 and above, mapped numbers can appear on the map. In **Smart search**, opt in to saving individual confirmed pins on this phone.
- Tap the map strip to inspect **Live information**. Check MET Malaysia forecasts and warnings, nearby JPS station alerts, district flood bulletins and the limited LATAR Class 1 rate table. Times use Malaysia time. A high water level alone cannot establish whether a road is flooded.
- Square navigation controls share space with up to three prioritised alerts and a count for more. Tap for details. Map-based restrictions and construction indicators depend on route geometry and road data. Directions and spoken manoeuvres keep priority.
- Use **Navigation alerts** to choose reminders. Use **Live information** to control foreground refresh and the map strip. Cached, unavailable and built-in data are labelled.

## 0.9.2-alpha.3 · Build 35 — 2026-12-29

### Driving in Malaysia

- Read distance, turn and road name in that order. The yellow hexagon identifies a route like **181** or **E5**. An exit number has its own label. The custom shield belongs to the guidance card. The base map uses the map provider's own symbols.
- A fuel chevron points toward a mapped access branch. Distance counts down to the branch. The app suppresses uncertain, reverse and disconnected approaches. Sparse mapping may hide some stations and R&R stops.
- **Prefer toll-free routes** compares available alternatives. A substantially longer detour or a failed exclusion can still give you a tolled route. Purple highlights known paid sections. **Tolls unverified** means the provider supplied insufficient evidence. A posted Class 1 amount at a supported LATAR plaza only covers that plaza. Verify current rates with the operator.
- Mapped speed limits require a matching road segment. A sustained excess can trigger a reminder. Camera reminders require a directed enforcement relation matching your route. Coverage is partial. Use posted signs and drive within the legal limit regardless of alerts. Urgent guidance takes precedence.
- At arrival, tap a blue **P** to route to a mapped parking place. Tap grouped pins to zoom. The list favours mapped entrances and considers estimated driving time, fees when known and straight-line distance to the destination. Confirm **Parked here** when stopped with precise GPS. The original arrival stays on the trip. End guidance with **×**.
- Optional parking entrance learning uses repeated confirmations for saved destinations. Clear learned entrances separately from your last parking pin. Mapped parking does not guarantee public access or a free bay.
- The traffic directory includes official road, camera, parking and flood resources. Optional MET Malaysia alerts use district names and current warning validity. Weather coverage depends on the district match and network. Operator availability, flood maps and road closures open externally.

Sources include [JKR traffic signs, §1C.11](https://glob.com.my/user_profile/files/MANUAL_ON_TRAFFIC_CONTROL_DEVICES___STANDARD_TRAFFIC_SIGNS_APPLICATION_2019.pdf#page=25), [Federal Gazette P.U. (A) 283/2026](https://lom.agc.gov.my/ilims/upload/portal/akta/outputp/3646073/PUA%20283_2026.pdf#page=12), [MET Malaysia through data.gov.my](https://developer.data.gov.my/realtime-api/weather), OpenStreetMap and OSRM.

### Navigation reliability

- Favour comparable forward options when rerouting. Require sustained heading disagreement before treating direction as inconsistent. Group adjacent toll spans and fall back to signal-only lookups if the combined road request fails.

## 0.9.2-alpha.2 · Build 34 — 2026-12-29

### Smart commute
- Open the map at home or work, or leave it open as the commute window begins. The optional departure radius is now 1.5 km.
- See the route with approximate location. At ±100 m, a five-second countdown opens the waiting screen. Precise GPS is still required for turn instructions and rerouting.
- Check commute status in Settings, defer an offer or skip a day. An unrelated trip or a failed route request no longer consumes the commute.
- Review typical departure times from local trip history. Your schedule changes only when you edit it.

### App updates
- Open Settings → About → App updates. The About row keeps the installed version and shows available updates.
- Retry temporary connection failures and distinguish rate limits from a successful check. Download cleanup no longer changes a successful result.

## 0.9.2-alpha.1 · Build 33 — 2026-12-29

### Turn guidance
- Read the direction beside the arrow and distance, with road and lane information below. Ordinary turns no longer show a guessed entrance number. Roundabout and signed exit numbers remain.
- Follow the highlighted turn as the map adjusts to speed, nearby entrances and consecutive turns. Pan to pause following. GPS alerts take priority.
- Voice prompts adapt to speed and can repeat once when moving again near a turn. Enable local learning to flag junctions where you repeatedly left the route.

### Commutes and parking
- Enable Smart commute after saving Home and Work. Open the idle map within an hour of either time for a cancellable five-second route preview. The defaults are Monday to Friday at 08:00 and 17:00.
- Optional system reminders use the phone clock. Android may delay them. They do not start navigation or collect background location.
- Enable Last parking to remember a stationary position after arrival. Find the purple P, adjust its location or add a level, zone or bay. Finding your car pauses automatic departure.

## 0.9.1-alpha.4 · Build 32 — 2026-12-28

### Returning to the app

- Keep controls clear of the system navigation area, including three-button navigation and side bars in landscape. Refresh the layout on window focus and configuration changes.
- Pause and resume the map renderer with the activity. Refresh the camera and pending overlays on return. Show hidden navigation controls again when returning to guidance.
- Offer a retry if the map style takes too long to load.

### Trip recovery

- Return to the map during trip restoration, or retry after an eight-second timeout. Keep the saved trip available.
- Ignore stale read results after cancellation or retry. Resume guidance only when the activity is ready.

## 0.9.1-alpha.3 · Build 31 — 2026-12-28

### App updates

- Check GitHub Releases from Settings or About. Follow Alpha updates until a higher channel becomes available. A Beta or stable installation will not be offered an Alpha.
- Pause and resume an APK download, use optional automatic downloads on Wi-Fi, or defer a reminder by one day. Skipped versions remain accessible on a manual check.
- Verify the release digest, application ID, version, signing certificate and device compatibility before opening the Android installer. Updates wait while guidance is active.

### Navigation

- Add a place as the next stop, append it after the original destination, or change the destination. Review the itinerary before applying.
- Move the destination in Manage stops. The last place becomes the new destination. Undo an eligible route edit for eight seconds.

### Maps and interface

- Keep attribution separate from the map controls and collapse it to a map information control during guidance.
- Find licence details, provider links, privacy information, credits and the offline release history in About.

## 0.9.1-alpha.2 · Build 30 — 2026-12-28

### Guidance and trip editing

- Open Trip actions with **+**. Add a next stop, insert one before the destination, replace the destination, check alternatives for a direct trip, or manage the remaining stops.
- Review a proposed route on the map. Check estimated arrival, time difference and individual legs. Choose **Apply changes** to replace the active route. Arrival, location and trip changes can invalidate a review.
- Drag a stop by its handle or use the arrow buttons. Replace or remove a stop in the draft, then calculate once. Undo eligible stop edits or skips for eight seconds with a new calculation.
- Use the map rail for tools, overview/follow and navigation audio. The red × ends navigation. Keep the parking and trip information shortcuts after arrival.
- Browse fuel, EV charging, parking, food, rest areas, ATMs and pharmacies. Search along the route, near the current position or near the destination. Look for a straight-line label when road access is unverified.

### Controls and audio

- Use consistent action sheets, nested settings and return controls. Adjust compact guidance, left-side portrait controls, control visibility, the arrival shortcut and fuel hints.
- Tap the speaker for Full guidance, Alerts only or Silent. Long-press to toggle silence. Select reduced volume, pause or mix independently of guidance. Media responses vary by player and device.
- Adjust the voice and effect levels separately. Ten short local cues cover route, GPS, stop and arrival events. Fuel and turn cues are opt-in. Speech takes priority.
- Keep the committed itinerary with each active trace checkpoint. On interruption the app drops an unconfirmed review, rejects late edits and keeps the last committed trip available for recovery.
- Add checks for route edit validity, stop order, audio migration and cue cooldowns. The core label catalogue contains 270 entries across five languages.

## 0.9.1-alpha.1 · Build 29 — 2026-12-28

### Navigation

- Compare alternate routes on the map before departure. Tap a separate purple branch or a route chip to switch and pause the countdown. See the estimated arrival time and the extra minutes relative to the fastest option.
- Keep the arrival flag while showing the next leg’s live ETA, distance and progress when leaving for parking or another destination. The red × still ends the trip.
- Keep the active itinerary until a revised route succeeds, including when moving, skipping or removing stops. Show numbered amber stops in route order. Reject duplicate stops within ten metres and late responses after the itinerary has changed.
- Reject duplicate and invalid GPS readings. Hold an isolated large position jump for confirmation. Clear outdated lane hints on signal loss and let the app rejoin the existing road after a failed reroute.
- Limit follow-mode route geometry to the next six kilometres plus the segment endpoint. Preserve the whole path in overview. Use the same vector turn symbols on map markers and guidance cards.
- Respect the device clock format for ETA, adjust compass input for screen rotation and reevaluate automatic day/night mode during long sessions.
- Test an installed offline voice from Settings. Continue eligible spoken prompts under the running navigation foreground service, subject to call and audio focus conditions.

### Search and trips

- Focus a selected nearby result on the map and return to follow mode when the panel closes if it was following. Search for parking near the current position after arrival.
- Restore a saved trace and its stops, arrival and elapsed driving time. Insert a gap at recovery. Offer explicit deletion of an unfinished trip.
- Search up to 100 local trips by destination, see total matching distance and plan a new route to the saved target. Older trips without a stored target remain readable.
- Export a completed track to GPX using the system document picker. Keep gaps separate and omit unavailable point timestamps.
- Expand core translations and add release metadata, language completeness, long-route, recovery, GPX and junction checks.

## 0.9.0-alpha.6 · Build 28 — 2026-12-27

- Keep navigation active after arrival. Show the destination direction and distance after passing it. Use parking, trip information and route-back actions independently of the red × finish control.
- Show arrival-time statistics in the live summary and full-trip statistics in history.
- Add a stop, change the destination with optional remaining stops, or select a next destination. Apply the route only after a successful calculation.
- Match numbered search and facility markers to their list entries. Add View on map and a return to the original search.
- Refine lane arrows, roundabout preview numbers, fuel badge sizing and landscape controls.
- Add system language detection and language selectors for the interface and offline voice. Cover core navigation in English, Bahasa Melayu, simplified Chinese, traditional Chinese and Tamil. Some secondary text remains in English.
- Add a manual and pull-request Android build workflow for GitHub.

## 0.9.0-alpha.5 · Build 27 — 2026-12-27

- Record arrival while moving or via Mark arrived. Keep guidance and screen wake active by default.
- Add a tappable arrival flag, undo, parking navigation and return to the original destination.
- Keep the arrival milestone separate from the end of the trip in history. Preserve existing per-place auto-end preferences.


## 0.9.0-alpha.5 · Build 26 — 2026-12-27

- Show one upcoming fuel station with a live distance estimate, brand icon and inferred approach side where available. Tap for the detour and stop options.
- Rank nearby searches locally first and widen the search when no strong local result is available. Preserve address and postcode matching.
- Preview shared two-point Google Maps directions and choose a current or shared origin.
- Show a two-by-two trip summary with start, end, duration and tracked distance. Mark inferred start times and number intermediate stops.
- Learn usual routes from completed trips to saved places. Prefer the usual alternative within three minutes and 15% of the fastest estimate. Manage this per place.


## 0.9.0-alpha.5 · Build 25 — 2026-12-27

- Use recent GPS travel direction to constrain the departure segment during guidance recalculation. Retry without the bearing when OSRM reports no matching segment or route.

## 0.9.0-alpha.5 · Build 24 — 2026-12-25

- Introduce an L-shaped road with a mint northeast arrow across the adaptive launcher, home and About.
- Replace Backdrop with opaque day and night surfaces, removing snapshot capture and the blur dependency.

## 0.9.0-alpha.5 · Build 23 — 2026-12-25

- Redraw the adaptive launcher and in-app logo, refine controls and align the search surface with Home and Work.
- Apply Backdrop to idle home controls on Android 13+, with solid surfaces as fallback. Improve contrast in the default night map.
- Separate arrival confirmation from guidance labels. Distinguish successful arrival, intermediate stops and early cancellation.
- Add local trip history, deletion and a collapsible summary with recorded route segments and stop markers.
- Verify arrival and GPS trace logic with synthetic inputs. Device rendering and live navigation need on-device checks.

## 0.9.0-alpha.5 · Build 22 — 2026-12-22

- Unify the blue tonal palette for settings, Nearby actions, selection controls and search in day and night themes.
- Apply identical Material 3 Expressive shapes, size and colors to zoom in/out, location and other map controls. Use a matching vector zoom-out icon with an accessible label.
- Preserve the navigation-specific teal, warning and destructive action colors.

Validation: Release build, vital lint, signature and alignment passed. Shared zoom control and palette checks passed. Signed with the existing certificate, version code 22. Device appearance remains to be verified.

## 0.9.0-alpha.4 — 2026-12-22

- Adopt Material 3 Expressive using the public 1.5.0-alpha01 API and a shared day/night theme, shapes and typography.
- Use animated button and toggle shapes, expressive loading and wavy search progress, and an expanding Quick Menu.
- Refine home search, Nearby categories, navigation status transitions, arrival metrics and appearance selection with coordinated tonal surfaces.
- Retain responsive floating navigation cards and independent upcoming-turn pills.

Validation: Release build, vital lint, APK v2/v3 signature and alignment passed. Version code 21 and existing signing certificate verified. Actual device rendering, motion, and navigation remain to be tested.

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


## 1.0.0-rc6 — 2026-12-20

- Use Photon category reverse search for local Nearby queries, with a 12 km radius and verified amenity filtering. Retain Overpass for route-corridor queries, with a clearly indicated local fallback.
- Report provider unavailability separately from an empty result. Filter invalid coordinates, deduplicate results and keep nearest-first ordering. Skip obsolete queued requests after category switches.
- Diagnostic requests in Klang returned HTTP 502 from the default Overpass endpoint and HTTP 200 HTML from the alternate endpoint. Photon returned mapped facilities in all four supported categories.

## 1.0.0-rc5 — 2026-12-20

- Retain active trip state across window resizing, split-screen and orientation changes, with recovery after Activity recreation.
- Adapt map overlays to landscape and short windows; reserve viewport space for maneuver and ETA cards and keep the driving camera responsive to layout changes.
- Unify map controls and the header with Compose Material 3 surfaces and draw maneuver arrows using Compose Canvas. Expose Nearby categories on Map home and a compact dedicated control during guidance.
- Remove unsupported media playback controls and player settings. Retain navigation voice audio focus and optional audio-mode call indication.

## 1.0.0-rc4 — 2026-12-20

- Improve Malaysian address matching, abbreviation handling, postcode and house-number precision, and optional nearby-first bias.
- Add on-demand structured address search and explicitly labelled road-only matches. Preserve locality and distinct map coordinates.
- Confirm search destinations on the map before routing; add nearby mapped addresses and place search within the selected area.
- Support coordinate and full/short Plus Code searches, Android share-target and geo: intents, and user-shared Google Maps redirect links. The supplied business/lot example is absent from exact Photon results; no unverified point is fabricated.

## 1.0.0-rc3 — 2026-12-20

- Decouple full-screen address search and keyboard focus from GPS acquisition and map camera updates.
- Accept a recent approximate or last-known position for labelled route estimates, while requiring a precise fix for reliable navigation and disabling auto-departure on approximate previews.
- Keep the selected destination and map pin accessible when no route origin is available.
- Separate location retry from online search retry and retain the RC2 permission profile.

## 1.0.0-rc2 — 2026-12-20

- Address the reported RC1 installation block by removing the READ_PHONE_STATE permission and notification-listener service declaration.
- Control the active Android player using standard media keys and retain a preferred-player launch shortcut. Track call indications using ordinary audio mode during navigation; availability varies by device.
- Retain navigation, map, place management, foreground trip tracking and data-only component updates.

## 1.0.0-rc1 — 2026-12-20

- Simplify Map home and introduce a full-screen destination directory with automatic search focus and optional GPS warnings.
- Save and edit Home, Work and favorites using a shared map pin adjustment screen; display saved places and recent destinations on the map.
- Add route corridor facility queries and up to five ordered intermediate stops, with the next stop and final trip estimates.
- Integrate optional Android media session controls, transient audio focus, optional call indicators and active-trip foreground location service.
- Add arrival summary, recovered network routing, About, credits, and staged versioned service-configuration updates with restore.
- Retain the previous compatible SDK and dependency versions. Live traffic and a published component update source are pending.

## 0.11.0 — 2026-12-20

- Share the horizontal Quick Menu across map and guidance; retain in-app service panels.
- Debounce address search and save Home, Work, favorites, recent destinations and unfinished trips locally.
- Add a resizable route-step sheet, upcoming turns and voice replay, route alternatives, and a cancelable five-second auto-start.
- Calculate one optional R&R waypoint within the complete trip, with stop and final ETA and a detour estimate.
- Add voice volume, avoidance preferences, map/UI appearance and native ambient cache settings.

## 0.10.0 — 2026-12-20

- Separate driving maneuvers from GPS, off-route, rerouting and route-service status with colour-coded cards and small status lamps.
- Use compact voice/follow/overview icons, preserve an explicit End action and improve system-bar contrast.
- Add the driving Quick Menu, resizable R&R, camera, traffic and SOS panels, and partial-height official source pages.
- Route via one optional R&R stop while retaining the original final destination; Continue trip or Skip stop restores routing to the destination.
- Auto-calculate selected destinations and simplify the planner. Display nearby mapped traffic signal positions and highlight those near the upcoming route.


## 0.9.0 — 2026-12-19

- Migrate the Android interface to Jetpack Compose and Material 3, with native map overlays, destination lists, route preview, navigation, R&R, sources and actions.
- Replace the custom raster renderer with MapLibre Native OpenGL and the OpenFreeMap Liberty vector style. Use native camera tilt, map labels, route source layers and in-app controls.
- Keep the existing GPS, OSRM, search, voice and trip cancellation behavior, with Compose observable state and the MapLibre view lifecycle.

## 0.8.0 — 2026-12-19

- Reworked driving mode with a tilted heading-up map, lower vehicle marker, adaptive zoom, prominent maneuver card and simplified navigation controls.
- Display only the remaining route in the driving camera; overview retains the full trip in muted styling. Confirm deviation faster and shorten the reroute cooldown.
- Add optional offline English voice guidance and explicit end-trip cleanup of route, destination, search and pending requests.

## 0.7.0 — 2026-12-19

- Keep the screen on during foreground guidance, resume on returning to the activity, and suppress stale turn and ETA information when accurate GPS is absent.
- Reuse a matching route preview near the tracked position, allow automatic retry of failed route requests, and validate route endpoints.
- Bound route projection to the reachable portion and estimate time using per-step durations. Retain near-turn instructions until the vehicle passes the maneuver.

## 0.6.0 — 2026-12-19

- Search across Malaysia without location bias; rank exact and complete name/address matches before proximity. Label one-edit spelling suggestions and exclude unrelated partial matches.
- Remove the previous route when editing or submitting a destination search and discard outdated responses. Display the selected place in the search field.
- Add the mapped Taman Pontian Jaya neighbourhood in Johor as a saved search result.

## 0.5.0 — 2026-12-19

- Acquire location on launch when permission is already granted. Require a recent location for GPS-based routes, with an explicit map-centre option.
- Label search distance and route origin, and distinguish road distance and estimated driving time without live traffic.

## 0.4.0 — 2026-12-19

- Separated route preview and active guidance layouts.
- Added compact controls, collapsible menu, heading-up camera, vehicle arrow, compass, speed and estimated arrival.
- Added rate-limited off-route recalculation for sustained movement.

## 0.3.0 — 2026-12-19

- Fixed route visibility by retaining full-route overview and adding explicit camera controls.
- Recalculate from a fresh accurate GPS fix on guidance start.
- Distinguish approaching a mapped road from leaving a previously joined route.

## 0.2.0 — 2026-12-19

- Added native address/business search and a verified mapped AEON fallback.
- Sorted nearby R&R by current location with in-app directions and saved mapped places.
- Added GPS route-following guidance and kept external official sources inside the app.

## 0.1.0 — 2026-12-19

Initial native Kotlin prototype with OpenStreetMap, on-demand positioning, R&R search, highway camera source cards, traffic channels, route preview and emergency dialer links. No Google Maps dependency.
