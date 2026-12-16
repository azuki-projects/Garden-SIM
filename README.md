# Garden Simulator

**Garden Simulator** is a native Android isometric pixel-art garden game by **Azuki Dan**.

> Grow your world, one seed at a time.

## Android / CodeAssist project

This repository is a standard Android Gradle project. Open the repository root in CodeAssist (or Android Studio) and sync Gradle.

- Language: Java
- Rendering: Native Android Canvas (no WebView)
- Orientation: Landscape
- Minimum Android version: Android 6.0 (API 23)
- Compile SDK: 35
- Android Gradle Plugin: 8.6.1
- Gradle: 8.7
- External libraries: None

## Build

Use CodeAssist's Gradle sync and Build APK action.

Command-line equivalent:

```sh
gradle assembleDebug
```

APK output:

`app/build/outputs/apk/debug/app-debug.apk`

## Current prototype

- Native Android game activity
- Landscape fullscreen display
- Isometric tile world
- Drag-to-pan camera
- Pixelated grass, soil and tilled plots drawn with pixel-style Canvas primitives
- Basic plant sprite shapes
- Starter HUD

## Planned

1. Dedicated pixel-art texture atlas and animated sprites
2. Loading screen with growing plant and animated title
3. Selectable soil plots and planting
4. Crop growth stages and harvesting
5. Shop, selling, inventory and quick slots
6. Timestamp-based offline crop growth and local saves
7. Garden expansion
8. Optional online features in a later update

## Credits

Creator: Azuki Dan

Contributors and idea supporters: To be added.
