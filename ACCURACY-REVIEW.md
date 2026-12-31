# Laluan MY accuracy review

Build 38 · 0.9.3-alpha.3 · 31 December 2026 · Malaysia time

The review started from the Build 37 source tree and the signed P001 behavior. It covers public feed parsing, district and time matching, trip summaries, road advisories, street lookup, and software status. No user's trip or device coordinates were sent to a provider.

## Observations from national feeds

The replay uses four public responses obtained around 23:00 MYT. The responses are time-dependent. The regression suite uses synthetic cases so it also works offline.

| Data | Observed failure mode | Build 38 treatment |
| --- | --- | --- |
| [MET Malaysia forecast](https://developer.data.gov.my/realtime-api/weather) | A generic rain or storm label discarded frequency and area, and the night slot could be selected for the morning before dawn. | Keep the source qualifiers, retain unknown phrases verbatim, show daily temperature bounds and full-width period rows. The app highlights morning from 06:00, afternoon from 12:00 and night from 19:00. These are display estimates. Before 06:00 the daily rows remain available without an active period. |
| [MET warnings](https://api.data.gov.my/weather/warning/?limit=100) | Two thunderstorm windows repeated both numbered areas in the same text. Substring matching could extend the Mersing warning by an hour or end the Klang warning too early. | Parse a section's full end date and time, including 12 AM, and bind it to the corresponding validity window. Check state and district and keep distinct simultaneous warning types. Unresolved multi-part text and marine bulletins stay in the national directory without triggering local road warnings. |
| [JPS water readings](https://publicinfobanjir.water.gov.my/wp-content/themes/enlighten/data/latestreadingstrendabc.json) | 140 rows contained a water value of -9999. Sixteen of those also had alert, warning or danger status. These sixteen were already too old to trigger an alert in this snapshot. Some rows explicitly represented test sites. | Reject the sentinel even on a recent timestamp, exclude named test sites, and check sample age separately from download age. At most 45 minutes old, within 5 km, with a fresh feed. A high river reading does not establish road flooding. |
| [JPS flood bulletins](https://publicinfobanjir.water.gov.my/wp-content/themes/enlighten/query/getdisse.php) | Empty response array. No live cancellation sequence was available. | Synthetic tests cover later withdrawals and tied timestamps. Group by normalized area and state, suppress ambiguous withdrawals and require a matching validity window. Treat missing observations as unknown. |

The [official data dictionary](https://developer.data.gov.my/realtime-api/weather) describes a daily seven-day forecast. The app's hourly fetch interval is a separate policy. Fetched time records when the app retrieved the response. The location or route timestamp refers to the forecast being viewed. For example, a forecast fetched at 19:12 and viewed at 20:10 is 58 minutes old. A failed request cannot renew an old response.

### Sample replay

- 1,176 forecast records across 168 districts. Six warning rows included one no-advisory entry. Five time-bounded records were parsed. The English and Malay views were checked at 23:00, midnight and 01:00 MYT using Mersing, Klang and Pontian district labels. A separate continuous rain warning for Mersing begins at midnight. The test distinguishes that warning from the expired thunderstorm.
- JPS supplied 2,720 rows. Two coordinates were outside the supported region and 17 names indicated test installations. Of 2,701 remaining rows, 639 had an eligible recent reading at 23:00. District keys matched 2,683 rows against 2,555 of 2,718 in the old parser. The denominators differ because of test-site filtering. This measures spelling and coverage only. The 18 unmatched records were left unresolved.
- A weather zone remains a station-based estimate within 12 km. Any competing district within 1.5 km of the nearest distance can suppress the estimate, including a fifth or later station. The app does not infer a district from the capital's catchment labels alone. Where the forecast lacks a district, it does not borrow another district's forecast.
- The route is sampled at current location, remaining distance midpoint and destination. Midpoint time now uses the route steps when available. A synthetic 600-second trip with 100 seconds in the first half now samples that point at 100 seconds. During navigation the local sample requires a fix no older than 30 seconds and accuracy within 250 m. The planning map allows a last known position for up to ten minutes.

## Road and search checks

| Finding | Change and residual risk |
| --- | --- |
| A possible paid road could look like a confirmed charge. | Route flags are labelled as possible tolls. [OSM toll tags](https://wiki.openstreetmap.org/wiki/Key:toll) can override charges by vehicle class. Explicit exemptions and unresolved conditional fees suppress local plaza prompts. A matched booth or gantry is still required. The [LATAR list](https://www.latar.com.my/faqs) covers seven plazas. A rough corridor, operator when supplied, name and validity date constrain fare display. This is not a nationwide tariff calculation. |
| A camera distance could refer to the end of enforcement. | [OSM enforcement roles](https://wiki.openstreetmap.org/wiki/Relation:enforcement) distinguish devices and directed approaches. Require an unambiguous device and ordered route nodes. Missing or complex relations can result in fewer alerts. The [JPJ AwAS directory](https://www.jpj.gov.my/pusat-media-3/informasi-perkhidmatan-jpj/penguatkuasaan/lokasipenguatkuasaankameraawas/) is a separate official reference. The app has no live JPJ camera integration. |
| A vehicle on a parallel approach could see another road's speed limit. | Compare [OSRM node annotations](https://project-osrm.org/docs/v5.24.0/api/) with directed OSM way edges. Drop repeated nodes, conflicting directions and gaps between speed spans. Suppress road notices beyond a 15 m lateral offset, or 10 m near mapped ramps and grade separation. Check available reliable movement bearings. These are provisional thresholds. [Android location accuracy](https://developer.android.com/reference/android/location/Location#getAccuracy()) is an estimate and cannot identify a bridge deck. |
| A house lookup could select a road of the same name in another town. | Reject road fallbacks with missing requested locality or conflicting postcodes. A more conservative search can produce fewer results. Retain mapped, estimated and road-only distinctions. Address coverage depends on contributors. |
| A patch request failure could overwrite a successful APK check. | Keep APK and patch results distinguishable. Scope the successful check timestamp to the installed build, preserve the retry delay and verify the previous signed patch remains restricted to Build 37. P001 defaults are incorporated in the new APK. |

## Validation boundaries

Run `python3 tests/check_guidance.py` with the project's Android SDK, JDK and Gradle libraries. It exercises deterministic route and forecast fixtures, signed-patch policy, and a simulated feed cache with URL and Android test doubles. JSON parsing uses a JVM adapter. The separate verification file records the signed APK checks and sample replay. No tests here establish real GPS accuracy, coverage of every road, live flood detection, vehicle-specific charges, Android installation or visual behavior on a handset. Follow the [device acceptance plan](DEVICE-TESTS.md) before considering a wider rollout.
