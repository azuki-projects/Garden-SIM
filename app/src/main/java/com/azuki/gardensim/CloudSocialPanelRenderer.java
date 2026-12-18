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

    public static final int LB_MODE_LEVEL = 0;
    public static final int LB_MODE_COIN = 1;
    public static final int LB_MODE_KG = 2;

    public void draw(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     int subTab, int lbSortMode, float scrollPx,
                     List<CloudGiftClient.InboxGift> inbox,
                     List<CloudGiftClient.LeaderboardEntry> leaderboard,
                     String recipientId, String recipientPreview,
                     int selectedGiftOpt, int giftSeedIndex, int giftCropBasketIndex,
                     double giftCoinAmount, int giftItemQty,
                     List<CloudGiftClient.GiftDraft> giftBundle,
                     String giftNote, String statusMessage, boolean busy) {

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
        PixelArtDraw.drawPixelText(c, p, "CLOUD, GIFTS & RANKS", x + 18, y + 36, 16.8f, 0xffffe8a4, true, false);

        GardenPanelRenderer.drawPopupHeaderControls(c, p, x + pw, y, ps);

        // 4 Large Sub-tabs: INBOX | SEND GIFT | RANKS | CLOUD ID
        String[] subTitles = {
                inbox.isEmpty() ? "INBOX" : "INBOX(" + inbox.size() + ")",
                giftBundle.isEmpty() ? "SEND GIFT" : "GIFT (" + giftBundle.size() + ")",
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
            PixelArtDraw.drawPixelText(c, p, subTitles[i], tx + tabW * 0.5f, tabY + 26f, 12.2f, 0xfffff2cf, true, true);
        }

        float bodyT = tabY + tabH + 8f;
        float bodyB = y + ph - 36f;

        if (subTab == SUB_INBOX) {
            drawInboxTab(c, p, kenney, extras, data, x, pw, bodyT, bodyB, scrollPx, inbox, busy);
        } else if (subTab == SUB_SEND) {
            drawSendTab(c, p, kenney, extras, data, x, pw, bodyT, bodyB,
                    recipientId, recipientPreview, selectedGiftOpt,
                    giftSeedIndex, giftCropBasketIndex, giftCoinAmount, giftItemQty,
                    giftBundle, giftNote, busy);
        } else if (subTab == SUB_LEADERBOARD) {
            drawLeaderboardTab(c, p, extras, data, x, pw, bodyT, bodyB, lbSortMode, scrollPx, leaderboard, busy);
        } else {
            drawProfileTab(c, p, data, x, pw, bodyT, bodyB, busy);
        }

        PixelArtDraw.fillRect(c, p, x + 12, y + ph - 30, x + pw - 12, y + ph - 10, 0xaa172619);
        String msg = busy ? "CONNECTING TO MONGODB SERVER..." : (statusMessage.isEmpty() ? ("ID: " + data.cloudId + " - READY") : statusMessage);
        PixelArtDraw.drawPixelText(c, p, msg, x + pw * 0.5f, y + ph - 15, 11.2f, 0xffd5efc0, false, true);
        c.restore();
    }

    public float getMaxSocialScroll(int w, int h, int subTab, int itemCount) {
        float ph = Math.min(380f, h - 134f);
        float y = (h - ph) * 0.5f - 8f;
        float bodyT = y + 58f + 40f + 8f;
        float bodyB = y + ph - 36f;
        if (subTab == SUB_INBOX) {
            float listT = bodyT + 42f;
            float rowH = 62f;
            float contentH = itemCount * (rowH + 4f);
            return Math.max(0f, contentH - (bodyB - listT));
        } else if (subTab == SUB_LEADERBOARD) {
            int cap = Math.min(20, itemCount);
            float listT = bodyT + 74f;
            float rowH = 50f;
            float contentH = cap * (rowH + 4f);
            return Math.max(0f, contentH - (bodyB - listT));
        }
        return 0f;
    }

    private void drawInboxTab(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                              GardenPersistence.GameData data, float x, float pw,
                              float bodyT, float bodyB, float scrollPx,
                              List<CloudGiftClient.InboxGift> inbox, boolean busy) {
        PixelArtDraw.drawPixelText(c, p, "MY ID: " + data.cloudId + " (" + data.displayName + ")",
                x + 16, bodyT + 22, 12.5f, 0xffffe599, true, false);

        boolean canClaimAll = !inbox.isEmpty() && !busy;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 252, bodyT, x + pw - 138, bodyT + 36, canClaimAll, !canClaimAll);
        PixelArtDraw.drawPixelText(c, p, "CLAIM ALL", x + pw - 195, bodyT + 23, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 132, bodyT, x + pw - 14, bodyT + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 73, bodyT + 23, 12f, 0xffffffff, true, true);

        float listT = bodyT + 42f;
        if (inbox.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO PENDING GIFTS IN INBOX",
                    x + pw * 0.5f, listT + 66f, 15f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Share your Cloud ID (" + data.cloudId + ") with friends.",
                    x + pw * 0.5f, listT + 92f, 12.2f, 0xffc6e0b8, false, true);
            PixelArtDraw.drawPixelText(c, p, "Gifts sent while you are offline wait here until claimed!",
                    x + pw * 0.5f, listT + 114f, 11.8f, 0xffa8cca0, false, true);
            return;
        }

        float rowH = 62f;
        float step = rowH + 4f;
        float contentH = inbox.size() * step;
        float viewH = bodyB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = x + pw - 32f;

        c.save();
        c.clipRect(x + 12f, listT, x + pw - 28f, bodyB);
        for (int r = 0; r < inbox.size(); r++) {
            float iy = listT + r * step - scroll;
            if (iy + rowH < listT - 4f || iy > bodyB + 4f) continue;
            CloudGiftClient.InboxGift g = inbox.get(r);
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, cardR, iy + rowH,
                    0xff253e27, 0xff132014, 0xff466f47, 0xff192a1a, 2f);

            drawGiftIcon(c, p, kenney, extras, g.giftType, g.cropIndex, g.mutationsMask,
                    x + 22, iy + (rowH - 32f) * 0.5f, 32f);

            PixelArtDraw.drawPixelText(c, p, formatGiftSummary(g), x + 62, iy + rowH * 0.42f, 13f, 0xffffe89e, true, false);
            String fromStr = "From: " + g.senderDisplayName + " (" + g.senderCloudId + ")";
            if (!g.message.isEmpty()) fromStr += " - " + g.message;
            PixelArtDraw.drawPixelText(c, p, fromStr, x + 62, iy + rowH * 0.79f, 10.8f, 0xffcbe2be, false, false);

            PixelArtDraw.drawGreenButton(c, p, cardR - 94, iy + 5, cardR - 6, iy + rowH - 5, !busy);
            PixelArtDraw.drawPixelText(c, p, "CLAIM", cardR - 50, iy + rowH * 0.63f, 12.2f, 0xffffffff, true, true);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, listT, x + pw - 15f, bodyB,
                scroll, maxScroll, viewH, contentH);
    }

    private void drawLeaderboardTab(Canvas c, Paint p, Bitmap extras,
                                    GardenPersistence.GameData data, float x, float pw,
                                    float bodyT, float bodyB, int lbSortMode, float scrollPx,
                                    List<CloudGiftClient.LeaderboardEntry> entries, boolean busy) {
        PixelArtDraw.drawExtraIcon(c, extras, 7, 2, x + 16, bodyT + 2, 26, 26, p);
        String lbTitle = lbSortMode == LB_MODE_COIN
                ? "TOP 20 RICHEST FARMERS"
                : (lbSortMode == LB_MODE_KG ? "TOP 20 HARVEST WEIGHT" : "TOP 20 HIGHEST LEVEL");
        PixelArtDraw.drawPixelText(c, p, lbTitle, x + 48, bodyT + 21, 13.5f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 32, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 21, 12f, 0xffffffff, true, true);

        // 3 Leaderboard mode buttons: TOP LEVEL | TOP COIN | TOP KG
        float modeY = bodyT + 36f;
        float modeH = 32f;
        float modeW = (pw - 36f) / 3f;
        String[] modeLabels = {"TOP LEVEL", "TOP COIN", "TOP KG"};
        for (int i = 0; i < 3; i++) {
            float mx = x + 14f + i * (modeW + 4f);
            if (lbSortMode == i) {
                PixelArtDraw.drawWoodButton(c, p, mx, modeY, mx + modeW, modeY + modeH, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, mx, modeY, mx + modeW, modeY + modeH, false);
            }
            PixelArtDraw.drawPixelText(c, p, modeLabels[i], mx + modeW * 0.5f, modeY + 21f,
                    11.5f, lbSortMode == i ? 0xfffff2a6 : 0xffe6f2dc, true, true);
        }

        float listT = bodyT + 74f;
        if (entries.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "YOUR LOCAL RECORD", x + pw * 0.5f, listT + 38f, 14.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "%s (%s) - LV.%d - %s COINS - %.2f KG",
                            data.displayName, data.cloudId, data.level,
                            GardenModels.formatCoins(data.coins), data.totalKgHarvested),
                    x + pw * 0.5f, listT + 66f, 12.2f, 0xffffffff, true, true);
            PixelArtDraw.drawPixelText(c, p, "Sync to MongoDB and tap REFRESH to view Top 20 global ranks!",
                    x + pw * 0.5f, listT + 96f, 11.5f, 0xffbfe0a8, false, true);
            return;
        }

        int totalCap = Math.min(20, entries.size());
        float rowH = 50f;
        float step = rowH + 4f;
        float contentH = totalCap * step;
        float viewH = bodyB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = x + pw - 32f;

        c.save();
        c.clipRect(x + 12f, listT, x + pw - 28f, bodyB);
        for (int r = 0; r < totalCap; r++) {
            float iy = listT + r * step - scroll;
            if (iy + rowH < listT - 4f || iy > bodyB + 4f) continue;
            CloudGiftClient.LeaderboardEntry e = entries.get(r);
            int displayRank = r + 1;
            boolean isMe = e.cloudId.equalsIgnoreCase(data.cloudId);
            int borderCol = displayRank == 1 ? 0xffffd24a : (displayRank == 2 ? 0xffd5e2ee : (displayRank == 3 ? 0xffe09352 : (isMe ? 0xffa6e570 : 0xff466f47)));
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, cardR, iy + rowH,
                    isMe ? 0xff486b3a : 0xff253e27, 0xff132014,
                    borderCol, 0xff192a1a, 2f);

            if (displayRank <= 3) {
                PixelArtDraw.drawMedalBadge(c, p, displayRank, x + 36, iy + rowH * 0.52f, 30f);
            } else {
                PixelArtDraw.drawPixelText(c, p, "#" + displayRank, x + 36, iy + rowH * 0.62f, 13.5f, 0xffbfe0a8, true, true);
            }

            PixelArtDraw.drawPixelText(c, p, e.displayName + " (" + e.cloudId + ")",
                    x + 62, iy + rowH * 0.43f, 12.5f, 0xffffffff, true, false);

            String subText;
            String mainMetric;
            int metricCol;
            if (lbSortMode == LB_MODE_COIN) {
                subText = String.format(Locale.US, "LV.%d  -  %.1f KG  -  %d PLOTS", e.level, e.totalKg, e.plotCount);
                mainMetric = GardenModels.formatCoins(e.coins);
                metricCol = 0xffffdc64;
            } else if (lbSortMode == LB_MODE_KG) {
                subText = String.format(Locale.US, "LV.%d  -  %s COINS  -  %d PLOTS", e.level, GardenModels.formatCoins(e.coins), e.plotCount);
                mainMetric = String.format(Locale.US, "%.1f KG", e.totalKg);
                metricCol = 0xff94f3ff;
            } else {
                subText = String.format(Locale.US, "%s COINS  -  %.1f KG  -  %d PLOTS", GardenModels.formatCoins(e.coins), e.totalKg, e.plotCount);
                mainMetric = "LV." + e.level;
                metricCol = 0xffa8f578;
            }
            PixelArtDraw.drawPixelText(c, p, subText, x + 62, iy + rowH * 0.80f, 10.6f, 0xffbfe0a8, false, false);
            PixelArtDraw.drawPixelText(c, p, mainMetric, cardR - 54f, iy + rowH * 0.62f, 13.5f, metricCol, true, true);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, listT, x + pw - 15f, bodyB,
                scroll, maxScroll, viewH, contentH);
    }

    private void drawSendTab(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                             GardenPersistence.GameData data, float x, float pw,
                             float bodyT, float bodyB,
                             String recipientId, String recipientPreview,
                             int selectedGiftOpt, int giftSeedIndex, int giftCropBasketIndex,
                             double giftCoinAmount, int giftItemQty,
                             List<CloudGiftClient.GiftDraft> giftBundle,
                             String giftNote, boolean busy) {
        // 1. Recipient Bar
        PixelArtDraw.drawPixelFrame(c, p, x + 14, bodyT, x + pw - 14, bodyT + 42f,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        String recDisplay = recipientId.isEmpty() ? "NO RECIPIENT SET" : recipientId;
        PixelArtDraw.drawPixelText(c, p, "TO: " + recDisplay, x + 22, bodyT + 18, 12.2f, 0xffffe8a4, true, false);
        PixelArtDraw.drawPixelText(c, p, recipientPreview.isEmpty() ? "Pick from Friends or enter Cloud ID!" : recipientPreview,
                x + 22, bodyT + 36, 10.5f, 0xffbfe0a8, false, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 246, bodyT + 4, x + pw - 152, bodyT + 38, !busy);
        PixelArtDraw.drawPixelText(c, p, "FRIENDS", x + pw - 199, bodyT + 25, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 146, bodyT + 4, x + pw - 20, bodyT + 38, true, busy);
        PixelArtDraw.drawPixelText(c, p, "ENTER ID", x + pw - 83, bodyT + 25, 12f, 0xffffffff, true, true);

        // 2. Category Selector Pills: COINS | SEEDS | COMPOST | CROPS
        float optY = bodyT + 47f;
        float optH = 38f;
        float optW = (pw - 40f) / 4f;
        String[] optLabels = {"COINS", "SEEDS", "COMPOST", "CROPS"};
        for (int i = 0; i < 4; i++) {
            float ox = x + 14f + i * (optW + 4f);
            boolean isSel = selectedGiftOpt == i;
            if (isSel) {
                PixelArtDraw.drawWoodButton(c, p, ox, optY, ox + optW, optY + optH, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, ox, optY, ox + optW, optY + optH, false);
            }
            PixelArtDraw.drawPixelText(c, p, optLabels[i], ox + optW * 0.5f, optY + 24f, 12f, 0xfffff2cf, true, true);
        }

        // 3. Item & Quantity Picker Card
        float pickY = optY + optH + 6f;
        float pickH = 66f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, pickY, x + pw - 14, pickY + pickH,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);

        if (selectedGiftOpt == GIFT_OPT_COINS) {
            PixelArtDraw.drawExtraIcon(c, extras, 7, 0, x + 22, pickY + 14, 36, 36, p);
            PixelArtDraw.drawPixelText(c, p, "UNLIMITED COIN SHARE", x + 66, pickY + 26, 12.5f, 0xffffdc64, true, false);
            PixelArtDraw.drawPixelText(c, p, "OWN: " + GardenModels.formatCoins(data.coins) + " COINS (NO LIMIT)", x + 66, pickY + 47, 10.8f, 0xffbfe0a8, false, false);

            // [-] [ AMOUNT (tap to edit) ] [+] [ALL]
            PixelArtDraw.drawWoodButton(c, p, x + pw - 252, pickY + 14, x + pw - 216, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "-", x + pw - 234, pickY + 38, 16f, 0xffffffff, true, true);

            PixelArtDraw.drawPixelFrame(c, p, x + pw - 212, pickY + 14, x + pw - 118, pickY + 52,
                    0xff162417, 0xff0d150e, 0xff4c754d, 0xff182619, 2f);
            PixelArtDraw.drawPixelText(c, p, GardenModels.formatCoins(giftCoinAmount), x + pw - 165, pickY + 33, 12f, 0xffffe582, true, true);
            PixelArtDraw.drawPixelText(c, p, "TAP TO EDIT", x + pw - 165, pickY + 48, 8.8f, 0xff9ec796, false, true);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 114, pickY + 14, x + pw - 78, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "+", x + pw - 96, pickY + 38, 16f, 0xffffffff, true, true);

            PixelArtDraw.drawGreenButton(c, p, x + pw - 74, pickY + 14, x + pw - 22, pickY + 52, data.coins > 0);
            PixelArtDraw.drawPixelText(c, p, "ALL", x + pw - 48, pickY + 37, 11.5f, 0xffffffff, true, true);

        } else if (selectedGiftOpt == GIFT_OPT_SEEDS) {
            GardenModels.CropType[] crops = GardenModels.CropType.values();
            int sIdx = Math.max(0, Math.min(crops.length - 1, giftSeedIndex));
            GardenModels.CropType ct = crops[sIdx];
            int owned = data.seeds[sIdx];

            // [<] [Icon + Crop Name] [>]
            PixelArtDraw.drawWoodButton(c, p, x + 20, pickY + 14, x + 52, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "<", x + 36, pickY + 38, 15f, 0xffffffff, true, true);

            PixelArtDraw.drawCropStage(c, kenney, extras, ct, 4, x + 58, pickY + 15, 34, 34, p);
            PixelArtDraw.drawPixelText(c, p, ct.displayName.toUpperCase(Locale.US), x + 98, pickY + 28, 12.5f, 0xffffffff, true, false);
            PixelArtDraw.drawPixelText(c, p, "OWN: " + owned + " SEEDS", x + 98, pickY + 47, 10.8f, owned > 0 ? 0xffa8f278 : 0xffff9e82, false, false);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 292, pickY + 14, x + pw - 260, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, ">", x + pw - 276, pickY + 38, 15f, 0xffffffff, true, true);

            // [-] [qty] [+] [MAX]
            PixelArtDraw.drawWoodButton(c, p, x + pw - 252, pickY + 14, x + pw - 216, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "-", x + pw - 234, pickY + 38, 16f, 0xffffffff, true, true);

            PixelArtDraw.drawPixelFrame(c, p, x + pw - 212, pickY + 14, x + pw - 118, pickY + 52,
                    0xff162417, 0xff0d150e, 0xff4c754d, 0xff182619, 2f);
            PixelArtDraw.drawPixelText(c, p, "x" + giftItemQty, x + pw - 165, pickY + 33, 12.8f, 0xffffe582, true, true);
            PixelArtDraw.drawPixelText(c, p, "TAP QTY", x + pw - 165, pickY + 48, 8.8f, 0xff9ec796, false, true);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 114, pickY + 14, x + pw - 78, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "+", x + pw - 96, pickY + 38, 16f, 0xffffffff, true, true);

            PixelArtDraw.drawGreenButton(c, p, x + pw - 74, pickY + 14, x + pw - 22, pickY + 52, owned > 0);
            PixelArtDraw.drawPixelText(c, p, "MAX", x + pw - 48, pickY + 37, 11.5f, 0xffffffff, true, true);

        } else if (selectedGiftOpt == GIFT_OPT_COMPOST) {
            PixelArtDraw.drawExtraIcon(c, extras, 5, 0, x + 22, pickY + 14, 36, 36, p);
            PixelArtDraw.drawPixelText(c, p, "RICH COMPOST", x + 66, pickY + 26, 13f, 0xffffe57a, true, false);
            PixelArtDraw.drawPixelText(c, p, "OWN: " + data.fertilizerCount + " IN BAG", x + 66, pickY + 47, 10.8f, 0xffbfe0a8, false, false);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 252, pickY + 14, x + pw - 216, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "-", x + pw - 234, pickY + 38, 16f, 0xffffffff, true, true);

            PixelArtDraw.drawPixelFrame(c, p, x + pw - 212, pickY + 14, x + pw - 118, pickY + 52,
                    0xff162417, 0xff0d150e, 0xff4c754d, 0xff182619, 2f);
            PixelArtDraw.drawPixelText(c, p, "x" + giftItemQty, x + pw - 165, pickY + 33, 12.8f, 0xffffe582, true, true);
            PixelArtDraw.drawPixelText(c, p, "TAP QTY", x + pw - 165, pickY + 48, 8.8f, 0xff9ec796, false, true);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 114, pickY + 14, x + pw - 78, pickY + 52, false, busy);
            PixelArtDraw.drawPixelText(c, p, "+", x + pw - 96, pickY + 38, 16f, 0xffffffff, true, true);

            PixelArtDraw.drawGreenButton(c, p, x + pw - 74, pickY + 14, x + pw - 22, pickY + 52, data.fertilizerCount > 0);
            PixelArtDraw.drawPixelText(c, p, "MAX", x + pw - 48, pickY + 37, 11.5f, 0xffffffff, true, true);

        } else {
            // CROPS selector from Harvest Basket
            if (data.basket.isEmpty()) {
                PixelArtDraw.drawExtraIcon(c, extras, 6, 0, x + 22, pickY + 14, 36, 36, p);
                PixelArtDraw.drawPixelText(c, p, "HARVEST BASKET IS EMPTY", x + 68, pickY + 28, 13f, 0xffffb38a, true, false);
                PixelArtDraw.drawPixelText(c, p, "Harvest ripe crops in your garden first to select and gift them!",
                        x + 68, pickY + 49, 10.8f, 0xffbfe0a8, false, false);
            } else {
                int bIdx = Math.max(0, Math.min(data.basket.size() - 1, giftCropBasketIndex));
                GardenModels.HarvestItem item = data.basket.get(bIdx);

                PixelArtDraw.drawWoodButton(c, p, x + 20, pickY + 14, x + 54, pickY + 52, data.basket.size() > 1, data.basket.size() <= 1);
                PixelArtDraw.drawPixelText(c, p, "<", x + 37, pickY + 38, 15f, 0xffffffff, true, true);

                PixelArtDraw.drawCropStage(c, kenney, extras, item.type, 3, x + 64, pickY + 14, 36, 36, p);
                if (item.mutationsMask != 0) {
                    PixelArtDraw.drawMutationOverlay(c, p, item.mutationsMask, x + 64, pickY + 14, 36, 36, 0f, bIdx);
                }
                String mutNote = item.mutationsMask != 0
                        ? (" [" + GardenModels.MutationType.formatTags(item.mutationsMask, 2) + "]")
                        : "";
                PixelArtDraw.drawPixelText(c, p,
                        String.format(Locale.US, "%s%s - %.2f KG (%s)",
                                item.favorite ? "FAV* " : "",
                                item.type.displayName.toUpperCase(Locale.US), item.weightKg, item.quality.tag),
                        x + 108, pickY + 26, 12.2f, item.favorite ? 0xffffe566 : item.quality.color, true, false);
                PixelArtDraw.drawPixelText(c, p,
                        item.favorite
                                ? "FAVORITED (UNFAV IN STORAGE TO GIFT)"
                                : ("STORAGE " + (bIdx + 1) + "/" + data.basket.size() + mutNote),
                        x + 108, pickY + 48, 10.6f, item.favorite ? 0xffffb38a : 0xffbfe0a8, false, false);

                PixelArtDraw.drawWoodButton(c, p, x + pw - 54, pickY + 14, x + pw - 20, pickY + 52, data.basket.size() > 1, data.basket.size() <= 1);
                PixelArtDraw.drawPixelText(c, p, ">", x + pw - 37, pickY + 38, 15f, 0xffffffff, true, true);
            }
        }

        // 4. Multi-Gift Bundle Bar + Note button
        float bundleY = pickY + pickH + 6f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, bundleY, x + pw - 14, bundleY + 40f,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        String bundleText = giftBundle.isEmpty()
                ? ("BUNDLE: 0 (TAP +ADD FOR MULTI-GIFT)  |  NOTE: \"" + giftNote + "\"")
                : ("BUNDLE (" + giftBundle.size() + " ITEMS READY): " + summarizeBundle(giftBundle));
        PixelArtDraw.drawPixelText(c, p, bundleText, x + 22, bundleY + 25, 10.8f,
                giftBundle.isEmpty() ? 0xffd2eab9 : 0xffffe582, !giftBundle.isEmpty(), false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 238, bundleY + 4, x + pw - 152, bundleY + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "+ ADD", x + pw - 195, bundleY + 24, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 148, bundleY + 4, x + pw - 96, bundleY + 36, false, giftBundle.isEmpty() || busy);
        PixelArtDraw.drawPixelText(c, p, "CLR", x + pw - 122, bundleY + 24, 11f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 92, bundleY + 4, x + pw - 20, bundleY + 36, false, busy);
        PixelArtDraw.drawPixelText(c, p, "NOTE", x + pw - 56, bundleY + 24, 11f, 0xffffffff, true, true);

        // 5. Send Button
        float sendY = bodyB - 42f;
        boolean canSend = !busy && !recipientId.isEmpty();
        PixelArtDraw.drawGreenButton(c, p, x + 24, sendY, x + pw - 24, bodyB, canSend);
        String sendLabel = giftBundle.isEmpty()
                ? "SEND GIFT TO PLAYER INBOX"
                : ("SEND " + giftBundle.size() + " BUNDLED GIFTS TO INBOX");
        PixelArtDraw.drawPixelText(c, p, sendLabel,
                x + pw * 0.5f, sendY + 27f, 14.5f, canSend ? 0xffffffff : 0xff9aa896, true, true);
    }

    private String summarizeBundle(List<CloudGiftClient.GiftDraft> bundle) {
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(3, bundle.size());
        for (int i = 0; i < shown; i++) {
            CloudGiftClient.GiftDraft d = bundle.get(i);
            if (i > 0) sb.append(", ");
            if ("COINS".equals(d.giftType)) sb.append(GardenModels.formatCoins(d.amount)).append(" COINS");
            else if ("COMPOST".equals(d.giftType)) sb.append("Compost x").append((int) Math.round(d.amount));
            else if ("SEEDS".equals(d.giftType)) {
                GardenModels.CropType ct = GardenModels.CropType.values()[d.cropIndex];
                sb.append(ct.displayName).append(" x").append((int) Math.round(d.amount));
            } else {
                GardenModels.CropType ct = GardenModels.CropType.values()[d.cropIndex];
                sb.append(ct.displayName).append(" ").append(String.format(Locale.US, "%.1fkg", d.weightKg));
            }
        }
        if (bundle.size() > 3) sb.append(" +").append(bundle.size() - 3).append(" more");
        return sb.toString();
    }

    private void drawProfileTab(Canvas c, Paint p, GardenPersistence.GameData data,
                                float x, float pw, float bodyT, float bodyB, boolean busy) {
        PixelArtDraw.drawPixelFrame(c, p, x + 14, bodyT, x + pw - 14, bodyT + 60,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p, "AUTO CLOUD ID (UNIQUE KEY)", x + 24, bodyT + 20, 11.2f, 0xffbfe0a8, false, false);
        PixelArtDraw.drawPixelText(c, p, data.cloudId, x + 24, bodyT + 46, 17.5f, 0xffffe57a, true, false);
        PixelArtDraw.drawWoodButton(c, p, x + pw - 140, bodyT + 8, x + pw - 22, bodyT + 52, false, false);
        PixelArtDraw.drawPixelText(c, p, "COPY ID", x + pw - 81, bodyT + 35, 12.2f, 0xffffffff, true, true);

        float nameY = bodyT + 68f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, nameY, x + pw - 14, nameY + 60,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p, "DISPLAY USERNAME (DISPLAY ONLY)", x + 24, nameY + 20, 11.2f, 0xffbfe0a8, false, false);
        PixelArtDraw.drawPixelText(c, p, data.displayName, x + 24, nameY + 46, 16.8f, 0xffffffff, true, false);
        PixelArtDraw.drawWoodButton(c, p, x + pw - 140, nameY + 8, x + pw - 22, nameY + 52, false, busy);
        PixelArtDraw.drawPixelText(c, p, "RENAME", x + pw - 81, nameY + 35, 12.2f, 0xffffffff, true, true);

        PixelArtDraw.drawPixelText(c, p, "MONGODB STATUS: " + data.lastCloudSync,
                x + pw * 0.5f, nameY + 83f, 11.5f, 0xffd2eab9, false, true);

        float btnY = bodyB - 48f;
        float halfW = (pw - 40f) * 0.5f;
        PixelArtDraw.drawGreenButton(c, p, x + 14, btnY, x + 14 + halfW, bodyB, !busy);
        PixelArtDraw.drawPixelText(c, p, "SAVE TO MONGODB", x + 14 + halfW * 0.5f, btnY + 30f, 13.5f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 26 + halfW, btnY, x + pw - 14, bodyB, !busy, busy);
        PixelArtDraw.drawPixelText(c, p, "LOAD FROM CLOUD", x + 26 + halfW + halfW * 0.5f, btnY + 30f, 13.5f, 0xffffffff, true, true);
    }

    private void drawGiftIcon(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                              String giftType, int cropIndex, long mutationsMask, float x, float y, float sz) {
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
            if (mutationsMask != 0) {
                PixelArtDraw.drawMutationOverlay(c, p, mutationsMask, x, y, sz, sz, 0f, cropIndex);
            }
        }
    }

    private String formatGiftSummary(CloudGiftClient.InboxGift g) {
        if ("COINS".equals(g.giftType)) return "+" + GardenModels.formatCoins(g.amount) + " COINS";
        if ("COMPOST".equals(g.giftType)) return "RICH COMPOST x" + ((int) Math.round(g.amount));
        GardenModels.CropType ct = GardenModels.CropType.values()[Math.max(0, Math.min(GardenModels.CropType.values().length - 1, g.cropIndex))];
        if ("SEEDS".equals(g.giftType)) return ct.displayName.toUpperCase(Locale.US) + " SEEDS x" + ((int) Math.round(g.amount));
        String base = String.format(Locale.US, "%s (%.2f KG - %s)", ct.displayName.toUpperCase(Locale.US), g.weightKg, g.quality);
        if (g.mutationsMask != 0) {
            base += " [" + GardenModels.MutationType.formatTags(g.mutationsMask, 2) + "]";
        }
        return base;
    }
}
