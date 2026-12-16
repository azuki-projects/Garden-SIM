import Phaser from "phaser";
import BootScene from "./scenes/BootScene.js";
import GardenScene from "./scenes/GardenScene.js";

export const gameConfig = {
  type: Phaser.AUTO,
  backgroundColor: "#18251c",
  pixelArt: true,
  roundPixels: true,
  antialias: false,
  scale: {
    mode: Phaser.Scale.RESIZE,
    autoCenter: Phaser.Scale.CENTER_BOTH,
    width: window.innerWidth,
    height: window.innerHeight,
    min: {
      width: 320,
      height: 240
    }
  },
  render: {
    pixelArt: true,
    antialias: false,
    roundPixels: true,
    powerPreference: "high-performance"
  },
  input: {
    activePointers: 2
  },
  scene: [BootScene, GardenScene]
};