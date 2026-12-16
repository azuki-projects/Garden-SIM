import Phaser from "phaser";
import { gameConfig } from "./game-config.js";
import "./styles.css";

const game = new Phaser.Game({
  ...gameConfig,
  parent: "game-root"
});

window.addEventListener("contextmenu", (event) => event.preventDefault());

window.addEventListener("orientationchange", () => {
  window.setTimeout(() => game.scale.refresh(), 150);
});

export default game;