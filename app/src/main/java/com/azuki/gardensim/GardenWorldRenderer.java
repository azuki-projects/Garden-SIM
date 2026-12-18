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

    private static final int GRASS_TILE_TEX = 252;
    private Bitmap grassBackdrop;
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

    private void ensureGrassBackdrop() {
        if (grassBackdrop != null) return;
        int gw = GRASS_TILE_TEX;
        int gh = GRASS_TILE_TEX;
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
                     List<GardenModels.WorldPhenomenon> phenomena,
                     List<GardenModels.Particle> particles,
                     List<GardenModels.FloatingText> popups) {

        computeLayout(w, h, camX, camY);

        // 1. WORLD-ANCHORED PIXEL GRASS TEXTURE (moves with Barn & Plots; never follows the screen!)
        ensureGrassBackdrop();
        float tileScreenSz = GRASS_TILE_TEX * 2f;
        float offX = ((originX % tileScreenSz) + tileScreenSz) % tileScreenSz;
        float offY = ((originY % tileScreenSz) + tileScreenSz) % tileScreenSz;
        for (float gy = offY - tileScreenSz; gy < h; gy += tileScreenSz) {
            for (float gx = offX - tileScreenSz; gx < w; gx += tileScreenSz) {
                grassDst.set(Math.round(gx), Math.round(gy),
                        Math.round(gx + tileScreenSz), Math.round(gy + tileScreenSz));
                c.drawBitmap(grassBackdrop, grassSrc, grassDst, p);
            }
        }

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
                p.setAlpha(255);
            }
        }

        // 6c. Plot-Anchored Admin Abuse Phenomena (Tornadoes, Super Thunder, Meteors, Solar, Void Rift)
        drawWorldPhenomena(c, p, phenomena, elapsedSec);

        // 7. Multi-Event / Weather Atmosphere (realistic anti-aliased effects)
        if (data.activeEvents != null && !data.activeEvents.isEmpty()) {
            boolean prevAA = p.isAntiAlias();
            p.setAntiAlias(true);
            for (int eIdx = 0; eIdx < data.activeEvents.size(); eIdx++) {
                GardenModels.ActiveEvent ev = data.activeEvents.get(eIdx);
                GardenModels.WorldEventType et = ev.type;
                PixelArtDraw.fillRect(c, p, 0, 0, w, h, et.tintColor);

                if (et == GardenModels.WorldEventType.RAINSTORM
                        || et == GardenModels.WorldEventType.THUNDERSTORM
                        || et == GardenModels.WorldEventType.RAINBOW_PRISM) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setColor(et == GardenModels.WorldEventType.THUNDERSTORM ? 0xb49edbff : 0x99b8e6ff);
                    p.setStrokeWidth(et == GardenModels.WorldEventType.THUNDERSTORM ? 2.1f : 1.7f);
                    int drops = et == GardenModels.WorldEventType.THUNDERSTORM ? 58 : 42;
                    for (int r = 0; r < drops; r++) {
                        float rx = ((r * 83 + eIdx * 31 + elapsedSec * 225f) % (w + 48)) - 24;
                        float ry = ((r * 59 + eIdx * 19 + elapsedSec * 520f) % (h + 48)) - 24;
                        c.drawLine(rx, ry, rx - 9f, ry + 18f, p);
                        if (r % 5 == 0) {
                            float splashY = (r * 73) % Math.max(120, h - 100) + 80f;
                            float spR = 2.5f + ((elapsedSec * 6f + r) % 4f);
                            p.setColor(0x55d8f4ff);
                            c.drawOval(rx - spR, splashY - spR * 0.4f, rx + spR, splashY + spR * 0.4f, p);
                            p.setColor(et == GardenModels.WorldEventType.THUNDERSTORM ? 0xb49edbff : 0x99b8e6ff);
                        }
                    }
                    if (et == GardenModels.WorldEventType.RAINBOW_PRISM) {
                        int[] rbCols = {0x22ff5c8a, 0x22ffb84d, 0x22ffff66, 0x226bff8e, 0x2266e0ff, 0x22b885ff};
                        p.setStyle(Paint.Style.FILL);
                        for (int b = 0; b < rbCols.length; b++) {
                            PixelArtDraw.fillRect(c, p, 0, 78f + b * 14f, w, 92f + b * 14f, rbCols[b]);
                        }
                    }
                    if (et == GardenModels.WorldEventType.THUNDERSTORM) {
                        int flash = (int) (elapsedSec * 6f) % 23;
                        if (flash == 0) {
                            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x2ce8f9ff);
                        }
                    }
                } else if (et == GardenModels.WorldEventType.FROST_CHILL
                        || et == GardenModels.WorldEventType.BLIZZARD_GUST) {
                    p.setStyle(Paint.Style.FILL);
                    int flakes = et == GardenModels.WorldEventType.BLIZZARD_GUST ? 46 : 26;
                    float windX = et == GardenModels.WorldEventType.BLIZZARD_GUST ? 145f : 38f;
                    float fallY = et == GardenModels.WorldEventType.BLIZZARD_GUST ? 165f : 86f;
                    for (int f = 0; f < flakes; f++) {
                        float sx = ((f * 97 + elapsedSec * windX) % (w + 24)) - 12;
                        float sy = ((f * 61 + elapsedSec * fallY) % (h + 24)) - 12;
                        float rad = 1.8f + (f % 3) * 0.9f;
                        p.setColor(f % 2 == 0 ? 0xd8f0fcff : 0xb0a6e6ff);
                        c.drawCircle(sx, sy, rad, p);
                    }
                } else if (et == GardenModels.WorldEventType.MORNING_MIST) {
                    p.setStyle(Paint.Style.FILL);
                    for (int b = 0; b < 4; b++) {
                        float my = h * (0.22f + b * 0.18f) + (float) Math.sin(elapsedSec * 0.6f + b) * 10f;
                        PixelArtDraw.fillRect(c, p, 0, my, w, my + 32f, 0x16d2fff2);
                    }
                    for (int f = 0; f < 16; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.4f + f * 1.7f) * 0.45f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.5f + f * 1.5f) * 0.36f + 0.5f) * h);
                        p.setColor(0x998ffae0);
                        c.drawCircle(lx, ly, 2.5f, p);
                    }
                } else if (et == GardenModels.WorldEventType.SAKURA_BREEZE) {
                    p.setStyle(Paint.Style.FILL);
                    for (int f = 0; f < 28; f++) {
                        float px = ((f * 109 + elapsedSec * (68f + (f % 3) * 18f)) % (w + 30)) - 15;
                        float py = ((f * 67 + elapsedSec * (44f + (f % 4) * 12f) + (float) Math.sin(elapsedSec * 2f + f) * 14f) % (h + 30)) - 15;
                        p.setColor(f % 2 == 0 ? 0xd8ffa8d2 : 0xd8ffd6eb);
                        c.save();
                        c.rotate((elapsedSec * 45f + f * 25f) % 360f, px, py);
                        c.drawOval(px - 4.2f, py - 2.2f, px + 4.2f, py + 2.2f, p);
                        c.restore();
                    }
                } else if (et == GardenModels.WorldEventType.GALE_WINDS) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.6f);
                    for (int r = 0; r < 14; r++) {
                        float wx = ((r * 130 + elapsedSec * 360f) % (w + 180)) - 120;
                        float wy = 84f + ((r * 53) % Math.max(120, h - 180));
                        p.setColor(0x66b8fff5);
                        c.drawLine(wx, wy, wx + 68f, wy - 8f, p);
                    }
                } else if (et == GardenModels.WorldEventType.FOREST_SPORES) {
                    p.setStyle(Paint.Style.FILL);
                    for (int f = 0; f < 22; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.45f + f * 1.9f) * 0.46f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.55f + f * 1.4f) * 0.38f + 0.5f) * h);
                        int alpha = (int) (130 + 95 * Math.sin(elapsedSec * 3.2f + f));
                        p.setColor((alpha << 24) | 0x9eff7a);
                        c.drawCircle(lx, ly, 2.6f + (f % 2), p);
                    }
                } else if (et == GardenModels.WorldEventType.GOLDEN_HOUR
                        || et == GardenModels.WorldEventType.SOLAR_FLARE) {
                    p.setStyle(Paint.Style.FILL);
                    int beamCol = et == GardenModels.WorldEventType.SOLAR_FLARE ? 0x1effd866 : 0x16ffe680;
                    for (int b = 0; b < 4; b++) {
                        float bx = w * (0.15f + b * 0.24f) + (float) Math.sin(elapsedSec * 0.4f + b) * 18f;
                        c.save();
                        c.rotate(-18f, bx, 0f);
                        PixelArtDraw.fillRect(c, p, bx - 28f, -40f, bx + 28f, h + 120f, beamCol);
                        c.restore();
                    }
                    for (int f = 0; f < 18; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.4f + f * 2.1f) * 0.46f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.5f + f * 1.7f) * 0.36f + 0.5f) * h);
                        p.setColor(0xb8fff099);
                        c.drawCircle(lx, ly, 2.2f, p);
                    }
                } else if (et == GardenModels.WorldEventType.VOLCANIC_ASH
                        || et == GardenModels.WorldEventType.BLOOD_MOON) {
                    p.setStyle(Paint.Style.FILL);
                    int emberCol = et == GardenModels.WorldEventType.VOLCANIC_ASH ? 0xff7a2e : 0xff4255;
                    for (int f = 0; f < 24; f++) {
                        float ex = ((f * 91 + (float) Math.sin(elapsedSec * 1.8f + f) * 24f) % w + w) % w;
                        float ey = h - ((f * 53 + elapsedSec * (68f + (f % 3) * 22f)) % (h + 20));
                        int alpha = (int) (145 + 100 * Math.sin(elapsedSec * 5f + f));
                        p.setColor((alpha << 24) | emberCol);
                        c.drawCircle(ex, ey, 2.0f + (f % 2) * 1.1f, p);
                    }
                } else if (et == GardenModels.WorldEventType.AURORA_SKIES) {
                    float waveY = 88f + (float) Math.sin(elapsedSec * 0.9f) * 12f;
                    PixelArtDraw.fillRect(c, p, 0, waveY, w, waveY + 26f, 0x2654ffad);
                    PixelArtDraw.fillRect(c, p, 0, waveY + 18f, w, waveY + 42f, 0x22b085ff);
                } else if (et == GardenModels.WorldEventType.STARRY_NIGHT
                        || et == GardenModels.WorldEventType.CELESTIAL_ECLIPSE
                        || et == GardenModels.WorldEventType.METEOR_SHOWER) {
                    p.setStyle(Paint.Style.FILL);
                    int col = et == GardenModels.WorldEventType.METEOR_SHOWER ? 0xffa852 : 0xffe97d;
                    for (int f = 0; f < 18; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.45f + f * 2.1f) * 0.45f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.65f + f * 1.7f) * 0.35f + 0.5f) * h);
                        int alpha = (int) (135 + 115 * Math.sin(elapsedSec * 4f + f));
                        p.setColor((alpha << 24) | col);
                        c.drawCircle(lx, ly, 2.1f, p);
                    }
                    if (et == GardenModels.WorldEventType.METEOR_SHOWER || et == GardenModels.WorldEventType.CELESTIAL_ECLIPSE) {
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(2.4f);
                        for (int m = 0; m < 4; m++) {
                            float mt = (elapsedSec * 0.85f + m * 0.37f) % 1.6f;
                            if (mt < 1.0f) {
                                float mx0 = w * (0.25f + m * 0.22f) + mt * 190f;
                                float my0 = 50f + mt * 160f;
                                p.setColor(0xccffd27a);
                                c.drawLine(mx0, my0, mx0 - 34f, my0 - 26f, p);
                            }
                        }
                    }
                } else if (et == GardenModels.WorldEventType.SUPERNOVA_BURST
                        || et == GardenModels.WorldEventType.HYPERION_DAWN) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.6f);
                    for (int s = 0; s < 3; s++) {
                        float t = (elapsedSec * 0.7f + s * 0.33f) % 1.0f;
                        float rad = 30f + t * Math.max(w, h) * 0.55f;
                        int alpha = (int) ((1f - t) * 140f);
                        p.setColor((alpha << 24) | (et == GardenModels.WorldEventType.SUPERNOVA_BURST ? 0xff9438 : 0xffdf5e));
                        c.drawCircle(w * 0.5f, h * 0.36f, rad, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    for (int f = 0; f < 22; f++) {
                        float ang = elapsedSec * 1.1f + f * 0.65f;
                        float dist = 40f + ((f * 47 + elapsedSec * 90f) % (Math.max(w, h) * 0.55f));
                        float px = w * 0.5f + (float) Math.cos(ang) * dist;
                        float py = h * 0.36f + (float) Math.sin(ang) * dist;
                        p.setColor(0xb8ffe89e);
                        c.drawCircle(px, py, 2.5f, p);
                    }
                } else if (et == GardenModels.WorldEventType.QUANTUM_STORM
                        || et == GardenModels.WorldEventType.OMEGA_TEMPEST) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.1f);
                    int boltCol = et == GardenModels.WorldEventType.OMEGA_TEMPEST ? 0xb4ff69e0 : 0xb054f6ff;
                    for (int r = 0; r < 46; r++) {
                        float rx = ((r * 89 + eIdx * 23 + elapsedSec * 255f) % (w + 48)) - 24;
                        float ry = ((r * 61 + eIdx * 17 + elapsedSec * 560f) % (h + 48)) - 24;
                        p.setColor(r % 3 == 0 ? boltCol : 0x88b4e8ff);
                        c.drawLine(rx, ry, rx - 10f, ry + 20f, p);
                    }
                    if (((int) (elapsedSec * 7f)) % 19 == 0) {
                        PixelArtDraw.fillRect(c, p, 0, 0, w, h, et == GardenModels.WorldEventType.OMEGA_TEMPEST ? 0x22ff9ef0 : 0x2282f7ff);
                    }
                } else if (et == GardenModels.WorldEventType.CHRONO_SURGE
                        || et == GardenModels.WorldEventType.DIVINE_BLESSING) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.0f);
                    for (int r = 0; r < 4; r++) {
                        float pulse = (elapsedSec * 0.55f + r * 0.25f) % 1.0f;
                        int alpha = (int) ((1f - pulse) * 120f);
                        p.setColor((alpha << 24) | (et == GardenModels.WorldEventType.CHRONO_SURGE ? 0xffd24d : 0xfff5a6));
                        c.drawCircle(w * 0.5f, h * 0.48f, 48f + pulse * w * 0.42f, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    for (int b = 0; b < 5; b++) {
                        float bx = w * (0.1f + b * 0.2f) + (float) Math.sin(elapsedSec * 0.7f + b) * 14f;
                        PixelArtDraw.fillRect(c, p, bx - 16f, 0, bx + 16f, h, 0x16fff6a6);
                    }
                } else if (et == GardenModels.WorldEventType.SINGULARITY_WELL
                        || et == GardenModels.WorldEventType.ASTRAL_CONVERGENCE) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.2f);
                    for (int s = 0; s < 5; s++) {
                        float rr = 28f + s * 36f + (float) Math.sin(elapsedSec * 2f + s) * 8f;
                        p.setColor(et == GardenModels.WorldEventType.SINGULARITY_WELL ? 0x66c96bff : 0x669ec4ff);
                        c.drawCircle(w * 0.5f, h * 0.45f, rr, p);
                    }
                    p.setStyle(Paint.Style.FILL);
                    for (int f = 0; f < 22; f++) {
                        float ang = elapsedSec * (1.2f + (f % 3) * 0.35f) + f * 0.7f;
                        float dist = 36f + (f % 5) * 44f;
                        float px = w * 0.5f + (float) Math.cos(ang) * dist;
                        float py = h * 0.45f + (float) Math.sin(ang) * dist * 0.65f;
                        p.setColor(0xccffd4ff);
                        c.drawCircle(px, py, 2.4f, p);
                    }
                } else if (et == GardenModels.WorldEventType.INFINITY_AURORA
                        || et == GardenModels.WorldEventType.GENESIS_OVERDRIVE) {
                    int[] cols = et == GardenModels.WorldEventType.GENESIS_OVERDRIVE
                            ? new int[]{0x22ff69c4, 0x22ffd259, 0x2266ff9e, 0x2266e8ff, 0x22c878ff}
                            : new int[]{0x2454ffad, 0x2466e0ff, 0x24b085ff, 0x24ff94d2};
                    p.setStyle(Paint.Style.FILL);
                    for (int b = 0; b < cols.length; b++) {
                        float wy = 68f + b * 20f + (float) Math.sin(elapsedSec * 1.3f + b) * 12f;
                        PixelArtDraw.fillRect(c, p, 0, wy, w, wy + 22f, cols[b]);
                    }
                    for (int f = 0; f < 24; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.6f + f * 1.7f) * 0.46f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.7f + f * 1.5f) * 0.38f + 0.5f) * h);
                        p.setColor(f % 2 == 0 ? 0xd8fff59e : 0xd8a8fff0);
                        c.drawCircle(lx, ly, 2.6f, p);
                    }
                } else {
                    p.setStyle(Paint.Style.FILL);
                    int moteCol = et.mutation.primaryColor & 0x00FFFFFF;
                    for (int f = 0; f < 16; f++) {
                        float lx = (float) ((Math.sin(elapsedSec * 0.35f + f * 1.9f + eIdx) * 0.46f + 0.5f) * w);
                        float ly = (float) ((Math.cos(elapsedSec * 0.55f + f * 1.3f + eIdx) * 0.38f + 0.5f) * h);
                        int alpha = (int) (115 + 95 * Math.sin(elapsedSec * 3.5f + f));
                        p.setColor((alpha << 24) | moteCol);
                        c.drawCircle(lx, ly, 2.4f, p);
                    }
                }
            }
            p.setStyle(Paint.Style.FILL);
            p.setAntiAlias(prevAA);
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
                    : "TAP FIXED '+' SLOT TO BUILD (" + data.plots.size() + "/50 - " + GardenModels.formatCoins(cost) + " COINS)");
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

    private void drawWorldPhenomena(Canvas c, Paint p, List<GardenModels.WorldPhenomenon> phenomena, float elapsedSec) {
        if (phenomena == null || phenomena.isEmpty()) return;
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        RectF oval = new RectF();
        long nowMs = System.currentTimeMillis();

        for (GardenModels.WorldPhenomenon ph : phenomena) {
            if (nowMs >= ph.expiresAtMs) continue;
            float sx = originX + ph.gridX * plotW;
            float sy = originY + ph.gridY * plotH;
            float rx = Math.max(24f, ph.type.radiusPlots * plotW);
            float ry = Math.max(20f, ph.type.radiusPlots * plotH);
            float phase = elapsedSec * 3.4f + ph.seed * 0.71f;

            // Ground aura / mutation radius ring anchored to plot coordinates
            oval.set(sx - rx, sy - ry, sx + rx, sy + ry);
            p.setStyle(Paint.Style.FILL);
            p.setColor((ph.type.mutation.primaryColor & 0x00FFFFFF) | 0x16000000);
            c.drawOval(oval, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.0f);
            p.setPathEffect(sprinklerRadiusDash);
            p.setColor((ph.type.mutation.primaryColor & 0x00FFFFFF) | 0x88000000);
            c.drawOval(oval, p);
            p.setPathEffect(null);

            if (ph.type == GardenModels.WorldEventType.ADMIN_TORNADO) {
                // Realistic multi-layered tornado funnel anchored to plot ground (sx, sy)
                p.setStyle(Paint.Style.FILL);
                oval.set(sx - plotW * 0.72f, sy - plotH * 0.25f, sx + plotW * 0.72f, sy + plotH * 0.30f);
                p.setColor(0x551b2630);
                c.drawOval(oval, p);

                // Ground swirling dust skirt
                for (int d = 0; d < 3; d++) {
                    float dw = plotW * (0.45f + d * 0.24f) + (float) Math.sin(phase * 1.9f + d) * 6f;
                    float dh = plotH * (0.14f + d * 0.06f);
                    oval.set(sx - dw, sy - dh * 0.5f, sx + dw, sy + dh * 0.7f);
                    p.setColor(d == 0 ? 0x888ea2b0 : 0x44b8ccd8);
                    c.drawOval(oval, p);
                }

                // Stacked funnel cloud cones rising upward into world sky
                int layers = 13;
                float topH = plotH * 3.15f;
                for (int l = 0; l < layers; l++) {
                    float t = l / (float) (layers - 1);
                    float ly = sy - t * topH;
                    float sway = (float) Math.sin(phase * 1.35f - t * 3.2f) * (10f + t * 18f);
                    float lx = sx + sway;
                    float lw = (plotW * 0.17f) + (float) Math.pow(t, 1.45) * (plotW * 1.05f);
                    float lh = Math.max(8f, lw * 0.36f);
                    int alpha = (int) (135 - t * 30);
                    int ringCol = (l % 2 == 0) ? 0x728fa4 : 0x5c7385;
                    oval.set(lx - lw, ly - lh, lx + lw, ly + lh);
                    p.setColor((alpha << 24) | ringCol);
                    c.drawOval(oval, p);

                    // Bright inner wind rim highlight
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.5f);
                    p.setColor(((alpha / 2) << 24) | 0xd6eefc);
                    c.drawOval(oval, p);
                    p.setStyle(Paint.Style.FILL);
                }

                // Storm supercell anvil cloud above funnel tip
                float topSway = (float) Math.sin(phase * 1.35f - 3.2f) * 28f;
                oval.set(sx + topSway - plotW * 1.65f, sy - topH - plotH * 0.45f,
                        sx + topSway + plotW * 1.65f, sy - topH + plotH * 0.35f);
                p.setColor(0xb824323f);
                c.drawOval(oval, p);

                // Swirling debris & leaves orbiting funnel waist in 3D ellipse
                for (int m = 0; m < 16; m++) {
                    float mt = (m / 16f);
                    float my = sy - mt * topH * 0.85f;
                    float ang = elapsedSec * (5.2f - mt * 2.1f) + m * 1.1f;
                    float orbR = plotW * (0.28f + mt * 0.72f);
                    float mx = sx + (float) Math.sin(phase * 1.35f - mt * 3.0f) * (10f + mt * 16f)
                            + (float) Math.cos(ang) * orbR;
                    my += (float) Math.sin(ang) * orbR * 0.25f;
                    p.setColor(m % 3 == 0 ? 0xd888d46e : (m % 3 == 1 ? 0xd8d8f6ff : 0xcc9e7b52));
                    c.drawCircle(mx, my, 2.3f + (1f - mt) * 1.6f, p);
                }
            } else if (ph.type == GardenModels.WorldEventType.ADMIN_SUPER_THUNDER) {
                // Forked high-voltage super thunder bolt striking plot (sx, sy)
                float pulse = (float) Math.abs(Math.sin(elapsedSec * 7.5f + ph.seed));
                float skyY = sy - plotH * 3.6f;
                float curX = sx + (float) Math.sin(ph.seed * 2.1f) * plotW * 0.28f;
                float curY = skyY;
                p.setStyle(Paint.Style.STROKE);
                int segs = 7;
                for (int s = 1; s <= segs; s++) {
                    float t = s / (float) segs;
                    float nx = sx + (s == segs ? 0f : (float) Math.sin(elapsedSec * 18f + s * 2.3f + ph.seed) * 14f * (1f - t));
                    float ny = skyY + t * (sy - skyY);
                    p.setStrokeWidth(7.5f);
                    p.setColor(((int) (80 + 110 * pulse) << 24) | 0x42d9ff);
                    c.drawLine(curX, curY, nx, ny, p);
                    p.setStrokeWidth(3.0f);
                    p.setColor(((int) (170 + 85 * pulse) << 24) | 0xffffe8);
                    c.drawLine(curX, curY, nx, ny, p);
                    if (s == 3 || s == 5) {
                        float fx = nx + (s == 3 ? -26f : 28f);
                        float fy = ny + 26f;
                        p.setStrokeWidth(2.4f);
                        p.setColor(0xb872f4ff);
                        c.drawLine(nx, ny, fx, fy, p);
                    }
                    curX = nx;
                    curY = ny;
                }
                // Electric ground shockwave rings
                float shock = (elapsedSec * 1.4f + ph.seed * 0.2f) % 1.0f;
                oval.set(sx - rx * shock, sy - ry * shock, sx + rx * shock, sy + ry * shock);
                p.setStrokeWidth(2.8f);
                p.setColor(((int) ((1f - shock) * 210f) << 24) | 0x8ef8ff);
                c.drawOval(oval, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xdcffffff);
                c.drawCircle(sx, sy, 6f + 4f * pulse, p);
            } else if (ph.type == GardenModels.WorldEventType.ADMIN_SOLAR_ERUPTION) {
                // Radiant solar plasma beam & fiery heat waves on plot (sx, sy)
                p.setStyle(Paint.Style.FILL);
                float wPulse = 1f + 0.16f * (float) Math.sin(phase * 2.2f);
                float colW = plotW * 0.55f * wPulse;
                oval.set(sx - colW, sy - plotH * 3.3f, sx + colW, sy + plotH * 0.2f);
                p.setColor(0x3aff7722);
                c.drawOval(oval, p);
                oval.set(sx - colW * 0.45f, sy - plotH * 3.1f, sx + colW * 0.45f, sy + plotH * 0.12f);
                p.setColor(0x7effeb7a);
                c.drawOval(oval, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f);
                for (int r = 0; r < 2; r++) {
                    float rt = (elapsedSec * 0.9f + r * 0.5f) % 1.0f;
                    oval.set(sx - rx * rt, sy - ry * rt, sx + rx * rt, sy + ry * rt);
                    p.setColor(((int) ((1f - rt) * 200f) << 24) | 0xff9838);
                    c.drawOval(oval, p);
                }
            } else if (ph.type == GardenModels.WorldEventType.ADMIN_METEOR_IMPACT) {
                // Flaming meteor impacting plot (sx, sy) + glowing lava crater
                float cycle = (elapsedSec * 0.72f + ph.seed * 0.31f) % 1.0f;
                p.setStyle(Paint.Style.FILL);
                // Glowing impact crater at (sx, sy)
                oval.set(sx - plotW * 0.55f, sy - plotH * 0.26f, sx + plotW * 0.55f, sy + plotH * 0.26f);
                p.setColor(0x883a1912);
                c.drawOval(oval, p);
                oval.inset(plotW * 0.14f, plotH * 0.08f);
                p.setColor(0xccff6e24);
                c.drawOval(oval, p);

                if (cycle < 0.48f) {
                    float ft = cycle / 0.48f;
                    float mx = sx - (1f - ft) * plotW * 2.4f;
                    float my = sy - (1f - ft) * plotH * 3.6f;
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(8f);
                    p.setColor(0xaaff7028);
                    c.drawLine(mx - 42f, my - 64f, mx, my, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(0xffff5226);
                    c.drawCircle(mx, my, 12f, p);
                    p.setColor(0xffffea88);
                    c.drawCircle(mx, my, 6.5f, p);
                } else {
                    float st = (cycle - 0.48f) / 0.52f;
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(3.2f);
                    oval.set(sx - rx * st, sy - ry * st, sx + rx * st, sy + ry * st);
                    p.setColor(((int) ((1f - st) * 230f) << 24) | 0xff8838);
                    c.drawOval(oval, p);
                }
            } else if (ph.type == GardenModels.WorldEventType.ADMIN_VOID_VORTEX) {
                // Dark abyssal rift & swirling magenta accretion rings anchored at plot (sx, sy)
                p.setStyle(Paint.Style.FILL);
                float liftY = sy - plotH * 0.35f;
                oval.set(sx - plotW * 0.72f, liftY - plotH * 0.48f, sx + plotW * 0.72f, liftY + plotH * 0.48f);
                p.setColor(0xcc180828);
                c.drawOval(oval, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3.0f);
                p.setColor(0xd8c85cff);
                c.drawOval(oval, p);

                p.setStyle(Paint.Style.FILL);
                p.setColor(0xee07020c);
                c.drawCircle(sx, liftY, Math.min(plotW, plotH) * 0.28f, p);

                for (int k = 0; k < 14; k++) {
                    float ang = elapsedSec * 3.6f + k * (float) (Math.PI * 2.0 / 14.0);
                    float dist = (0.35f + 0.55f * ((k % 3) / 2f)) * plotW;
                    float kx = sx + (float) Math.cos(ang) * dist;
                    float ky = liftY + (float) Math.sin(ang) * dist * 0.58f;
                    p.setColor(k % 2 == 0 ? 0xe0e894ff : 0xe078e8ff);
                    c.drawCircle(kx, ky, 2.7f, p);
                }
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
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
