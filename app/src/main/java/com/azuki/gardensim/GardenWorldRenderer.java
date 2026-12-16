package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;

public final class GardenWorldRenderer {
    public float plotW = 74f;
    public float plotH = 64f;
    public float originX = 0f;
    public float originY = 0f;

    public float barnL, barnT, barnR, barnB;
    public float marketL, marketT, marketR, marketB;

    public void computeLayout(int w, int h, float camX, float camY) {
        plotW = Math.max(60f, Math.min(86f, (w - 240f) / 6.5f));
        plotH = Math.max(54f, Math.min(74f, (h - 210f) / 3.4f));
        originX = (w - 4f * plotW) * 0.5f + camX;
        originY = 98f + camY;
    }

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     float camX, float camY, float elapsedSec,
                     int selectedPlot, GardenModels.Tool activeTool,
                     GardenModels.InvSlot activeSlot,
                     int draggingPropIdx,
                     List<GardenModels.AnimalEntity> animals,
                     List<GardenModels.Particle> particles,
                     List<GardenModels.FloatingText> popups) {

        computeLayout(w, h, camX, camY);

        // 1. SOLID STATIC BACKGROUND (completely unmoving when camera pans!)
        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0xff689b41);
        // Subtle solid static border frame & corners so the meadow feels grounded and rich
        PixelArtDraw.fillRect(c, p, 0, 0, w, 86, 0xff5a8a37);
        PixelArtDraw.fillRect(c, p, 0, h - 126, w, h, 0xff5a8a37);
        // Static pixel flowers/pebbles anchored to screen edges (never moving with camera!)
        for (int i = 0; i < 10; i++) {
            float sx = ((i * 137 + 42) % Math.max(200, w - 40)) + 20f;
            float sy = ((i * 89 + 95) % Math.max(120, h - 220)) + 90f;
            PixelArtDraw.fillRect(c, p, sx, sy, sx + 4, sy + 4, (i % 2 == 0) ? 0xff5b8c36 : 0xff77ac4c);
        }

        // 2. Build-Mode Grid Preview when BUILD_PLOT tool is selected
        if (activeTool == GardenModels.Tool.BUILD_PLOT) {
            for (int r = GardenModels.GRID_MIN_ROW; r <= GardenModels.GRID_MAX_ROW; r++) {
                for (int col = GardenModels.GRID_MIN_COL; col <= GardenModels.GRID_MAX_COL; col++) {
                    if (findPlotAt(data.plots, col, r) != null) continue;
                    float gx = originX + col * plotW;
                    float gy = originY + r * plotH;
                    if (gx + plotW < 0 || gx > w || gy + plotH < 70 || gy > h - 120) continue;
                    PixelArtDraw.strokeRect(c, p, gx + 4, gy + 4, gx + plotW - 4, gy + plotH - 4, 0x77e9ff9b, 2f);
                    PixelArtDraw.drawPixelText(c, p, "+", gx + plotW * 0.5f, gy + plotH * 0.58f, 16f, 0x88e9ff9b, true, true);
                }
            }
        }

        // 3. Scenic Farm Buildings (Barn & Market House)
        float bldgW = 94f;
        float bldgH = 124f;
        barnL = originX - bldgW - 64f;
        barnT = originY - 12f;
        barnR = barnL + bldgW;
        barnB = barnT + bldgH;
        PixelArtDraw.drawKenneyRegion(c, kenney, 6, 7, 3, 4, barnL, barnT, bldgW, bldgH, p);
        PixelArtDraw.drawPixelText(c, p, "BARN", (barnL + barnR) * 0.5f, barnB + 14f, 11f, 0xffffe6a6, true, true);

        marketL = originX + 4.8f * plotW;
        marketT = originY - 12f;
        marketR = marketL + bldgW;
        marketB = marketT + bldgH;
        PixelArtDraw.drawKenneyRegion(c, kenney, 9, 7, 3, 4, marketL, marketT, bldgW, bldgH, p);
        PixelArtDraw.drawPixelText(c, p, "MARKET", (marketL + marketR) * 0.5f, marketB + 14f, 11f, 0xffffe6a6, true, true);

        // 4. Placed Props & Decorations (moveable & buyable!)
        float propSize = Math.min(plotW, plotH) * 0.68f;
        for (int i = 0; i < data.placedProps.size(); i++) {
            GardenModels.DecorProp prop = data.placedProps.get(i);
            float px = originX + prop.gridX * plotW;
            float py = originY + prop.gridY * plotH;
            PixelArtDraw.drawDecorProp(c, kenney, extras, prop.type, px, py, propSize, propSize, p);
            if (i == draggingPropIdx) {
                PixelArtDraw.strokeRect(c, p, px - 2, py - 2, px + propSize + 2, py + propSize + 2, 0xffffe96b, 2.5f);
            }
        }

        // 5. Wandering Barnyard Animals (in world coordinates)
        long now = System.currentTimeMillis();
        for (GardenModels.AnimalEntity a : animals) {
            float ax = originX + a.xNorm * (4f * plotW);
            float ay = originY + a.yNorm * (3f * plotH);
            float bob = (float) Math.abs(Math.sin(elapsedSec * 4.5f + a.bobPhase)) * 3f;
            PixelArtDraw.drawKenneyTile(c, kenney, a.spriteId, ax - 18f, ay - 18f - bob, 36f, 36f, p);
            if (now < a.bubbleUntil) {
                PixelArtDraw.drawPixelFrame(c, p, ax - 26f, ay - 46f, ax + 26f, ay - 22f,
                        0xfffffae8, 0xff281e19, 0xffffffff, 0xffd7cbb3, 2f);
                PixelArtDraw.drawPixelText(c, p, a.soundBubble, ax, ay - 29f, 10f, 0xff3b271a, true, true);
            }
        }

        // 6. Freeform Plots & Growing Crops
        for (int i = 0; i < data.plots.size(); i++) {
            GardenModels.PlotState plot = data.plots.get(i);
            float x = originX + plot.col * plotW;
            float y = originY + plot.row * plotH;

            PixelArtDraw.drawKenneyTile(c, kenney, 0, x + 2, y + 2, plotW - 4, plotH - 4, p);

            if (plot.watered) {
                PixelArtDraw.fillRect(c, p, x + 7, y + 7, x + plotW - 7, y + plotH - 7, 0x55221409);
                PixelArtDraw.fillRect(c, p, x + 9, y + 9, x + 15, y + 15, 0xff6bd1ff);
                PixelArtDraw.fillRect(c, p, x + 11, y + 7, x + 13, y + 9, 0xffc7f1ff);
            }

            if (plot.fertilized) {
                PixelArtDraw.strokeRect(c, p, x + 5, y + 5, x + plotW - 5, y + plotH - 5, 0xffffd859, 2f);
                if (((int) (elapsedSec * 4f + i)) % 2 == 0) {
                    PixelArtDraw.fillRect(c, p, x + plotW - 14, y + 8, x + plotW - 10, y + 12, 0xffffef99);
                }
            }

            if (plot.hasWeed) {
                PixelArtDraw.drawKenneyTile(c, kenney, 80, x + plotW * 0.22f, y + plotH * 0.18f,
                        plotW * 0.56f, plotH * 0.56f, p);
                PixelArtDraw.drawPixelText(c, p, "WEED", x + plotW * 0.5f, y + plotH - 6f, 8.5f, 0xffffdf99, true, true);
            } else if (plot.isEmpty()) {
                PixelArtDraw.drawPixelText(c, p, "+", x + plotW * 0.5f, y + plotH * 0.58f, 18f, 0xbbffe0a6, true, true);
            } else {
                GardenModels.CropType ct = GardenModels.CropType.values()[plot.cropIndex];
                int stage;
                float sizeRatio;
                if (plot.progress < 0.35f) {
                    stage = 0;
                    sizeRatio = 0.52f;
                } else if (plot.progress < 1.0f) {
                    stage = 1;
                    sizeRatio = 0.64f;
                } else {
                    stage = 2;
                    sizeRatio = 0.78f;
                }
                float spriteSz = Math.min(plotW, plotH) * sizeRatio;
                float bob = plot.isRipe() ? (float) Math.sin(elapsedSec * 5f + i * 0.7f) * 2.5f : 0f;
                PixelArtDraw.drawCropStage(c, kenney, extras, ct, stage,
                        x + (plotW - spriteSz) * 0.5f,
                        y + (plotH - spriteSz) * 0.42f + bob,
                        spriteSz, spriteSz, p);

                if (plot.isRipe()) {
                    int tagColor = (((int) (elapsedSec * 4f + i)) % 2 == 0) ? 0xffffe566 : 0xffffffff;
                    PixelArtDraw.drawPixelText(c, p, "RIPE!", x + plotW * 0.5f, y + plotH - 5f, 9.5f, tagColor, true, true);
                } else {
                    float barW = plotW - 18f;
                    float bx = x + 9f;
                    float by = y + plotH - 11f;
                    PixelArtDraw.fillRect(c, p, bx, by, bx + barW, by + 5f, 0xcc182419);
                    PixelArtDraw.fillRect(c, p, bx + 1, by + 1, bx + 1 + (barW - 2) * plot.progress, by + 4f,
                            plot.watered ? 0xff7ae564 : 0xffb8e06c);
                }
            }

            if (selectedPlot == i) {
                PixelArtDraw.strokeRect(c, p, x + 2, y + 2, x + plotW - 2, y + plotH - 2, 0xffffea70, 3f);
            }
        }

        // 7. Farmer standing near selected plot
        float fx = originX - 16f;
        float fy = originY - 14f;
        if (selectedPlot >= 0 && selectedPlot < data.plots.size()) {
            GardenModels.PlotState sp = data.plots.get(selectedPlot);
            fx = originX + sp.col * plotW - 14f;
            fy = originY + sp.row * plotH - 14f;
        }
        float fBob = (float) Math.sin(elapsedSec * 3.5f) * 2f;
        PixelArtDraw.drawKenneyTile(c, kenney, 109, fx, fy + fBob, 34f, 34f, p);

        // 8. Weather Atmosphere
        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        if (weather == GardenModels.WeatherType.RAINY) {
            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x221c3b57);
            p.setColor(0x99a9e1ff);
            p.setStrokeWidth(2f);
            for (int r = 0; r < 42; r++) {
                float rx = ((r * 83 + elapsedSec * 180f) % (w + 40)) - 20;
                float ry = ((r * 59 + elapsedSec * 420f) % (h + 40)) - 20;
                c.drawLine(rx, ry, rx - 8, ry + 16, p);
            }
        } else if (weather == GardenModels.WeatherType.GOLDEN_HOUR) {
            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x22ff9e38);
        } else if (weather == GardenModels.WeatherType.STARRY_NIGHT) {
            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x44101638);
            for (int f = 0; f < 16; f++) {
                float lx = (float) ((Math.sin(elapsedSec * 0.45f + f * 2.1f) * 0.45f + 0.5f) * w);
                float ly = (float) ((Math.cos(elapsedSec * 0.65f + f * 1.7f) * 0.35f + 0.5f) * h);
                int alpha = (int) (135 + 115 * Math.sin(elapsedSec * 4f + f));
                PixelArtDraw.fillRect(c, p, lx, ly, lx + 4, ly + 4, (alpha << 24) | 0xffe97d);
            }
        }

        // 9. Particles & Floating Popups
        for (GardenModels.Particle pt : particles) {
            int alpha = (int) Math.max(0, Math.min(255, (pt.life / pt.maxLife) * 255f));
            int col = (alpha << 24) | (pt.color & 0x00FFFFFF);
            PixelArtDraw.fillRect(c, p, pt.x, pt.y, pt.x + pt.size, pt.y + pt.size, col);
        }
        for (GardenModels.FloatingText ft : popups) {
            int alpha = (int) Math.max(0, Math.min(255, (ft.life / ft.maxLife) * 255f));
            float textSz = 13.5f * Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
            PixelArtDraw.drawPixelTextAlpha(c, p, ft.text, ft.x, ft.y, textSz, ft.color, alpha, true, true);
        }

        // Placement hint banner if Decor item or Build Plot active
        if (activeTool == GardenModels.Tool.BUILD_PLOT) {
            int cost = data.unlockedPlotPermits > 0 ? 0 : GardenModels.nextPlotBuildCost(data.plots.size());
            String tip = data.plots.size() >= GardenModels.MAX_PLOTS
                    ? "MAX PLOTS REACHED (" + GardenModels.MAX_PLOTS + ")"
                    : (cost == 0
                    ? "TAP ANY '+' GRASS SLOT TO BUILD PLOT (FREE PERMIT! " + data.unlockedPlotPermits + " LEFT)"
                    : "TAP ANY '+' GRASS SLOT TO BUILD PLOT (" + cost + "G)");
            PixelArtDraw.fillRect(c, p, w * 0.5f - 240f, 78f, w * 0.5f + 240f, 102f, 0xcc18281a);
            PixelArtDraw.drawPixelText(c, p, tip, w * 0.5f, 94f, 10.5f, 0xffd7ff99, true, true);
        } else if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.DECOR) {
            GardenModels.DecorType dt = GardenModels.DecorType.values()[activeSlot.itemIndex];
            PixelArtDraw.fillRect(c, p, w * 0.5f - 210f, 78f, w * 0.5f + 210f, 102f, 0xcc18281a);
            PixelArtDraw.drawPixelText(c, p, "TAP OR DRAG ON FARM TO PLACE: " + dt.displayName.toUpperCase(),
                    w * 0.5f, 94f, 10.5f, 0xffffe58a, true, true);
        }
    }

    public static GardenModels.PlotState findPlotAt(List<GardenModels.PlotState> plots, int col, int row) {
        for (GardenModels.PlotState p : plots) {
            if (p.col == col && p.row == row) return p;
        }
        return null;
    }

    public int hitTestPlotIndex(List<GardenModels.PlotState> plots, float x, float y) {
        int col = (int) Math.floor((x - originX) / plotW);
        int row = (int) Math.floor((y - originY) / plotH);
        for (int i = 0; i < plots.size(); i++) {
            GardenModels.PlotState ps = plots.get(i);
            if (ps.col == col && ps.row == row) return i;
        }
        return -1;
    }

    public int hitTestGridCol(float x) {
        return (int) Math.floor((x - originX) / plotW);
    }

    public int hitTestGridRow(float y) {
        return (int) Math.floor((y - originY) / plotH);
    }

    public int hitTestPropIndex(List<GardenModels.DecorProp> props, float x, float y) {
        float propSize = Math.min(plotW, plotH) * 0.68f;
        for (int i = props.size() - 1; i >= 0; i--) {
            GardenModels.DecorProp pr = props.get(i);
            float px = originX + pr.gridX * plotW;
            float py = originY + pr.gridY * plotH;
            if (x >= px - 8 && x <= px + propSize + 8 && y >= py - 8 && y <= py + propSize + 8) {
                return i;
            }
        }
        return -1;
    }

    public boolean hitTestBarn(float x, float y) {
        return x >= barnL && x <= barnR && y >= barnT && y <= barnB;
    }

    public boolean hitTestMarket(float x, float y) {
        return x >= marketL && x <= marketR && y >= marketT && y <= marketB;
    }
}
