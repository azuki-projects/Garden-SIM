package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class GardenWorldRenderer {
    public float plotW = 70f;
    public float plotH = 58f;
    public float originX = 0f;
    public float originY = 0f;

    public float barnL, barnT, barnR, barnB;
    public float marketL, marketT, marketR, marketB;
    public float standL, standT, standR, standB;

    private Bitmap grassBackdrop;
    private int grassW = 0, grassH = 0;
    private final Rect grassSrc = new Rect();
    private final Rect grassDst = new Rect();
    private final DashPathEffect sprinklerRadiusDash = new DashPathEffect(new float[]{6f, 7f}, 0f);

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

        float standW = 76f;
        float standH = 84f;
        standL = marketL + 4f;
        standT = marketB + 28f;
        standR = standL + standW;
        standB = standT + standH;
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

        // 2b. Harvest All Stand collision box
        float sL = (standL - originX) / Math.max(1f, plotW) - 0.08f;
        float sT = (standT - originY) / Math.max(1f, plotH) - 0.08f;
        float sR = (standR - originX) / Math.max(1f, plotW) + 0.08f;
        float sB = (standB - originY) / Math.max(1f, plotH) + 0.28f;
        if (rectsOverlap(gx, gy, gr, gb, sL, sT, sR, sB)) return true;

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
        int scale = 2;
        int gw = Math.max(128, (w + scale - 1) / scale);
        int gh = Math.max(96, (h + scale - 1) / scale);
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

        // Rich multi-toned sunlit meadow grass base
        bc.drawColor(0xff5f933a);

        Random r = new Random(202604L);
        int tilePx = 6;
        for (int ty = 0; ty < gh; ty += tilePx) {
            for (int tx = 0; tx < gw; tx += tilePx) {
                int roll = r.nextInt(24);
                if (roll < 4) {
                    bp.setColor(0xff568634);
                    bc.drawRect(tx, ty, tx + tilePx, ty + tilePx, bp);
                } else if (roll == 5 || roll == 6) {
                    bp.setColor(0xff699e41);
                    bc.drawRect(tx, ty, tx + tilePx, ty + tilePx, bp);
                } else if (roll == 7) {
                    bp.setColor(0xff507d30);
                    bc.drawRect(tx + 1, ty + 1, tx + tilePx - 1, ty + tilePx - 1, bp);
                }

                // Detailed pixel grass blades
                if (roll == 8 || roll == 9 || roll == 10) {
                    bp.setColor(0xff456e28);
                    bc.drawRect(tx + 1, ty + 3, tx + 2, ty + 5, bp);
                    bc.drawRect(tx + 4, ty + 2, tx + 5, ty + 5, bp);
                    bp.setColor(0xff84bd55);
                    bc.drawRect(tx + 1, ty + 2, tx + 2, ty + 3, bp);
                    bc.drawRect(tx + 4, ty + 1, tx + 5, ty + 2, bp);
                } else if (roll == 11) {
                    // Clover cluster
                    bp.setColor(0xff447229);
                    bc.drawRect(tx + 1, ty + 2, tx + 4, ty + 4, bp);
                    bp.setColor(0xff72b444);
                    bc.drawRect(tx + 1, ty + 1, tx + 2, ty + 2, bp);
                    bc.drawRect(tx + 3, ty + 1, tx + 4, ty + 2, bp);
                } else if (roll == 12) {
                    // Wildflower daisy / buttercup
                    bp.setColor(0xff3e6924);
                    bc.drawRect(tx + 2, ty + 3, tx + 3, ty + 5, bp);
                    bp.setColor((tx + ty) % 3 == 0 ? 0xffffec85 : 0xfff8fae6);
                    bc.drawRect(tx + 1, ty + 2, tx + 4, ty + 3, bp);
                    bc.drawRect(tx + 2, ty + 1, tx + 3, ty + 4, bp);
                    bp.setColor(0xffe69c28);
                    bc.drawRect(tx + 2, ty + 2, tx + 3, ty + 3, bp);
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

        // 2. Fixed 10x5 Garden Plot Enclosure Frame (Textured timber raised-bed frame)
        float bedL = originX - 8f;
        float bedT = originY - 8f;
        float bedR = originX + 10f * plotW + 8f;
        float bedB = originY + 5f * plotH + 8f;
        // Soft ground shadow under raised timber frame
        PixelArtDraw.fillRect(c, p, bedL + 4f, bedT + 5f, bedR + 5f, bedB + 6f, 0x44101c0e);
        // Rich dark loam bed interior behind plot slots
        PixelArtDraw.fillRect(c, p, bedL + 4f, bedT + 4f, bedR - 4f, bedB - 4f, 0xff496e2c);
        // Wooden raised-bed timber perimeter
        PixelArtDraw.strokeRect(c, p, bedL, bedT, bedR, bedB, 0xff22140c, 6f);
        PixelArtDraw.strokeRect(c, p, bedL + 1f, bedT + 1f, bedR - 1f, bedB - 1f, 0xff7c4a26, 3f);
        PixelArtDraw.fillRect(c, p, bedL + 3f, bedT, bedR - 3f, bedT + 2.5f, 0xffa86a3a);
        PixelArtDraw.fillRect(c, p, bedL, bedT + 3f, bedL + 2.5f, bedB - 3f, 0xff9b6034);
        // Four wooden corner post caps
        float[][] posts = {{bedL, bedT}, {bedR - 9f, bedT}, {bedL, bedB - 9f}, {bedR - 9f, bedB - 9f}};
        for (float[] pt : posts) {
            PixelArtDraw.drawPixelFrame(c, p, pt[0] - 1f, pt[1] - 1f, pt[0] + 10f, pt[1] + 10f,
                    0xff9b6034, 0xff22140c, 0xffcca068, 0xff5a3319, 2f);
        }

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

        // 3. Scenic Farm Buildings (Barn, Storage House & Harvest All Stand)
        PixelArtDraw.drawBarnBuilding(c, p, barnL, barnT, barnR, barnB);
        PixelArtDraw.drawPixelText(c, p, "BARN", (barnL + barnR) * 0.5f, barnB + 15f, 13f, 0xffffe6a6, true, true);

        PixelArtDraw.drawStorageBuilding(c, kenney, p, marketL, marketT, marketR, marketB);
        PixelArtDraw.drawPixelText(c, p, "STORAGE", (marketL + marketR) * 0.5f, marketB + 15f, 13f, 0xffffe6a6, true, true);

        PixelArtDraw.drawHarvestStand(c, p, standL, standT, standR, standB);
        PixelArtDraw.drawPixelText(c, p, "HARVEST ALL", (standL + standR) * 0.5f, standB + 15f, 12f, 0xffffea82, true, true);
        PixelArtDraw.drawPixelText(c, p, "1M COINS", (standL + standR) * 0.5f, standB + 30f, 11.5f, 0xff94f56b, true, true);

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
                PixelArtDraw.drawPixelFrame(c, p, ax - 30f, ay - 48f, ax + 30f, ay - 22f,
                        0xfffffae8, 0xff281e19, 0xffffffff, 0xffd7cbb3, 2f);
                PixelArtDraw.drawPixelText(c, p, a.soundBubble, ax, ay - 30f, 12f, 0xff3b271a, true, true);
            }
        }

        // 6. Fixed 20 Plots & Growing Crops
        for (int i = 0; i < data.plots.size(); i++) {
            GardenModels.PlotState plot = data.plots.get(i);
            float x = originX + plot.col * plotW;
            float y = originY + plot.row * plotH;

            int soilVariant = Math.abs(plot.col * 7 + plot.row * 13);
            PixelArtDraw.drawSoilPlot(c, p, x + 2, y + 2, x + plotW - 2, y + plotH - 2, plot.watered, soilVariant);

            if (plot.watered) {
                int shimmerPhase = ((int) (elapsedSec * 2.5f + i * 1.7f)) % 6;
                float u = (plotW - 4f) / 28f;
                float v = (plotH - 4f) / 24f;
                if (shimmerPhase == 0 || shimmerPhase == 3) {
                    PixelArtDraw.fillRect(c, p, x + 2 + u * 6f, y + 2 + v * 7f, x + 2 + u * 8f, y + 2 + v * 8f, 0xccdcf6ff);
                }
                if (shimmerPhase == 2 || shimmerPhase == 4) {
                    PixelArtDraw.fillRect(c, p, x + 2 + u * 18f, y + 2 + v * 17f, x + 2 + u * 20f, y + 2 + v * 18f, 0xbbbfeaff);
                }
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
                PixelArtDraw.drawPixelText(c, p, "WEED", x + plotW * 0.5f, y + plotH - 5f, 10.5f, 0xffffdf99, true, true);
            } else if (plot.isEmpty()) {
                PixelArtDraw.drawPixelText(c, p, "+", x + plotW * 0.5f, y + plotH * 0.58f, 19f, 0xbbffe0a6, true, true);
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
                GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                        data.placedSprinklers, plot.col, plot.row, now);
                float spriteSz = Math.min(plotW, plotH) * sizeRatio * spFx.cropVisualScale;
                float bob = plot.isRipe() ? (float) Math.sin(elapsedSec * 5f + i * 0.7f) * 2.5f : 0f;
                float cropDrawX = x + (plotW - spriteSz) * 0.5f;
                float cropDrawY = y + (plotH - spriteSz) * 0.42f - Math.max(0f, spriteSz - Math.min(plotW, plotH) * 0.78f) * 0.25f + bob;
                PixelArtDraw.drawCropStage(c, kenney, extras, ct, stage,
                        cropDrawX, cropDrawY, spriteSz, spriteSz, p);

                if (plot.mutationsMask != 0) {
                    PixelArtDraw.drawMutationOverlay(c, p, plot.mutationsMask,
                            cropDrawX, cropDrawY, spriteSz, spriteSz, elapsedSec, i + 17);
                    int mCount = GardenModels.MutationType.count(plot.mutationsMask);
                    double mMult = GardenModels.MutationType.computeMultiplier(plot.mutationsMask);
                    String badge = mCount + "M " + GardenModels.MutationType.formatMultiplier(mMult);
                    PixelArtDraw.fillRect(c, p, x + 3f, y + 3f, x + Math.min(plotW - 4f, 54f), y + 16f, 0xcc181224);
                    PixelArtDraw.drawPixelText(c, p, badge, x + 5f, y + 13f, 9.2f, 0xffffea78, true, false);
                }

                if (plot.isRipe()) {
                    int tagColor = (((int) (elapsedSec * 4f + i)) % 2 == 0) ? 0xffffe566 : 0xffffffff;
                    PixelArtDraw.drawPixelText(c, p, "RIPE!", x + plotW * 0.5f, y + plotH - 4f, 11.5f, tagColor, true, true);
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

        // 6b. Placed Sprinklers (Ultra-transparent adaptive radius rings + Sprites + Timers)
        if (data.placedSprinklers != null && !data.placedSprinklers.isEmpty()) {
            int activeSprinklerCount = 0;
            for (GardenModels.PlacedSprinkler sp : data.placedSprinklers) {
                if (now < sp.endsAtMs) activeSprinklerCount++;
            }
            if (activeSprinklerCount > 0) {
                boolean placingSprinkler = activeSlot != null && activeSlot.kind == GardenModels.InvKind.SPRINKLER;
                int fillAlpha = (placingSprinkler && activeSprinklerCount <= 3) ? 0x07 : 0x00;
                int strokeAlpha = placingSprinkler
                        ? Math.max(32, Math.min(92, 160 / activeSprinklerCount))
                        : Math.max(14, Math.min(46, 80 / activeSprinklerCount));

                RectF oval = new RectF();
                for (GardenModels.PlacedSprinkler sp : data.placedSprinklers) {
                    if (now >= sp.endsAtMs) continue;
                    float sx = originX + sp.gridX * plotW;
                    float sy = originY + sp.gridY * plotH;
                    float rx = sp.type.radiusPlots * plotW;
                    float ry = sp.type.radiusPlots * plotH;
                    oval.set(sx - rx, sy - ry, sx + rx, sy + ry);

                    if (fillAlpha > 0) {
                        p.setStyle(Paint.Style.FILL);
                        p.setPathEffect(null);
                        p.setColor((sp.type.primaryColor & 0x00FFFFFF) | (fillAlpha << 24));
                        c.drawOval(oval, p);
                    }

                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(placingSprinkler ? 1.6f : 1.2f);
                    p.setPathEffect(sprinklerRadiusDash);
                    p.setColor((sp.type.accentColor & 0x00FFFFFF) | (strokeAlpha << 24));
                    c.drawOval(oval, p);
                }
                p.setPathEffect(null);
                p.setStyle(Paint.Style.FILL);

                float spSz = Math.min(plotW, plotH) * 0.50f;
                for (GardenModels.PlacedSprinkler sp : data.placedSprinklers) {
                    if (now >= sp.endsAtMs) continue;
                    float sx = originX + sp.gridX * plotW;
                    float sy = originY + sp.gridY * plotH;
                    PixelArtDraw.drawSprinklerSprite(c, p, sp.type, sx - spSz * 0.5f, sy - spSz * 0.5f, spSz, spSz, elapsedSec);

                    String rem = sp.formatRemaining(now);
                    PixelArtDraw.fillRect(c, p, sx - 20f, sy + spSz * 0.34f, sx + 20f, sy + spSz * 0.34f + 14f, 0x99122229);
                    PixelArtDraw.drawPixelText(c, p, rem, sx, sy + spSz * 0.34f + 11f, 9.8f, sp.type.accentColor, true, true);
                }
            }
        }

        // 7. Multi-Event / Weather Atmosphere (rendered behind farmer so farmer stays 100% crisp & opaque)
        if (data.activeEvents != null && !data.activeEvents.isEmpty()) {
            for (int eIdx = 0; eIdx < data.activeEvents.size(); eIdx++) {
                GardenModels.ActiveEvent ev = data.activeEvents.get(eIdx);
                GardenModels.WorldEventType et = ev.type;
                PixelArtDraw.fillRect(c, p, 0, 0, w, h, et.tintColor);

                if (et == GardenModels.WorldEventType.RAINSTORM
                        || et == GardenModels.WorldEventType.THUNDERSTORM
                        || et == GardenModels.WorldEventType.RAINBOW_PRISM) {
                    p.setColor(et == GardenModels.WorldEventType.THUNDERSTORM ? 0xaa9ad8ff : 0x99a9e1ff);
                    p.setStrokeWidth(2f);
                    int drops = et == GardenModels.WorldEventType.THUNDERSTORM ? 52 : 36;
                    for (int r = 0; r < drops; r++) {
                        float rx = ((r * 83 + eIdx * 31 + elapsedSec * 195f) % (w + 40)) - 20;
                        float ry = ((r * 59 + eIdx * 19 + elapsedSec * 440f) % (h + 40)) - 20;
                        c.drawLine(rx, ry, rx - 8, ry + 16, p);
                    }
                    if (et == GardenModels.WorldEventType.THUNDERSTORM) {
                        int flash = (int) (elapsedSec * 6f) % 19;
                        if (flash == 0) {
                            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x26e8f9ff);
                        }
                    }
                } else if (et == GardenModels.WorldEventType.FROST_CHILL) {
                    for (int f = 0; f < 22; f++) {
                        float sx = ((f * 97 + elapsedSec * 38f) % (w + 20)) - 10;
                        float sy = ((f * 61 + elapsedSec * 92f) % (h + 20)) - 10;
                        PixelArtDraw.fillRect(c, p, sx, sy, sx + 4, sy + 4, 0xcee8fcff);
                    }
                } else if (et == GardenModels.WorldEventType.AURORA_SKIES) {
                    float waveY = 88f + (float) Math.sin(elapsedSec * 0.9f) * 12f;
                    PixelArtDraw.fillRect(c, p, 0, waveY, w, waveY + 24f, 0x2254ffad);
                    PixelArtDraw.fillRect(c, p, 0, waveY + 18f, w, waveY + 38f, 0x1eb085ff);
                } else if (et == GardenModels.WorldEventType.STARRY_NIGHT
                        || et == GardenModels.WorldEventType.CELESTIAL_ECLIPSE) {
                    int col = et == GardenModels.WorldEventType.CELESTIAL_ECLIPSE ? 0xfff078 : 0xffe97d;
                    for (int f = 0; f < 16; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.45f + f * 2.1f) * 0.45f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.65f + f * 1.7f) * 0.35f + 0.5f) * h);
                        int alpha = (int) (135 + 115 * Math.sin(elapsedSec * 4f + f));
                        PixelArtDraw.fillRect(c, p, lx, ly, lx + 4, ly + 4, (alpha << 24) | col);
                    }
                } else {
                    int moteCol = et.mutation.primaryColor & 0x00FFFFFF;
                    for (int f = 0; f < 14; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.35f + f * 1.9f + eIdx) * 0.46f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.55f + f * 1.3f + eIdx) * 0.38f + 0.5f) * h);
                        int alpha = (int) (110 + 95 * Math.sin(elapsedSec * 3.5f + f));
                        PixelArtDraw.fillRect(c, p, lx, ly, lx + 4, ly + 4, (alpha << 24) | moteCol);
                    }
                }
            }
        } else {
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
            float textSz = 15.5f * Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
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
            PixelArtDraw.fillRect(c, p, w * 0.5f - 265f, 78f, w * 0.5f + 265f, 105f, 0xcc18281a);
            PixelArtDraw.drawPixelText(c, p, tip, w * 0.5f, 97f, 12.2f, 0xffd7ff99, true, true);
        } else if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.DECOR) {
            GardenModels.DecorType dt = GardenModels.DecorType.values()[activeSlot.itemIndex];
            PixelArtDraw.fillRect(c, p, w * 0.5f - 235f, 78f, w * 0.5f + 235f, 105f, 0xcc18281a);
            PixelArtDraw.drawPixelText(c, p, "TAP GRASS TO PLACE: " + dt.displayName.toUpperCase(Locale.US),
                    w * 0.5f, 97f, 12.2f, 0xffffe58a, true, true);
        } else if (activeSlot != null && activeSlot.kind == GardenModels.InvKind.SPRINKLER) {
            GardenModels.SprinklerType st = GardenModels.SprinklerType.values()[activeSlot.itemIndex];
            PixelArtDraw.fillRect(c, p, w * 0.5f - 270f, 78f, w * 0.5f + 270f, 105f, 0xcc12242d);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "TAP ANYWHERE ON PLOTS TO PLACE: %s (R:%.1f)", st.displayName.toUpperCase(Locale.US), st.radiusPlots),
                    w * 0.5f, 97f, 11.8f, 0xff8ef2ff, true, true);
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

    public boolean hitTestHarvestStand(float x, float y) {
        return x >= standL - 4f && x <= standR + 4f && y >= standT - 4f && y <= standB + 32f;
    }

    public boolean hitTestPlotBed(float x, float y) {
        return x >= originX - 0.2f * plotW && x <= originX + 10.2f * plotW
                && y >= originY - 0.2f * plotH && y <= originY + 5.2f * plotH;
    }
}
