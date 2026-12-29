# Laluan MY

A personal, non-profit, open-source Android navigation companion for Malaysia. Created and maintained by Alan Tan with AI assistance from ChatGPT and OpenAI Codex.

**0.9.2 Alpha 1 · Build 33** · 29 December 2026 · Android 8.0 or later

[**Download the signed APK**](https://github.com/ymhomer/laluan-my/releases/download/v0.9.2-alpha.1/LaluanMY-v0.9.2-alpha.1-build33.apk) · [Release notes and SHA-256](https://github.com/ymhomer/laluan-my/releases/tag/v0.9.2-alpha.1) · [All releases](https://github.com/ymhomer/laluan-my/releases) · [Report an issue](#report-a-problem)

This is an early test release. Device and road testing for Build 33 are still pending. Check the route before departure and follow road signs. ETAs exclude live traffic. Mapped signals do not show live light phases.

[Changelog](CHANGELOG.md) · [Device test plan](DEVICE-TESTS.md) · [Build 33 source](https://github.com/ymhomer/laluan-my/tree/v0.9.2-alpha.1)

> The guide and test plan cover the published Build 33 APK. The source on `main` still builds version 0.9.0 Alpha 6 (Build 28). To reproduce Build 33, use the [tagged project metadata](https://github.com/ymhomer/laluan-my/blob/v0.9.2-alpha.1/PROJECT.json) and [build instructions below](#build-from-source).

## What's new in Build 33

- **Clearer turns.** The next direction sits beside the arrow and distance. Road names and lane guidance appear below. Ordinary turns no longer show an estimated entrance number. Roundabout exits and signed exit numbers remain.
- **Smart guidance.** The map can zoom in on closely spaced entrances. Voice prompts adapt to speed and can repeat once when you start moving again near a turn. Enable local learning to highlight junctions where you often leave the route.
- **Smart commute.** Save Home and Work, then enable **Settings → Smart commute**. Open the idle map on weekdays between 07:00 and 09:00 for Work or 16:00 and 18:00 for Home. With a fresh, precise location and a route ready, you have five seconds to cancel before navigation starts. You can change the schedule or skip a day.
- **Last parking.** Enable **Settings → Last parking** to remember where you stopped after arrival. Tap **Find my car** to check the purple P, adjust the pin or add a level and bay number. Check the pin in covered car parks where GPS may be inaccurate.

Smart commute and Last parking are off by default. [Read the detailed guide](https://github.com/ymhomer/laluan-my/blob/v0.9.2-alpha.1/README.md#smart-driving-in-build-33) for departure conditions, reminders and parking detection.

## Install or update

Install the signed APK above over your existing installation to keep your saved places and trips. For Build 30 or earlier, use the download link to upgrade manually.

From Build 31, open **Settings → App updates** or **Settings → About → App updates**. Automatic checks are enabled by default and run on the foreground map up to once every six hours after a successful check. Alpha builds can receive newer Alpha releases. Wi-Fi auto-download is optional and off by default. Installation always needs your confirmation.

If you see **Update check failed**, compare the version and build shown in **About** with the [published releases](https://github.com/ymhomer/laluan-my/releases). If they match the newest compatible release, you already have that build.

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

## Privacy

Home, Work, favorites, recent destinations, settings and trip checkpoints are stored on the device. Relevant location coordinates, route requests and search text are sent to configured service providers as needed. Optional data-only service configuration checks can be disabled. Navigation needs location permission and uses an active-trip foreground service. The app observes ordinary audio mode for optional call indications. It does not collect caller identity or phone state. The project does not operate an analytics service.

Commute planning sends the same route request as manual planning. System reminders use local time and can reschedule after restart without background location access. Parking stores one location and note on this phone. Turning parking memory off deletes the pin. Optional turn learning keeps up to 100 approximate junction keys per list on the device, including approach direction and turn type. Repeated deviations can include intentional detours. Use **Smart guidance → Clear turn history** to delete both lists.

While navigating, the app saves an active trace in private storage about every 20 seconds and at lifecycle or itinerary changes. Recovery may lose the last unsaved fixes. After process death, guidance needs a fresh position and online route calculation. Time spent with the process stopped is excluded from the recovered elapsed time. A new trip replaces the unfinished one. Only the latest 100 saved trips are kept.

GPX export writes the recorded coordinates, destination name, stops and available arrival and finish points to the document provider you choose. A cloud folder may sync the file. Exported copies remain there after deletion from trip history. Share these files only if you intend to share the locations.

## Build from source

For Build 33, check out [`v0.9.2-alpha.1`](https://github.com/ymhomer/laluan-my/tree/v0.9.2-alpha.1). Use JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. The wrapper pins Gradle 8.13.

```sh
git clone --branch v0.9.2-alpha.1 --single-branch https://github.com/ymhomer/laluan-my.git
cd laluan-my
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat` in place of `./gradlew`. The debug APK appears at `app/build/outputs/apk/debug/app-debug.apk` and uses your local debug signing key. Use the signed release APK for in-place updates.

Run `./gradlew :app:assembleRelease :app:lintRelease` and `python3 tests/check_guidance.py` from the tagged checkout. See the [device test plan](DEVICE-TESTS.md) and [release instructions](https://github.com/ymhomer/laluan-my/blob/v0.9.2-alpha.1/README.md#publishing-an-update). Contributions are welcome.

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
