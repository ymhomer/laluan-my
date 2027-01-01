# Laluan MY

A personal, non-profit, open-source Android navigation companion for Malaysia. Created and maintained by Alan Tan with AI assistance from ChatGPT and OpenAI Codex.

**0.9.4 Alpha 1 · Build 39** · 1 January 2027 · Android 8.0 or later

[Download a published APK](https://github.com/ymhomer/laluan-my/releases) · [Changelog](CHANGELOG.md) · [Device tests](DEVICE-TESTS.md) · [Report a problem](#report-a-problem)

Look for `LaluanMY-v0.9.4-alpha.1-build39.apk` under the matching release. Source builds can precede publication. This alpha still needs device and road testing. Review your route before departure and follow road signs. ETAs exclude live traffic. Mapped signals do not show live light phases.

## What's new in Build 39

### Drive Hub

- Open the map menu for a weather summary, fuel prices, toll reference, road information, cameras, rest areas and your last saved parking location. During guidance the menu prioritises fuel, parking, assistance and route alerts. Weather, water and toll reminders open their own details.
- Check weekly Ministry of Finance retail and subsidy prices, regional diesel, recent history and weekly changes. Retail is the default. Selecting a scheme does not confirm eligibility, remaining allowance, station acceptance or stock.
- Estimate litres, spending and potential savings. Set consumption in L/100 km and review fuel cost from a route preview. Only explicitly entered tolls are added. Optional in-app price reminders appear on the idle map.
- The app checks effective dates in Malaysia and excludes weekly change rows from prices. Estimates are unavailable when the current price is missing. Official data may change.

### Fuel data and assumptions

[Ministry of Finance via data.gov.my](https://data.gov.my/data-catalogue/fuelprice) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Laluan MY filters the weekly national CSV, computes week-on-week differences and calculates estimates locally. No location, MyKad or vehicle identifier is needed for prices. The original dataset is unchanged. The app checks every six hours while open with automatic refresh enabled, retries on expiry and supports manual refresh. Only a record effective for the current seven-day MYT period is used, including offline. Live information settings control the feed and the optional price reminder. Check [BUDI MADANI](https://www.budimadani.gov.my/) for your own entitlement.

Choose the rate and save it before leaving the screen. Diesel defaults to Peninsular Malaysia. Enable the East Malaysia switch for Sabah, Sarawak or Labuan. Estimates assume the chosen rate for the entire fill. Trip cost starts at 7.5 L/100 km until you save your vehicle's consumption. Enter known tolls manually. LATAR schedules alone cannot determine trip charges. Price reminders are in-app only, at most once per effective week when a comparable rate changed.

## Build 38 background

### Forecasts and alerts

- Separate district forecast periods, daily temperature range and retrieval age. Keep rain coverage and display each period in a full-width row. Before 06:00 MYT, show the daily forecast without selecting tonight.
- Match numbered MET warnings to their own expiration, keep marine bulletins in the national directory and check district ambiguity across all nearby stations. Display concurrent warning types and honor withdrawals when their timestamps tie an active flood bulletin.
- Keep station coordinates for district lookup for up to a day on cold starts. Exclude test stations and missing measurements. Estimate midpoint arrival from route step times.

### Route evidence and updates

- Treat route toll flags as possible charges. Check vehicle exemptions, direction, repeated nodes and road proximity. Require a mapped device for a camera distance. Avoid announcing a speed change across a gap.
- Filter same-name street fallbacks against requested localities. Keep the Build 37 P001 defaults in the APK and distinguish patch verification failures from APK catalogue results.

### Updates and links

- Open **Settings → About → App updates** for APKs, cumulative signed data patches and advanced service settings. The Settings badge is inset. Supported web links open inside the app with back, share, retry and external browser actions.
- Install Build 39 using the APK or the built-in updater. Build 37 P001 stays scoped to its original APK. The new baseline narrows road matching to 10 m, uses lead distances of 750 m for toll plazas and 500 m for mapped cameras, and uses a teal forecast card. See the [accuracy review](ACCURACY-REVIEW.md) for evidence and limits.
- Future supported upgrades can reconstruct a verified APK from a smaller signed difference file. Android installation still requires user action. Patches cannot execute code.

### Data and coverage

The app refreshes enabled feeds while visible. MET district forecasts refresh hourly, warnings every 10 minutes, JPS data every 15 minutes and the project tariff table daily. Each service can be delayed or unavailable. The temperature range is a forecast. The source list records fetch times. Water alerts require a station reading no older than 45 minutes within 5 km. The nearest unambiguous monitoring district approximates your location, the route midpoint and destination. These samples can miss local hazards. Check [MET Malaysia](https://developer.data.gov.my/realtime-api/weather), [Public InfoBanjir](https://publicinfobanjir.water.gov.my/) and the [highway authority](https://www.llm.gov.my/) before travelling. The bundled LATAR table covers seven named plazas. A daily GitHub check can refresh that table. Always confirm fares and restrictions with operators.

Live feeds use public datasets without sending your route or coordinates. JPS station locations also support district matching for weather. Automatic refresh can be turned off. Turn off house numbers to disable zoom-based Overpass queries near the map centre. Deep search may send street and locality to Nominatim and a road centre to Overpass. The original search still uses Photon. Coverage varies by street. Estimates need four nearby matching addresses. Never rely on an estimated pin as a verified entrance. Saved pins remain local until cleared.

## Previous driving features

### Driving in Malaysia

- Read distance, turn and road name in that order. The yellow hexagon identifies a route like **181** or **E5**. An exit number has its own label. The custom shield belongs to the guidance card. The base map uses the map provider's own symbols.
- A fuel chevron points toward a mapped access branch. Distance counts down to the branch. The app suppresses uncertain, reverse and disconnected approaches. Sparse mapping may hide some stations and R&R stops.
- **Prefer toll-free routes** compares available alternatives. A substantially longer detour or a failed exclusion can still give you a tolled route. Purple highlights known paid sections. **Tolls unverified** means the provider supplied insufficient evidence. A posted Class 1 amount at a supported LATAR plaza only covers that plaza. Verify current rates with the operator.
- Mapped speed limits require a matching road segment. A sustained excess can trigger a reminder. Camera reminders require a directed enforcement relation matching your route. Coverage is partial. Use posted signs and drive within the legal limit regardless of alerts. Urgent guidance takes precedence.
- At arrival, tap a blue **P** to route to a mapped parking place. Tap grouped pins to zoom. The list favours mapped entrances and considers estimated driving time, fees when known and straight-line distance to the destination. Confirm **Parked here** when stopped with precise GPS. The original arrival stays on the trip. End guidance with **×**.
- Optional parking entrance learning uses repeated confirmations for saved destinations. Clear learned entrances separately from your last parking pin. Mapped parking does not guarantee public access or a free bay.
- The traffic directory includes official road, camera, parking and flood resources. Optional MET Malaysia alerts use district names and current warning validity. Weather coverage depends on the district match and network. Operator availability, flood maps and road closures open externally.

Sources include [JKR traffic signs, §1C.11](https://glob.com.my/user_profile/files/MANUAL_ON_TRAFFIC_CONTROL_DEVICES___STANDARD_TRAFFIC_SIGNS_APPLICATION_2019.pdf#page=25), [Federal Gazette P.U. (A) 283/2026](https://lom.agc.gov.my/ilims/upload/portal/akta/outputp/3646073/PUA%20283_2026.pdf#page=12), [MET Malaysia through data.gov.my](https://developer.data.gov.my/realtime-api/weather), OpenStreetMap and OSRM.


### Smart commute

Save **Home** and **Work**, allow precise location and enable **Settings → Smart commute → Auto-start commute**. The default weekday windows are 07:00–09:00 toward Work and 16:00–18:00 toward Home. The visible map checks again when a window opens. A pending trip, manual destination or shared location takes priority.

For example, open the app at 17:06 near Work with a location estimate of ±100 m. When the route is ready, you have five seconds to cancel. The screen stays awake while waiting for precise GPS. Once the phone gets a reliable fix, the app calculates directions from the improved position. No second tap is required.

| Reported accuracy | What to expect |
| --- | --- |
| Up to 50 m | Five-second countdown to navigation. Directions require a fresh fix within 40 m. |
| Over 50 through 150 m | Five-second countdown to the navigation screen, then wait for precise GPS. |
| Over 150 through 500 m | Preview the route. The countdown can start when accuracy improves. |
| Over 500 through 1,000 m | Tap the suggested commute to review it. |
| Over 1,000 m or stale | Wait for a new fix. The foreground map can retry beyond 25 seconds. |

- **Only near Home or Work** uses a 1.5 km departure radius. If the reported position is just outside but its uncertainty overlaps the radius, confirm manually. No automatic trip begins within 300 m of the destination.
- **Later · 10 min** defers the offer when enough time remains. **Cancel** dismisses the current slot. **Skip today** pauses both directions. **Retry commute** in Smart commute settings reopens a dismissed or deferred slot.
- The status card shows the current or next time window, readiness and available GPS details. With usual routes enabled, the app can show a typical departure time after three matching completed trips. It uses the median of up to 12 qualifying departures. It never changes your schedule automatically.
- **System reminders** are optional. Android may delay them. Open the app to navigate. Touching the idle map pauses automatic departure for that visit. A failed route request or unrelated trip leaves the commute available.

### Install or update

Install the signed APK over the existing installation to keep saved places and history. Build 30 and earlier need a manual download. From Build 34 open **Settings → About → App updates**. The About row shows the installed version and flags available updates. Scroll down for **Components & updates** to manage optional service endpoints.

Automatic checks use the public GitHub release catalogue on the foreground map, normally six hours after a successful check. Temporary connection errors get one retry. If the catalogue is unreachable, the last successful check stays visible. A rate-limit notice means you should try again later. Compare the installed version with [published releases](https://github.com/ymhomer/laluan-my/releases) if needed.

- An Alpha installation accepts newer Alpha builds. A compatible stable release takes priority, followed by RC, Beta and Alpha. After upgrading, the app excludes lower channels. No channel selector is required.
- The Settings badge can be deferred for 24 hours or hidden for the suggested build. Manual checks still show skipped builds. Wi-Fi auto-download is optional and off by default. Transfers can pause and resume. Starting guidance interrupts downloads.
- Installation requires an explicit tap. Android may ask to allow installs from this app. Return and tap Install again. The APK must match the release digest, package, version and installed signing certificate and support the device. Keep the old app installed if validation fails.
- Patch checks share the GitHub catalogue. Automatic patches follow automatic checks. Enable Wi-Fi only to defer patch payloads on mobile data. Applying a verified patch waits for an idle foreground map. To roll back, use Patch history. The restored version stays in use until a newer compatible patch arrives. A new build starts with its own defaults.
- Patch assets are for the app. Download only the APK for manual installation. [Patch publishing and trust model](patches/README.md).

## Report a problem

Open **Settings → About**, scroll to **Project** and tap **Report an issue**. You can also [check existing reports](https://github.com/ymhomer/laluan-my/issues) or [open a new issue](https://github.com/ymhomer/laluan-my/issues/new) directly. You need a GitHub account to submit a report.

A short description in your own words is enough. If possible, include your Android version and the app version shown in **About**. Here is an example.

> In Build 33, I opened App updates and tapped Check for updates. I expected to see that I was up to date. Sometimes I see “Update check failed” instead.

**Reports are public.** Remove private addresses, exact locations and personal details from screenshots. Avoid uploading trip logs or GPX files that reveal your route.

## Using Laluan MY

- **Plan a trip.** Search for a destination or long-press the map. Tap a purple route or a time chip to compare alternatives. **View on map** matches numbered pins to search results and nearby facilities.
- **Change a route.** Open **+ → Trip actions** to add a stop, change the destination or find facilities. You can append a destination and keep the previous one as a stop. In **Manage stops**, reorder up to five intermediate stops and review the route before applying changes. **Undo** is available for eight seconds while the trip remains active and before you reach a stop.
- **Adjust audio.** Tap the speaker to change guidance mode or how prompts interact with media. Long-press to mute or restore the previous mode.
- **Finish or resume.** Arrival keeps guidance active. Tap the flag for details, choose **Parking** to search nearby or use the red **×** to finish and save. Recover an interrupted trip from **Where to? → Resume trip**. Open **Trip history** to review a route, export GPX or travel there again.

### Maps and languages

- Turn-by-turn GPS guidance, automatic rerouting, up to four upcoming turns within one kilometre, lane guidance and mapped traffic signals.
- Fuel, EV charging, parking, food, highway rest areas and official traffic and CCTV information.
- Home, Work, favourites, recent places, coordinates and shared map links.
- Portrait, landscape and split-screen layouts with movable guidance and ETA cards in landscape.
- English, Bahasa Melayu, Simplified Chinese, Traditional Chinese and Tamil. The app follows the phone language when supported. You can select a separate installed offline voice. Some screens and provider messages use English.

### Guidance and parking

**Settings → Smart guidance** controls zoom, tilt, the highlighted turn, speed-based voice timing, reminders after a stop and complex junction warnings. The app uses available junction data and the spacing of upcoming turns. An amber warning can appear even if you know the road. Pan to take over the camera and recenter to resume. A missing entrance on the map can affect the result.

**Settings → Last parking** is off by default. Following a drive and final arrival, a minute of stable GPS at rest can save a purple P. Ending guidance while stopped can save a recent stop sooner. Resuming driving clears the previous pin. Tap **Find my car** on the home map or in a commute preview to check the location, adjust the pin, add a parking note or remove it. GPS cannot determine a garage level, and a long stop can be mistaken for parking. Check the pin before relying on it.

## Returning to the map

After switching apps, the map resumes and guidance controls reappear. The controls reserve space for Android's navigation bar on the bottom or side. If you see **Restoring trip**, you can choose **Back to map** without deleting the saved trip. Choose **Retry** after an eight-second timeout, or use **Where to?** to resume later. If the map style is still loading after 15 seconds in the foreground, tap **Map unavailable · retry** to try again.

## Privacy

Home, Work, favorites, recent destinations, settings and trip checkpoints are stored on the device. Relevant location coordinates, route requests and search text are sent to configured service providers as needed. Optional data-only service configuration checks can be disabled. Navigation needs location permission and uses an active-trip foreground service. The app observes ordinary audio mode for optional call indications. It does not collect caller identity or phone state. The project does not operate an analytics service.

Commute planning sends the same route request as manual planning. System reminders use local time and can reschedule after restart without background location access. Parking stores one location and note on this phone. Optional entrance learning stores separate entrance coordinates and visit counts. Road and parking lookups send route coordinates and nearby locations to Overpass and routing providers. Forecasts, warnings and station readings are downloaded for on-device filtering. The strip shows the oldest fresh fetch time among enabled weather and water feeds. Tap it for individual timestamps. Turning parking memory off deletes the pin. Optional turn learning keeps up to 100 approximate junction keys per list on the device, including approach direction and turn type. Repeated deviations can include intentional detours. Use **Smart guidance → Clear turn history** to delete both lists.

While navigating, the app saves an active trace in private storage about every 20 seconds and at lifecycle or itinerary changes. Recovery may lose the last unsaved fixes. After process death, guidance needs a fresh position and online route calculation. Time spent with the process stopped is excluded from the recovered elapsed time. A new trip replaces the unfinished one. Only the latest 100 saved trips are kept.

GPX export writes the recorded coordinates, destination name, stops and available arrival and finish points to the document provider you choose. A cloud folder may sync the file. Exported copies remain there after deletion from trip history. Share these files only if you intend to share the locations.

## Build from source

Use JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. The wrapper pins Gradle 8.13. For a published APK, check out its exact tag before building.

```sh
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease :app:lintRelease
python3 tests/check_guidance.py
```

On Windows, replace `./gradlew` with `gradlew.bat`. The debug APK appears at `app/build/outputs/apk/debug/app-debug.apk`. It uses a local debug key. Use the signed release APK for in-place updates.

### Publishing an update

1. Increment the Android version code and align the project metadata, Gradle, user agents, homepage, change history and device tests. Keep the signing key outside Git.
2. Run the build and tests above. Verify the candidate with `python3 tests/release_metadata.py path/to/LaluanMY-v0.9.4-alpha.1-build39.apk`. Use the correct filename for each build.
3. Integrate reviewed source, documentation, tests and workflows into `main`. Recheck the resulting tree and tag the verified commit. Preserve all previous tags and releases.
4. Use the matching GitHub tag, such as `v0.9.4-alpha.1`. Mark Alpha, Beta and RC builds as pre-releases. Attach one signed APK with the exact name, such as `LaluanMY-v0.9.4-alpha.1-build39.apk`. GitHub release metadata must include its SHA-256 digest.
5. Compare the two remote Git trees at publication. Verify the public download against the tagged metadata and the previous signer. The read-only **Audit published APK** workflow supports the `LALUAN_SIGNER_SHA256` certificate fingerprint variable. Confirm the previous version detects the update and the new version does not offer itself again. Report any outstanding differences.

## Technology and services

| Component | Role |
|---|---|
| Kotlin 2.2.21 and Android Gradle Plugin 8.13.2 | Android implementation and build |
| Jetpack Compose BOM 2025.10.00 and Material 3 1.5.0-alpha01 | Native user interface |
| MapLibre Native 13.8.0 and OpenFreeMap | Vector map and styles |
| OpenStreetMap | Map and road data |
| OSRM | Route calculations and intersection topology |
| Photon, Nominatim and Overpass API | Address, facilities and mapped road features |
| MET Malaysia and JPS | District weather and water alerts |
| Android Text-to-Speech and location APIs | Voice guidance and positioning |

Internet access is required for online search, routing and uncached map data. The application uses public service endpoints for personal testing. Availability, rate limits, geographic coverage and applicable terms depend on each provider. Operators of larger deployments should arrange appropriate service infrastructure. See [OpenStreetMap attribution and licensing](https://www.openstreetmap.org/copyright), [OpenFreeMap](https://openfreemap.org/), [OSRM](https://project-osrm.org/), [Photon](https://github.com/komoot/photon), and [Overpass API](https://wiki.openstreetmap.org/wiki/Overpass_API).

## Credits and license

- **Creator & maintainer:** Alan Tan
- **AI-assisted development:** ChatGPT & OpenAI Codex
- **Project:** Independent, personal, non-profit and open source

Project source is licensed under [Apache License 2.0](LICENSE). Third-party libraries, map data and external services retain their applicable licenses and terms. See [NOTICE](NOTICE).

Brand icons are used to identify stations. Trademarks belong to their respective owners.

- [PETRONAS](https://www.petronas.com/favicon.png)
- [Shell](https://www.shell.com.my/etc.clientlibs/amidala/clientlibs/theme-base/resources/favicon/apple-touch-icon.png)
- [Petron](https://www.petron.com.my/wp-content/uploads/2018/01/petron-70.png)
- [Caltex](https://www.caltex.com/etc/designs/caltex/favicon/favicon-32x32.png)
