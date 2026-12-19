package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.Locale;

public final class GardenPanelRenderer {
    public static final int TAB_GARDEN = 0;
    public static final int TAB_SHOP = 1;
    public static final int TAB_MARKET = 2;
    public static final int TAB_BAG = 3;
    public static final int TAB_FARM = 4;
    public static final int PANEL_QUESTS = 5;
    public static final int PANEL_ALMANAC = 6;
    public static final int PANEL_CREDITS = 7;
    public static final int PANEL_SOCIAL = 8;
    public static final int PANEL_SETTINGS = 9;
    public static final int PANEL_FRIENDS = 10;
    public static final int PANEL_CHAT = 11;
    public static final int PANEL_EVENTS = 12;
    public static final int PANEL_ADMIN = 13;

    public static final int SHOP_SUB_SEEDS = 0;
    public static final int SHOP_SUB_SPRINKLERS = 1;
    public static final int SHOP_SUB_DECOR = 2;
    public static final int SHOP_SUB_SUPPLIES = 3;

    // Top bar interactive areas (in scaled top-bar virtual coordinates)
    public float chatBtnL, chatBtnT, chatBtnR, chatBtnB;
    public float friendsBtnL, friendsBtnT, friendsBtnR, friendsBtnB;
    public float inboxBtnL, inboxBtnT, inboxBtnR, inboxBtnB;
    public float questBtnL, questBtnT, questBtnR, questBtnB;
    public float almanacBtnL, almanacBtnT, almanacBtnR, almanacBtnB;
    public float scaleBtnL, scaleBtnT, scaleBtnR, scaleBtnB;
    public float updateBtnL, updateBtnT, updateBtnR, updateBtnB;
    public float settingsBtnL, settingsBtnT, settingsBtnR, settingsBtnB;
    public float weatherBtnL, weatherBtnT, weatherBtnR, weatherBtnB;

    public float navTopY = 0f;
    public float toolStripTopY = 0f;
    public float hotbarStartX = 0f;
    public float hotbarSlotW = 54f;
    public float dockToolW = 50f;
    public float dockWCache = 620f;
    public float lockBtnL, lockBtnT, lockBtnR, lockBtnB;
    public float zoomSliderL, zoomSliderT, zoomSliderR, zoomSliderB;
    public float zoomTrackT, zoomTrackB;
    public float zoomResetL, zoomResetT, zoomResetR, zoomResetB;

    public float panelX(int w) { return (w - panelW(w)) * 0.5f; }
    public float panelY(int h) { return (h - panelH(h)) * 0.5f - 6f; }
    public float panelW(int w) { return Math.min(600f, w - 28f); }
    public float panelH(int h) { return Math.min(380f, h - 134f); }

    public static void drawPopupHeaderControls(Canvas c, Paint p, float rightX, float topY, float popupScale) {
        // [ - ] [ 1.0x ] [ + ] [ X ]
        float btnT = topY + 10f;
        float btnB = topY + 48f;
        float midY = topY + 35f;

        PixelArtDraw.drawGreenButton(c, p, rightX - 178f, btnT, rightX - 144f, btnB, popupScale > 0.76f);
        PixelArtDraw.drawPixelText(c, p, "-", rightX - 161f, midY, 16f, 0xffffffff, true, true);

        PixelArtDraw.drawPixelFrame(c, p, rightX - 140f, btnT, rightX - 96f, btnB,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "%.1fx", popupScale),
                rightX - 118f, midY - 1f, 10.5f, 0xffffe582, true, true);

        PixelArtDraw.drawGreenButton(c, p, rightX - 92f, btnT, rightX - 58f, btnB, popupScale < 1.29f);
        PixelArtDraw.drawPixelText(c, p, "+", rightX - 75f, midY, 16f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, rightX - 54f, btnT, rightX - 10f, btnB, true, false);
        PixelArtDraw.drawPixelText(c, p, "X", rightX - 32f, midY, 16f, 0xffffffff, true, true);
    }

    public void drawHudAndNav(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                              GardenPersistence.GameData data, int w, int h,
                              int activePanel, GardenModels.Tool activeTool,
                              GardenModels.InvSlot activeSlot,
                              float basketWeightKg, float maxBasketKg,
                              int pendingGiftCount, int pendingFriendReqCount,
                              boolean hasUnreadChat, boolean updateAvailable) {
        float ms = Math.max(0.75f, Math.min(1.30f, data.mainUiScale));
        float vw = w / ms;

        // --- TOP BAR (scaled from top-left) ---
        c.save();
        c.scale(ms, ms, 0f, 0f);

        // 1. Top-Left Farm Plaque (Level + XP + Plots/50)
        float leftW = Math.min(168f, vw * 0.21f);
        PixelArtDraw.drawWoodPanel(c, p, 8, 6, 8 + leftW, 74, 3f);
        PixelArtDraw.drawPixelText(c, p, "GARDEN LV." + data.level, 18, 29, 13.2f, 0xffffe8a2, true, false);

        int xpNeeded = GardenModels.xpForNextLevel(data.level);
        float xpFrac = Math.min(1f, data.xp / (float) xpNeeded);
        PixelArtDraw.fillRect(c, p, 18, 36, leftW - 4, 46, 0xff162217);
        PixelArtDraw.fillRect(c, p, 19, 37, 19 + Math.max(4f, (leftW - 24f) * xpFrac), 45, 0xff81d958);
        PixelArtDraw.drawPixelText(c, p, "XP " + data.xp + "/" + xpNeeded + " - " + data.plots.size() + "/50P",
                18, 63, 10.2f, 0xffd0e8bc, false, false);

        // Multi-Event / Weather pill with End Timer
        long nowMs = System.currentTimeMillis();
        weatherBtnL = 8 + leftW + 4;
        weatherBtnT = 6;
        weatherBtnR = weatherBtnL + 96;
        weatherBtnB = 74;
        PixelArtDraw.drawWoodPanel(c, p, weatherBtnL, weatherBtnT, weatherBtnR, weatherBtnB, 3f);
        if (data.activeEvents != null && !data.activeEvents.isEmpty()) {
            GardenModels.ActiveEvent firstEv = data.activeEvents.get(0);
            long minEnd = Long.MAX_VALUE;
            GardenModels.ActiveEvent soonest = firstEv;
            for (GardenModels.ActiveEvent ev : data.activeEvents) {
                if (ev.endsAtMs < minEnd) {
                    minEnd = ev.endsAtMs;
                    soonest = ev;
                }
            }
            PixelArtDraw.drawExtraIcon(c, extras, firstEv.type.iconCol, 1, weatherBtnL + 4, weatherBtnT + 14, 20, 20, p);
            String topLbl = data.activeEvents.size() > 1
                    ? (data.activeEvents.size() + " EVENTS")
                    : firstEv.type.label;
            if (topLbl.length() > 8) topLbl = topLbl.substring(0, 8);
            PixelArtDraw.drawPixelText(c, p, topLbl, weatherBtnL + 26, weatherBtnT + 27, 9.8f, 0xffffea82, true, false);
            PixelArtDraw.drawPixelText(c, p, "END " + soonest.formatRemaining(nowMs),
                    weatherBtnL + 26, weatherBtnT + 46, 9.8f, 0xff9ef7b0, true, false);
            PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "x%.1f SPD",
                    GardenModels.computeEventsGrowMultiplier(data.activeEvents, null)),
                    weatherBtnL + 26, weatherBtnT + 62, 9.2f, 0xffbdeeff, false, false);
        } else {
            GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
            long nextSec = Math.max(0L, (data.nextEventSpawnAt - nowMs + 999L) / 1000L);
            String nextStr = String.format(Locale.US, "%d:%02d", nextSec / 60L, nextSec % 60L);
            PixelArtDraw.drawExtraIcon(c, extras, weather.iconCol, 1, weatherBtnL + 4, weatherBtnT + 16, 20, 20, p);
            PixelArtDraw.drawPixelText(c, p, "CALM", weatherBtnL + 27, weatherBtnT + 29, 10.2f, 0xfffff0bf, true, false);
            PixelArtDraw.drawPixelText(c, p, "NEXT " + nextStr, weatherBtnL + 27, weatherBtnT + 50, 9.6f, 0xffb9e59e, false, false);
        }

        // 2. Top-Right Utility Buttons: CHAT | FRIENDS | INBOX | QUEST | ALMANAC | SCALE | UPD | SETTINGS
        float rightEnd = vw - 8f;
        float gap = 4f;
        float minStatusW = 154f;
        float reservedLeft = weatherBtnR + gap + minStatusW + gap;
        float availRight = Math.max(320f, rightEnd - reservedLeft);
        float btnW = Math.max(42f, Math.min(60f, (availRight - 7f * gap - 4f) / 8f));
        float scaleW = btnW + 4f;
        boolean wideLabels = btnW >= 48f;

        settingsBtnR = rightEnd;
        settingsBtnL = settingsBtnR - btnW;
        settingsBtnT = 6f;
        settingsBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, settingsBtnL, settingsBtnT, settingsBtnR, settingsBtnB, 3f);
        PixelArtDraw.drawSettingsIcon(c, p, settingsBtnL + (btnW - 24f) * 0.5f, settingsBtnT + 10f, 24f);
        PixelArtDraw.drawPixelText(c, p, "SET", settingsBtnL + btnW * 0.5f, settingsBtnB - 9f, 10f, 0xffffe599, true, true);

        updateBtnR = settingsBtnL - gap;
        updateBtnL = updateBtnR - btnW;
        updateBtnT = 6f;
        updateBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, updateBtnL, updateBtnT, updateBtnR, updateBtnB, 3f);
        float ux = updateBtnL + (btnW - 20f) * 0.5f, uy = updateBtnT + 10f;
        PixelArtDraw.fillRect(c, p, ux + 8f, uy + 2f, ux + 12f, uy + 18f, updateAvailable ? 0xff94f56b : 0xffbde6ff);
        PixelArtDraw.fillRect(c, p, ux + 4f, uy + 6f, ux + 16f, uy + 10f, updateAvailable ? 0xff94f56b : 0xffbde6ff);
        PixelArtDraw.fillRect(c, p, ux + 2f, uy + 19f, ux + 18f, uy + 22f, 0xffffe582);
        PixelArtDraw.drawPixelText(c, p, "UPD", updateBtnL + btnW * 0.5f, updateBtnB - 9f, 10f,
                updateAvailable ? 0xff94f56b : 0xffd7f0ff, true, true);
        if (updateAvailable) {
            PixelArtDraw.fillRect(c, p, updateBtnR - 11, updateBtnT + 5, updateBtnR - 4, updateBtnT + 12, 0xffff5544);
        }

        scaleBtnR = updateBtnL - gap;
        scaleBtnL = scaleBtnR - scaleW;
        scaleBtnT = 6f;
        scaleBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, scaleBtnL, scaleBtnT, scaleBtnR, scaleBtnB, 3f);
        PixelArtDraw.drawScaleIcon(c, p, scaleBtnL + (scaleW - 24f) * 0.5f, scaleBtnT + 10f, 24f);
        PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "%.1fx", ms),
                scaleBtnL + scaleW * 0.5f, scaleBtnB - 9f, 10.2f, 0xffa8f278, true, true);

        almanacBtnR = scaleBtnL - gap;
        almanacBtnL = almanacBtnR - btnW;
        almanacBtnT = 6f;
        almanacBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, almanacBtnL, almanacBtnT, almanacBtnR, almanacBtnB, 3f);
        PixelArtDraw.drawExtraIcon(c, extras, 5, 1, almanacBtnL + (btnW - 24f) * 0.5f, almanacBtnT + 10f, 24, 24, p);
        PixelArtDraw.drawPixelText(c, p, "BOOK", almanacBtnL + btnW * 0.5f, almanacBtnB - 9f, 10f, 0xfff5e9c2, true, true);

        questBtnR = almanacBtnL - gap;
        questBtnL = questBtnR - btnW;
        questBtnT = 6f;
        questBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, questBtnL, questBtnT, questBtnR, questBtnB, 3f);
        PixelArtDraw.drawExtraIcon(c, extras, 4, 1, questBtnL + (btnW - 24f) * 0.5f, questBtnT + 10f, 24, 24, p);
        PixelArtDraw.drawPixelText(c, p, "TASK", questBtnL + btnW * 0.5f, questBtnB - 9f, 10f, 0xffe4efc8, true, true);
        GardenModels.FarmQuest activeQ = GardenModels.QUEST_POOL[data.questIndex];
        if (data.questProgress >= activeQ.targetAmount) {
            PixelArtDraw.fillRect(c, p, questBtnR - 11, questBtnT + 5, questBtnR - 4, questBtnT + 12, 0xffffd84d);
        }

        inboxBtnR = questBtnL - gap;
        inboxBtnL = inboxBtnR - btnW;
        inboxBtnT = 6f;
        inboxBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, inboxBtnL, inboxBtnT, inboxBtnR, inboxBtnB, 3f);
        PixelArtDraw.drawEnvelopeIcon(c, p, inboxBtnL + (btnW - 26f) * 0.5f, inboxBtnT + 11f, 26, 23);
        PixelArtDraw.drawPixelText(c, p, "GIFT", inboxBtnL + btnW * 0.5f, inboxBtnB - 9f, 10f, 0xffffe599, true, true);
        if (pendingGiftCount > 0) {
            PixelArtDraw.fillRect(c, p, inboxBtnR - 11, inboxBtnT + 5, inboxBtnR - 4, inboxBtnT + 12, 0xffff6655);
        }

        friendsBtnR = inboxBtnL - gap;
        friendsBtnL = friendsBtnR - btnW;
        friendsBtnT = 6f;
        friendsBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, friendsBtnL, friendsBtnT, friendsBtnR, friendsBtnB, 3f);
        PixelArtDraw.drawFriendsIcon(c, p, friendsBtnL + (btnW - 24f) * 0.5f, friendsBtnT + 10f, 24f);
        PixelArtDraw.drawPixelText(c, p, wideLabels ? "FRND" : "FRD", friendsBtnL + btnW * 0.5f, friendsBtnB - 9f, 10f, 0xffa8f278, true, true);
        if (pendingFriendReqCount > 0) {
            PixelArtDraw.fillRect(c, p, friendsBtnR - 11, friendsBtnT + 5, friendsBtnR - 4, friendsBtnT + 12, 0xffffd84d);
        }

        chatBtnR = friendsBtnL - gap;
        chatBtnL = chatBtnR - btnW;
        chatBtnT = 6f;
        chatBtnB = 74f;
        PixelArtDraw.drawWoodPanel(c, p, chatBtnL, chatBtnT, chatBtnR, chatBtnB, 3f);
        PixelArtDraw.drawChatIcon(c, p, chatBtnL + (btnW - 24f) * 0.5f, chatBtnT + 10f, 24f);
        PixelArtDraw.drawPixelText(c, p, wideLabels ? "CHAT" : "CHT", chatBtnL + btnW * 0.5f, chatBtnB - 9f, 10f, 0xffffe8a2, true, true);
        if (hasUnreadChat) {
            PixelArtDraw.fillRect(c, p, chatBtnR - 11, chatBtnT + 5, chatBtnR - 4, chatBtnT + 12, 0xff94f56b);
        }

        // Coin & 100-Crop Storage Plaque (No KG limit!)
        float statusR = chatBtnL - gap;
        float statusL = Math.max(weatherBtnR + gap, statusR - 166f);
        float statusW = statusR - statusL;
        if (statusW > 65f) {
            PixelArtDraw.drawWoodPanel(c, p, statusL, 6, statusR, 74, 3f);
            PixelArtDraw.drawExtraIcon(c, extras, 7, 0, statusL + 6, 13, 20, 20, p);
            String formattedCoins = GardenModels.formatCoins(data.coins);
            String coinStr = statusW < 135f ? formattedCoins : (formattedCoins + " COINS");
            PixelArtDraw.drawPixelText(c, p, coinStr, statusL + 29, 30, 13f, 0xffffdc64, true, false);

            PixelArtDraw.drawExtraIcon(c, extras, 6, 0, statusL + 6, 41, 20, 20, p);
            int stored = data.basket.size();
            int capColor = stored >= GardenModels.MAX_STORAGE ? 0xffff6f61 : (stored >= 80 ? 0xffffc857 : 0xff8fe86c);
            String capStr = statusW < 140f
                    ? (stored + "/" + GardenModels.MAX_STORAGE)
                    : String.format(Locale.US, "%d/%d (%.1fkg)", stored, GardenModels.MAX_STORAGE, basketWeightKg);
            PixelArtDraw.drawPixelText(c, p, capStr, statusL + 29, 59, 11.2f, capColor, true, false);
        }

        c.restore();

        // --- BOTTOM NAV & HOTBAR (scaled from bottom-left) ---
        c.save();
        c.scale(ms, ms, 0f, h);

        navTopY = h - 60f;
        PixelArtDraw.drawWoodPanel(c, p, 8, navTopY, vw - 8, h - 4, 3f);
        String[] tabs = {"GARDEN", "SHOP", "STORAGE", "BAG", "FARM"};
        float bw = (vw - 28f) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            float bx = 14f + i * bw;
            boolean isSel = activePanel == i;
            if (isSel) {
                PixelArtDraw.drawWoodButton(c, p, bx, navTopY + 5, bx + bw - 5, h - 9, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, bx, navTopY + 5, bx + bw - 5, h - 9, false);
            }
            String label = tabs[i];
            if (i == TAB_MARKET && !data.basket.isEmpty()) {
                label = "STORAGE(" + data.basket.size() + ")";
            }
            PixelArtDraw.drawPixelText(c, p, label, bx + (bw - 5) * 0.5f, navTopY + 34f, 13.5f, 0xfffff2cf, true, true);
        }

        if (activePanel == TAB_GARDEN) {
            toolStripTopY = navTopY - 62f;
            float dockW = Math.min(720f, vw - 16f);
            dockWCache = dockW;
            float sx = (vw - dockW) * 0.5f;
            PixelArtDraw.drawWoodPanel(c, p, sx, toolStripTopY, sx + dockW, navTopY - 3f, 3f);

            GardenModels.Tool[] tools = GardenModels.Tool.values();
            float toolW = dockW < 620f ? 44f : 52f;
            dockToolW = toolW;
            for (int i = 0; i < tools.length; i++) {
                float tx = sx + 7f + i * (toolW + 3f);
                boolean isSel = activeTool == tools[i] && (tools[i] != GardenModels.Tool.PLANT_HARVEST || activeSlot == null || activeSlot.kind == GardenModels.InvKind.SEED);
                PixelArtDraw.drawWoodButton(c, p, tx, toolStripTopY + 5, tx + toolW, navTopY - 8, isSel, false);
                float iconSz = 24f;
                float iconX = tx + (toolW - iconSz) * 0.5f;
                float iconY = toolStripTopY + 8f;
                if (tools[i] == GardenModels.Tool.PLANT_HARVEST) {
                    GardenModels.CropType selCrop = GardenModels.CropType.values()[data.selectedSeed];
                    PixelArtDraw.drawCropStage(c, kenney, extras, selCrop, 4, iconX, iconY, iconSz, iconSz, p);
                } else if (tools[i] == GardenModels.Tool.WATER) {
                    PixelArtDraw.drawKenneyTile(c, kenney, 84, iconX, iconY, iconSz, iconSz, p);
                } else if (tools[i] == GardenModels.Tool.LOCK) {
                    PixelArtDraw.drawPadlockIcon(c, p, iconX + 2f, iconY + 1f, 20f, isSel);
                } else if (tools[i] == GardenModels.Tool.INFO) {
                    float icx = tx + toolW * 0.5f;
                    float icy = iconY + 12f;
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(isSel ? 0xff4ab8f5 : 0xff2f6f99);
                    c.drawCircle(icx, icy, 10.5f, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.6f);
                    p.setColor(0xffd8f4ff);
                    c.drawCircle(icx, icy, 10.5f, p);
                    p.setStyle(Paint.Style.FILL);
                    PixelArtDraw.drawPixelText(c, p, "i", icx, icy + 5f, 14f, 0xffffffff, true, true);
                } else if (tools[i] == GardenModels.Tool.BUILD_PLOT) {
                    PixelArtDraw.drawExtraIcon(c, extras, 5, 2, iconX, iconY, iconSz, iconSz, p);
                } else {
                    PixelArtDraw.drawKenneyTile(c, kenney, 88, iconX, iconY, iconSz, iconSz, p);
                }
                PixelArtDraw.drawPixelText(c, p, tools[i].label, tx + toolW * 0.5f, navTopY - 10f,
                        toolW < 48f ? 8.6f : 9.6f, isSel ? 0xffffea78 : 0xfffff0c2, true, true);
            }

            hotbarStartX = sx + 12f + tools.length * (toolW + 3f);
            float lockW = 46f;
            lockBtnL = sx + dockW - lockW - 6f;
            lockBtnT = toolStripTopY + 5f;
            lockBtnR = sx + dockW - 6f;
            lockBtnB = navTopY - 8f;

            float availHotbar = (lockBtnL - 6f) - hotbarStartX;
            int maxSlots = Math.max(2, Math.min(5, (int) (availHotbar / 44f)));
            hotbarSlotW = Math.min(56f, (availHotbar - (maxSlots - 1) * 4f) / maxSlots);

            for (int i = 0; i < maxSlots; i++) {
                float hx = hotbarStartX + i * (hotbarSlotW + 4f);
                GardenModels.InvSlot slot = i < data.dynamicInv.size() ? data.dynamicInv.get(i) : null;
                boolean isSel = slot != null && activeSlot != null && activeSlot.matches(slot.kind, slot.itemIndex);
                int borderHi = data.hotbarLocked ? (isSel ? 0xffffd859 : 0xff9e7d34) : (isSel ? 0xffadf278 : 0xff416342);
                PixelArtDraw.drawPixelFrame(c, p, hx, toolStripTopY + 5, hx + hotbarSlotW, navTopY - 8,
                        isSel ? 0xff5a8742 : 0xff213623, 0xff111d13,
                        borderHi, 0xff162618, 2f);
                if (slot != null) {
                    drawInvSlotIcon(c, p, kenney, extras, slot, hx + (hotbarSlotW - 28f) * 0.5f, toolStripTopY + 8f, 28f);
                    int count = GardenPersistence.getCountForSlot(data, slot);
                    PixelArtDraw.drawPixelText(c, p, "x" + count, hx + hotbarSlotW - 5f, navTopY - 10f,
                            10.8f, 0xffffe582, true, true);
                }
            }

            PixelArtDraw.drawWoodButton(c, p, lockBtnL, lockBtnT, lockBtnR, lockBtnB, data.hotbarLocked, false);
            PixelArtDraw.drawPadlockIcon(c, p, (lockBtnL + lockBtnR) * 0.5f - 8f, lockBtnT + 6f, 16f, data.hotbarLocked);
            PixelArtDraw.drawPixelText(c, p, data.hotbarLocked ? "BAR!" : "BAR",
                    (lockBtnL + lockBtnR) * 0.5f, lockBtnB - 5f, 8.8f,
                    data.hotbarLocked ? 0xffffe878 : 0xffdbe8cf, true, true);
        }
        c.restore();
    }

    /**
     * Draws a compact vertical world zoom slider on the middle-left edge of the garden screen.
     */
    public void drawZoomSlider(Canvas c, Paint p, GardenPersistence.GameData data,
                               int w, int h, float camZoom, float minZoom, float maxZoom) {
        float ms = Math.max(0.75f, Math.min(1.30f, data.mainUiScale));
        float topLimit = 80f * ms;
        float botLimit = h - 126f * ms;
        float midY = (topLimit + botLimit) * 0.5f;
        float sliderH = Math.max(120f, Math.min(168f, botLimit - topLimit - 24f));
        float sliderW = 38f;
        float sl = 10f;
        float st = midY - sliderH * 0.5f;
        float sr = sl + sliderW;
        float sb = st + sliderH;

        zoomSliderL = sl;
        zoomSliderT = st;
        zoomSliderR = sr;
        zoomSliderB = sb;

        // Wood-framed vertical pill container
        PixelArtDraw.drawPixelFrame(c, p, sl, st, sr, sb,
                0xd8213623, 0xff111d13, 0xff629152, 0xff162618, 2.5f);

        // "+" icon at top
        PixelArtDraw.drawPixelText(c, p, "+", (sl + sr) * 0.5f, st + 16f, 15f, 0xffffea82, true, true);

        // Vertical slider track
        zoomTrackT = st + 24f;
        zoomTrackB = sb - 42f;
        float trackCx = (sl + sr) * 0.5f;
        PixelArtDraw.fillRect(c, p, trackCx - 3f, zoomTrackT, trackCx + 3f, zoomTrackB, 0xff111d13);

        float t = Math.max(0f, Math.min(1f, (camZoom - minZoom) / Math.max(0.01f, maxZoom - minZoom)));
        float knobY = zoomTrackB - t * (zoomTrackB - zoomTrackT);

        // Filled lower portion
        PixelArtDraw.fillRect(c, p, trackCx - 2.5f, knobY, trackCx + 2.5f, zoomTrackB, 0xff8ce05a);

        // Draggable golden knob
        PixelArtDraw.drawPixelFrame(c, p, sl + 6f, knobY - 7f, sr - 6f, knobY + 7f,
                0xffffd859, 0xff422d0b, 0xfffff4b8, 0xffb3861e, 1.8f);

        // "-" icon below track
        PixelArtDraw.drawPixelText(c, p, "-", trackCx, zoomTrackB + 15f, 16f, 0xffffea82, true, true);

        // Percent readout (tap to reset to 100%)
        zoomResetL = sl;
        zoomResetT = sb - 22f;
        zoomResetR = sr;
        zoomResetB = sb;
        int pct = Math.round(camZoom * 100f);
        PixelArtDraw.drawPixelText(c, p, pct + "%", trackCx, sb - 7f, 9.0f, 0xffeef7df, true, true);
    }

    public void drawAdminBroadcastBanner(Canvas c, Paint p, GardenPersistence.GameData data,
                                         int w, String sender, String message, long expiresAtMs) {
        if (message == null || message.trim().isEmpty()) return;
        if (expiresAtMs <= System.currentTimeMillis()) return;
        float ms = Math.max(0.75f, Math.min(1.30f, data.mainUiScale));
        float vw = w / ms;
        c.save();
        c.scale(ms, ms, 0f, 0f);

        String who = (sender == null || sender.trim().isEmpty()) ? "Dan" : sender.trim();
        String msgClean = message.trim();
        float maxTotalW = Math.min(440f, vw - 52f);
        float nameW = PixelArtDraw.measureRichLineWidth(p, who + ":", 12.2f, true);
        float maxMsgW = Math.max(60f, maxTotalW - nameW - 6f);
        String msgPart = msgClean;
        if (PixelArtDraw.measureRichLineWidth(p, msgPart, 12.2f, false) > maxMsgW) {
            while (msgPart.length() > 6 && PixelArtDraw.measureRichLineWidth(p, msgPart + "...", 12.2f, false) > maxMsgW) {
                msgPart = msgPart.substring(0, msgPart.length() - 1);
            }
            msgPart = msgPart + "...";
        }
        float msgW = PixelArtDraw.measureRichLineWidth(p, msgPart, 12.2f, false);
        float pillW = Math.min(vw - 24f, Math.max(120f, nameW + 6f + msgW + 26f));
        float px = (vw - pillW) * 0.5f;
        float py = 74f;
        float ph = 24f;
        PixelArtDraw.fillRect(c, p, px, py, px + pillW, py + ph, 0xd81b1326);
        PixelArtDraw.strokeRect(c, p, px, py, px + pillW, py + ph, 0xffd185ff, 1.8f);
        float startX = px + 12f;
        PixelArtDraw.drawPixelText(c, p, who + ":", startX, py + 16.5f, 12.2f, 0xffffd866, true, false);
        PixelArtDraw.drawPixelText(c, p, msgPart, startX + nameW + 6f, py + 16.5f, 12.2f, 0xfff8f2ff, false, false);
        c.restore();
    }

    public static void drawInvSlotIcon(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                       GardenModels.InvSlot slot, float x, float y, float sz) {
        if (slot.kind == GardenModels.InvKind.SEED) {
            GardenModels.CropType ct = GardenModels.CropType.values()[slot.itemIndex];
            PixelArtDraw.drawCropStage(c, kenney, extras, ct, 4, x, y, sz, sz, p);
        } else if (slot.kind == GardenModels.InvKind.COMPOST) {
            PixelArtDraw.drawExtraIcon(c, extras, 5, 0, x, y, sz, sz, p);
        } else if (slot.kind == GardenModels.InvKind.SPRINKLER) {
            GardenModels.SprinklerType st = GardenModels.SprinklerType.values()[slot.itemIndex];
            PixelArtDraw.drawSprinklerSprite(c, p, st, x, y, sz, sz, 0f);
        } else {
            GardenModels.DecorType dt = GardenModels.DecorType.values()[slot.itemIndex];
            PixelArtDraw.drawDecorProp(c, kenney, extras, dt, x, y, sz, sz, p);
        }
    }

    public void drawActivePanel(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                GardenPersistence.GameData data, SoundEngine sound,
                                int w, int h, int activePanel, int shopSubTab, float scrollPx,
                                int draggingInvIdx, float dragX, float dragY,
                                float basketWeightKg, float maxBasketKg,
                                LoadingSceneRenderer loadingRenderer) {
        if (activePanel == TAB_GARDEN) return;
        if (activePanel == PANEL_CREDITS) {
            loadingRenderer.drawCreditsModal(c, p, kenney, extras, w, h, data.popupUiScale, true);
            return;
        }

        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x880c140e);
        float ps = Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
        c.save();
        c.scale(ps, ps, w * 0.5f, h * 0.5f);

        float x = panelX(w), y = panelY(h), pw = panelW(w), ph = panelH(h);
        PixelArtDraw.drawWoodPanel(c, p, x, y, x + pw, y + ph, 4f);
        PixelArtDraw.fillRect(c, p, x + 8, y + 8, x + pw - 8, y + 52, 0xff70472c);

        String title;
        switch (activePanel) {
            case TAB_SHOP: title = "FARM MARKET & DECOR"; break;
            case TAB_MARKET: title = "CROP STORAGE (" + data.basket.size() + "/" + GardenModels.MAX_STORAGE + ")"; break;
            case TAB_BAG: title = "DYNAMIC INVENTORY"; break;
            case TAB_FARM: title = "FARM & STORAGE"; break;
            case PANEL_QUESTS: title = "DAILY FARM ORDER"; break;
            case PANEL_ALMANAC: title = "WEIGHT ALMANAC"; break;
            case PANEL_SETTINGS: title = "GAME SETTINGS"; break;
            case PANEL_EVENTS: title = "ACTIVE EVENTS & WEATHER"; break;
            default: title = "FARM"; break;
        }
        PixelArtDraw.drawPixelText(c, p, title, x + 18, y + 36, 16.8f, 0xffffe8a4, true, false);
        drawPopupHeaderControls(c, p, x + pw, y, ps);

        if (activePanel == TAB_SHOP) {
            drawShopPanel(c, p, kenney, extras, data, x, y, pw, ph, shopSubTab, scrollPx);
        } else if (activePanel == TAB_MARKET) {
            drawMarketPanel(c, p, kenney, extras, data, x, y, pw, ph, basketWeightKg, scrollPx);
        } else if (activePanel == TAB_BAG) {
            drawDynamicBagPanel(c, p, kenney, extras, data, x, y, pw, ph, draggingInvIdx, dragX, dragY);
        } else if (activePanel == TAB_FARM) {
            drawFarmPanel(c, p, kenney, extras, data, x, y, pw, ph, basketWeightKg);
        } else if (activePanel == PANEL_QUESTS) {
            drawQuestPanel(c, p, extras, data, x, y, pw, ph);
        } else if (activePanel == PANEL_ALMANAC) {
            drawAlmanacPanel(c, p, kenney, extras, data, x, y, pw, ph, scrollPx);
        } else if (activePanel == PANEL_SETTINGS) {
            drawSettingsPanel(c, p, data, sound, x, y, pw, ph);
        } else if (activePanel == PANEL_EVENTS) {
            drawEventsPanel(c, p, extras, data, x, y, pw, ph, scrollPx);
        }

        c.restore();
    }

    public float getMaxPanelScroll(GardenPersistence.GameData data, int w, int h, int activePanel, int shopSubTab) {
        float pw = panelW(w), ph = panelH(h);
        float y = panelY(h);
        if (activePanel == TAB_SHOP) {
            if (shopSubTab == SHOP_SUB_SUPPLIES) return 0f;
            float listT = y + 58f + 38f + 8f;
            float listB = y + ph - 14f;
            int totalRows = (shopSubTab == SHOP_SUB_SEEDS)
                    ? GardenModels.getShopSeedCrops().size()
                    : (shopSubTab == SHOP_SUB_SPRINKLERS ? GardenModels.SprinklerType.values().length : GardenModels.DecorType.values().length);
            float rowH = 56f;
            float contentH = totalRows * (rowH + 5f);
            return Math.max(0f, contentH - (listB - listT));
        } else if (activePanel == TAB_MARKET) {
            if (data.basket.isEmpty()) return 0f;
            float listT = y + 104f;
            float listB = y + ph - 66f;
            float rowH = 56f;
            float contentH = data.basket.size() * (rowH + 4f);
            return Math.max(0f, contentH - (listB - listT));
        } else if (activePanel == PANEL_ALMANAC) {
            float gridTop = y + 84f;
            float gridBottom = y + ph - 60f;
            int totalRows = (GardenModels.CropType.values().length + 3) / 4;
            float cellH = 48f;
            float contentH = totalRows * (cellH + 6f) - 6f;
            return Math.max(0f, contentH - (gridBottom - gridTop));
        } else if (activePanel == PANEL_EVENTS) {
            if (data.activeEvents.isEmpty()) return 0f;
            float listT = y + 104f;
            float listB = y + ph - 16f;
            float rowH = 58f;
            float contentH = data.activeEvents.size() * (rowH + 5f);
            return Math.max(0f, contentH - (listB - listT));
        }
        return 0f;
    }

    private void drawSettingsPanel(Canvas c, Paint p, GardenPersistence.GameData data, SoundEngine sound,
                                   float x, float y, float pw, float ph) {
        // 1. Multi-Song Music Player & Upload Card
        float mT = y + 58f;
        float mB = y + 128f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, mT, x + pw - 14, mB,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawMusicNoteIcon(c, p, x + 22, mT + 8, 22f);

        String trackName = sound.getCurrentTrackLabel();
        if (trackName.length() > 24) trackName = trackName.substring(0, 21) + "...";
        String stateStr = sound.isMusicPlaying() ? "PLAYING" : (data.musicEnabled ? "READY" : "OFF");
        int trackNum = sound.getCurrentTrackIndex() + 1;
        int trackTot = sound.getTrackCount();
        PixelArtDraw.drawPixelText(c, p,
                "SONG " + trackNum + "/" + trackTot + ": " + trackName + " (" + stateStr + ")",
                x + 50, mT + 25, 12f, 0xffffe89e, true, false);

        float mbY = mT + 34f;
        float mbB = mB - 7f;
        boolean playing = sound.isMusicPlaying();
        boolean multi = trackTot > 1;

        // [|<] [PLAY/PAUSE] [>|] [REPLAY] [AUTO: ON/OFF] [+ SONG] [DEL]
        PixelArtDraw.drawWoodButton(c, p, x + 20, mbY, x + 60, mbB, false, !multi);
        PixelArtDraw.drawPixelText(c, p, "|<", x + 40, mbY + 20f, 12f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + 64, mbY, x + 148, mbB, !playing);
        PixelArtDraw.drawPixelText(c, p, playing ? "PAUSE" : "PLAY", x + 106, mbY + 20f, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 152, mbY, x + 192, mbB, false, !multi);
        PixelArtDraw.drawPixelText(c, p, ">|", x + 172, mbY + 20f, 12f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 198, mbY, x + 278, mbB, false, !data.musicEnabled);
        PixelArtDraw.drawPixelText(c, p, "REPLAY", x + 238, mbY + 20f, 11f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + 284, mbY, x + 394, mbB, data.musicAutoReplay);
        PixelArtDraw.drawPixelText(c, p, data.musicAutoReplay ? "AUTO: ON" : "AUTO: OFF",
                x + 339, mbY + 20f, 11f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 400, mbY, x + pw - 74, mbB, true, false);
        PixelArtDraw.drawPixelText(c, p, "+ SONG", x + 400 + (pw - 474) * 0.5f, mbY + 20f, 11.5f, 0xffffffff, true, true);

        boolean canDel = sound.isCurrentTrackUploaded();
        PixelArtDraw.drawWoodButton(c, p, x + pw - 68, mbY, x + pw - 20, mbB, false, !canDel);
        PixelArtDraw.drawPixelText(c, p, "DEL", x + pw - 44, mbY + 20f, 11f, canDel ? 0xffffb8a2 : 0xff9aa596, true, true);

        // 2. Volume Card (Music Vol & SFX Vol)
        float vT = y + 134f;
        float vB = y + 218f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, vT, x + pw - 14, vB,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);

        drawSliderRow(c, p, x, pw, vT + 6f, "MUSIC VOL", data.musicVolume, 0f, 1f,
                Math.round(data.musicVolume * 100) + "%", data.musicEnabled ? "MUTE" : "UNMUTE", data.musicEnabled);
        drawSliderRow(c, p, x, pw, vT + 46f, "SFX VOL", data.sfxVolume, 0f, 1f,
                Math.round(data.sfxVolume * 100) + "%", data.soundEnabled ? "SFX ON" : "MUTED", data.soundEnabled);

        // 3. UI Scale Card (Main Interface Scale & Popups Scale)
        float sT = y + 224f;
        float sB = y + 308f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, sT, x + pw - 14, sB,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);

        drawSliderRow(c, p, x, pw, sT + 6f, "MAIN HUD", data.mainUiScale, 0.75f, 1.30f,
                String.format(Locale.US, "%.2fx", data.mainUiScale), "1.0x", Math.abs(data.mainUiScale - 1.0f) < 0.02f);
        drawSliderRow(c, p, x, pw, sT + 46f, "POPUPS", data.popupUiScale, 0.75f, 1.30f,
                String.format(Locale.US, "%.2fx", data.popupUiScale), "1.0x", Math.abs(data.popupUiScale - 1.0f) < 0.02f);

        // 4. Bottom Row: Reset Defaults | Admin Panel | View Credits
        float bT = y + 316f;
        float bB = y + ph - 12f;
        float thirdW = (pw - 40f) / 3f;
        PixelArtDraw.drawWoodButton(c, p, x + 14, bT, x + 14 + thirdW, bB, false, false);
        PixelArtDraw.drawPixelText(c, p, "RESET DEFAULTS", x + 14 + thirdW * 0.5f, bT + 28f, 11.8f, 0xffffe599, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 20 + thirdW, bT, x + 20 + thirdW * 2f, bB, true, false);
        PixelArtDraw.drawPixelText(c, p, "ADMIN PANEL", x + 20 + thirdW * 1.5f, bT + 28f, 12.2f, 0xffffc4f0, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + 26 + thirdW * 2f, bT, x + pw - 14, bB, true);
        PixelArtDraw.drawPixelText(c, p, "VIEW CREDITS", x + 26 + thirdW * 2.5f, bT + 28f, 12.2f, 0xffffffff, true, true);
    }

    private void drawSliderRow(Canvas c, Paint p, float x, float pw, float rowY,
                               String label, float val, float minVal, float maxVal,
                               String valueText, String rightBtnText, boolean rightBtnActive) {
        float rowB = rowY + 34f;
        PixelArtDraw.drawPixelText(c, p, label, x + 22f, rowY + 23f, 12.5f, 0xffffffff, true, false);

        PixelArtDraw.drawWoodButton(c, p, x + 138f, rowY, x + 174f, rowB, false, false);
        PixelArtDraw.drawPixelText(c, p, "-", x + 156f, rowY + 23f, 16f, 0xffffffff, true, true);

        float barL = x + 180f;
        float barR = x + pw - 160f;
        PixelArtDraw.drawPixelFrame(c, p, barL, rowY + 4f, barR, rowB - 4f,
                0xff131e14, 0xff0c120d, 0xff365238, 0xff162417, 2f);
        float frac = Math.max(0f, Math.min(1f, (val - minVal) / Math.max(0.01f, maxVal - minVal)));
        float fillR = barL + 4f + Math.max(4f, (barR - barL - 8f) * frac);
        PixelArtDraw.fillRect(c, p, barL + 4f, rowY + 8f, fillR, rowB - 8f, 0xff7cd64f);
        PixelArtDraw.drawPixelText(c, p, valueText, (barL + barR) * 0.5f, rowY + 22f, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 154f, rowY, x + pw - 118f, rowB, false, false);
        PixelArtDraw.drawPixelText(c, p, "+", x + pw - 136f, rowY + 23f, 16f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 112f, rowY, x + pw - 20f, rowB, rightBtnActive);
        PixelArtDraw.drawPixelText(c, p, rightBtnText, x + pw - 66f, rowY + 22f, 11.5f, 0xffffffff, true, true);
    }

    private void drawShopPanel(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                               GardenPersistence.GameData data, float x, float y, float pw, float ph,
                               int shopSubTab, float scrollPx) {
        java.util.List<GardenModels.CropType> shopCrops = GardenModels.getShopSeedCrops();
        String[] subs = {
                "SEEDS (" + shopCrops.size() + ")",
                "SPRINKLERS (" + GardenModels.SprinklerType.values().length + ")",
                "DECOR (" + GardenModels.DecorType.values().length + ")",
                "SUPPLIES"
        };
        float tabY = y + 58f;
        float tabH = 38f;
        float tabW = (pw - 40f) / 4f;
        for (int i = 0; i < 4; i++) {
            float tx = x + 14f + i * (tabW + 4f);
            if (shopSubTab == i) {
                PixelArtDraw.drawWoodButton(c, p, tx, tabY, tx + tabW, tabY + tabH, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, tx, tabY, tx + tabW, tabY + tabH, false);
            }
            PixelArtDraw.drawPixelText(c, p, subs[i], tx + tabW * 0.5f, tabY + 25f, 11.2f, 0xfffff2cf, true, true);
        }

        float listT = tabY + tabH + 8f;
        if (shopSubTab == SHOP_SUB_SUPPLIES) {
            float rowH = 68f;
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, listT + rowH,
                    0xff243c26, 0xff142116, 0xff446a45, 0xff19291a, 2f);
            PixelArtDraw.drawExtraIcon(c, extras, 5, 0, x + 22, listT + 14, 40, 40, p);
            PixelArtDraw.drawPixelText(c, p, "RICH COMPOST (OWN: " + data.fertilizerCount + ")",
                    x + 70, listT + 28, 14f, 0xffffe87a, true, false);
            PixelArtDraw.drawPixelText(c, p, "Boosts crop growth speed + Giant Weight luck!",
                    x + 70, listT + 51, 11.2f, 0xffbfe0a8, false, false);
            PixelArtDraw.drawGreenButton(c, p, x + pw - 150, listT + 10, x + pw - 24, listT + rowH - 10, data.coins >= 18);
            PixelArtDraw.drawPixelText(c, p, "BUY 18", x + pw - 87, listT + 41, 13f, 0xffffffff, true, true);

            float r2 = listT + rowH + 10f;
            PixelArtDraw.drawPixelFrame(c, p, x + 14, r2, x + pw - 14, r2 + rowH,
                    0xff243c26, 0xff142116, 0xff446a45, 0xff19291a, 2f);
            PixelArtDraw.drawExtraIcon(c, extras, 5, 2, x + 22, r2 + 14, 40, 40, p);
            PixelArtDraw.drawPixelText(c, p, "PLOT PERMIT (OWN: " + data.unlockedPlotPermits + ")",
                    x + 70, r2 + 28, 14f, 0xffb7f587, true, false);
            PixelArtDraw.drawPixelText(c, p, "Use BUILD tool to tap anywhere on grass & place plot!",
                    x + 70, r2 + 51, 11.2f, 0xffbfe0a8, false, false);
            int permitCost = GardenModels.nextPlotBuildCost(data.plots.size());
            PixelArtDraw.drawWoodButton(c, p, x + pw - 150, r2 + 10, x + pw - 24, r2 + rowH - 10,
                    data.coins >= permitCost, data.coins < permitCost);
            PixelArtDraw.drawPixelText(c, p, "BUY " + GardenModels.formatCoins(permitCost), x + pw - 87, r2 + 41, 13f, 0xffffffff, true, true);
            return;
        }

        int totalRows;
        if (shopSubTab == SHOP_SUB_SEEDS) {
            totalRows = shopCrops.size();
        } else if (shopSubTab == SHOP_SUB_SPRINKLERS) {
            totalRows = GardenModels.SprinklerType.values().length;
        } else {
            totalRows = GardenModels.DecorType.values().length;
        }
        float listB = y + ph - 14f;
        float rowH = 56f;
        float step = rowH + 5f;
        float contentH = totalRows * step;
        float viewH = listB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = x + pw - 32f;

        c.save();
        c.clipRect(x + 12f, listT, x + pw - 28f, listB);
        for (int r = 0; r < totalRows; r++) {
            float iy = listT + r * step - scroll;
            if (iy + rowH < listT - 4f || iy > listB + 4f) continue;
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, cardR, iy + rowH,
                    0xff243c26, 0xff142116, 0xff446a45, 0xff19291a, 2f);

            if (shopSubTab == SHOP_SUB_SEEDS) {
                GardenModels.CropType ct = shopCrops.get(r);
                int ord = ct.ordinal();
                boolean locked = data.level < ct.unlockLevel;
                PixelArtDraw.drawCropStage(c, kenney, extras, ct, 4, x + 22, iy + (rowH - 36f) * 0.5f, 36, 36, p);
                PixelArtDraw.drawPixelText(c, p, ct.displayName.toUpperCase(Locale.US),
                        x + 66, iy + rowH * 0.42f, 13.8f, locked ? 0xff9aa596 : 0xffffffff, true, false);
                String priceKgStr = GardenModels.formatCoins(ct.pricePerKg);
                String sub = locked
                        ? ("UNLOCKS AT FARM LV." + ct.unlockLevel)
                        : String.format(Locale.US, "OWN:%d - %.1f-%.1fkg - %s/kg",
                        data.seeds[ord], ct.minWeightKg, ct.maxWeightKg, priceKgStr);
                PixelArtDraw.drawPixelText(c, p, sub, x + 66, iy + rowH * 0.79f, 10.6f,
                        locked ? 0xffffb899 : 0xffbfe0a8, false, false);

                String seedCostStr = GardenModels.formatCoins(ct.seedCost);
                PixelArtDraw.drawWoodButton(c, p, cardR - 172, iy + 5, cardR - 80, iy + rowH - 5,
                        false, locked || data.coins < ct.seedCost);
                PixelArtDraw.drawPixelText(c, p, seedCostStr, cardR - 126, iy + rowH * 0.65f,
                        seedCostStr.length() > 7 ? 10.8f : 12.2f, 0xffffffff, true, true);

                double cost5 = ct.seedCost * 5.0;
                PixelArtDraw.drawGreenButton(c, p, cardR - 74, iy + 5, cardR - 6, iy + rowH - 5,
                        !locked && data.coins >= cost5);
                PixelArtDraw.drawPixelText(c, p, "x5", cardR - 40, iy + rowH * 0.65f, 12.8f, 0xffffffff, true, true);
            } else if (shopSubTab == SHOP_SUB_SPRINKLERS) {
                GardenModels.SprinklerType st = GardenModels.SprinklerType.values()[r];
                PixelArtDraw.drawSprinklerSprite(c, p, st, x + 22, iy + (rowH - 36f) * 0.5f, 36, 36, 0f);
                PixelArtDraw.drawPixelText(c, p,
                        st.displayName.toUpperCase(Locale.US) + " (OWN:" + data.sprinklerBag[r] + ")",
                        x + 66, iy + rowH * 0.42f, 13.2f, st.accentColor, true, false);
                long durSec = st.durationMs / 1000L;
                String sub = String.format(Locale.US, "R:%.1f  %d:%02d  +%d%% SPD  +%d%% WT",
                        st.radiusPlots, durSec / 60L, durSec % 60L,
                        Math.round(st.speedBonus * 100f), Math.round(st.weightBonus * 100f));
                PixelArtDraw.drawPixelText(c, p, sub, x + 66, iy + rowH * 0.79f, 10.5f, 0xffbcecff, false, false);

                PixelArtDraw.drawGreenButton(c, p, cardR - 112, iy + 5, cardR - 6, iy + rowH - 5, data.coins >= st.cost);
                PixelArtDraw.drawPixelText(c, p, "BUY " + GardenModels.formatCoins(st.cost), cardR - 59, iy + rowH * 0.65f, 12f, 0xffffffff, true, true);
            } else {
                GardenModels.DecorType dt = GardenModels.DecorType.values()[r];
                PixelArtDraw.drawDecorProp(c, kenney, extras, dt, x + 22, iy + (rowH - 36f) * 0.5f, 36, 36, p);
                PixelArtDraw.drawPixelText(c, p, dt.displayName.toUpperCase(Locale.US),
                        x + 66, iy + rowH * 0.42f, 13.8f, 0xffffe8a4, true, false);
                PixelArtDraw.drawPixelText(c, p, "IN BAG: " + data.decorBag[r] + " - Place anywhere on farm!",
                        x + 66, iy + rowH * 0.79f, 10.6f, 0xffbfe0a8, false, false);

                PixelArtDraw.drawGreenButton(c, p, cardR - 112, iy + 5, cardR - 6, iy + rowH - 5, data.coins >= dt.cost);
                PixelArtDraw.drawPixelText(c, p, "BUY " + GardenModels.formatCoins(dt.cost), cardR - 59, iy + rowH * 0.65f, 12.2f, 0xffffffff, true, true);
            }
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, listT, x + pw - 15f, listB,
                scroll, maxScroll, viewH, contentH);
    }

    private void drawDynamicBagPanel(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                     GardenPersistence.GameData data, float x, float y, float pw, float ph,
                                     int draggingInvIdx, float dragX, float dragY) {
        String hint = data.hotbarLocked
                ? "BOTTOM BAR LOCKED - UNLOCK ON DOCK TO REORDER"
                : "DRAG ANY ITEM TO REORDER HOTBAR  -  TAP TO EQUIP";
        PixelArtDraw.drawPixelText(c, p,
                hint,
                x + pw * 0.5f, y + 74, 12f,
                data.hotbarLocked ? 0xffffdc72 : 0xffd2eab9, data.hotbarLocked, true);

        int cols = 5;
        int rows = 3;
        float gridT = y + 86f;
        float cellW = (pw - 44f - (cols - 1) * 6f) / cols;
        float cellH = (ph - 104f - (rows - 1) * 6f) / rows;

        for (int i = 0; i < cols * rows; i++) {
            int col = i % cols;
            int row = i / cols;
            float cx = x + 22f + col * (cellW + 6f);
            float cy = gridT + row * (cellH + 6f);

            GardenModels.InvSlot slot = i < data.dynamicInv.size() ? data.dynamicInv.get(i) : null;
            boolean isDraggingSource = (i == draggingInvIdx);
            boolean isHotbarSlot = (i < 5);

            PixelArtDraw.drawPixelFrame(c, p, cx, cy, cx + cellW, cy + cellH,
                    isDraggingSource ? 0xff1b2b1d : (isHotbarSlot ? 0xff2b472d : 0xff223824),
                    0xff111d13,
                    isHotbarSlot ? 0xff6da45c : 0xff446a45,
                    0xff172719, 2.5f);

            if (slot != null && !isDraggingSource) {
                drawInvSlotIcon(c, p, kenney, extras, slot, cx + (cellW - 34f) * 0.5f, cy + 8f, 34f);
                int cnt = GardenPersistence.getCountForSlot(data, slot);
                String name;
                if (slot.kind == GardenModels.InvKind.SEED) {
                    name = GardenModels.CropType.values()[slot.itemIndex].displayName;
                } else if (slot.kind == GardenModels.InvKind.COMPOST) {
                    name = "Compost";
                } else if (slot.kind == GardenModels.InvKind.SPRINKLER) {
                    name = GardenModels.SprinklerType.values()[slot.itemIndex].displayName;
                } else {
                    name = GardenModels.DecorType.values()[slot.itemIndex].displayName;
                }
                PixelArtDraw.drawPixelText(c, p, name, cx + cellW * 0.5f, cy + cellH - 20f, 10.8f, 0xffffffff, true, true);
                PixelArtDraw.drawPixelText(c, p, "x" + cnt, cx + cellW * 0.5f, cy + cellH - 6f, 11.2f, 0xffffe57a, true, true);
            }
        }

        if (draggingInvIdx >= 0 && draggingInvIdx < data.dynamicInv.size()) {
            GardenModels.InvSlot dragged = data.dynamicInv.get(draggingInvIdx);
            PixelArtDraw.drawPixelFrame(c, p, dragX - 28, dragY - 28, dragX + 28, dragY + 28,
                    0xdd4a733f, 0xff142116, 0xffb3f27c, 0xff213623, 3f);
            drawInvSlotIcon(c, p, kenney, extras, dragged, dragX - 20, dragY - 20, 40f);
        }
    }

    private void drawMarketPanel(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                 GardenPersistence.GameData data, float x, float y, float pw, float ph,
                                 float basketWeightKg, float scrollPx) {
        GardenModels.CropType surgeCrop = GardenModels.CropType.values()[data.surgeCropIndex];

        PixelArtDraw.drawPixelFrame(c, p, x + 14, y + 58, x + pw - 14, y + 98,
                0xff223824, 0xff121e14, 0xff466f47, 0xff172719, 2f);
        PixelArtDraw.drawCropStage(c, kenney, extras, surgeCrop, 3, x + 22, y + 63, 28, 28, p);
        PixelArtDraw.drawPixelText(c, p, "SURGE: " + surgeCrop.displayName.toUpperCase(Locale.US) + " (+35%)",
                x + 56, y + 83, 12.2f, 0xffffdf76, true, false);
        PixelArtDraw.drawExtraIcon(c, extras, 6, 0, x + pw - 210, y + 67, 22, 22, p);
        int stored = data.basket.size();
        PixelArtDraw.drawPixelText(c, p,
                String.format(Locale.US, "%d/%d  (%.1f KG - NO CAP)", stored, GardenModels.MAX_STORAGE, basketWeightKg),
                x + pw - 104, y + 83, 11.2f, stored >= GardenModels.MAX_STORAGE ? 0xffff7e6b : 0xff9cf27e, true, true);

        if (data.basket.isEmpty()) {
            PixelArtDraw.drawExtraIcon(c, extras, 6, 0, x + pw * 0.5f - 28, y + 132, 56, 56, p);
            PixelArtDraw.drawPixelText(c, p, "YOUR CROP STORAGE IS EMPTY", x + pw * 0.5f, y + 214, 15.5f, 0xffffe8a2, true, true);
            PixelArtDraw.drawPixelText(c, p, "Store up to 100 crops with weights, sell prices & mutations!",
                    x + pw * 0.5f, y + 240, 12.5f, 0xffcbe2be, false, true);
            return;
        }

        int totalRows = data.basket.size();
        float listT = y + 104f;
        float listB = y + ph - 66f;
        float rowH = 56f;
        float step = rowH + 4f;
        float contentH = totalRows * step;
        float viewH = listB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = x + pw - 32f;

        c.save();
        c.clipRect(x + 12f, listT, x + pw - 28f, listB);
        for (int r = 0; r < totalRows; r++) {
            float iy = listT + r * step - scroll;
            if (iy + rowH < listT - 4f || iy > listB + 4f) continue;
            GardenModels.HarvestItem item = data.basket.get(r);
            double val = item.computePrice(data.activeEvents, data.surgeCropIndex);
            String valStr = GardenModels.formatCoins(val);

            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, cardR, iy + rowH,
                    item.favorite ? 0xff2f4a28 : (item.mutationsMask != 0 ? 0xff283842 : 0xff243c26),
                    0xff142116,
                    item.favorite ? 0xffd9b24c : (item.mutationsMask != 0 ? 0xff62b6d9 : 0xff466e47),
                    0xff19291a, 2f);

            float iconSz = Math.min(34f, rowH - 8f);
            float iconX = x + 20f;
            float iconY = iy + (rowH - iconSz) * 0.5f;
            PixelArtDraw.drawCropStage(c, kenney, extras, item.type, 3, iconX, iconY, iconSz, iconSz, p);
            if (item.mutationsMask != 0) {
                PixelArtDraw.drawMutationOverlay(c, p, item.mutationsMask, iconX, iconY, iconSz, iconSz, 0f, r + 1);
            }

            String titleLine = item.type.displayName.toUpperCase(Locale.US)
                    + (item.favorite ? " [FAV]" : "");
            PixelArtDraw.drawPixelText(c, p, titleLine, x + 58, iy + rowH * 0.34f, 12.2f,
                    item.favorite ? 0xffffe57a : 0xffffffff, true, false);

            String midLine = String.format(Locale.US, "WT: %.2fkg  |  %s  |  SELL: +%s",
                    item.weightKg, item.quality.tag, valStr);
            PixelArtDraw.drawPixelText(c, p, midLine, x + 58, iy + rowH * 0.62f, 10.2f,
                    item.quality.color, false, false);

            String mutLine;
            int mutCol;
            if (item.mutationsMask != 0) {
                double mMult = GardenModels.MutationType.computeMultiplier(item.mutationsMask);
                mutLine = "MUT: " + GardenModels.MutationType.formatTags(item.mutationsMask, 3)
                        + " (" + GardenModels.MutationType.formatMultiplier(mMult) + ")";
                mutCol = 0xff94f3ff;
            } else {
                mutLine = "MUT: None";
                mutCol = 0xff85a382;
            }
            PixelArtDraw.drawPixelText(c, p, mutLine, x + 58, iy + rowH * 0.89f, 10f, mutCol, item.mutationsMask != 0, false);

            // [FAV] toggle button
            PixelArtDraw.drawWoodButton(c, p, cardR - 166, iy + 5, cardR - 102, iy + rowH - 5,
                    item.favorite, false);
            PixelArtDraw.drawPixelText(c, p, item.favorite ? "FAV*" : "FAV",
                    cardR - 134, iy + rowH * 0.64f, 11.5f,
                    item.favorite ? 0xffffe566 : 0xffd5e8c8, true, true);

            // [SELL THIS] button
            PixelArtDraw.drawGreenButton(c, p, cardR - 96, iy + 5, cardR - 6, iy + rowH - 5,
                    !item.favorite);
            PixelArtDraw.drawPixelText(c, p, item.favorite ? "LOCKED" : ("SELL +" + valStr),
                    cardR - 51, iy + rowH * 0.64f, 9.8f,
                    item.favorite ? 0xff9aa896 : 0xffffffff, true, true);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, listT, x + pw - 15f, listB,
                scroll, maxScroll, viewH, contentH);

        int sellableCount = 0;
        double sellableTotal = 0.0;
        int favCount = 0;
        for (GardenModels.HarvestItem item : data.basket) {
            if (item.favorite) {
                favCount++;
            } else {
                sellableCount++;
                sellableTotal += item.computePrice(data.activeEvents, data.surgeCropIndex);
            }
        }

        float btnY = y + ph - 58f;
        PixelArtDraw.drawWoodButton(c, p, x + 18, btnY, x + pw - 18, btnY + 48f, sellableCount > 0, sellableCount == 0);
        String sellAllLabel = sellableCount > 0
                ? String.format(Locale.US, "SELL ALL (%d) - +%s COINS%s",
                sellableCount, GardenModels.formatCoins(sellableTotal), favCount > 0 ? (" (KEEPS " + favCount + " FAV)") : "")
                : ("ALL " + favCount + " CROP(S) FAVORITED - TAP FAV TO UNLOCK");
        PixelArtDraw.drawPixelText(c, p, sellAllLabel, x + pw * 0.5f, btnY + 30f,
                sellableCount > 0 ? 13.5f : 12f,
                sellableCount > 0 ? 0xffffffff : 0xffffe582, true, true);
    }

    private void drawFarmPanel(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                               GardenPersistence.GameData data, float x, float y, float pw, float ph, float basketWeightKg) {
        float halfW = (pw - 36f) * 0.5f;
        float cardT = y + 60f;
        float cardB = y + ph - 62f;

        PixelArtDraw.drawPixelFrame(c, p, x + 14, cardT, x + 14 + halfW, cardB,
                0xff243c26, 0xff142116, 0xff466e47, 0xff19291a, 2f);
        PixelArtDraw.drawExtraIcon(c, extras, 5, 2, x + 14 + halfW * 0.5f - 18, cardT + 12, 36, 36, p);
        PixelArtDraw.drawPixelText(c, p, "PLOT PERMITS", x + 14 + halfW * 0.5f, cardT + 66, 14.5f, 0xffffe8a4, true, true);
        PixelArtDraw.drawPixelText(c, p, data.plots.size() + "/50 BUILT  -  " + data.unlockedPlotPermits + " FREE",
                x + 14 + halfW * 0.5f, cardT + 88, 11.8f, 0xffffffff, false, true);

        int bundleCost = Math.max(80, GardenModels.nextPlotBuildCost(data.plots.size()) * 3);
        if (data.plots.size() + data.unlockedPlotPermits < GardenModels.MAX_PLOTS) {
            PixelArtDraw.drawWoodButton(c, p, x + 24, cardB - 58, x + 4 + halfW, cardB - 10,
                    data.coins >= bundleCost, data.coins < bundleCost);
            PixelArtDraw.drawPixelText(c, p, "+4 PERMITS - " + GardenModels.formatCoins(bundleCost),
                    x + 14 + halfW * 0.5f, cardB - 29, 12.2f, 0xffffffff, true, true);
        } else {
            PixelArtDraw.drawPixelText(c, p, "MAX 50 PLOTS!", x + 14 + halfW * 0.5f, cardB - 28, 13f, 0xff9ae570, true, true);
        }

        float rx = x + 22 + halfW;
        PixelArtDraw.drawPixelFrame(c, p, rx, cardT, rx + halfW, cardB,
                0xff243c26, 0xff142116, 0xff466e47, 0xff19291a, 2f);
        PixelArtDraw.drawExtraIcon(c, extras, 6, 0, rx + halfW * 0.5f - 18, cardT + 12, 36, 36, p);
        PixelArtDraw.drawPixelText(c, p, "CROP STORAGE", rx + halfW * 0.5f, cardT + 66, 14.5f, 0xffffe8a4, true, true);
        PixelArtDraw.drawPixelText(c, p, data.basket.size() + " / " + GardenModels.MAX_STORAGE + " ITEMS",
                rx + halfW * 0.5f, cardT + 88, 12f, 0xffffffff, false, true);
        PixelArtDraw.drawPixelText(c, p, String.format(Locale.US, "NO KG LIMIT! (%.1f KG STORED)", basketWeightKg),
                rx + halfW * 0.5f, cardT + 109, 10.8f, 0xffa8f278, false, true);

        PixelArtDraw.drawGreenButton(c, p, rx + 10, cardB - 58, rx + halfW - 10, cardB - 10, true);
        PixelArtDraw.drawPixelText(c, p, "OPEN STORAGE",
                rx + halfW * 0.5f, cardB - 29, 12.2f, 0xffffffff, true, true);

        float subBtnY = y + ph - 52f;
        float quarterW = (pw - 46f) / 4f;
        PixelArtDraw.drawWoodButton(c, p, x + 14, subBtnY, x + 14 + quarterW, subBtnY + 42f, false, false);
        PixelArtDraw.drawPixelText(c, p, "ALMANAC", x + 14 + quarterW * 0.5f, subBtnY + 26f, 11.4f, 0xffffe8a4, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + 20 + quarterW, subBtnY, x + 20 + quarterW * 2f, subBtnY + 42f, true);
        PixelArtDraw.drawPixelText(c, p, "LEADERBOARD", x + 20 + quarterW * 1.5f, subBtnY + 26f, 10.8f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 26 + quarterW * 2f, subBtnY, x + 26 + quarterW * 3f, subBtnY + 42f, true, false);
        PixelArtDraw.drawPixelText(c, p, "ADMIN", x + 26 + quarterW * 2.5f, subBtnY + 26f, 11.4f, 0xffffc4f0, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + 32 + quarterW * 3f, subBtnY, x + pw - 14, subBtnY + 42f, false, false);
        PixelArtDraw.drawPixelText(c, p, "CREDITS", x + 32 + quarterW * 3.5f, subBtnY + 26f, 11.4f, 0xffffe8a4, true, true);
    }

    private void drawQuestPanel(Canvas c, Paint p, Bitmap extras,
                                GardenPersistence.GameData data, float x, float y, float pw, float ph) {
        GardenModels.FarmQuest q = GardenModels.QUEST_POOL[data.questIndex];
        PixelArtDraw.drawExtraIcon(c, extras, 4, 1, x + pw * 0.5f - 28, y + 66, 56, 56, p);
        PixelArtDraw.drawPixelText(c, p, q.title.toUpperCase(Locale.US), x + pw * 0.5f, y + 146, 18.5f, 0xffffe89e, true, true);
        PixelArtDraw.drawPixelText(c, p, q.description, x + pw * 0.5f, y + 174, 14.8f, 0xffffffff, false, true);

        float frac = Math.min(1f, data.questProgress / Math.max(0.1f, q.targetAmount));
        float bx = x + 48f, bw = pw - 96f, by = y + 194f;
        PixelArtDraw.drawPixelFrame(c, p, bx, by, bx + bw, by + 26f, 0xff18261a, 0xff0d150e, 0xff3b523d, 0xff121c13, 2f);
        PixelArtDraw.fillRect(c, p, bx + 4, by + 4, bx + 4 + (bw - 8) * frac, by + 22f, 0xff7cd64f);

        String progStr = (q.kind == 1)
                ? String.format(Locale.US, "%.1f / %.1f KG", Math.min(q.targetAmount, data.questProgress), q.targetAmount)
                : String.format(Locale.US, "%d / %d", (int) Math.min(q.targetAmount, data.questProgress), (int) q.targetAmount);
        PixelArtDraw.drawPixelText(c, p, progStr, x + pw * 0.5f, by + 18f, 13f, 0xffffffff, true, true);

        PixelArtDraw.drawPixelText(c, p, "REWARD: +" + q.rewardCoins + " COINS  &  +" + q.rewardXp + " XP",
                x + pw * 0.5f, y + 248f, 13.8f, 0xffffd85a, true, true);

        boolean ready = data.questProgress >= q.targetAmount;
        PixelArtDraw.drawGreenButton(c, p, x + 48, y + ph - 68, x + pw - 48, y + ph - 16, ready);
        PixelArtDraw.drawPixelText(c, p, ready ? "CLAIM REWARD!" : "IN PROGRESS...",
                x + pw * 0.5f, y + ph - 36, 15.2f, ready ? 0xffffffff : 0xffa8b8a4, true, true);
    }

    private void drawAlmanacPanel(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                  GardenPersistence.GameData data, float x, float y, float pw, float ph,
                                  float scrollPx) {
        PixelArtDraw.drawPixelText(c, p,
                String.format(Locale.US, "TOTAL: %.1f KG  |  QUESTS: %d  |  EARNED: %s",
                        data.totalKgHarvested, data.questsCompleted, GardenModels.formatCoins(data.totalSoldCoins)),
                x + pw * 0.5f, y + 73, 12f, 0xffd2eab9, false, true);

        GardenModels.CropType[] crops = GardenModels.CropType.values();
        int cols = 4;
        int totalRows = (crops.length + cols - 1) / cols;
        float gridTop = y + 84f;
        float gridBottom = y + ph - 60f;
        float gridRight = x + pw - 32f;
        float cellW = (gridRight - (x + 14f) - (cols - 1) * 6f) / cols;
        float cellH = 48f;
        float step = cellH + 6f;
        float contentH = totalRows * step - 6f;
        float viewH = gridBottom - gridTop;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));

        c.save();
        c.clipRect(x + 12f, gridTop, x + pw - 28f, gridBottom);
        for (int row = 0; row < totalRows; row++) {
            float cy = gridTop + row * step - scroll;
            if (cy + cellH < gridTop - 4f || cy > gridBottom + 4f) continue;
            for (int col = 0; col < cols; col++) {
                int i = row * cols + col;
                if (i >= crops.length) break;
                float cx = x + 14f + col * (cellW + 6f);
                boolean isLim = crops[i].isLimited;
                PixelArtDraw.drawPixelFrame(c, p, cx, cy, cx + cellW, cy + cellH,
                        isLim ? 0xff362247 : 0xff243c26, 0xff142116,
                        isLim ? 0xffd97aff : 0xff466e47, 0xff19291a, 2f);
                PixelArtDraw.drawCropStage(c, kenney, extras, crops[i], 3, cx + 4, cy + 11, 24, 24, p);
                float best = data.bestWeightKg[i];
                String name = crops[i].displayName.toUpperCase(Locale.US);
                float nameSz = name.length() > 11 ? 8.6f : 9.6f;
                String rec = best > 0f
                        ? String.format(Locale.US, "%.1fkg (%dx)", best, data.harvestCounts[i])
                        : (isLim ? "LIMITED" : ("Lv." + crops[i].unlockLevel));
                PixelArtDraw.drawPixelText(c, p, name, cx + 31, cy + 20, nameSz, isLim ? 0xffffc4f0 : 0xffffffff, true, false);
                PixelArtDraw.drawPixelText(c, p, rec, cx + 31, cy + 37, 9.2f,
                        best > 0f ? 0xffffdf7a : (isLim ? 0xffdda6ff : 0xff99a896), false, false);
            }
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, gridTop, x + pw - 15f, gridBottom,
                scroll, maxScroll, viewH, contentH);

        float subBtnY = y + ph - 52f;
        PixelArtDraw.drawGreenButton(c, p, x + 16, subBtnY, x + pw * 0.5f - 6, subBtnY + 40f, true);
        PixelArtDraw.drawPixelText(c, p, "GLOBAL LEADERBOARD", x + 16 + (pw * 0.5f - 22) * 0.5f, subBtnY + 25f, 12.8f, 0xffffffff, true, true);

        PixelArtDraw.drawWoodButton(c, p, x + pw * 0.5f + 6, subBtnY, x + pw - 16, subBtnY + 40f, false, false);
        PixelArtDraw.drawPixelText(c, p, "GAME CREDITS", x + pw * 0.5f + 6 + (pw * 0.5f - 22) * 0.5f, subBtnY + 25f, 12.8f, 0xffffe8a2, true, true);
    }

    public void drawUpdateModal(Canvas c, Paint p, Bitmap extras, int w, int h, float popupScale,
                                CloudGiftClient.UpdateInfo info) {
        if (info == null) return;
        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0xaa0b130d);
        float ps = Math.max(0.75f, Math.min(1.30f, popupScale));
        c.save();
        c.scale(ps, ps, w * 0.5f, h * 0.5f);

        float mw = Math.min(480f, w - 36f);
        float mh = 232f;
        float mx = (w - mw) * 0.5f;
        float my = (h - mh) * 0.5f;

        PixelArtDraw.drawWoodPanel(c, p, mx, my, mx + mw, my + mh, 4f);
        PixelArtDraw.fillRect(c, p, mx + 8, my + 8, mx + mw - 8, my + 52, 0xff70472c);
        PixelArtDraw.drawExtraIcon(c, extras, 5, 2, mx + 16, my + 14, 30, 30, p);
        PixelArtDraw.drawPixelText(c, p, "GAME UPDATE AVAILABLE", mx + 54, my + 36, 16.8f, 0xffffe8a2, true, false);

        PixelArtDraw.drawPixelText(c, p, "Your game version is outdated.", w * 0.5f, my + 92f, 15.8f, 0xffffffff, true, true);
        PixelArtDraw.drawPixelText(c, p, "Please update it.", w * 0.5f, my + 118f, 15.8f, 0xffffe582, true, true);

        PixelArtDraw.drawPixelText(c, p,
                "Installed: v" + BuildConfig.VERSION_NAME + "  ->  Latest: v" + info.latestVersionName,
                w * 0.5f, my + 148f, 12.5f, 0xffc6e8b5, false, true);

        float btnY = my + mh - 64f;
        float btnB = my + mh - 16f;
        float halfW = (mw - 44f) * 0.5f;
        PixelArtDraw.drawWoodButton(c, p, mx + 16f, btnY, mx + 16f + halfW, btnB, false, false);
        PixelArtDraw.drawPixelText(c, p, "NO", mx + 16f + halfW * 0.5f, btnY + 31f, 15f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, mx + 28f + halfW, btnY, mx + mw - 16f, btnB, true);
        PixelArtDraw.drawPixelText(c, p, "UPDATE", mx + 28f + halfW + halfW * 0.5f, btnY + 31f, 15f, 0xffffffff, true, true);

        c.restore();
    }

    private void drawEventsPanel(Canvas c, Paint p, Bitmap extras, GardenPersistence.GameData data,
                                 float x, float y, float pw, float ph, float scrollPx) {
        long nowMs = System.currentTimeMillis();
        long nextSec = Math.max(0L, (data.nextEventSpawnAt - nowMs + 999L) / 1000L);
        String nextStr = String.format(Locale.US, "%d:%02d", nextSec / 60L, nextSec % 60L);
        float growMult = GardenModels.computeEventsGrowMultiplier(data.activeEvents, null);
        double sellMult = GardenModels.computeEventsSellMultiplier(data.activeEvents, null);

        PixelArtDraw.drawPixelFrame(c, p, x + 14, y + 58, x + pw - 14, y + 96,
                0xff223824, 0xff121e14, 0xff466f47, 0xff172719, 2f);
        PixelArtDraw.drawPixelText(c, p,
                String.format(Locale.US, "ACTIVE: %d  |  GROW: x%.2f  |  SELL: x%.2f  |  NEXT: %s",
                        data.activeEvents.size(), growMult, sellMult, nextStr),
                x + pw * 0.5f, y + 81f, 11.4f, 0xffffea88, true, true);

        if (data.activeEvents.isEmpty()) {
            PixelArtDraw.drawExtraIcon(c, extras, 0, 1, x + pw * 0.5f - 28, y + 126, 56, 56, p);
            PixelArtDraw.drawPixelText(c, p, "SKIES ARE CALM RIGHT NOW",
                    x + pw * 0.5f, y + 206f, 15.5f, 0xffffe8a2, true, true);
            PixelArtDraw.drawPixelText(c, p, "Multiple events & weather can stack with end timers!",
                    x + pw * 0.5f, y + 232f, 12f, 0xffcbe2be, false, true);
            PixelArtDraw.drawPixelText(c, p, "Each event rolls luck to mutate random crops still on plots.",
                    x + pw * 0.5f, y + 252f, 11.5f, 0xff9ef2ff, false, true);
            return;
        }

        int totalRows = data.activeEvents.size();
        float listT = y + 104f;
        float listB = y + ph - 16f;
        float rowH = 58f;
        float step = rowH + 5f;
        float contentH = totalRows * step;
        float viewH = listB - listT;
        float maxScroll = Math.max(0f, contentH - viewH);
        float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));
        float cardR = x + pw - 32f;

        c.save();
        c.clipRect(x + 12f, listT, x + pw - 28f, listB);
        for (int r = 0; r < totalRows; r++) {
            float iy = listT + r * step - scroll;
            if (iy + rowH < listT - 4f || iy > listB + 4f) continue;
            GardenModels.ActiveEvent ev = data.activeEvents.get(r);
            GardenModels.WorldEventType et = ev.type;

            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, cardR, iy + rowH,
                    0xff22362a, 0xff131f18, et.mutation.primaryColor, 0xff18261e, 2f);
            PixelArtDraw.drawMutationIcon(c, p, et.mutation, x + 22, iy + (rowH - 32f) * 0.5f, 32, 0f);

            PixelArtDraw.drawPixelText(c, p,
                    et.label + " -> " + et.mutation.displayName.toUpperCase(Locale.US)
                            + " (" + GardenModels.MutationType.formatMultiplier(et.mutation.multiplier) + ")",
                    x + 62, iy + rowH * 0.40f, 12.2f, et.mutation.primaryColor, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    et.effectText + String.format(Locale.US, " | %d%% luck", Math.round(et.mutationChance * 100f)),
                    x + 62, iy + rowH * 0.78f, 10.2f, 0xffd2eab9, false, false);

            // Live End Timer Badge
            PixelArtDraw.drawPixelFrame(c, p, cardR - 88, iy + 6, cardR - 6, iy + rowH - 6,
                    0xff162922, 0xff0d1814, 0xff62d48f, 0xff12201b, 2f);
            PixelArtDraw.drawPixelText(c, p, "END " + ev.formatRemaining(nowMs),
                    cardR - 47, iy + rowH * 0.63f, 11.4f, 0xffffea82, true, true);
        }
        c.restore();

        PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, listT, x + pw - 15f, listB,
                scroll, maxScroll, viewH, contentH);
    }
}
