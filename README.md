# Garden Simulator

A detailed isometric pixel-art garden game for Android, created by **Azuki Dan**.

> Grow your world, one seed at a time.

## Current milestone: Engine foundation

This first commit establishes the Phaser 3 game engine and a temporary isometric garden made from vector tile shapes. Pixel-art sprites and textures are the next milestone.

### Current features

- Phaser 3.90 game engine
- Vite development and production build
- Landscape-friendly responsive canvas
- Pixel-art rendering settings (nearest-neighbor / round pixels)
- Isometric tile grid prototype
- Touch and mouse drag camera movement
- Garden area and locked land placeholders
- Android-sized viewport support

### Requirements

- Node.js 20 or newer
- npm

### Run locally

```sh
npm install
npm run dev
```

Open the Vite address shown in the terminal. For a LAN test, use the device's local network address and port 5173.

### Production build

```sh
npm run build
npm run preview
```

The production output is written to `dist/`.

## Planned systems

1. Pixel-art environment and spritesheets
2. Loading screen and animated title
3. Isometric garden plots and expansion
4. Seeds, plant stages, planting and harvesting
5. Shop, selling, inventory and quick slots
6. Timestamp-based offline crop growth and local saves
7. Android APK packaging
8. Optional online services in a later release

## Credits

- Creator: Azuki Dan
- Contributors: To be added
- Idea supporters: To be added
