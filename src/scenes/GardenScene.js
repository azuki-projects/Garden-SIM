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

  preload() {
    this.load.svg("grass-tile", "/assets/grass-tile.svg", { width: 64, height: 32 });
    this.load.svg("soil-tile", "/assets/soil-tile.svg", { width: 64, height: 32 });
    this.load.svg("tilled-tile", "/assets/tilled-tile.svg", { width: 64, height: 32 });
    this.load.svg("sprout", "/assets/sprout.svg", { width: 32, height: 48 });
    this.load.svg("growing-plant", "/assets/growing-plant.svg", { width: 40, height: 56 });
    this.load.svg("carrot-mature", "/assets/carrot-mature.svg", { width: 48, height: 64 });
  }

  create() {
    this.cameras.main.setBackgroundColor("#18251c");
    this.worldLayer = this.add.container(0, 0);
    this.drawPrototypeWorld();
    this.drawTextureShowcase();
    this.centerCamera();
    this.setupCameraDrag();
    this.setupResize();

    this.add.text(18, 16, "GARDEN SIMULATOR", {
      fontFamily: "monospace",
      fontSize: "16px",
      color: "#e4efcf",
      fontStyle: "bold"
    }).setScrollFactor(0).setDepth(1000);

    this.add.text(18, 40, "ISOMETRIC ENGINE  •  DRAG TO MOVE", {
      fontFamily: "monospace",
      fontSize: "9px",
      color: "#a9c19b"
    }).setScrollFactor(0).setDepth(1000);
  }

  tilePosition(col, row) {
    return {
      x: (col - row) * (TILE_WIDTH / 2),
      y: (col + row) * (TILE_HEIGHT / 2)
    };
  }

  drawPrototypeWorld() {
    for (let row = 0; row < MAP_ROWS; row += 1) {
      for (let col = 0; col < MAP_COLUMNS; col += 1) {
        const { x, y } = this.tilePosition(col, row);
        const isGarden = col >= 7 && col <= 16 && row >= 5 && row <= 14;
        const isUnlocked = col >= 9 && col <= 14 && row >= 7 && row <= 12;
        const isPlot = isUnlocked && col % 2 === 0 && row % 2 === 0;

        const key = isPlot ? "tilled-tile" : isGarden ? "soil-tile" : "grass-tile";
        const tile = this.add.image(x, y, key);

        if (isGarden && !isUnlocked) tile.setTint(0x82907a);
        this.worldLayer.add(tile);
      }
    }

    this.worldLayer.setDepth(0);
  }

  drawTextureShowcase() {
    const examples = [
      { col: 10, row: 8, key: "sprout", depth: 2 },
      { col: 12, row: 8, key: "growing-plant", depth: 3 },
      { col: 14, row: 8, key: "carrot-mature", depth: 4 }
    ];

    for (const item of examples) {
      const { x, y } = this.tilePosition(item.col, item.row);
      const plant = this.add.image(x, y - 5, item.key);
      plant.setOrigin(0.5, 0.85);
      plant.setDepth(y + item.depth);
    }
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