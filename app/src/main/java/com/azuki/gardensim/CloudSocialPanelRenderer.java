package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;
import java.util.Locale;

public final class CloudSocialPanelRenderer {
    public static final int SUB_INBOX = 0;
    public static final int SUB_SEND = 1;
    public static final int SUB_LEADERBOARD = 2;
    public static final int SUB_PROFILE = 3;

    public static final int GIFT_OPT_COINS = 0;
    public static final int GIFT_OPT_SEEDS = 1;
    public static final int GIFT_OPT_COMPOST = 2;
    public static final int GIFT_OPT_CROP = 3;

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     int subTab, int scrollOffset,
                     List<CloudGiftClient.InboxGift> inbox,
                     List<CloudGiftClient.LeaderboardEntry> leaderboard,
                     String recipientId, String recipientPreview,
                     int selectedGiftOpt, String giftNote,
                     String statusMessage, boolean busy) {

        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x880c140e);
        float ps = Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
        c.save();
        c.scale(ps, ps, w * 0.5f, h * 0.5f);

        float pw = Math.min(600f, w - 28f);
        float ph = Math.min(380f, h - 134f);
        float x = (w - pw) * 0.5f;
        float y = (h - ph) * 0.5f - 8f;

        PixelArtDraw.drawWoodPanel(c, p, x, y, x + pw, y + ph, 4f);
        PixelArtDraw.fillRect(c, p, x + 8, y + 8, x + pw - 8, y + 52, 0xff70472c);
        PixelArtDraw.drawPixelText(c, p, "CLOUD, GIFTS & RANKS", x + 18, y + 36, 15.5f, 0xffffe8a4, true, false);

        GardenPanelRenderer.drawPopupHeaderControls(c, p, x + pw, y, ps);

        // 4 Large Sub-tabs: INBOX | SEND GIFT | RANKS | CLOUD ID
        String[] subTitles = {
                inbox.isEmpty() ? "INBOX" : "INBOX(" + inbox.size() + ")",
                "SEND GIFT",
                "RANKS",
                "CLOUD ID"
        };
        float tabY = y + 58f;
        float tabH = 40f;
        float tabW = (pw - 40f) / 4f;
        for (int i = 0; i < 4; i++) {
            float tx = x + 14f + i * (tabW + 4f);
            if (subTab == i) {
                PixelArtDraw.drawWoodButton(c, p, tx, tabY, tx + tabW, tabY + tabH, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, tx, tabY, tx + tabW, tabY + tabH, false);
            }
            PixelArtDraw.drawPixelText(c, p, subTitles[i], tx + tabW * 0.5f, tabY + 26f, 11.5f, 0xfffff2cf, true, true);
        }

        float bodyT = tabY + tabH + 8f;
        float bodyB = y + ph - 36f;

        if (subTab == SUB_INBOX) {
            drawInboxTab(c, p, kenney, extras, data, x, pw, bodyT, bodyB, scrollOffset, inbox, busy);
        } else if (subTab == SUB_SEND) {
            drawSendTab(c, p, kenney, extras, data, x, pw, bodyT, bodyB,
                    recipientId, recipientPreview, selectedGiftOpt, giftNote, busy);
        } else if (subTab == SUB_LEADERBOARD) {
            drawLeaderboardTab(c, p, extras, data, x, pw, bodyT, bodyB, scrollOffset, leaderboard, busy);
        } else {
            drawProfileTab(c, p, data, x, pw, bodyT, bodyB, busy);
        }

        PixelArtDraw.fillRect(c, p, x + 12, y + ph - 30, x + pw - 12, y + ph - 10, 0xaa172619);
        String msg = busy ? "CONNECTING TO MONGODB SERVER..." : (statusMessage.isEmpty() ? ("ID: " + data.cloudId + " - READY") : statusMessage);
        PixelArtDraw.drawPixelText(c, p, msg, x + pw * 0.5f, y + ph - 16, 10f, 0xffd5efc0, false, true);
        c.restore();
    }

    private void drawInboxTab(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                              GardenPersistence.GameData data, float x, float pw,
                              float bodyT, float bodyB, int scroll,
                              List<CloudGiftClient.InboxGift> inbox, boolean busy) {
        PixelArtDraw.drawPixelText(c, p, "MY ID: " + data.cloudId + " (" + data.displayName + ")",
                x + 16, bodyT + 22, 12f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 23, 11.5f, 0xffffffff, true, true);

        float listT = bodyT + 42f;
        if (inbox.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO PENDING GIFTS IN INBOX",
                    x + pw * 0.5f, listT + 66f, 14f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Share your Cloud ID (" + data.cloudId + ") with friends.",
                    x + pw * 0.5f, listT + 92f, 11f, 0xffc6e0b8, false, true);
            PixelArtDraw.drawPixelText(c, p, "Gifts sent while you are offline wait here until claimed!",
                    x + pw * 0.5f, listT + 112f, 10.5f, 0xffa8cca0, false, true);
            return;
        }

        int maxVis = 3;
        int start = Math.max(0, Math.min(Math.max(0, inbox.size() - maxVis), scroll));
        float rowH = (bodyB - listT - 8f) / maxVis - 4f;

        for (int idx = 0; idx < maxVis; idx++) {
            int r = start + idx;
            if (r >= inbox.size()) break;
            CloudGiftClient.InboxGift g = inbox.get(r);
            float iy = listT + idx * (rowH + 4f);
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, x + pw - 56, iy + rowH,
                    0xff253e27, 0xff132014, 0xff466f47, 0xff192a1a, 2f);

            drawGiftIcon(c, p, kenney, extras, g.giftType, g.cropIndex, x + 22, iy + (rowH - 32f) * 0.5f, 32f);

            PixelArtDraw.drawPixelText(c, p, formatGiftSummary(g), x + 62, iy + rowH * 0.42f, 12f, 0xffffe89e, true, false);
            String fromStr = "From: " + g.senderDisplayName + " (" + g.senderCloudId + ")";
            if (!g.message.isEmpty()) fromStr += " - " + g.message;
            PixelArtDraw.drawPixelText(c, p, fromStr, x + 62, iy + rowH * 0.78f, 9.5f, 0xffcbe2be, false, false);

            PixelArtDraw.drawGreenButton(c, p, x + pw - 150, iy + 5, x + pw - 62, iy + rowH - 5, !busy);
            PixelArtDraw.drawPixelText(c, p, "CLAIM", x + pw - 106, iy + rowH * 0.63f, 11.5f, 0xffffffff, true, true);
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 10.5f, 0xffffffff, true, true);

        boolean canDown = start < inbox.size() - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 10.5f, 0xffffffff, true, true);
    }

    private void drawLeaderboardTab(Canvas c, Paint p, Bitmap extras,
                                    GardenPersistence.GameData data, float x, float pw,
                                    float bodyT, float bodyB, int scroll,
                                    List<CloudGiftClient.LeaderboardEntry> entries, boolean busy) {
        PixelArtDraw.drawExtraIcon(c, extras, 7, 2, x + 16, bodyT + 2, 28, 28, p);
        PixelArtDraw.drawPixelText(c, p, "GLOBAL HARVEST WEIGHT LEADERBOARD",
                x + 50, bodyT + 22, 12.5f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 34, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 22, 11.5f, 0xffffffff, true, true);

        float listT = bodyT + 40f;
        if (entries.isEmpty()) {
            // Show local player summary card + offline notice
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "YOUR LOCAL RECORD", x + pw * 0.5f, listT + 42f, 13.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "%s (%s) - LV.%d - %.2f KG", data.displayName, data.cloudId, data.level, data.totalKgHarvested),
                    x + pw * 0.5f, listT + 72f, 12.5f, 0xffffffff, true, true);
            PixelArtDraw.drawPixelText(c, p, "Sync to MongoDB and tap REFRESH to view global rankings!",
                    x + pw * 0.5f, listT + 104f, 10.5f, 0xffbfe0a8, false, true);
            return;
        }

        int maxVis = 4;
        int start = Math.max(0, Math.min(Math.max(0, entries.size() - maxVis), scroll));
        float rowH = (bodyB - listT - 8f) / maxVis - 4f;

        for (int idx = 0; idx < maxVis; idx++) {
            int r = start + idx;
            if (r >= entries.size()) break;
            CloudGiftClient.LeaderboardEntry e = entries.get(r);
            float iy = listT + idx * (rowH + 4f);
            boolean isMe = e.cloudId.equalsIgnoreCase(data.cloudId);
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, x + pw - 56, iy + rowH,
                    isMe ? 0xff486b3a : 0xff253e27, 0xff132014,
                    isMe ? 0xffa6e570 : 0xff466f47, 0xff192a1a, 2f);

            int rankCol = e.rank == 1 ? 0xffffdf59 : (e.rank == 2 ? 0xffdbe3ec : (e.rank == 3 ? 0xffe09b5c : 0xffbfe0a8));
            PixelArtDraw.drawPixelText(c, p, "#" + e.rank, x + 36, iy + rowH * 0.63f, 13f, rankCol, true, true);
            PixelArtDraw.drawPixelText(c, p, e.displayName + " (" + e.cloudId + ")",
                    x + 62, iy + rowH * 0.44f, 11.5f, 0xffffffff, true, false);
            PixelArtDraw.drawPixelText(c, p, "LV." + e.level + " - " + e.plotCount + " PLOTS - " + e.coins + "G",
                    x + 62, iy + rowH * 0.80f, 9.5f, 0xffbfe0a8, false, false);
            PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "%.1f KG", e.totalKg),
                    x + pw - 96, iy + rowH * 0.63f, 12.5f, 0xffffe57a, true, true);
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 48, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 30, 10.5f, 0xffffffff, true, true);

        boolean canDown = start < entries.size() - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 50, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 20, 10.5f, 0xffffffff, true, true);
    }

    private void drawSendTab(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                             GardenPersistence.GameData data, float x, float pw,
                             float bodyT, float bodyB,
                             String recipientId, String recipientPreview,
                             int selectedGiftOpt, String giftNote, boolean busy) {
        PixelArtDraw.drawPixelFrame(c, p, x + 14, bodyT, x + pw - 14, bodyT + 50,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        String recDisplay = recipientId.isEmpty() ? "NO RECIPIENT SET" : recipientId;
        PixelArtDraw.drawPixelText(c, p, "TO: " + recDisplay, x + 24, bodyT + 21, 12f, 0xffffe8a4, true, false);
        PixelArtDraw.drawPixelText(c, p, recipientPreview.isEmpty() ? "Works even if player is offline!" : recipientPreview,
                x + 24, bodyT + 40, 9.5f, 0xffbfe0a8, false, false);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 150, bodyT + 5, x + pw - 20, bodyT + 45, true, busy);
        PixelArtDraw.drawPixelText(c, p, "ENTER ID", x + pw - 85, bodyT + 30, 11.5f, 0xffffffff, true, true);

        float optY = bodyT + 58f;
        float optH = 66f;
        float optW = (pw - 40f) / 4f;
        GardenModels.CropType selSeed = GardenModels.CropType.values()[data.selectedSeed];

        for (int i = 0; i < 4; i++) {
            float ox = x + 14f + i * (optW + 4f);
            boolean isSel = selectedGiftOpt == i;
            PixelArtDraw.drawPixelFrame(c, p, ox, optY, ox + optW, optY + optH,
                    isSel ? 0xff496e3b : 0xff243c26, 0xff142116,
                    isSel ? 0xff9ee06f : 0xff446a45, 0xff19291a, 2f);

            float iconX = ox + optW * 0.5f - 14f;
            if (i == GIFT_OPT_COINS) {
                PixelArtDraw.drawExtraIcon(c, extras, 7, 0, iconX, optY + 6, 28, 28, p);
                PixelArtDraw.drawPixelText(c, p, "25 COINS", ox + optW * 0.5f, optY + 51, 10.5f, 0xffffdc64, true, true);
            } else if (i == GIFT_OPT_SEEDS) {
                PixelArtDraw.drawCropStage(c, kenney, extras, selSeed, 4, iconX, optY + 6, 28, 28, p);
                PixelArtDraw.drawPixelText(c, p, selSeed.displayName.toUpperCase(Locale.US) + " x2",
                        ox + optW * 0.5f, optY + 51, 9.5f, 0xffffffff, true, true);
            } else if (i == GIFT_OPT_COMPOST) {
                PixelArtDraw.drawExtraIcon(c, extras, 5, 0, iconX, optY + 6, 28, 28, p);
                PixelArtDraw.drawPixelText(c, p, "COMPOST x1", ox + optW * 0.5f, optY + 51, 9.5f, 0xffffe57a, true, true);
            } else {
                if (!data.basket.isEmpty()) {
                    GardenModels.HarvestItem first = data.basket.get(0);
                    PixelArtDraw.drawCropStage(c, kenney, extras, first.type, 3, iconX, optY + 6, 28, 28, p);
                    PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "%.1fKG CROP", first.weightKg),
                            ox + optW * 0.5f, optY + 51, 9.5f, 0xff9ef27a, true, true);
                } else {
                    PixelArtDraw.drawExtraIcon(c, extras, 6, 0, iconX, optY + 6, 28, 28, p);
                    PixelArtDraw.drawPixelText(c, p, "NO CROP", ox + optW * 0.5f, optY + 51, 9.5f, 0xff8d9c89, true, true);
                }
            }
        }

        float noteY = optY + optH + 8f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, noteY, x + pw - 14, noteY + 38,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p, "NOTE: \"" + giftNote + "\"", x + 24, noteY + 24, 10.5f, 0xffe4f0d8, false, false);
        PixelArtDraw.drawWoodButton(c, p, x + pw - 130, noteY + 4, x + pw - 20, noteY + 34, false, busy);
        PixelArtDraw.drawPixelText(c, p, "EDIT NOTE", x + pw - 75, noteY + 23, 10f, 0xffffffff, true, true);

        float sendY = bodyB - 48f;
        boolean canSend = !busy && !recipientId.isEmpty();
        PixelArtDraw.drawGreenButton(c, p, x + 28, sendY, x + pw - 28, bodyB, canSend);
        PixelArtDraw.drawPixelText(c, p, "SEND GIFT TO PLAYER INBOX",
                x + pw * 0.5f, sendY + 30f, 14f, canSend ? 0xffffffff : 0xff9aa896, true, true);
    }

    private void drawProfileTab(Canvas c, Paint p, GardenPersistence.GameData data,
                                float x, float pw, float bodyT, float bodyB, boolean busy) {
        PixelArtDraw.drawPixelFrame(c, p, x + 14, bodyT, x + pw - 14, bodyT + 60,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p, "AUTO CLOUD ID (UNIQUE KEY)", x + 24, bodyT + 20, 10f, 0xffbfe0a8, false, false);
        PixelArtDraw.drawPixelText(c, p, data.cloudId, x + 24, bodyT + 46, 17f, 0xffffe57a, true, false);
        PixelArtDraw.drawWoodButton(c, p, x + pw - 140, bodyT + 8, x + pw - 22, bodyT + 52, false, false);
        PixelArtDraw.drawPixelText(c, p, "COPY ID", x + pw - 81, bodyT + 35, 11.5f, 0xffffffff, true, true);

        float nameY = bodyT + 68f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, nameY, x + pw - 14, nameY + 60,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p, "DISPLAY USERNAME (DISPLAY ONLY)", x + 24, nameY + 20, 10f, 0xffbfe0a8, false, false);
        PixelArtDraw.drawPixelText(c, p, data.displayName, x + 24, nameY + 46, 16f, 0xffffffff, true, false);
        PixelArtDraw.drawWoodButton(c, p, x + pw - 140, nameY + 8, x + pw - 22, nameY + 52, false, busy);
        PixelArtDraw.drawPixelText(c, p, "RENAME", x + pw - 81, nameY + 35, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawPixelText(c, p, "MONGODB STATUS: " + data.lastCloudSync,
                x + pw * 0.5f, nameY + 82f, 10.5f, 0xffd2eab9, false, true);

        float btnY = bodyB - 48f;
        float halfW = (pw - 40f) * 0.5f;
        PixelArtDraw.drawGreenButton(c, p, x + 14, btnY, x + 14 + halfW, bodyB, !busy);
        PixelArtDraw.drawPixelText(c, p, "SAVE TO MONGODB", x + 14 + halfW * 0.5f, btnY + 30f, 12.5f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 26 + halfW, btnY, x + pw - 14, bodyB, !busy, busy);
        PixelArtDraw.drawPixelText(c, p, "LOAD FROM CLOUD", x + 26 + halfW + halfW * 0.5f, btnY + 30f, 12.5f, 0xffffffff, true, true);
    }

    private void drawGiftIcon(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                              String giftType, int cropIndex, float x, float y, float sz) {
        if ("COINS".equals(giftType)) {
            PixelArtDraw.drawExtraIcon(c, extras, 7, 0, x, y, sz, sz, p);
        } else if ("COMPOST".equals(giftType)) {
            PixelArtDraw.drawExtraIcon(c, extras, 5, 0, x, y, sz, sz, p);
        } else if ("SEEDS".equals(giftType)) {
            GardenModels.CropType ct = GardenModels.CropType.values()[Math.max(0, Math.min(GardenModels.CropType.values().length - 1, cropIndex))];
            PixelArtDraw.drawCropStage(c, kenney, extras, ct, 4, x, y, sz, sz, p);
        } else {
            GardenModels.CropType ct = GardenModels.CropType.values()[Math.max(0, Math.min(GardenModels.CropType.values().length - 1, cropIndex))];
            PixelArtDraw.drawCropStage(c, kenney, extras, ct, 3, x, y, sz, sz, p);
        }
    }

    private String formatGiftSummary(CloudGiftClient.InboxGift g) {
        if ("COINS".equals(g.giftType)) return "+" + g.amount + " COINS";
        if ("COMPOST".equals(g.giftType)) return "RICH COMPOST x" + g.amount;
        GardenModels.CropType ct = GardenModels.CropType.values()[Math.max(0, Math.min(GardenModels.CropType.values().length - 1, g.cropIndex))];
        if ("SEEDS".equals(g.giftType)) return ct.displayName.toUpperCase(Locale.US) + " SEEDS x" + g.amount;
        return String.format(Locale.US, "%s (%.2f KG - %s)", ct.displayName.toUpperCase(Locale.US), g.weightKg, g.quality);
    }
}
