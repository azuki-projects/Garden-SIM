package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

import java.util.List;
import java.util.Random;

public final class GardenWorldRenderer {
    public float plotW = 70f;
    public float plotH = 58f;
    public float originX = 0f;
    public float originY = 0f;

    public float barnL, barnT, barnR, barnB;
    public float marketL, marketT, marketR, marketB;

    private Bitmap grassBackdrop;
    private int grassW = 0, grassH = 0;
    private final Rect grassSrc = new Rect();
    private final Rect grassDst = new Rect();

    public void computeLayout(int w, int h, float camX, float camY) {
        plotW = Math.max(40f, Math.min(62f, (w - 204f) / 10.7f));
        plotH = Math.max(36f, Math.min(52f, (h - 214f) / 5.2f));
        originX = (w - 10f * plotW) * 0.5f + camX;
        originY = 90f + camY;

        float bldgW = 84f;
        float bldgH = 112f;
        barnL = originX - bldgW - 0.35f * plotW;
        barnT = originY + 0.12f * plotH;
        barnR = barnL + bldgW;
        barnB = barnT + bldgH;

        marketL = originX + 10.35f * plotW;
        marketT = originY + 0.12f * plotH;
        marketR = marketL + bldgW;
        marketB = marketT + bldgH;
    }

    public float propSizeGridW() {
        return (Math.min(plotW, plotH) * 0.68f) / Math.max(1f, plotW);
    }

    public float propSizeGridH() {
        return (Math.min(plotW, plotH) * 0.68f) / Math.max(1f, plotH);
    }

    /**
     * Checks AABB collision in farm grid coordinates against Barn, Storage,
     * fixed 10x5 garden plots (when blockPlots=true), and other placed props.
     */
    public boolean collidesWithWorld(List<GardenModels.DecorProp> props, int ignorePropIdx,
                                     float gx, float gy, float gw, float gh, boolean blockPlots) {
        float gr = gx + gw;
        float gb = gy + gh;

        // 1. Barn collision box (in grid coordinates)
        float bL = (barnL - originX) / Math.max(1f, plotW) - 0.08f;
        float bT = (barnT - originY) / Math.max(1f, plotH) - 0.08f;
        float bR = (barnR - originX) / Math.max(1f, plotW) + 0.08f;
        float bB = (barnB - originY) / Math.max(1f, plotH) + 0.16f;
        if (rectsOverlap(gx, gy, gr, gb, bL, bT, bR, bB)) return true;

        // 2. Market / Storage collision box
        float mL = (marketL - originX) / Math.max(1f, plotW) - 0.08f;
        float mT = (marketT - originY) / Math.max(1f, plotH) - 0.08f;
        float mR = (marketR - originX) / Math.max(1f, plotW) + 0.08f;
        float mB = (marketB - originY) / Math.max(1f, plotH) + 0.16f;
        if (rectsOverlap(gx, gy, gr, gb, mL, mT, mR, mB)) return true;

        // 3. Fixed 10x5 Garden Plot Zone (max 50 plots at col 0..9, row 0..4)
        if (blockPlots) {
            if (rectsOverlap(gx, gy, gr, gb, -0.06f, -0.06f, 10.06f, 5.06f)) return true;
        }

        // 4. Placed Decor Props
        float pw = propSizeGridW();
        float ph = propSizeGridH();
        if (props != null) {
            for (int i = 0; i < props.size(); i++) {
                if (i == ignorePropIdx) continue;
                GardenModels.DecorProp pr = props.get(i);
                if (rectsOverlap(gx, gy, gr, gb,
                        pr.gridX + 0.05f, pr.gridY + 0.05f,
                        pr.gridX + pw - 0.05f, pr.gridY + ph - 0.05f)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean rectsOverlap(float l1, float t1, float r1, float b1,
                                        float l2, float t2, float r2, float b2) {
        return l1 < r2 && r1 > l2 && t1 < b2 && b1 > t2;
    }

    private void ensureGrassBackdrop(int w, int h) {
        int scale = 4;
        int gw = Math.max(64, (w + scale - 1) / scale);
        int gh = Math.max(48, (h + scale - 1) / scale);
        if (grassBackdrop != null && grassW == gw && grassH == gh) return;

        if (grassBackdrop != null) {
            grassBackdrop.recycle();
        }
        grassW = gw;
        grassH = gh;
        grassBackdrop = Bitmap.createBitmap(gw, gh, Bitmap.Config.ARGB_8888);
        Canvas bc = new Canvas(grassBackdrop);
        Paint bp = new Paint();
        bp.setAntiAlias(false);

        // Base rich lush meadow green
        bc.drawColor(0xff64983e);

        Random r = new Random(202604L);
        int tilePx = 4; // 4x4 micro-grid (16px on screen!)
        for (int ty = 0; ty < gh; ty += tilePx) {
            for (int tx = 0; tx < gw; tx += tilePx) {
                int roll = r.nextInt(16);
                if (roll < 3) {
                    bp.setColor(0xff5b8d37);
                    bc.drawRect(tx, ty, tx + tilePx, ty + tilePx, bp);
                } else if (roll == 4) {
                    bp.setColor(0xff6ea444);
                    bc.drawRect(tx, ty, tx + tilePx, ty + tilePx, bp);
                }

                // Pixel grass blade tufts
                if (roll == 5 || roll == 6) {
                    bp.setColor(0xff4c792c);
                    bc.drawRect(tx + 1, ty + 2, tx + 2, ty + 4, bp);
                    bc.drawRect(tx + 3, ty + 1, tx + 4, ty + 3, bp);
                    bp.setColor(0xff84bd55);
                    bc.drawRect(tx + 1, ty + 1, tx + 2, ty + 2, bp);
                    bc.drawRect(tx + 3, ty, tx + 4, ty + 1, bp);
                } else if (roll == 7) {
                    // Clover / wildflower pixel
                    bp.setColor(0xff4b782b);
                    bc.drawRect(tx + 1, ty + 2, tx + 3, ty + 3, bp);
                    bp.setColor((tx + ty) % 3 == 0 ? 0xffffec85 : 0xfff5f9e0);
                    bc.drawRect(tx + 1, ty + 1, tx + 2, ty + 2, bp);
                }
            }
        }
        grassSrc.set(0, 0, gw, gh);
    }

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     float camX, float camY, float elapsedSec,
                     int selectedPlot, GardenModels.Tool activeTool,
                     GardenModels.InvSlot activeSlot,
                     int draggingPropIdx,
                     GardenModels.FarmerState farmer,
                     List<GardenModels.AnimalEntity> animals,
                     List<GardenModels.Particle> particles,
                     List<GardenModels.FloatingText> popups) {

        computeLayout(w, h, camX, camY);

        // 1. SOLID STATIC PIXEL GRASS BACKGROUND (never slides when panning camera!)
        ensureGrassBackdrop(w, h);
        grassDst.set(0, 0, w, h);
        c.drawBitmap(grassBackdrop, grassSrc, grassDst, p);
        // Subtle darker mowed edge strips along HUD top/bottom bars
        PixelArtDraw.fillRect(c, p, 0, 0, w, 82, 0x33274018);
        PixelArtDraw.fillRect(c, p, 0, h - 122, w, h, 0x33274018);

        // 2. Fixed 10x5 Garden Plot Enclosure Frame (50 max fixed positions)
        float bedL = originX - 6f;
        float bedT = originY - 6f;
        float bedR = originX + 10f * plotW + 6f;
        float bedB = originY + 5f * plotH + 6f;
        PixelArtDraw.fillRect(c, p, bedL, bedT, bedR, bedB, 0x444c772e);
        PixelArtDraw.strokeRect(c, p, bedL, bedT, bedR, bedB, 0xff49331f, 3f);

        // Fixed 50-plot slots: show subtle locked outline normally, bright '+' slot in BUILD_PLOT mode
        for (int r = GardenModels.GRID_MIN_ROW; r <= GardenModels.GRID_MAX_ROW; r++) {
            for (int col = GardenModels.GRID_MIN_COL; col <= GardenModels.GRID_MAX_COL; col++) {
                if (findPlotAt(data.plots, col, r) != null) continue;
                float gx = originX + col * plotW;
                float gy = originY + r * plotH;
                if (activeTool == GardenModels.Tool.BUILD_PLOT) {
                    PixelArtDraw.fillRect(c, p, gx + 4, gy + 4, gx + plotW - 4, gy + plotH - 4, 0x33b5f57b);
                    PixelArtDraw.strokeRect(c, p, gx + 4, gy + 4, gx + plotW - 4, gy + plotH - 4, 0xaae9ff9b, 2.5f);
                    PixelArtDraw.drawPixelText(c, p, "+", gx + plotW * 0.5f, gy + plotH * 0.60f, 16f, 0xffe9ff9b, true, true);
                } else {
                    PixelArtDraw.strokeRect(c, p, gx + 6, gy + 6, gx + plotW - 6, gy + plotH - 6, 0x383a5c24, 1.5f);
                }
            }
        }

        // 3. Scenic Farm Buildings (Barn & Storage House)
        float bldgW = barnR - barnL;
        float bldgH = barnB - barnT;
        PixelArtDraw.drawKenneyRegion(c, kenney, 6, 7, 3, 4, barnL, barnT, bldgW, bldgH, p);
        PixelArtDraw.drawPixelText(c, p, "BARN", (barnL + barnR) * 0.5f, barnB + 14f, 11f, 0xffffe6a6, true, true);

        PixelArtDraw.drawKenneyRegion(c, kenney, 9, 7, 3, 4, marketL, marketT, bldgW, bldgH, p);
        PixelArtDraw.drawPixelText(c, p, "STORAGE", (marketL + marketR) * 0.5f, marketB + 14f, 11f, 0xffffe6a6, true, true);

        // 4. Placed Props & Decorations (collision-protected & moveable!)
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

        // 5. Wandering Barnyard Animals (kept strictly off plots, buildings & props!)
        long now = System.currentTimeMillis();
        for (GardenModels.AnimalEntity a : animals) {
            float ax = originX + a.xNorm * plotW;
            float ay = originY + a.yNorm * plotH;
            float bob = (float) Math.abs(Math.sin(elapsedSec * 4.5f + a.bobPhase)) * 3f;
            PixelArtDraw.drawKenneyTile(c, kenney, a.spriteId, ax - 18f, ay - 18f - bob, 36f, 36f, p);
            if (now < a.bubbleUntil) {
                PixelArtDraw.drawPixelFrame(c, p, ax - 26f, ay - 46f, ax + 26f, ay - 22f,
                        0xfffffae8, 0xff281e19, 0xffffffff, 0xffd7cbb3, 2f);
                PixelArtDraw.drawPixelText(c, p, a.soundBubble, ax, ay - 29f, 10f, 0xff3b271a, true, true);
            }
        }

        // 6. Fixed 20 Plots & Growing Crops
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

        // 7. Weather Atmosphere (rendered behind farmer so farmer stays 100% crisp & opaque)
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

        // 8. Walking Farmer (no collision, 100% opaque, smooth stride!)
        float fx = originX + farmer.gridX * plotW;
        float fy = originY + farmer.gridY * plotH;
        float fBob = farmer.walking
                ? (float) Math.abs(Math.sin(farmer.walkPhase * 8f)) * 4.5f
                : (float) Math.sin(elapsedSec * 3.0f) * 1.5f;
        // Shadow under farmer
        PixelArtDraw.fillRect(c, p, fx - 11f, fy + 10f, fx + 11f, fy + 15f, 0x55122014);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(255);
        c.save();
        if (farmer.facingLeft) {
            c.scale(-1f, 1f, fx, fy);
        }
        PixelArtDraw.drawKenneyTile(c, kenney, 109, fx - 17f, fy - 19f - fBob, 34f, 34f, p);
        c.restore();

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
                    ? "MAX PLOTS REACHED (" + GardenModels.MAX_PLOTS + "/50)"
                    : (cost == 0
                    ? "TAP FIXED '+' SLOT TO BUILD (" + data.plots.size() + "/50 - FREE PERMIT!)"
                    : "TAP FIXED '+' SLOT TO BUILD (" + data.plots.size() + "/50 - " + cost + "G)");
            PixelArtDraw.fillRect(c, p, w * 0.5f - 245f, 78f, w * 0.5f + 245f, 102f, 0xcc18281a);
            PixelArtDraw.drawPixelText(c, p, tip, w * 0.5f, 94f, 10.5f, 0xffd7ff99, true, true);
        } else if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.DECOR) {
            GardenModels.DecorType dt = GardenModels.DecorType.values()[activeSlot.itemIndex];
            PixelArtDraw.fillRect(c, p, w * 0.5f - 210f, 78f, w * 0.5f + 210f, 102f, 0xcc18281a);
            PixelArtDraw.drawPixelText(c, p, "TAP GRASS TO PLACE: " + dt.displayName.toUpperCase(),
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
