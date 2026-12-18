package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;
import java.util.Locale;

public final class AdminPanelRenderer {
    public static final int SUB_CUSTOM_CROP = 0;
    public static final int SUB_SEND_COINS = 1;
    public static final int SUB_LIMITED_SEEDS = 2;
    public static final int SUB_PLAYERS_EVENTS = 3;
    public static final int SUB_ADMIN_ABUSE = 4;

    public float panelX(int w) { return (w - panelW(w)) * 0.5f; }
    public float panelY(int h) { return (h - panelH(h)) * 0.5f - 8f; }
    public float panelW(int w) { return Math.min(600f, w - 28f); }
    public float panelH(int h) { return Math.min(380f, h - 134f); }

    public float computeMaxScroll(int w, int h, int subTab, boolean showAllSeeds,
                                  boolean eventsSubMode, int playerCount) {
        float ph = panelH(h);
        if (subTab == SUB_CUSTOM_CROP) {
            float viewH = (ph - 62f) - 248f;
            int rows = (GardenModels.MutationType.values().length + 2) / 3;
            float contentH = rows * 34f;
            return Math.max(0f, contentH - viewH);
        }
        if (subTab == SUB_LIMITED_SEEDS) {
            float viewH = (ph - 26f) - 174f;
            int count = showAllSeeds
                    ? GardenModels.CropType.values().length
                    : GardenModels.getLimitedSeedCrops().size();
            float contentH = count * 58f;
            return Math.max(0f, contentH - viewH);
        }
        if (subTab == SUB_PLAYERS_EVENTS) {
            float viewH = (ph - 26f) - 174f;
            int count = eventsSubMode ? GardenModels.getRegularEvents().size() : playerCount;
            float contentH = count * 54f;
            return Math.max(0f, contentH - viewH);
        }
        if (subTab == SUB_ADMIN_ABUSE) {
            float viewH = (ph - 24f) - 216f;
            int count = GardenModels.getLimitedAdminEvents().size();
            float contentH = count * 54f;
            return Math.max(0f, contentH - viewH);
        }
        return 0f;
    }

    public boolean getScrollBounds(int w, int h, int subTab, boolean adminUnlocked,
                                   boolean showAllSeeds, boolean eventsSubMode,
                                   int playerCount, float[] out) {
        if (!adminUnlocked) return false;
        float maxS = computeMaxScroll(w, h, subTab, showAllSeeds, eventsSubMode, playerCount);
        if (maxS <= 0.5f) return false;
        float px = panelX(w), py = panelY(h), pw = panelW(w), ph = panelH(h);
        float listT = (subTab == SUB_CUSTOM_CROP) ? (py + 248f)
                : (subTab == SUB_ADMIN_ABUSE ? (py + 216f) : (py + 174f));
        float listB = (subTab == SUB_CUSTOM_CROP) ? (py + ph - 62f)
                : (subTab == SUB_ADMIN_ABUSE ? (py + ph - 24f) : (py + ph - 26f));
        out[0] = px; out[1] = py; out[2] = pw; out[3] = ph;
        out[4] = listT; out[5] = listB; out[6] = maxS;
        return true;
    }

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     boolean adminUnlocked, int subTab, float scrollPx,
                     String recipientId, int cropIdx, float weightKg, int qualityIdx,
                     long mutationsMask, double coinGiftAmount, int seedQty,
                     boolean showAllSeeds, boolean eventsSubMode,
                     List<CloudGiftClient.AdminPlayerSummary> players,
                     String broadcastSender, String broadcastDraft, int abuseDurationSec,
                     String adminStatus, boolean adminBusy) {
        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x8a0b120e);
        float ps = Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
        c.save();
        c.scale(ps, ps, w * 0.5f, h * 0.5f);

        float px = panelX(w), py = panelY(h), pw = panelW(w), ph = panelH(h);
        PixelArtDraw.drawWoodPanel(c, p, px, py, px + pw, py + ph, 4f);
        PixelArtDraw.fillRect(c, p, px + 8, py + 8, px + pw - 8, py + 52, 0xff5a2c6b);
        PixelArtDraw.drawPixelText(c, p,
                adminUnlocked ? "ADMIN PANEL (UNLOCKED)" : "ADMIN PANEL (LOCKED)",
                px + 18, py + 36, 16.2f, 0xffffe5ff, true, false);
        GardenPanelRenderer.drawPopupHeaderControls(c, p, px + pw, py, ps);

        if (!adminUnlocked) {
            drawLockedView(c, p, px, py, pw, ph, adminStatus, adminBusy);
            c.restore();
            return;
        }

        // 1. Sub-tabs (5 tabs)
        String[] tabs = {"CROP GIFT", "COINS", "SEEDS", "PLAYERS", "ABUSE"};
        float tabY = py + 56f, tabH = 34f, tabW = (pw - 44f) / 5f;
        for (int i = 0; i < tabs.length; i++) {
            float tx = px + 14f + i * (tabW + 4f);
            if (subTab == i) {
                PixelArtDraw.drawWoodButton(c, p, tx, tabY, tx + tabW, tabY + tabH, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, tx, tabY, tx + tabW, tabY + tabH, false);
            }
            PixelArtDraw.drawPixelText(c, p, tabs[i], tx + tabW * 0.5f, tabY + 22f, 10.2f,
                    i == SUB_ADMIN_ABUSE ? 0xffffc8ff : 0xfffff2ff, true, true);
        }

        // 2. Recipient & Lock Bar
        float recY = py + 94f, recB = recY + 34f;
        float idR = px + pw - 196f;
        PixelArtDraw.drawPixelFrame(c, p, px + 14f, recY, idR, recB,
                0xff1a2b1d, 0xff0d150f, 0xff80cf65, 0xff162418, 2f);
        String recDisp = (recipientId == null || recipientId.trim().isEmpty())
                ? "TAP TO ENTER CLOUD ID" : ("TO: " + recipientId);
        PixelArtDraw.drawPixelText(c, p, recDisp, px + 22f, recY + 22f, 11.4f, 0xffffea88, true, false);

        PixelArtDraw.drawGreenButton(c, p, px + pw - 190f, recY, px + pw - 134f, recB, true);
        PixelArtDraw.drawPixelText(c, p, "SELF", px + pw - 162f, recY + 22f, 10.6f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, px + pw - 128f, recY, px + pw - 64f, recB, false, false);
        PixelArtDraw.drawPixelText(c, p, "PICK", px + pw - 96f, recY + 22f, 10.6f, 0xffffe599, true, true);

        PixelArtDraw.drawWoodButton(c, p, px + pw - 58f, recY, px + pw - 14f, recB, true, false);
        PixelArtDraw.drawPixelText(c, p, "LOCK", px + pw - 36f, recY + 22f, 10.2f, 0xffffb8c8, true, true);

        if (subTab == SUB_CUSTOM_CROP) {
            drawCustomCropTab(c, p, kenney, extras, data, px, py, pw, ph, scrollPx,
                    cropIdx, weightKg, qualityIdx, mutationsMask, adminBusy);
        } else if (subTab == SUB_SEND_COINS) {
            drawSendCoinsTab(c, p, px, py, pw, coinGiftAmount, adminBusy);
        } else if (subTab == SUB_LIMITED_SEEDS) {
            drawLimitedSeedsTab(c, p, kenney, extras, px, py, pw, ph, scrollPx, seedQty, showAllSeeds, adminBusy);
        } else if (subTab == SUB_PLAYERS_EVENTS) {
            drawPlayersEventsTab(c, p, extras, px, py, pw, ph, scrollPx, eventsSubMode, players, adminBusy);
        } else {
            drawAdminAbuseTab(c, p, data, px, py, pw, ph, scrollPx, broadcastSender, broadcastDraft, abuseDurationSec, adminBusy);
        }

        // Bottom status strip
        String st = adminStatus == null ? "" : adminStatus;
        if (!st.isEmpty()) {
            PixelArtDraw.drawPixelText(c, p, st, px + pw * 0.5f, py + ph - 10f, 10.8f,
                    adminBusy ? 0xff9ee8ff : 0xffffe582, false, true);
        }

        c.restore();
    }

    private void drawLockedView(Canvas c, Paint p, float px, float py, float pw, float ph,
                                String status, boolean busy) {
        PixelArtDraw.drawPixelFrame(c, p, px + 24f, py + 74f, px + pw - 24f, py + ph - 26f,
                0xff22192d, 0xff120c18, 0xffb36be8, 0xff1b1324, 3f);
        PixelArtDraw.drawPixelText(c, p, "SERVER ADMIN AUTHENTICATION",
                px + pw * 0.5f, py + 114f, 15.5f, 0xffffd8ff, true, true);
        PixelArtDraw.drawPixelText(c, p, "Enter the Admin Password configured on the game server",
                px + pw * 0.5f, py + 138f, 12.0f, 0xffdfd4ed, false, true);
        PixelArtDraw.drawPixelText(c, p, "to send custom crops, OP coins, limited seeds, & spawn events.",
                px + pw * 0.5f, py + 156f, 11.6f, 0xffbfb0d4, false, true);

        float btnL = px + 60f, btnR = px + pw - 60f, btnT = py + 182f, btnB = py + 234f;
        PixelArtDraw.drawGreenButton(c, p, btnL, btnT, btnR, btnB, !busy);
        PixelArtDraw.drawPixelText(c, p,
                busy ? "VERIFYING PASSWORD..." : "ENTER PASSWORD & UNLOCK",
                px + pw * 0.5f, btnT + 33f, 14.2f, 0xffffffff, true, true);

        String msg = (status == null || status.isEmpty())
                ? "Password is stored strictly on server.js / env" : status;
        PixelArtDraw.drawPixelText(c, p, msg, px + pw * 0.5f, py + 270f, 11.8f, 0xffffe582, false, true);
    }

    private void drawCustomCropTab(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                   GardenPersistence.GameData data, float px, float py, float pw, float ph,
                                   float scrollPx, int cropIdx, float weightKg, int qualityIdx,
                                   long mutationsMask, boolean busy) {
        GardenModels.CropType[] crops = GardenModels.CropType.values();
        int safeIdx = Math.max(0, Math.min(crops.length - 1, cropIdx));
        GardenModels.CropType ct = crops[safeIdx];

        // Row 1: Crop Picker
        float r1T = py + 132f, r1B = r1T + 42f;
        PixelArtDraw.drawWoodButton(c, p, px + 14f, r1T, px + 50f, r1B, false, false);
        PixelArtDraw.drawPixelText(c, p, "<", px + 32f, r1T + 27f, 16f, 0xffffffff, true, true);

        PixelArtDraw.drawPixelFrame(c, p, px + 54f, r1T, px + pw - 54f, r1B,
                ct.isLimited ? 0xff362247 : 0xff223824, 0xff121e14,
                ct.isLimited ? 0xffd97aff : 0xff5a8f54, 0xff172719, 2f);
        PixelArtDraw.drawCropStage(c, kenney, extras, ct, 3, px + 62f, r1T + 6f, 30f, 30f, p);
        if (mutationsMask != 0L) {
            PixelArtDraw.drawMutationOverlay(c, p, mutationsMask, px + 62f, r1T + 6f, 30f, 30f, 0f, 1);
        }
        String cName = (safeIdx + 1) + "/" + crops.length + " " + ct.displayName.toUpperCase(Locale.US)
                + (ct.isLimited ? " [LIMITED]" : "");
        PixelArtDraw.drawPixelText(c, p, cName, px + 98f, r1T + 19f, 11.8f,
                ct.isLimited ? 0xffffc4ff : 0xffffffff, true, false);
        PixelArtDraw.drawPixelText(c, p, GardenModels.formatCoins(ct.pricePerKg) + "/kg base",
                px + 98f, r1T + 34f, 10.2f, 0xffbfe0a8, false, false);

        PixelArtDraw.drawWoodButton(c, p, px + pw - 50f, r1T, px + pw - 14f, r1B, false, false);
        PixelArtDraw.drawPixelText(c, p, ">", px + pw - 32f, r1T + 27f, 16f, 0xffffffff, true, true);

        // Row 2: Weight + Quality
        float r2T = py + 178f, r2B = r2T + 34f;
        float splitX = px + pw * 0.44f;
        PixelArtDraw.drawPixelFrame(c, p, px + 14f, r2T, splitX - 6f, r2B,
                0xff1a2b1d, 0xff0d150f, 0xff62a858, 0xff162418, 2f);
        PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "WT: %.2f kg (EDIT)", weightKg),
                (px + 14f + splitX - 6f) * 0.5f, r2T + 22f, 11.2f, 0xffffea88, true, true);

        GardenModels.QualityTier[] quals = GardenModels.QualityTier.values();
        GardenModels.QualityTier qt = quals[Math.max(0, Math.min(quals.length - 1, qualityIdx))];
        PixelArtDraw.drawWoodButton(c, p, splitX, r2T, splitX + 34f, r2B, false, false);
        PixelArtDraw.drawPixelText(c, p, "<", splitX + 17f, r2T + 22f, 14f, 0xffffffff, true, true);
        PixelArtDraw.drawPixelFrame(c, p, splitX + 38f, r2T, px + pw - 52f, r2B,
                0xff223824, 0xff121e14, qt.color, 0xff172719, 2f);
        PixelArtDraw.drawPixelText(c, p, qt.tag + " (" + qt.priceMultiplier + "x)",
                (splitX + 38f + px + pw - 52f) * 0.5f, r2T + 22f, 11.2f, qt.color, true, true);
        PixelArtDraw.drawWoodButton(c, p, px + pw - 48f, r2T, px + pw - 14f, r2B, false, false);
        PixelArtDraw.drawPixelText(c, p, ">", px + pw - 31f, r2T + 22f, 14f, 0xffffffff, true, true);

        // Row 3: Mutations Header + Presets
        float r3T = py + 216f, r3B = r3T + 28f;
        int mCount = GardenModels.MutationType.count(mutationsMask);
        double mMult = GardenModels.MutationType.computeMultiplier(mutationsMask);
        PixelArtDraw.drawPixelText(c, p,
                "MUTATIONS: " + mCount + "/35 (" + GardenModels.MutationType.formatMultiplier(mMult) + ")",
                px + 16f, r3T + 19f, 11.2f, 0xff94f3ff, true, false);

        PixelArtDraw.drawWoodButton(c, p, px + pw - 196f, r3T, px + pw - 134f, r3B, true, false);
        PixelArtDraw.drawPixelText(c, p, "OP+LIM", px + pw - 165f, r3T + 19f, 9.8f, 0xffffe599, true, true);
        PixelArtDraw.drawWoodButton(c, p, px + pw - 128f, r3T, px + pw - 74f, r3B, false, false);
        PixelArtDraw.drawPixelText(c, p, "ALL", px + pw - 101f, r3T + 19f, 10f, 0xffffffff, true, true);
        PixelArtDraw.drawWoodButton(c, p, px + pw - 68f, r3T, px + pw - 14f, r3B, false, false);
        PixelArtDraw.drawPixelText(c, p, "CLR", px + pw - 41f, r3T + 19f, 10f, 0xffffb8a2, true, true);

        // Scrollable 3-column Mutation Checklist
        float gridT = py + 248f, gridB = py + ph - 62f;
        float gridR = px + pw - 30f;
        int cols = 3;
        float cellW = (gridR - (px + 14f) - (cols - 1) * 6f) / cols;
        float cellH = 30f, step = 34f;
        GardenModels.MutationType[] allMuts = GardenModels.MutationType.values();
        int rows = (allMuts.length + cols - 1) / cols;
        float contentH = rows * step;
        float viewH = gridB - gridT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));

        c.save();
        c.clipRect(px + 12f, gridT, px + pw - 26f, gridB);
        for (int i = 0; i < allMuts.length; i++) {
            int row = i / cols, col = i % cols;
            float cy = gridT + row * step - scroll;
            if (cy + cellH < gridT - 2f || cy > gridB + 2f) continue;
            float cx = px + 14f + col * (cellW + 6f);
            GardenModels.MutationType m = allMuts[i];
            boolean on = GardenModels.MutationType.has(mutationsMask, m);
            PixelArtDraw.drawPixelFrame(c, p, cx, cy, cx + cellW, cy + cellH,
                    on ? 0xff2b4734 : 0xff19261c, 0xff0e1711,
                    on ? m.primaryColor : 0xff3d5c40, 0xff121c14, 1.8f);
            PixelArtDraw.drawMutationIcon(c, p, m, cx + 4f, cy + 5f, 20f, 0f);
            String label = m.shortTag + " " + GardenModels.MutationType.formatMultiplier(m.multiplier);
            PixelArtDraw.drawPixelText(c, p, label, cx + 27f, cy + 20f, 10.2f,
                    on ? m.primaryColor : 0xffb8cbb4, on, false);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, px + pw - 23f, gridT, px + pw - 15f, gridB,
                scroll, maxScroll, viewH, contentH);

        // Bottom Value Preview + Send Button
        GardenModels.HarvestItem preview = new GardenModels.HarvestItem(ct, weightKg, qt, false, mutationsMask);
        double totalVal = preview.computePrice(data.activeEvents, data.surgeCropIndex);
        float sendT = py + ph - 58f, sendB = sendT + 34f;
        PixelArtDraw.drawPixelText(c, p, "VALUE: " + GardenModels.formatCoins(totalVal),
                px + 16f, sendT + 22f, 12.2f, 0xffffea78, true, false);
        PixelArtDraw.drawGreenButton(c, p, px + pw - 210f, sendT, px + pw - 14f, sendB, !busy);
        PixelArtDraw.drawPixelText(c, p, busy ? "SENDING..." : "SEND CUSTOM CROP",
                px + pw - 112f, sendT + 22f, 11.8f, 0xffffffff, true, true);
    }

    private void drawSendCoinsTab(Canvas c, Paint p, float px, float py, float pw,
                                  double coinGiftAmount, boolean busy) {
        PixelArtDraw.drawPixelFrame(c, p, px + 24f, py + 138f, px + pw - 24f, py + 190f,
                0xff1a2b1d, 0xff0d150f, 0xffffd859, 0xff162418, 2.5f);
        PixelArtDraw.drawPixelText(c, p,
                "COIN GIFT: " + GardenModels.formatCoins(coinGiftAmount) + "  (TAP TO EDIT)",
                px + pw * 0.5f, py + 170f, 14.5f, 0xffffe882, true, true);

        String[] labels = {"100B", "50T", "10QA", "1SX"};
        float btnY = py + 202f, btnB = btnY + 42f;
        float qW = (pw - 54f) / 4f;
        for (int i = 0; i < 4; i++) {
            float bx = px + 18f + i * (qW + 6f);
            PixelArtDraw.drawWoodButton(c, p, bx, btnY, bx + qW, btnB, false, false);
            PixelArtDraw.drawPixelText(c, p, labels[i], bx + qW * 0.5f, btnY + 26f, 13f, 0xffffe599, true, true);
        }

        PixelArtDraw.drawGreenButton(c, p, px + 60f, py + 260f, px + pw - 60f, py + 312f, !busy);
        PixelArtDraw.drawPixelText(c, p,
                busy ? "SENDING COINS..." : ("SEND " + GardenModels.formatCoins(coinGiftAmount) + " COINS"),
                px + pw * 0.5f, py + 292f, 14.2f, 0xffffffff, true, true);
    }

    private void drawLimitedSeedsTab(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                     float px, float py, float pw, float ph, float scrollPx,
                                     int seedQty, boolean showAllSeeds, boolean busy) {
        // Qty controls + Filter Toggle
        float topY = py + 134f, topB = topY + 34f;
        PixelArtDraw.drawWoodButton(c, p, px + 14f, topY, px + 50f, topB, false, false);
        PixelArtDraw.drawPixelText(c, p, "-", px + 32f, topY + 23f, 15f, 0xffffffff, true, true);

        PixelArtDraw.drawPixelFrame(c, p, px + 54f, topY, px + 162f, topB,
                0xff1a2b1d, 0xff0d150f, 0xff62a858, 0xff162418, 2f);
        PixelArtDraw.drawPixelText(c, p, "QTY: " + seedQty, px + 108f, topY + 22f, 11.6f, 0xffffea88, true, true);

        PixelArtDraw.drawWoodButton(c, p, px + 166f, topY, px + 202f, topB, false, false);
        PixelArtDraw.drawPixelText(c, p, "+", px + 184f, topY + 23f, 15f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, px + pw - 210f, topY, px + pw - 14f, topB, !showAllSeeds, false);
        PixelArtDraw.drawPixelText(c, p,
                showAllSeeds ? "SHOWING: ALL 61 SEEDS" : "SHOWING: 5 LIMITED ONLY",
                px + pw - 112f, topY + 22f, 10.6f, 0xffffc4ff, true, true);

        float listT = py + 174f, listB = py + ph - 26f;
        List<GardenModels.CropType> items = showAllSeeds
                ? java.util.Arrays.asList(GardenModels.CropType.values())
                : GardenModels.getLimitedSeedCrops();
        float rowH = 52f, step = 58f;
        float contentH = items.size() * step;
        float viewH = listB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = px + pw - 32f;

        c.save();
        c.clipRect(px + 12f, listT, px + pw - 26f, listB);
        for (int i = 0; i < items.size(); i++) {
            float iy = listT + i * step - scroll;
            if (iy + rowH < listT - 2f || iy > listB + 2f) continue;
            GardenModels.CropType ct = items.get(i);
            PixelArtDraw.drawPixelFrame(c, p, px + 14f, iy, cardR, iy + rowH,
                    ct.isLimited ? 0xff362247 : 0xff223824, 0xff121e14,
                    ct.isLimited ? 0xffd97aff : 0xff5a8f54, 0xff172719, 2f);
            PixelArtDraw.drawCropStage(c, kenney, extras, ct, 4, px + 22f, iy + 9f, 34f, 34f, p);
            PixelArtDraw.drawPixelText(c, p,
                    ct.displayName.toUpperCase(Locale.US) + (ct.isLimited ? " [LIMITED]" : ""),
                    px + 64f, iy + 21f, 12.2f, ct.isLimited ? 0xffffc4ff : 0xffffffff, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "%.0f-%.0fkg • %s/kg", ct.minWeightKg, ct.maxWeightKg,
                            GardenModels.formatCoins(ct.pricePerKg)),
                    px + 64f, iy + 40f, 10.4f, 0xffbfe0a8, false, false);

            PixelArtDraw.drawGreenButton(c, p, cardR - 110f, iy + 7f, cardR - 6f, iy + rowH - 7f, !busy);
            PixelArtDraw.drawPixelText(c, p, "SEND x" + seedQty, cardR - 58f, iy + 31f, 11.2f, 0xffffffff, true, true);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, px + pw - 23f, listT, px + pw - 15f, listB,
                scroll, maxScroll, viewH, contentH);
    }

    private void drawPlayersEventsTab(Canvas c, Paint p, Bitmap extras,
                                      float px, float py, float pw, float ph, float scrollPx,
                                      boolean eventsSubMode,
                                      List<CloudGiftClient.AdminPlayerSummary> players,
                                      boolean busy) {
        float topY = py + 134f, topB = topY + 34f;
        float thirdW = (pw - 40f) / 3f;
        PixelArtDraw.drawWoodButton(c, p, px + 14f, topY, px + 14f + thirdW, topB, !eventsSubMode, false);
        PixelArtDraw.drawPixelText(c, p, "PLAYERS (" + players.size() + ")",
                px + 14f + thirdW * 0.5f, topY + 22f, 10.8f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, px + 20f + thirdW, topY, px + 20f + thirdW * 2f, topB, eventsSubMode, false);
        PixelArtDraw.drawPixelText(c, p, "SPAWN EVENT (30)",
                px + 20f + thirdW * 1.5f, topY + 22f, 10.8f, 0xffffea88, true, true);

        PixelArtDraw.drawGreenButton(c, p, px + 26f + thirdW * 2f, topY, px + pw - 14f, topB, !busy);
        PixelArtDraw.drawPixelText(c, p, eventsSubMode ? "RANDOM OP" : "REFRESH",
                px + 26f + thirdW * 2.5f, topY + 22f, 10.8f, 0xffffffff, true, true);

        float listT = py + 174f, listB = py + ph - 26f;
        float rowH = 48f, step = 54f;
        List<GardenModels.WorldEventType> evs = GardenModels.getRegularEvents();
        int count = eventsSubMode ? evs.size() : players.size();
        float contentH = count * step;
        float viewH = listB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = px + pw - 32f;

        if (!eventsSubMode && players.isEmpty()) {
            PixelArtDraw.drawPixelText(c, p, "No players loaded — tap PLAYERS or REFRESH!",
                    px + pw * 0.5f, listT + 44f, 12.2f, 0xffbfe0a8, false, true);
            return;
        }

        c.save();
        c.clipRect(px + 12f, listT, px + pw - 26f, listB);
        for (int i = 0; i < count; i++) {
            float iy = listT + i * step - scroll;
            if (iy + rowH < listT - 2f || iy > listB + 2f) continue;

            if (eventsSubMode) {
                int evIdx = evs.size() - 1 - i; // Show Genesis & newest OP events first!
                GardenModels.WorldEventType et = evs.get(evIdx);
                PixelArtDraw.drawPixelFrame(c, p, px + 14f, iy, cardR, iy + rowH,
                        0xff22362a, 0xff121e14, et.mutation.primaryColor, 0xff18261e, 2f);
                PixelArtDraw.drawMutationIcon(c, p, et.mutation, px + 22f, iy + 8f, 32f, 0f);
                PixelArtDraw.drawPixelText(c, p,
                        et.label + " (" + GardenModels.MutationType.formatMultiplier(et.mutation.multiplier) + ")",
                        px + 62f, iy + 20f, 11.8f, et.mutation.primaryColor, true, false);
                PixelArtDraw.drawPixelText(c, p, et.effectText, px + 62f, iy + 38f, 9.8f, 0xffd2eab9, false, false);
                PixelArtDraw.drawGreenButton(c, p, cardR - 92f, iy + 6f, cardR - 6f, iy + rowH - 6f, true);
                PixelArtDraw.drawPixelText(c, p, "SPAWN", cardR - 49f, iy + 29f, 11.4f, 0xffffffff, true, true);
            } else {
                CloudGiftClient.AdminPlayerSummary pl = players.get(i);
                PixelArtDraw.drawPixelFrame(c, p, px + 14f, iy, cardR, iy + rowH,
                        0xff223824, 0xff121e14, 0xff5a8f54, 0xff172719, 2f);
                PixelArtDraw.drawExtraIcon(c, extras, 6, 0, px + 22f, iy + 10f, 28f, 28f, p);
                PixelArtDraw.drawPixelText(c, p,
                        pl.displayName + " (" + pl.cloudId + ")",
                        px + 56f, iy + 20f, 12.2f, 0xffffffff, true, false);
                PixelArtDraw.drawPixelText(c, p,
                        "Lv." + pl.level + " • " + GardenModels.formatCoins(pl.coins) + " coins • "
                                + String.format(Locale.US, "%.1fkg", pl.totalKg),
                        px + 56f, iy + 38f, 10.2f, 0xffbfe0a8, false, false);
                PixelArtDraw.drawGreenButton(c, p, cardR - 92f, iy + 6f, cardR - 6f, iy + rowH - 6f, true);
                PixelArtDraw.drawPixelText(c, p, "SELECT", cardR - 49f, iy + 29f, 11.2f, 0xffffffff, true, true);
            }
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, px + pw - 23f, listT, px + pw - 15f, listB,
                scroll, maxScroll, viewH, contentH);
    }

    private void drawAdminAbuseTab(Canvas c, Paint p, GardenPersistence.GameData data,
                                   float px, float py, float pw, float ph, float scrollPx,
                                   String broadcastSender, String broadcastDraft, int abuseDurationSec,
                                   boolean busy) {
        // Row 1: Compact On-Screen Global Chat ("Dan: <message>")
        float r1T = py + 132f, r1B = r1T + 36f;
        String sender = (broadcastSender == null || broadcastSender.trim().isEmpty()) ? "Dan" : broadcastSender.trim();
        PixelArtDraw.drawWoodButton(c, p, px + 14f, r1T, px + 114f, r1B, false, false);
        PixelArtDraw.drawPixelText(c, p, "AS: " + sender, px + 64f, r1T + 22f, 10.6f, 0xffffea88, true, true);

        PixelArtDraw.drawPixelFrame(c, p, px + 118f, r1T, px + pw - 88f, r1B,
                0xff1c1428, 0xff0d0914, 0xffc87cff, 0xff161020, 2f);
        String msgShow = (broadcastDraft == null || broadcastDraft.trim().isEmpty())
                ? "TAP TO TYPE ON-SCREEN CHAT..."
                : (sender + ": " + broadcastDraft.trim());
        PixelArtDraw.drawPixelText(c, p, msgShow, px + 126f, r1T + 22f, 10.6f,
                (broadcastDraft == null || broadcastDraft.trim().isEmpty()) ? 0xffb8a8d0 : 0xfff8f0ff,
                false, false);

        PixelArtDraw.drawGreenButton(c, p, px + pw - 82f, r1T, px + pw - 14f, r1B, !busy);
        PixelArtDraw.drawPixelText(c, p, "SEND", px + pw - 48f, r1T + 22f, 11.0f, 0xffffffff, true, true);

        // Row 2: Timer Presets + Custom + END ALL EVENTS
        float r2T = py + 174f, r2B = r2T + 34f;
        int[] presetSecs = {30, 60, 180, 300};
        String[] presetLbl = {"30s", "1m", "3m", "5m"};
        float btnW = 48f;
        for (int i = 0; i < 4; i++) {
            float bx = px + 14f + i * (btnW + 4f);
            boolean sel = abuseDurationSec == presetSecs[i];
            PixelArtDraw.drawWoodButton(c, p, bx, r2T, bx + btnW, r2B, sel, false);
            PixelArtDraw.drawPixelText(c, p, presetLbl[i], bx + btnW * 0.5f, r2T + 21f, 10.4f,
                    sel ? 0xffffea78 : 0xffffffff, true, true);
        }
        float customL = px + 14f + 4 * (btnW + 4f);
        float endL = px + pw - 148f;
        PixelArtDraw.drawWoodButton(c, p, customL, r2T, endL - 6f, r2B, false, false);
        PixelArtDraw.drawPixelText(c, p, "TIME: " + abuseDurationSec + "s",
                (customL + endL - 6f) * 0.5f, r2T + 21f, 10.4f, 0xff9ee8ff, true, true);

        PixelArtDraw.drawWoodButton(c, p, endL, r2T, px + pw - 14f, r2B, true, busy);
        PixelArtDraw.drawPixelText(c, p, "END ALL (" + data.activeEvents.size() + ")",
                (endL + px + pw - 14f) * 0.5f, r2T + 21f, 10.6f, 0xffff8888, true, true);

        // Scrollable 5 Limited Admin-Abuse Plot Events
        float listT = py + 216f, listB = py + ph - 24f;
        float rowH = 48f, step = 54f;
        List<GardenModels.WorldEventType> limEvs = GardenModels.getLimitedAdminEvents();
        float contentH = limEvs.size() * step;
        float viewH = listB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = px + pw - 32f;

        c.save();
        c.clipRect(px + 12f, listT, px + pw - 26f, listB);
        for (int i = 0; i < limEvs.size(); i++) {
            float iy = listT + i * step - scroll;
            if (iy + rowH < listT - 2f || iy > listB + 2f) continue;
            GardenModels.WorldEventType et = limEvs.get(i);
            PixelArtDraw.drawPixelFrame(c, p, px + 14f, iy, cardR, iy + rowH,
                    0xff2e1938, 0xff140a1a, et.mutation.primaryColor, 0xff22102b, 2f);
            PixelArtDraw.drawMutationIcon(c, p, et.mutation, px + 22f, iy + 8f, 32f, 0f);
            PixelArtDraw.drawPixelText(c, p,
                    "[LIMITED] " + et.label + " (" + GardenModels.MutationType.formatMultiplier(et.mutation.multiplier) + ")",
                    px + 62f, iy + 20f, 11.4f, et.mutation.primaryColor, true, false);
            PixelArtDraw.drawPixelText(c, p, et.effectText, px + 62f, iy + 38f, 9.8f, 0xffe8d2ff, false, false);
            PixelArtDraw.drawGreenButton(c, p, cardR - 92f, iy + 6f, cardR - 6f, iy + rowH - 6f, !busy);
            PixelArtDraw.drawPixelText(c, p, "SPAWN", cardR - 49f, iy + 29f, 11.2f, 0xffffffff, true, true);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, px + pw - 23f, listT, px + pw - 15f, listB,
                scroll, maxScroll, viewH, contentH);
    }
}
