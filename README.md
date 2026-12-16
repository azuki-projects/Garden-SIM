# Garden Simulator

A native Android garden game by **Azuki Dan**. Landscape, offline-first, and designed for CodeAssist.

## Open in CodeAssist
Open this repository root as an Android Gradle project, sync, then use Build APK.

- Java / native Android Canvas
- Minimum Android 6.0 (API 23)
- No WebView, Kotlin, npm or external libraries
- Gradle: 8.7 / Android Gradle Plugin: 8.6.1

## Current gameplay prototype
- Landscape game screen with garden plots
- Drag camera around the garden
- Seed shop with four crop types and coin prices
- Seed inventory and selected crop
- Plant seeds in empty garden plots
- Crop growth based on saved timestamps (continues while app is closed)
- Harvest ready crops for coins
- Garden / Shop / Sell / Bag navigation
- Local save data using SharedPreferences

## Art direction and asset sourcing
The game is being moved to real, imported pixel-art PNG spritesheets with nearest-neighbour rendering. The current Canvas artwork is still a temporary prototype and is not the final art direction.

Candidate farm asset pack:
- [Free Pixel Top-down Farm Tileset (16x16) by reodesuxz](https://reodesuxz.itch.io/free-pixel-top-down-farm-tileset-16x16)
- Includes transparent PNG sprites, spritesheet + JSON, terrain, soil, six crop types with growth stages, props, fences and animals.
- The creator's listing permits personal and commercial projects; it prohibits redistributing the pack itself.
- The PNG pack and a dedicated pixel-art launcher icon still need to be imported into the repository before this can be called an art-complete build.

## Build output
`app/build/outputs/apk/debug/app-debug.apk`

APK compilation has not yet been verified in CodeAssist.
