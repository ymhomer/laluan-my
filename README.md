# Laluan MY

A personal, non-profit, open-source Android navigation companion for Malaysia. Created and maintained by Alan Tan with AI assistance from ChatGPT and OpenAI Codex.

**Current version:** 0.9.2 Alpha 1 · Build 33 (early testing)

## Try this build

1. Choose a destination. If routing returns alternatives, tap a purple branch or a time chip to compare it with the blue route. This pauses auto-start. ETA uses the device clock and excludes live traffic.
2. Open **+ → Trip actions** for stops, the destination or facilities. Tap a facility row to inspect the pin and **Options** to act. In **Manage stops**, use the handle or arrows to reorder the remaining places. The last place is the destination. Check the proposed route before choosing **Apply changes**. An unconfirmed review expires after two minutes or 250 metres of movement.
3. After arrival, use **Parking** or continue to a new destination. The flag keeps the original arrival details. Close the information card to keep navigating. Use the red **×** to finish.
4. Open **Trip history** next to Settings. Search for a destination, open a trip and choose **Route again** or **Export GPX**. Open **Where to?** to resume or discard an unfinished trip.
5. Use **Settings → Navigation audio → Test voice** to check that a supported voice is installed. Voice selection defaults to the app language.

## Smart driving in Build 33

**Settings → Smart guidance** controls zoom, tilt, the highlighted turn, speed-based voice timing, reminders after a stop and complex junction warnings. The app uses available junction data and the spacing of upcoming turns. An amber warning can appear even if you know the road. Pan to take over the camera and recenter to resume. A missing entrance on the map can affect the result.

**Settings → Smart commute** is off by default. Save Home and Work, allow precise location and choose your workdays. Monday through Friday starts with a 07:00–09:00 window for Work and 16:00–18:00 for Home, using local time. Change the centre times or skip today. The optional proximity check limits departures to 750 m from the other saved place.

Open the idle map in that window. A fresh, precise fix at least 300 m from the target allows a route request even while stationary. Once the preview is ready, you have five seconds to cancel. This countdown operates independently of general route auto-start. Each offer consumes its time slot, even if you cancel. A pending trip or shared destination takes priority. Optional Android notifications are reminders at the centre times and may arrive late. Opening the app is required for navigation.

**Settings → Last parking** is also off by default. Following a drive and final arrival, a minute of stable GPS at rest can save a purple P. Ending guidance while stopped can save a recent stop sooner. Resuming driving clears the previous pin. Tap **Find my car** on the home map or in a commute preview to check the location, adjust the pin, add a parking note or remove it. GPS cannot determine a garage level, and a long stop can be mistaken for parking. Check the pin before relying on it.

## Returning to the map

After switching apps, the map resumes and guidance controls reappear. The controls reserve space for Android's navigation bar on the bottom or side. If you see **Restoring trip**, you can choose **Back to map** without deleting the saved trip. Choose **Retry** after an eight-second timeout, or use **Where to?** to resume later. If the map style is still loading after 15 seconds in the foreground, tap **Map unavailable · retry** to try again.

## During a trip

Tap the speaker to switch guidance mode or change how prompts interact with media. Long-press to mute or restore the previous mode. **Alerts only** uses enabled event sounds. **Silent** suppresses guidance and event sounds. Calls and spoken instructions take priority. Media ducking and pausing depend on the audio player.

Use **Settings** to adjust the layout, fuel hints, language, arrival shortcut and sound effects. Find facilities under **+** or open Parking after arrival. The app checks road access for a limited shortlist when possible. Further entries and destination-area searches show straight-line distances.

If guidance is interrupted, open **Where to? → Resume trip**. Recovery uses the last saved checkpoint and a fresh route calculation. Recent unsaved points and unconfirmed changes may be lost. A network connection and precise location are required. See [device checks](DEVICE-TESTS.md).

## Features

- Native Android interface built with Kotlin, Jetpack Compose and Material 3.
- Interactive MapLibre maps, Malaysian place and address search, map-pin adjustment and routing.
- Turn-by-turn GPS guidance, voice prompts, route alternatives, intermediate stops, automatic rerouting and route previews.
- Upcoming-turn map markers, route-specific mapped traffic signals, and a highlighted current turn with mapped roundabout exit numbers.
- Nearby fuel, EV charging, parking and dining, highway rest areas and official traffic/CCTV information.
- Home, Work, favorites and recent places, including coordinates and shared map-link imports.
- Responsive portrait, landscape and split-screen navigation layouts, with independent floating landscape guidance and ETA cards.
- Up to four independent upcoming-turn pills within one kilometre, mapped lane and exit instructions, and a trip summary.
- Arrival keeps guidance active. Tap the flag for arrival details or a route back. Use the parking control to find a place to park. The information icon opens a snapshot at arrival. Use the red × to finish and save the trip.
- Use + during guidance to insert the next stop, append a new destination while keeping the old one as a stop, or replace the current destination. Undo a committed change within eight seconds while the trip is still active and before reaching a stop. Undo recalculates from your current position. Choose a saved place, search, or long press the map. Up to five intermediate stops are supported.
- View on map links search results to numbered markers. Nearby facilities use the same numbering. Tap a marker to select the list entry. Use the row action to route.
- Choose English, Bahasa Melayu, simplified or traditional Chinese, or Tamil. The default follows a supported phone language. Voice follows the app language by default, with an independent override for installed offline voices. Some specialist screens and provider messages use English.

## Downloads

Published APKs appear under [GitHub Releases](https://github.com/ymhomer/laluan-my/releases). The version in this source tree may be newer. Android 8.0 (API 26) or later is required. This alpha is intended for testing; real-world guidance, road coverage, layout and external service availability will vary. Verify the route and follow road signs. There is no live traffic or live traffic-light phase feed.

## Software updates

If you have Build 30 or earlier, install the signed Build 33 APK over the existing app. Starting with Build 31, **Settings → App updates** and **About → App updates** show the installed version, latest check, release notes and download progress. **About → What's new** works offline. The home map credit and the information icon in guidance open the same attribution page.

- Automatic checks are enabled by default. Checks contact the public GitHub Releases API while the app is in the foreground on the map, at most once every six hours after a successful check. Failed checks back off for 15 minutes. A manual check is available. Checks send no trip data.
- An Alpha installation accepts newer Alpha builds. A compatible stable release takes priority, followed by RC, Beta and Alpha. After upgrading, the app excludes lower channels. No channel selector is required.
- The Settings badge can be deferred for 24 hours or hidden for the suggested build. Manual checks still show skipped builds. Wi-Fi auto-download is optional and off by default. Transfers can pause and resume. Starting guidance interrupts downloads.
- Installation requires an explicit tap. Android may ask to allow installs from this app. Return and tap Install again. The APK must match the release digest, package, version and installed signing certificate and support the device. Keep the old app installed if validation fails.
- Existing data-only service configuration is independent. This updater handles APKs only.

### Publishing an update

1. Increment the Android version code for every build. Match the version and build in PROJECT.json, Gradle, user agents and the first CHANGELOG.md entry. Keep the same signing key outside Git.
2. Publish a GitHub release from the matching commit. Use a tag such as `v0.9.2-alpha.1`, mark Alpha, Beta and RC as pre-releases and leave that flag clear for stable. Attach **LaluanMY-v0.9.2-alpha.1-build33.apk** for this build. Use the corresponding tag and filename for later builds. Keep one current signed APK per release.
3. The app reads the latest 100 public release entries, including pre-releases, and requires the uploaded asset's SHA-256 digest. Drafts and unsigned CI outputs are unsuitable for distribution. The client uses GitHub release data directly.
4. Run `python3 tests/release_metadata.py path/to/LaluanMY-v0.9.2-alpha.1-build33.apk` with ANDROID_HOME and Build Tools 35.0.0 to audit a local package. The read-only **Audit published APK** workflow also checks published metadata on release, or manually from a matching ref. It saves release.json and Release.md in a workflow artifact. Optionally set the repository variable LALUAN_SIGNER_SHA256 to the public certificate fingerprint to pin the CI signer. The app always checks its own signer.

## Build from source

Use Android Studio or JDK 17 with Android SDK Platform 36 and Build Tools 35.0.0 installed. The Gradle wrapper pins Gradle 8.13. Open the repository root in Android Studio, or run:

```sh
./gradlew :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. On Windows, use `gradlew.bat` in place of `./gradlew`. Debug builds use the local Android debug signing key. The local Build 33 APK uses the existing test signing key. Signing files stay outside the repository. GitHub Actions builds an unsigned release for review.

## Technology and services

| Component | Role |
|---|---|
| Kotlin 2.2.21 and Android Gradle Plugin 8.13.2 | Android implementation and build |
| Jetpack Compose BOM 2025.10.00 and Material 3 1.5.0-alpha01 | Native user interface |
| MapLibre Native 13.8.0 and OpenFreeMap | Vector map and styles |
| OpenStreetMap | Map and road data |
| OSRM | Route calculations and intersection topology |
| Photon and Overpass API | Address, facilities and mapped road features |
| Android Text-to-Speech and location APIs | Voice guidance and positioning |

Internet access is required for online search, routing and uncached map data. The application uses public service endpoints for personal testing. Availability, rate limits, geographic coverage and applicable terms depend on each provider. Operators of larger deployments should arrange appropriate service infrastructure. See [OpenStreetMap attribution and licensing](https://www.openstreetmap.org/copyright), [OpenFreeMap](https://openfreemap.org/), [OSRM](https://project-osrm.org/), [Photon](https://github.com/komoot/photon), and [Overpass API](https://wiki.openstreetmap.org/wiki/Overpass_API).

## Privacy

Home, Work, favorites, recent destinations, settings and trip checkpoints are stored on the device. Relevant location coordinates, route requests and search text are sent to configured service providers as needed. Optional data-only service configuration checks can be disabled. Navigation needs location permission and uses an active-trip foreground service. The app observes ordinary audio mode for optional call indications; it does not collect caller identity or phone state. The project does not operate an analytics service.

Commute planning sends the same route request as manual planning. System reminders use local time and can reschedule after restart without background location access. Parking stores one location and note on this phone. Turning parking memory off deletes the pin. Optional turn learning keeps up to 100 approximate junction keys per list on the device, including approach direction and turn type. Repeated deviations can include intentional detours. Use **Smart guidance → Clear turn history** to delete both lists.

While navigating, the app saves an active trace in private storage about every 20 seconds and at lifecycle or itinerary changes. Recovery may lose the last unsaved fixes. After process death, guidance needs a fresh position and online route calculation. Time spent with the process stopped is excluded from the recovered elapsed time. A new trip replaces the unfinished one. Only the latest 100 saved trips are kept.

GPX export writes the recorded coordinates, destination name, stops and available arrival and finish points to the document provider you choose. A cloud folder may sync the file. Exported copies remain there after deletion from trip history. Share these files only if you intend to share the locations.

## Checks

Run `./gradlew :app:assembleRelease :app:lintRelease` and `python3 tests/check_guidance.py` with the SDK and Gradle 8.13 available. The standalone checks cover synthetic GPS fixes, routes, history, fuel hints and language selection. Run the [device acceptance plan](DEVICE-TESTS.md) before considering a beta. See the [changelog](CHANGELOG.md) for the release history.

## Feedback and contributions

Use [Issues](https://github.com/ymhomer/laluan-my/issues) to report a reproducible problem, including Android version, app version, expected behavior and actual behavior. Avoid posting private addresses or exact personal locations. Contributions are welcome.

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
