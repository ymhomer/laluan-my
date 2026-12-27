# Laluan MY

A personal, non-profit, open-source Android navigation companion for Malaysia. Created and maintained by Alan Tan with AI assistance from ChatGPT and OpenAI Codex.

**Current version:** 0.9.0 Alpha 6 · Build 28 (early testing)

## Features

- Native Android interface built with Kotlin, Jetpack Compose and Material 3.
- Interactive MapLibre maps, Malaysian place and address search, map-pin adjustment and routing.
- Turn-by-turn GPS guidance, voice prompts, route alternatives, intermediate stops, automatic rerouting and route previews.
- Upcoming-turn map markers, route-specific mapped traffic signals, and junction/roundabout countdowns when road topology and positioning support them.
- Nearby fuel, EV charging, parking and dining, highway rest areas and official traffic/CCTV information.
- Home, Work, favorites and recent places, including coordinates and shared map-link imports.
- Responsive portrait, landscape and split-screen navigation layouts, with independent floating landscape guidance and ETA cards.
- Up to four independent upcoming-turn pills within one kilometre, mapped lane and exit instructions, and a trip summary.
- Arrival keeps guidance active. Tap the flag for arrival details or a route back. Use the parking control to find a place to park. The information icon opens a snapshot at arrival. Use the red × to finish and save the trip.
- Use + during guidance to insert a stop, replace the destination, or select the next destination after arrival. Choose a saved place, search, or long press the map. Up to five intermediate stops are supported.
- View on map links search results to numbered markers. Nearby facilities use the same numbering. Tap a marker to select the list entry. Use the row action to route.
- Choose English, Bahasa Melayu, simplified or traditional Chinese, or Tamil. The default follows a supported phone language. Voice follows the app language by default, with an independent override for installed offline voices. Some specialist screens and provider messages use English.

## Downloads

Download the signed Android package from [GitHub Releases](https://github.com/ymhomer/laluan-my/releases). Android 8.0 (API 26) or later is required. This alpha is intended for testing; real-world guidance, road coverage, layout and external service availability will vary. Verify the route and follow road signs. There is no live traffic or live traffic-light phase feed.

## Build from source

Use Android Studio or JDK 17 with Android SDK Platform 36 and Build Tools 35.0.0 installed. The Gradle wrapper pins Gradle 8.13. Open the repository root in Android Studio, or run:

```sh
./gradlew :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. On Windows, use `gradlew.bat` in place of `./gradlew`. Debug builds use the local Android debug signing key. The local Alpha 6 test APK uses the existing test signing key. Signing files stay outside the repository. GitHub Actions builds an unsigned release for review.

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

## Checks

Run `./gradlew :app:assembleRelease :app:lintVitalRelease` and `python3 tests/check_guidance.py` with the SDK and Gradle 8.13 available. The standalone checks cover synthetic GPS fixes, routes, history, fuel hints and language selection. See the [changelog](CHANGELOG.md) for the release history.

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
