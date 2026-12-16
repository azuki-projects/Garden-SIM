# Garden Simulator

**Garden Simulator** is a native Android isometric pixel-art garden game by **Azuki Dan**.

> Grow your world, one seed at a time.

## Android / CodeAssist project

Open the repository root in CodeAssist and sync the Gradle project.

- Language: Java
- Rendering: Native Android Canvas (no WebView)
- Orientation: Landscape
- Minimum Android: 6.0 (API 23)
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

- Native Android fullscreen activity
- Animated pixel-art loading screen with title, growing crop stages and progress bar
- Creator and contributor credits
- Isometric tile garden
- Drag-to-pan camera
- Pixel-style grass, soil and tilled plot details
- Basic plant visuals
- Starter HUD

## Next systems

1. Dedicated reusable pixel-art texture atlas and sprite assets
2. Selectable soil plots and planting
3. Crop growth stages, harvesting and timestamp-based offline growth
4. Shop, selling, inventory and quick slots
5. Local save system
6. Garden expansion
7. Optional online features in a later release

## Credits

Creator: Azuki Dan

Contributors and idea supporters: To be added.
