package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Complete 3D oblique-isometric farm world renderer for Garden Sim v5.9.0.
 * Uses a bijective 3D ground projection so all hit-tests match rendered positions precisely,
 * depth-sorts every building, soil plot, crop, prop, sprinkler, animal, and farmer back-to-front,
 * and delegates all weather/event rendering to WorldEvent3DRenderer (zero screen overlays!).
 */
public final class GardenWorldRenderer {
    public float plotW = 70f;
    public float plotH = 54f;
    public float originX = 0f;
    public float originY = 0f;
    public float skewPerRow = -8f;

    public float barnL, barnT, barnR, barnB;
    public float marketL, marketT, marketR, marketB;
    public float standL, standT, standR, standB;

    private static final int GRASS_TILE_TEX = 252;
    private Bitmap grassBackdrop;
    private final Rect grassSrc = new Rect();
    private final Rect grassDst = new Rect();
    private final DashPathEffect sprinklerRadiusDash = new DashPathEffect(new float[]{6f, 7f}, 0f);
    private final List<DepthEntry> depthList = new ArrayList<>();

    private static final class DepthEntry implements Comparable<DepthEntry> {
        final float sortY;
        final int kind; // 0=barn, 1=storage, 2=stand, 3=plot, 4=prop, 5=sprinkler, 6=animal, 7=farmer
        final int index;
        final Object ref;

        DepthEntry(float sortY, int kind, int index, Object ref) {
            this.sortY = sortY;
            this.kind = kind;
            this.index = index;
            this.ref = ref;
        }

        @Override
        public int compareTo(DepthEntry o) {
            int cmp = Float.compare(this.sortY, o.sortY);
            return cmp != 0 ? cmp : Integer.compare(this.kind, o.kind);
        }
    }

    public float gridToScreenX(float gx, float gy) {
        return originX + gx * plotW + (gy - 2.5f) * skewPerRow;
    }

    public float gridToScreenY(float gy) {
        return originY + gy * plotH;
    }

    public float screenToGridY(float sy) {
        return (sy - originY) / Math.max(1f, plotH);
    }

    public float screenToGridX(float sx, float sy) {
        float gy = screenToGridY(sy);
        return (sx - originX - (gy - 2.5f) * skewPerRow) / Math.max(1f, plotW);
    }

    public void computeLayout(int w, int h, float camX, float camY) {
        plotW = Math.max(40f, Math.min(60f, (w - 220f) / 10.9f));
        plotH = Math.max(34f, Math.min(48f, (h - 216f) / 5.2f));
        skewPerRow = -plotW * 0.14f;
        originX = (w - 10f * plotW) * 0.5f + camX;
        originY = 92f + camY;

        float bldgW = 84f;
        float bldgH = 112f;
        barnL = gridToScreenX(-0.45f, 2.2f) - bldgW;
        barnT = gridToScreenY(0.15f);
        barnR = barnL + bldgW;
        barnB = barnT + bldgH;

        marketL = gridToScreenX(10.35f, 1.5f);
        marketT = gridToScreenY(0.08f);
        marketR = marketL + bldgW;
        marketB = marketT + bldgH;

        float standW = 76f;
        float standH = 84f;
        standL = gridToScreenX(10.42f, 4.2f);
        standT = marketB + 26f;
        standR = standL + standW;
        standB = standT + standH;
    }

    public float propSizeGridW() {
        return (Math.min(plotW, plotH) * 0.68f) / Math.max(1f, plotW);
    }

    public float propSizeGridH() {
        return (Math.min(plotW, plotH) * 0.68f) / Math.max(1f, plotH);
    }

    public boolean collidesWithWorld(List<GardenModels.DecorProp> props, int ignorePropIdx,
                                     float gx, float gy, float gw, float gh, boolean blockPlots) {
        float gr = gx + gw;
        float gb = gy + gh;

        float bL = screenToGridX(barnL, barnB) - 0.10f;
        float bT = screenToGridY(barnT) - 0.08f;
        float bR = screenToGridX(barnR + 22f, barnB) + 0.10f;
        float bB = screenToGridY(barnB) + 0.16f;
        if (rectsOverlap(gx, gy, gr, gb, bL, bT, bR, bB)) return true;

        float mL = screenToGridX(marketL, marketB) - 0.10f;
        float mT = screenToGridY(marketT) - 0.08f;
        float mR = screenToGridX(marketR + 18f, marketB) + 0.10f;
        float mB = screenToGridY(marketB) + 0.16f;
        if (rectsOverlap(gx, gy, gr, gb, mL, mT, mR, mB)) return true;

        float sL = screenToGridX(standL, standB) - 0.10f;
        float sT = screenToGridY(standT) - 0.08f;
        float sR = screenToGridX(standR + 12f, standB) + 0.10f;
        float sB = screenToGridY(standB) + 0.28f;
        if (rectsOverlap(gx, gy, gr, gb, sL, sT, sR, sB)) return true;

        if (blockPlots && rectsOverlap(gx, gy, gr, gb, -0.06f, -0.06f, 10.06f, 5.06f)) {
            return true;
        }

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

        bc.drawColor(0xff5b8f38);
        Random r = new Random(202604L);
        int tilePx = 6;
        for (int ty = 0; ty < gh; ty += tilePx) {
            for (int tx = 0; tx < gw; tx += tilePx) {
                int roll = r.nextInt(24);
                if (roll < 4) {
                    bp.setColor(0xff528232);
                    bc.drawRect(tx, ty, tx + tilePx, ty + tilePx, bp);
                } else if (roll == 5 || roll == 6) {
                    bp.setColor(0xff679c40);
                    bc.drawRect(tx, ty, tx + tilePx, ty + tilePx, bp);
                } else if (roll == 7) {
                    bp.setColor(0xff4c782d);
                    bc.drawRect(tx + 1, ty + 1, tx + tilePx - 1, ty + tilePx - 1, bp);
                }
                if (roll >= 8 && roll <= 10) {
                    bp.setColor(0xff436b27);
                    bc.drawRect(tx + 1, ty + 3, tx + 2, ty + 5, bp);
                    bc.drawRect(tx + 4, ty + 2, tx + 5, ty + 5, bp);
                    bp.setColor(0xff84bd55);
                    bc.drawRect(tx + 1, ty + 2, tx + 2, ty + 3, bp);
                    bc.drawRect(tx + 4, ty + 1, tx + 5, ty + 2, bp);
                } else if (roll == 11) {
                    bp.setColor(0xff426e28);
                    bc.drawRect(tx + 1, ty + 2, tx + 4, ty + 4, bp);
                    bp.setColor(0xff72b444);
                    bc.drawRect(tx + 1, ty + 1, tx + 2, ty + 2, bp);
                    bc.drawRect(tx + 3, ty + 1, tx + 4, ty + 2, bp);
                } else if (roll == 12) {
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
        draw(c, p, kenney, extras, data, w, h, camX, camY, 1.0f, elapsedSec,
                selectedPlot, activeTool, activeSlot, draggingPropIdx,
                farmer, animals, phenomena, particles, popups);
    }

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     float camX, float camY, float camZoom, float elapsedSec,
                     int selectedPlot, GardenModels.Tool activeTool,
                     GardenModels.InvSlot activeSlot,
                     int draggingPropIdx,
                     GardenModels.FarmerState farmer,
                     List<GardenModels.AnimalEntity> animals,
                     List<GardenModels.WorldPhenomenon> phenomena,
                     List<GardenModels.Particle> particles,
                     List<GardenModels.FloatingText> popups) {

        computeLayout(w, h, camX, camY);
        long now = System.currentTimeMillis();

        // 1. World-anchored pixel grass meadow backdrop (expanded when zoomed out so edges never clip!)
        ensureGrassBackdrop();
        float tileScreenSz = GRASS_TILE_TEX * 2f;
        float safeZoom = Math.max(0.55f, camZoom);
        float extraX = ((w / safeZoom) - w) * 0.5f + 64f;
        float extraY = ((h / safeZoom) - h) * 0.5f + 64f;
        float minGX = -Math.max(0f, extraX);
        float minGY = -Math.max(0f, extraY);
        float maxGX = w + Math.max(0f, extraX);
        float maxGY = h + Math.max(0f, extraY);
        float offX = ((originX % tileScreenSz) + tileScreenSz) % tileScreenSz;
        float offY = ((originY % tileScreenSz) + tileScreenSz) % tileScreenSz;
        float startY = offY + (float) Math.floor((minGY - offY) / tileScreenSz) * tileScreenSz;
        float startX = offX + (float) Math.floor((minGX - offX) / tileScreenSz) * tileScreenSz;
        for (float gy = startY; gy < maxGY; gy += tileScreenSz) {
            for (float gx = startX; gx < maxGX; gx += tileScreenSz) {
                grassDst.set(Math.round(gx), Math.round(gy),
                        Math.round(gx + tileScreenSz), Math.round(gy + tileScreenSz));
                c.drawBitmap(grassBackdrop, grassSrc, grassDst, p);
            }
        }

        // 2. 3D Extruded Raised Timber Garden Bed Diorama Base (10x5 skewed 3D slab)
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        drawRaisedTimberBed3D(c, p, data, activeTool);

        // 3. Sprinkler ground-projected 3D elliptical radius rings (under crops)
        drawSprinklerRings3D(c, p, data, activeSlot, now);

        // 4. Depth-sorted Painter's Algorithm pass for ALL 3D world entities!
        depthList.clear();
        depthList.add(new DepthEntry(barnB, 0, -1, null));
        depthList.add(new DepthEntry(marketB, 1, -1, null));
        depthList.add(new DepthEntry(standB, 2, -1, null));

        for (int i = 0; i < data.plots.size(); i++) {
            GardenModels.PlotState pl = data.plots.get(i);
            depthList.add(new DepthEntry(gridToScreenY(pl.row + 0.96f), 3, i, pl));
        }
        for (int i = 0; i < data.placedProps.size(); i++) {
            GardenModels.DecorProp pr = data.placedProps.get(i);
            depthList.add(new DepthEntry(gridToScreenY(pr.gridY + propSizeGridH()), 4, i, pr));
        }
        if (data.placedSprinklers != null) {
            for (int i = 0; i < data.placedSprinklers.size(); i++) {
                GardenModels.PlacedSprinkler sp = data.placedSprinklers.get(i);
                if (now < sp.endsAtMs) {
                    depthList.add(new DepthEntry(gridToScreenY(sp.gridY + 0.1f), 5, i, sp));
                }
            }
        }
        for (int i = 0; i < animals.size(); i++) {
            GardenModels.AnimalEntity a = animals.get(i);
            depthList.add(new DepthEntry(gridToScreenY(a.yNorm), 6, i, a));
        }
        depthList.add(new DepthEntry(gridToScreenY(farmer.gridY), 7, -1, farmer));

        Collections.sort(depthList);

        float propSize = Math.min(plotW, plotH) * 0.72f;
        float spSz = Math.min(plotW, plotH) * 0.54f;

        for (int d = 0; d < depthList.size(); d++) {
            DepthEntry e = depthList.get(d);
            switch (e.kind) {
                case 0:
                    World3DDraw.drawBarn3D(c, p, barnL, barnT, barnR, barnB);
                    PixelArtDraw.drawPixelText(c, p, "BARN", (barnL + barnR) * 0.5f, barnB + 17f, 13f, 0xffffe6a6, true, true);
                    break;
                case 1:
                    World3DDraw.drawStorage3D(c, p, kenney, marketL, marketT, marketR, marketB);
                    PixelArtDraw.drawPixelText(c, p, "STORAGE", (marketL + marketR) * 0.5f, marketB + 17f, 13f, 0xffffe6a6, true, true);
                    break;
                case 2:
                    World3DDraw.drawHarvestStand3D(c, p, standL, standT, standR, standB, elapsedSec);
                    PixelArtDraw.drawPixelText(c, p, "HARVEST ALL", (standL + standR) * 0.5f, standB + 16f, 12f, 0xffffea82, true, true);
                    PixelArtDraw.drawPixelText(c, p, "1M COINS", (standL + standR) * 0.5f, standB + 31f, 11.5f, 0xff94f56b, true, true);
                    break;
                case 3:
                    drawPlotCell3D(c, p, kenney, extras, data, (GardenModels.PlotState) e.ref,
                            e.index, selectedPlot, elapsedSec, now);
                    break;
                case 4: {
                    GardenModels.DecorProp pr = (GardenModels.DecorProp) e.ref;
                    float cx = gridToScreenX(pr.gridX + propSizeGridW() * 0.5f, pr.gridY + propSizeGridH());
                    float gy = gridToScreenY(pr.gridY + propSizeGridH());
                    World3DDraw.drawDecorProp3D(c, p, pr.type, cx, gy, propSize, elapsedSec);
                    if (e.index == draggingPropIdx) {
                        PixelArtDraw.strokeRect(c, p, cx - propSize * 0.52f, gy - propSize,
                                cx + propSize * 0.52f, gy + 4f, 0xffffe96b, 2.5f);
                    }
                    break;
                }
                case 5: {
                    GardenModels.PlacedSprinkler sp = (GardenModels.PlacedSprinkler) e.ref;
                    float sx = gridToScreenX(sp.gridX, sp.gridY);
                    float sy = gridToScreenY(sp.gridY);
                    World3DDraw.drawSprinkler3D(c, p, sp.type, sx, sy, spSz, elapsedSec);
                    String rem = sp.formatRemaining(now);
                    PixelArtDraw.fillRect(c, p, sx - 20f, sy + 6f, sx + 20f, sy + 20f, 0x99122229);
                    PixelArtDraw.drawPixelText(c, p, rem, sx, sy + 17f, 9.6f, sp.type.accentColor, true, true);
                    break;
                }
                case 6: {
                    GardenModels.AnimalEntity a = (GardenModels.AnimalEntity) e.ref;
                    float ax = gridToScreenX(a.xNorm, a.yNorm);
                    float ay = gridToScreenY(a.yNorm);
                    World3DDraw.drawAnimal3D(c, p, a, ax, ay, elapsedSec);
                    if (now < a.bubbleUntil) {
                        PixelArtDraw.drawPixelFrame(c, p, ax - 30f, ay - 52f, ax + 30f, ay - 26f,
                                0xfffffae8, 0xff281e19, 0xffffffff, 0xffd7cbb3, 2f);
                        PixelArtDraw.drawPixelText(c, p, a.soundBubble, ax, ay - 34f, 12f, 0xff3b271a, true, true);
                    }
                    break;
                }
                case 7: {
                    float fx = gridToScreenX(farmer.gridX, farmer.gridY);
                    float fy = gridToScreenY(farmer.gridY);
                    World3DDraw.drawFarmer3D(c, p, fx, fy, farmer.walking, farmer.walkPhase,
                            farmer.facingLeft, activeTool, elapsedSec);
                    break;
                }
            }
        }
        p.setAntiAlias(prevAA);

        // 5. ALL 35 World Events & Ambient Weather rendered in 3D ON THE MAP PLOTS (no screen overlays!)
        WorldEvent3DRenderer.drawPlotEvents3D(c, p, this, data, phenomena, elapsedSec);

        // 6. Particles & Floating Popups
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

        // 7. Placement hints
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

    private void drawRaisedTimberBed3D(Canvas c, Paint p, GardenPersistence.GameData data,
                                       GardenModels.Tool activeTool) {
        float pad = 0.16f;
        float tlx = gridToScreenX(-pad, -pad), tly = gridToScreenY(-pad);
        float trx = gridToScreenX(10f + pad, -pad), try_ = gridToScreenY(-pad);
        float brx = gridToScreenX(10f + pad, 5f + pad), bry = gridToScreenY(5f + pad);
        float blx = gridToScreenX(-pad, 5f + pad), bly = gridToScreenY(5f + pad);
        float frameH = 16f;

        // Cast ground shadow of raised timber bed
        World3DDraw.drawQuad(c, p,
                blx + 10f, bly + frameH + 6f,
                brx + 14f, bry + frameH + 6f,
                trx + 14f, try_ + frameH + 4f,
                tlx + 10f, tly + frameH + 4f,
                0x520d190e, 0, 0f);

        // Front & right extruded timber walls
        World3DDraw.drawQuad(c, p, blx, bly, brx, bry, brx, bry + frameH, blx, bly + frameH,
                0xff6f4120, 0xff24140a, 1.8f);
        World3DDraw.drawQuad(c, p, brx, bry, trx, try_, trx, try_ + frameH, brx, bry + frameH,
                0xff4f2d16, 0xff1e1008, 1.8f);

        // Top plank border & dark mossy interior bed
        World3DDraw.drawQuad(c, p, tlx, tly, trx, try_, brx, bry, blx, bly,
                0xff9c6234, 0xff28160c, 2.2f);
        float in = 0.04f;
        World3DDraw.drawQuad(c, p,
                gridToScreenX(-in, -in), gridToScreenY(-in),
                gridToScreenX(10f + in, -in), gridToScreenY(-in),
                gridToScreenX(10f + in, 5f + in), gridToScreenY(5f + in),
                gridToScreenX(-in, 5f + in), gridToScreenY(5f + in),
                0xff426628, 0xff283e18, 1.4f);

        // Four 3D wooden corner posts
        World3DDraw.drawMiniBox(c, p, tlx, tly + 4f, 12f, 18f, 10f, 0xffb37542, 0xff29170b);
        World3DDraw.drawMiniBox(c, p, trx, try_ + 4f, 12f, 18f, 10f, 0xffa66b3a, 0xff29170b);
        World3DDraw.drawMiniBox(c, p, blx, bly + 4f, 12f, 18f, 10f, 0xffb87946, 0xff29170b);
        World3DDraw.drawMiniBox(c, p, brx, bry + 4f, 12f, 18f, 10f, 0xff9a6133, 0xff29170b);

        // Unbuilt fixed plot slot indicators (skewed 3D quads)
        for (int r = GardenModels.GRID_MIN_ROW; r <= GardenModels.GRID_MAX_ROW; r++) {
            for (int col = GardenModels.GRID_MIN_COL; col <= GardenModels.GRID_MAX_COL; col++) {
                if (findPlotAt(data.plots, col, r) != null) continue;
                float m = 0.08f;
                float x1 = gridToScreenX(col + m, r + m), y1 = gridToScreenY(r + m);
                float x2 = gridToScreenX(col + 1f - m, r + m), y2 = gridToScreenY(r + m);
                float x3 = gridToScreenX(col + 1f - m, r + 1f - m), y3 = gridToScreenY(r + 1f - m);
                float x4 = gridToScreenX(col + m, r + 1f - m), y4 = gridToScreenY(r + 1f - m);
                if (activeTool == GardenModels.Tool.BUILD_PLOT) {
                    World3DDraw.drawQuad(c, p, x1, y1, x2, y2, x3, y3, x4, y4, 0x33b5f57b, 0xbce9ff9b, 2.0f);
                    PixelArtDraw.drawPixelText(c, p, "+", (x1 + x3) * 0.5f, (y1 + y3) * 0.5f + 5f, 15f, 0xffe9ff9b, true, true);
                } else {
                    World3DDraw.drawQuad(c, p, x1, y1, x2, y2, x3, y3, x4, y4, 0, 0x383a5c24, 1.2f);
                }
            }
        }
    }

    private void drawPlotCell3D(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                GardenPersistence.GameData data, GardenModels.PlotState plot,
                                int plotIdx, int selectedPlot, float elapsedSec, long now) {
        float m = 0.05f;
        float tlx = gridToScreenX(plot.col + m, plot.row + m);
        float tly = gridToScreenY(plot.row + m);
        float trx = gridToScreenX(plot.col + 1f - m, plot.row + m);
        float try_ = gridToScreenY(plot.row + m);
        float brx = gridToScreenX(plot.col + 1f - m, plot.row + 1f - m);
        float bry = gridToScreenY(plot.row + 1f - m);
        float blx = gridToScreenX(plot.col + m, plot.row + 1f - m);
        float bly = gridToScreenY(plot.row + 1f - m);

        int soilVariant = Math.abs(plot.col * 7 + plot.row * 13);
        World3DDraw.drawSoilPlot3D(c, p, tlx, tly, trx, try_, brx, bry, blx, bly,
                plot.watered, plot.fertilized, soilVariant, elapsedSec, selectedPlot == plotIdx);

        float cx = (tlx + trx + brx + blx) * 0.25f;
        float cy = (tly + try_ + bry + bly) * 0.25f;

        if (plot.hasWeed) {
            World3DDraw.drawShadowOval(c, p, cx, cy + 4f, plotW * 0.25f, plotH * 0.14f, 95);
            PixelArtDraw.drawKenneyTile(c, kenney, 80, cx - plotW * 0.26f, cy - plotH * 0.42f,
                    plotW * 0.52f, plotH * 0.52f, p);
            PixelArtDraw.drawPixelText(c, p, "WEED", cx, bry - 3f, 10.2f, 0xffffdf99, true, true);
        } else if (plot.isEmpty()) {
            PixelArtDraw.drawPixelText(c, p, "+", cx, cy + 6f, 18f, 0xbbffe0a6, true, true);
        } else {
            GardenModels.CropType ct = GardenModels.CropType.values()[plot.cropIndex];
            int stage = (plot.progress < 0.35f) ? 0 : (plot.progress < 1.0f ? 1 : 2);
            float sizeRatio = (stage == 0) ? 0.78f : (stage == 1 ? 0.96f : 1.15f);
            GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                    data.placedSprinklers, plot.col, plot.row, now);
            float spriteSz = Math.min(plotW, plotH) * sizeRatio * spFx.cropVisualScale;
            World3DDraw.drawCrop3D(c, p, kenney, extras, ct, stage,
                    cx, cy + plotH * 0.22f, spriteSz, plot.mutationsMask,
                    elapsedSec, plotIdx + 17, plot.isRipe());

            if (plot.mutationsMask != 0) {
                int mCount = GardenModels.MutationType.count(plot.mutationsMask);
                double mMult = GardenModels.MutationType.computeMultiplier(plot.mutationsMask);
                String badge = mCount + "M " + GardenModels.MutationType.formatMultiplier(mMult);
                PixelArtDraw.fillRect(c, p, tlx + 2f, tly - 10f, tlx + Math.min(plotW - 2f, 52f), tly + 3f, 0xcc181224);
                PixelArtDraw.drawPixelText(c, p, badge, tlx + 4f, tly, 9.0f, 0xffffea78, true, false);
            }

            if (plot.locked) {
                PixelArtDraw.drawPadlockIcon(c, p, trx - 16f, tly - 12f, 16f, true);
            }

            if (plot.isRipe()) {
                int tagColor = (((int) (elapsedSec * 4f + plotIdx)) % 2 == 0) ? 0xffffe566 : 0xffffffff;
                PixelArtDraw.drawPixelText(c, p, "RIPE!", cx, bry + 8f, 11.2f, tagColor, true, true);
            } else {
                float barW = Math.max(24f, plotW - 18f);
                float bx = cx - barW * 0.5f;
                float by = bry - 2f;
                PixelArtDraw.fillRect(c, p, bx, by, bx + barW, by + 5f, 0xcc182419);
                PixelArtDraw.fillRect(c, p, bx + 1, by + 1, bx + 1 + (barW - 2) * plot.progress, by + 4f,
                        plot.watered ? 0xff7ae564 : 0xffb8e06c);
            }
        }
    }

    private void drawSprinklerRings3D(Canvas c, Paint p, GardenPersistence.GameData data,
                                      GardenModels.InvSlot activeSlot, long now) {
        if (data.placedSprinklers == null || data.placedSprinklers.isEmpty()) return;
        int activeCount = 0;
        for (GardenModels.PlacedSprinkler sp : data.placedSprinklers) {
            if (now < sp.endsAtMs) activeCount++;
        }
        if (activeCount == 0) return;
        boolean placing = activeSlot != null && activeSlot.kind == GardenModels.InvKind.SPRINKLER;
        int fillAlpha = (placing && activeCount <= 3) ? 0x07 : 0x00;
        int strokeAlpha = placing
                ? Math.max(32, Math.min(92, 160 / activeCount))
                : Math.max(14, Math.min(46, 80 / activeCount));
        RectF oval = new RectF();
        for (GardenModels.PlacedSprinkler sp : data.placedSprinklers) {
            if (now >= sp.endsAtMs) continue;
            float sx = gridToScreenX(sp.gridX, sp.gridY);
            float sy = gridToScreenY(sp.gridY);
            float rx = sp.type.radiusPlots * plotW;
            float ry = sp.type.radiusPlots * plotH * 0.85f;
            oval.set(sx - rx, sy - ry, sx + rx, sy + ry);
            if (fillAlpha > 0) {
                p.setStyle(Paint.Style.FILL);
                p.setPathEffect(null);
                p.setColor(World3DDraw.withAlpha(sp.type.primaryColor, fillAlpha));
                c.drawOval(oval, p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(placing ? 1.6f : 1.2f);
            p.setPathEffect(sprinklerRadiusDash);
            p.setColor(World3DDraw.withAlpha(sp.type.accentColor, strokeAlpha));
            c.drawOval(oval, p);
        }
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
    }

    public static GardenModels.PlotState findPlotAt(List<GardenModels.PlotState> plots, int col, int row) {
        for (GardenModels.PlotState p : plots) {
            if (p.col == col && p.row == row) return p;
        }
        return null;
    }

    public int hitTestPlotIndex(List<GardenModels.PlotState> plots, float x, float y) {
        int col = hitTestGridCol(x, y);
        int row = hitTestGridRow(y);
        for (int i = 0; i < plots.size(); i++) {
            GardenModels.PlotState ps = plots.get(i);
            if (ps.col == col && ps.row == row) return i;
        }
        return -1;
    }

    public int hitTestGridCol(float x) {
        return (int) Math.floor((x - originX) / Math.max(1f, plotW));
    }

    public int hitTestGridCol(float x, float y) {
        return (int) Math.floor(screenToGridX(x, y));
    }

    public int hitTestGridRow(float y) {
        return (int) Math.floor(screenToGridY(y));
    }

    public int hitTestPropIndex(List<GardenModels.DecorProp> props, float x, float y) {
        float propSize = Math.min(plotW, plotH) * 0.72f;
        for (int i = props.size() - 1; i >= 0; i--) {
            GardenModels.DecorProp pr = props.get(i);
            float cx = gridToScreenX(pr.gridX + propSizeGridW() * 0.5f, pr.gridY + propSizeGridH());
            float gy = gridToScreenY(pr.gridY + propSizeGridH());
            if (x >= cx - propSize * 0.6f && x <= cx + propSize * 0.6f
                    && y >= gy - propSize * 1.05f && y <= gy + 10f) {
                return i;
            }
        }
        return -1;
    }

    public boolean hitTestBarn(float x, float y) {
        return x >= barnL - 4f && x <= barnR + 28f && y >= barnT - 12f && y <= barnB + 12f;
    }

    public boolean hitTestMarket(float x, float y) {
        return x >= marketL - 4f && x <= marketR + 24f && y >= marketT - 12f && y <= marketB + 12f;
    }

    public boolean hitTestHarvestStand(float x, float y) {
        return x >= standL - 6f && x <= standR + 18f && y >= standT - 6f && y <= standB + 32f;
    }

    public boolean hitTestPlotBed(float x, float y) {
        float gx = screenToGridX(x, y);
        float gy = screenToGridY(y);
        return gx >= -0.2f && gx <= 10.2f && gy >= -0.2f && gy <= 5.2f;
    }
}
