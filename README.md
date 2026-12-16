# Garden Simulator

A native Android garden game by **Azuki Dan**. Landscape, offline-first, and designed for lightweight Android devices.

## Open in CodeAssist
Open this repository root as an Android Gradle project, sync, then use Build APK.

- Java / native Android Canvas
- Minimum Android 6.0 (API 23)
- No WebView, Kotlin, npm or external libraries
- Gradle: 8.7 / Android Gradle Plugin: 8.6.1

## Current gameplay
- Landscape garden with 12 starting plots, paid expansions up to 36 plots, and drag-to-pan camera
- Imported Kenney Tiny Farm pixel-art PNG tilesheet rendered with nearest-neighbour filtering
- Seed shop: buy Carrot, Tomato, Wheat and Pumpkin seeds using coins
- Seed bag: view owned seed counts and select what to plant
- Farm expansion panel: buy six additional plots per expansion with an increasing coin price
- Plant seeds in empty plots
- Crop growth is timestamp-based and continues while the app is closed
- Harvest ripe crops individually for coins
- Sell panel with a working **Sell All Ripe Crops** action
- Garden / Shop / Sell / Bag navigation
- Local save data using SharedPreferences

## Included art and license
- `app/src/main/assets/sprites/kenney_tiny_farm.png` — Kenney Tiny Farm tilesheet (192×176 PNG, 16×16 tiles).
- `app/src/main/assets/sprites/ASSET_LICENSES.txt` — source and CC0 1.0 license notice.
- Source: https://kenney.nl/assets/tiny-farm
- License: https://creativecommons.org/publicdomain/zero/1.0/

The game loads the PNG from Android assets and draws sprites from the tilesheet. The current crop display uses a farm plant sprite from the sheet as a shared placeholder across crop types; crop-specific art, a custom launcher icon, and a final art pass are still outstanding.

## Build output
`app/build/outputs/apk/debug/app-debug.apk`

APK compilation has not yet been verified in CodeAssist or Gradle CI. The GitHub Actions workflow currently fails during Android SDK setup; the Gradle compile step has not run.
