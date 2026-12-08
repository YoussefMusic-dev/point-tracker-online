# Point Tracker Online

A second, separate Point Tracker app: the same idea as Point Tracker Egypt, but the map comes from
the internet instead of downloaded map packages. Nothing to download, nothing to manage, no account,
no API key, no billing.

- Package name: `com.pointtracker.online` (its own identity, installs alongside the offline app)
- Minimum Android 8.0 (API 26), targets Android 15 (API 35)
- Kotlin, Jetpack Compose, Material 3, Room
- Map: OpenStreetMap raster tiles through osmdroid
- Arabic and English, full right-to-left in Arabic

## What it does

- **Point A** is the live GPS position, with accuracy in metres, satellites and provider from the
  phone itself. It can be frozen on purpose for a measurement and unfrozen again.
- **Point B** is the destination, drawn as the red teardrop pin. Set it by long-pressing the map, by
  "Set B at map centre", or by tapping a saved place. It never changes unless you change it.
- **A line between the two points** is drawn on the map as a dotted blue line and follows either
  point as it moves.
- **The walking route** comes from the public Valhalla routing server (free, no account, no key;
  every request identifies the app with a user agent and an `X-Client-Id` header as their terms ask),
  drawn along the streets as a dotted blue line with a small pill on it showing the walking time.
  The card shows the route distance and the walking minutes above the straight-line distance, which
  stays as the secondary figure. The last route is kept on the phone so the same two points are
  never asked for twice.
- **A start point you pick yourself**: after choosing a destination you can pick the start on the
  map instead of using your position. The card then says in orange that Point A is a chosen point,
  your real position stays visible as a blue dot, and one tap on "Use my position" puts Point A
  back. The route and its time follow whichever Point A is active.
- The main screen always shows Point A coordinates, Point B coordinates, the straight-line distance
  between them, the compass direction, and the accuracy of the fix.
- **Saved places** with full precision coordinates (7 decimals, about 1 cm), a name, a category and
  notes. Two places a metre apart stay two places: the row id is the identity, never the position.
  The list is searchable and sorted by distance from Point A.
- Deleting a place or everything asks for confirmation first.
- The map is drawn over the network and cached on the phone, so a repeated view is not downloaded
  twice. The app never downloads areas in advance.

## What it does not do

- No offline map packages and no map download manager. That is what Point Tracker Egypt is for.
- No turn-by-turn directions: the walking route is drawn and timed, but the app does not tell you
  which street to turn into.
- No compound path editor, no walking history, no import/export. Those belong to the offline app.

## When there is no connection, or a slow one

The map is the only part that needs the internet, and the app says so instead of showing a blank
screen:

- No connection: a red bar says the map will not load, and the position, the distance to Point B and
  every saved place keep working.
- The map server does not answer or the tiles fail: an amber bar says the map could not load, with a
  Retry button.
- A slow answer (over 4 seconds for one tile): an amber bar says the connection is slow and how long
  the map took.
- The routing server is slow, down or has no route: the straight line and the compass carry on, and
  one short line in the card says the walking route is not available.
- Tiles already seen stay on the screen from the local cache while offline.

## The map source and its usage policy

Tiles come from the OpenStreetMap standard tile server, `https://tile.openstreetmap.org/`. It is free
and needs no account, no key and no billing.

The OpenStreetMap Foundation's tile usage policy
(https://operations.osmfoundation.org/policies/tiles/) applies:

- the app must send its own user agent, not a library default: this app sends
  `PointTrackerOnline/1.0 (+https://github.com/YoussefMusic-dev/point-tracker-online)`
- attribution must be visible on the map: "© OpenStreetMap contributors" is drawn on the map
- tiles must be cached locally, which osmdroid does in the app's own storage
- bulk downloading and offline prefetching are forbidden, and this app never does either

The servers are donated capacity with no SLA, and heavy traffic can be blocked without notice. For a
single person using the app, the traffic is the tiles of the screens actually looked at, which is
well inside the policy. If the service ever blocks the app, the tile URL is in one place
(`PointTrackerOnlineApp.TILE_URL`) and can be pointed at another OSM-derived provider without
changing anything else.

## Build

```
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:assembleRelease      # signed release APK
./gradlew :app:testDebugUnitTest    # unit tests
./gradlew :app:connectedDebugAndroidTest  # device tests, needs a device or emulator
```

The release build signs with `app/pointtracker-online-release.jks` (alias `pointtracker`). The key is
committed to this private repository on purpose so that every future version of this app is signed
with the same key and installs over the previous one. It signs this app only.

## Tests

Unit tests cover the geodesic maths, the distance text rules, the tile numbering, and the 3 m and
5 m separations.

The device tests run on an emulator in CI and drive the real screens: the map opens with both
points, every tab opens its own screen, the map server answers, tiles are fetched, the distance to a
saved destination is shown, three places metres apart stay three places, deleting asks first, Arabic
switches the whole app to right-to-left, and a separate pass with the network switched off checks
that the app says the map cannot load while the distance keeps working.

## Licence

App code: personal project of the repository owner.
Map data: © OpenStreetMap contributors, ODbL 1.0.
