import Phaser from "phaser";

const TILE_WIDTH = 64;
const TILE_HEIGHT = 32;
const MAP_COLUMNS = 24;
const MAP_ROWS = 20;

export default class GardenScene extends Phaser.Scene {
  constructor() {
    super("GardenScene");
    this.isDragging = false;
    this.lastPointer = null;
  }

  create() {
    this.cameras.main.setBackgroundColor("#18251c");
    this.worldLayer = this.add.container(0, 0);
    this.drawPrototypeWorld();
    this.centerCamera();
    this.setupCameraDrag();
    this.setupResize();

    this.add.text(18, 16, "GARDEN SIMULATOR", {
      fontFamily: "monospace",
      fontSize: "16px",
      color: "#e4efcf",
      fontStyle: "bold"
    }).setScrollFactor(0).setDepth(1000);

    this.add.text(18, 40, "ENGINE PROTOTYPE  •  DRAG TO MOVE", {
      fontFamily: "monospace",
      fontSize: "9px",
      color: "#a9c19b"
    }).setScrollFactor(0).setDepth(1000);
  }

  drawPrototypeWorld() {
    const graphics = this.add.graphics();
    const halfW = TILE_WIDTH / 2;
    const halfH = TILE_HEIGHT / 2;

    for (let row = 0; row < MAP_ROWS; row += 1) {
      for (let col = 0; col < MAP_COLUMNS; col += 1) {
        const x = (col - row) * halfW;
        const y = (col + row) * halfH;
        const isGarden = col >= 7 && col <= 16 && row >= 5 && row <= 14;
        const isUnlocked = col >= 9 && col <= 14 && row >= 7 && row <= 12;
        const isPlot = isUnlocked && col % 2 === 0 && row % 2 === 0;

        let fill = ((row + col) % 2 === 0) ? 0x477b43 : 0x3f713d;
        if (isGarden) fill = ((row + col) % 2 === 0) ? 0x8a6744 : 0x79583b;
        if (isUnlocked) fill = ((row + col) % 2 === 0) ? 0x9a754b : 0x896640;
        if (isPlot) fill = 0x65472f;

        graphics.fillStyle(fill, 1);
        graphics.lineStyle(1, 0x263d2a, 0.55);
        graphics.beginPath();
        graphics.moveTo(x, y - halfH);
        graphics.lineTo(x + halfW, y);
        graphics.lineTo(x, y + halfH);
        graphics.lineTo(x - halfW, y);
        graphics.closePath();
        graphics.fillPath();
        graphics.strokePath();

        if (isPlot) {
          graphics.fillStyle(0x765538, 1);
          graphics.fillPoints([
            { x: x, y: y - 7 },
            { x: x + 15, y: y },
            { x: x, y: y + 7 },
            { x: x - 15, y: y }
          ], true);
        }

        if (isGarden && !isUnlocked && (row + col) % 3 === 0) {
          graphics.fillStyle(0x354d32, 0.55);
          graphics.fillPoints([
            { x: x, y: y - 5 },
            { x: x + 7, y: y },
            { x: x, y: y + 5 },
            { x: x - 7, y: y }
          ], true);
        }
      }
    }

    this.worldLayer.add(graphics);
    this.worldLayer.setDepth(0);
  }

  centerCamera() {
    const centerX = ((MAP_COLUMNS - MAP_ROWS) * TILE_WIDTH) / 4;
    const centerY = ((MAP_COLUMNS + MAP_ROWS) * TILE_HEIGHT) / 4;
    this.cameras.main.centerOn(centerX, centerY);
    this.cameras.main.setZoom(Math.min(
      this.scale.width / 900,
      this.scale.height / 560,
      1.15
    ));
  }

  setupCameraDrag() {
    this.input.on("pointerdown", (pointer) => {
      if (pointer.y < 62) return;
      this.isDragging = true;
      this.lastPointer = { x: pointer.x, y: pointer.y };
    });

    this.input.on("pointermove", (pointer) => {
      if (!this.isDragging || !pointer.isDown || !this.lastPointer) return;
      const camera = this.cameras.main;
      camera.scrollX -= (pointer.x - this.lastPointer.x) / camera.zoom;
      camera.scrollY -= (pointer.y - this.lastPointer.y) / camera.zoom;
      this.lastPointer = { x: pointer.x, y: pointer.y };
    });

    const stopDrag = () => {
      this.isDragging = false;
      this.lastPointer = null;
    };

    this.input.on("pointerup", stopDrag);
    this.input.on("pointerupoutside", stopDrag);
    this.input.on("gameout", stopDrag);
  }

  setupResize() {
    this.scale.on("resize", () => {
      this.cameras.main.setZoom(Math.min(
        this.scale.width / 900,
        this.scale.height / 560,
        1.15
      ));
    });
  }
}