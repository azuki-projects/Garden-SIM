package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders the Crop Info & All Mutations popup modal when a planted crop is clicked
 * (via INFO tool, tapping a growing crop, or tapping a locked crop).
 */
public final class CropInfoRenderer {

    public float panelW(int w) { return Math.min(540f, w - 32f); }
    public float panelH(int h) { return Math.min(372f, h - 40f); }
    public float panelX(int w) { return (w - panelW(w)) * 0.5f; }
    public float panelY(int h) { return (h - panelH(h)) * 0.5f; }

    public float closeL, closeT, closeR, closeB;
    public float lockBtnL, lockBtnT, lockBtnR, lockBtnB;
    public float harvestBtnL, harvestBtnT, harvestBtnR, harvestBtnB;
    public float mutListT, mutListB;

    private static List<GardenModels.MutationType> collectMutations(long mask) {
        List<GardenModels.MutationType> list = new ArrayList<>();
        long clean = mask & GardenModels.MUTATION_MASK_ALL;
        if (clean == 0L) return list;
        for (GardenModels.MutationType mt : GardenModels.MutationType.values()) {
            if ((clean & mt.bit()) != 0L) {
                list.add(mt);
            }
        }
        return list;
    }

    public float computeMaxScroll(int h, long mutationsMask) {
        float py = panelY(h);
        float ph = panelH(h);
        float listT = py + 178f;
        float listB = py + ph - 60f;
        float viewH = Math.max(40f, listB - listT);
        List<GardenModels.MutationType> muts = collectMutations(mutationsMask);
        float contentH = Math.max(0f, muts.size() * 34f);
        return Math.max(0f, contentH - viewH);
    }

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, GardenModels.PlotState plot,
                     int w, int h, float scroll, float elapsedSec) {
        if (plot == null || plot.isEmpty()) return;
        GardenModels.CropType ct = GardenModels.CropType.values()[plot.cropIndex];
        long now = System.currentTimeMillis();
        GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
        GardenModels.SprinklerEffect spFx = GardenModels.computePlotSprinklerEffect(
                data.placedSprinklers, plot.col, plot.row, now);
        List<GardenModels.MutationType> muts = collectMutations(plot.mutationsMask);
        double mutMult = GardenModels.MutationType.computeMultiplier(plot.mutationsMask);
        double evSell = GardenModels.computeEventsSellMultiplier(data.activeEvents, weather);
        boolean isSurge = (ct.ordinal() == data.surgeCropIndex);
        float estWeight = (ct.minWeightKg + ct.maxWeightKg) * 0.5f * spFx.weightMultiplier * (plot.fertilized ? 1.18f : 1.0f);
        double estValue = estWeight * ct.pricePerKg * evSell * (isSurge ? 1.35 : 1.0) * mutMult;
        float growSpeed = GardenModels.computeEventsGrowMultiplier(data.activeEvents, weather)
                * spFx.speedMultiplier
                * (plot.watered ? 1.50f : 1.0f)
                * (plot.fertilized ? 1.15f : 1.0f);
        long remMs = plot.isRipe() ? 0L : (long) Math.max(0f, ((1f - plot.progress) * ct.growMs) / Math.max(0.1f, growSpeed));
        long remSec = (remMs + 999L) / 1000L;

        // Backdrop scrim
        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x990b130d);

        float pw = panelW(w), ph = panelH(h);
        float px = panelX(w), py = panelY(h);
        PixelArtDraw.drawWoodPanel(c, p, px, py, px + pw, py + ph, 4f);
        PixelArtDraw.fillRect(c, p, px + 6, py + 6, px + pw - 6, py + 50, 0xff5a3822);

        // Header title + Close X
        String headerTitle = ct.displayName.toUpperCase(Locale.US)
                + (ct.isLimited ? "  [LIMITED]" : "")
                + "  •  PLOT (" + (plot.col + 1) + "," + (plot.row + 1) + ")";
        PixelArtDraw.drawPixelText(c, p, headerTitle, px + 18f, py + 34f, 15.5f,
                ct.isLimited ? 0xffff88e0 : 0xffffe8a2, true, false);

        closeL = px + pw - 46f;
        closeT = py + 10f;
        closeR = px + pw - 10f;
        closeB = py + 46f;
        PixelArtDraw.drawWoodButton(c, p, closeL, closeT, closeR, closeB, true, false);
        PixelArtDraw.drawPixelText(c, p, "X", (closeL + closeR) * 0.5f, closeT + 24f, 15f, 0xffffffff, true, true);

        // Top summary card: 3D Crop preview + Growth + Status badges + Full Stats
        float cardL = px + 14f, cardT = py + 58f, cardR = px + pw - 14f, cardB = py + 150f;
        PixelArtDraw.drawPixelFrame(c, p, cardL, cardT, cardR, cardB,
                0xff223824, 0xff111d13, plot.locked ? 0xffffd859 : 0xff466f47, 0xff172618, 2.5f);

        int stage = plot.progress < 0.35f ? 0 : (plot.progress < 1f ? 1 : 2);
        World3DDraw.drawCrop3D(c, p, kenney, extras, ct, stage,
                cardL + 44f, cardB - 14f, 52f, plot.mutationsMask, elapsedSec, plot.col * 7 + plot.row, plot.isRipe());

        if (plot.locked) {
            PixelArtDraw.drawPadlockIcon(c, p, cardL + 60f, cardT + 8f, 18f, true);
        }

        float sx = cardL + 92f;
        int pct = Math.min(100, Math.round(plot.progress * 100f));
        String stageText = plot.isRipe()
                ? "RIPE! (100%)"
                : String.format(Locale.US, "%s • %d%%  (%d:%02d left)",
                stage == 0 ? "SEED" : "GROWING", pct, remSec / 60L, remSec % 60L);
        PixelArtDraw.drawPixelText(c, p, stageText, sx, cardT + 22f, 13.0f,
                plot.isRipe() ? 0xffffea78 : 0xffc6f59e, true, false);

        // Progress bar
        float barW = Math.max(120f, cardR - sx - 16f);
        PixelArtDraw.fillRect(c, p, sx, cardT + 29f, sx + barW, cardT + 38f, 0xff142116);
        PixelArtDraw.fillRect(c, p, sx + 1, cardT + 30f, sx + 1 + (barW - 2) * Math.min(1f, plot.progress), cardT + 37f,
                plot.isRipe() ? 0xffffd859 : (plot.watered ? 0xff6ee05a : 0xffb8e06c));

        // Status chips line
        String flags = (plot.watered ? "WATERED" : "DRY")
                + (plot.fertilized ? " • FERTILIZED" : "")
                + (plot.locked ? " • LOCKED" : " • UNLOCKED")
                + (spFx.count > 0 ? (" • SPRINKLER x" + spFx.count) : "")
                + (isSurge ? " • SURGE 1.35x" : "");
        PixelArtDraw.drawPixelText(c, p, flags, sx, cardT + 55f, 10.6f,
                plot.locked ? 0xffffdf72 : 0xffd7e8cc, true, false);

        // Weight / Value / Multiplier line
        String statsLine = String.format(Locale.US, "Wt: %.2f–%.2fkg (est %.2fkg) • %s/kg",
                ct.minWeightKg, ct.maxWeightKg, estWeight, GardenModels.formatCoins(ct.pricePerKg));
        PixelArtDraw.drawPixelText(c, p, statsLine, sx, cardT + 71f, 10.6f, 0xffe4efc8, false, false);

        String valLine = "Est. Value: " + GardenModels.formatCoins(estValue)
                + "  •  Total Mult: " + GardenModels.MutationType.formatMultiplier(mutMult)
                + (evSell > 1.01 ? String.format(Locale.US, " (Ev x%.2f)", evSell) : "");
        PixelArtDraw.drawPixelText(c, p, valLine, sx, cardT + 86f, 10.8f, 0xffffe582, true, false);

        // Mutations Header
        PixelArtDraw.drawPixelText(c, p,
                "MUTATIONS (" + muts.size() + ")  —  COMBINED " + GardenModels.MutationType.formatMultiplier(mutMult),
                px + 18f, py + 170f, 12.6f, 0xffa8f57b, true, false);

        // Scrollable ALL Mutations List
        mutListT = py + 178f;
        mutListB = py + ph - 60f;
        PixelArtDraw.drawPixelFrame(c, p, px + 14f, mutListT, px + pw - 14f, mutListB,
                0xff19291b, 0xff0f1910, 0xff3b593c, 0xff142116, 2f);

        float maxScroll = computeMaxScroll(h, plot.mutationsMask);
        float clampedScroll = Math.max(0f, Math.min(maxScroll, scroll));

        c.save();
        c.clipRect(px + 16f, mutListT + 2f, px + pw - 16f, mutListB - 2f);
        if (muts.isEmpty()) {
            PixelArtDraw.drawPixelText(c, p, "No mutations yet — wait for weather or plot events!",
                    (px + pw * 0.5f), (mutListT + mutListB) * 0.5f + 5f, 12.2f, 0xffb8cbb0, false, true);
        } else {
            float yPos = mutListT + 6f - clampedScroll;
            for (int i = 0; i < muts.size(); i++) {
                GardenModels.MutationType mt = muts.get(i);
                float rowB = yPos + 30f;
                if (rowB >= mutListT && yPos <= mutListB) {
                    PixelArtDraw.fillRect(c, p, px + 20f, yPos, px + pw - 32f, rowB,
                            i % 2 == 0 ? 0xff243b27 : 0xff1f3422);
                    PixelArtDraw.strokeRect(c, p, px + 20f, yPos, px + pw - 32f, rowB,
                            World3DDraw.withAlpha(mt.primaryColor, 150), 1.3f);

                    // Color swatch orb
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(mt.primaryColor);
                    c.drawCircle(px + 35f, yPos + 15f, 7f, p);
                    p.setColor(mt.secondaryColor);
                    c.drawCircle(px + 33f, yPos + 13f, 2.6f, p);

                    String mLabel = mt.displayName + " (" + mt.shortTag + ")"
                            + (mt.isLimited ? "  [LIMITED]" : "");
                    PixelArtDraw.drawPixelText(c, p, mLabel, px + 50f, yPos + 20f, 12.4f,
                            mt.isLimited ? 0xffffa6ff : 0xfff5fae8, true, false);

                    String mMultStr = GardenModels.MutationType.formatMultiplier(mt.multiplier);
                    PixelArtDraw.drawPixelText(c, p, mMultStr, px + pw - 42f, yPos + 20f, 12.8f,
                            0xffffea78, true, true);
                }
                yPos += 34f;
            }
        }
        c.restore();

        // Scrollbar thumb if list overflows
        if (maxScroll > 0.5f) {
            float trackT = mutListT + 4f, trackB = mutListB - 4f;
            float trackH = trackB - trackT;
            float thumbH = Math.max(24f, trackH * (trackH / (trackH + maxScroll)));
            float thumbT = trackT + (trackH - thumbH) * (clampedScroll / maxScroll);
            PixelArtDraw.fillRect(c, p, px + pw - 24f, trackT, px + pw - 18f, trackB, 0x66101c11);
            PixelArtDraw.fillRect(c, p, px + pw - 24f, thumbT, px + pw - 18f, thumbT + thumbH, 0xffa8e06c);
        }

        // Footer Buttons: [ LOCK / UNLOCK ]  [ HARVEST (when ripe & unlocked) ]
        float btnT = py + ph - 50f, btnB = py + ph - 12f;
        float gap = 12f;
        float btnW = (pw - 28f - gap) * 0.5f;
        lockBtnL = px + 14f;
        lockBtnT = btnT;
        lockBtnR = lockBtnL + btnW;
        lockBtnB = btnB;
        PixelArtDraw.drawWoodButton(c, p, lockBtnL, lockBtnT, lockBtnR, lockBtnB, plot.locked, false);
        PixelArtDraw.drawPadlockIcon(c, p, lockBtnL + 16f, lockBtnT + 9f, 20f, plot.locked);
        PixelArtDraw.drawPixelText(c, p, plot.locked ? "UNLOCK CROP" : "LOCK CROP",
                (lockBtnL + lockBtnR) * 0.5f + 10f, lockBtnT + 25f, 13.0f,
                plot.locked ? 0xffffea78 : 0xffeef7df, true, true);

        harvestBtnL = lockBtnR + gap;
        harvestBtnT = btnT;
        harvestBtnR = px + pw - 14f;
        harvestBtnB = btnB;
        boolean canHarvest = plot.isRipe() && !plot.locked;
        PixelArtDraw.drawGreenButton(c, p, harvestBtnL, harvestBtnT, harvestBtnR, harvestBtnB, canHarvest);
        String hLabel = plot.locked ? "LOCKED" : (plot.isRipe() ? "HARVEST NOW" : "GROWING (" + pct + "%)");
        PixelArtDraw.drawPixelText(c, p, hLabel,
                (harvestBtnL + harvestBtnR) * 0.5f, harvestBtnT + 25f, 13.0f,
                canHarvest ? 0xfffff8d2 : 0xffb8cbb0, true, true);
    }
}
