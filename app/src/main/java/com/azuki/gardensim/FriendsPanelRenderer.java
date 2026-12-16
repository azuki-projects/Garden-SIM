package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.List;
import java.util.Locale;

public final class FriendsPanelRenderer {
    public static final int SUB_FRIENDS = 0;
    public static final int SUB_REQUESTS = 1;
    public static final int SUB_ADD_FRIEND = 2;

    public void draw(Canvas c, Paint p, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     int subTab, int scrollOffset,
                     List<CloudGiftClient.FriendEntry> friends,
                     List<CloudGiftClient.FriendRequestEntry> incoming,
                     List<CloudGiftClient.FriendRequestEntry> outgoing,
                     List<CloudGiftClient.DiscoverPlayerEntry> discoverPlayers,
                     String searchQuery, String statusMessage, boolean busy) {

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
        PixelArtDraw.drawFriendsIcon(c, p, x + 14, y + 14, 28f);
        PixelArtDraw.drawPixelText(c, p, "FRIENDS & DIRECT GIFTING", x + 48, y + 36, 15f, 0xffffe8a4, true, false);

        GardenPanelRenderer.drawPopupHeaderControls(c, p, x + pw, y, ps);

        // 3 Sub-Tabs: MY FRIENDS (N) | REQUESTS (N) | ADD FRIEND
        String[] subTitles = {
                "FRIENDS (" + friends.size() + ")",
                incoming.isEmpty() ? "REQUESTS (" + outgoing.size() + ")" : "REQUESTS (" + incoming.size() + "!)",
                "ADD FRIEND"
        };
        float tabY = y + 58f;
        float tabH = 40f;
        float tabW = (pw - 36f) / 3f;
        for (int i = 0; i < 3; i++) {
            float tx = x + 14f + i * (tabW + 4f);
            if (subTab == i) {
                PixelArtDraw.drawWoodButton(c, p, tx, tabY, tx + tabW, tabY + tabH, true, false);
            } else {
                PixelArtDraw.drawGreenButton(c, p, tx, tabY, tx + tabW, tabY + tabH, false);
            }
            int col = (i == SUB_REQUESTS && !incoming.isEmpty()) ? 0xffffe57a : 0xfffff2cf;
            PixelArtDraw.drawPixelText(c, p, subTitles[i], tx + tabW * 0.5f, tabY + 26f, 11.5f, col, true, true);
        }

        float bodyT = tabY + tabH + 8f;
        float bodyB = y + ph - 36f;

        if (subTab == SUB_FRIENDS) {
            drawFriendsTab(c, p, data, x, pw, bodyT, bodyB, scrollOffset, friends, busy);
        } else if (subTab == SUB_REQUESTS) {
            drawRequestsTab(c, p, x, pw, bodyT, bodyB, scrollOffset, incoming, outgoing, busy);
        } else {
            drawAddFriendTab(c, p, extras, data, x, pw, bodyT, bodyB, scrollOffset, discoverPlayers, searchQuery, busy);
        }

        PixelArtDraw.fillRect(c, p, x + 12, y + ph - 30, x + pw - 12, y + ph - 10, 0xaa172619);
        String msg = busy ? "SYNCING FRIENDS WITH MONGODB..." : (statusMessage.isEmpty() ? ("MY ID: " + data.cloudId) : statusMessage);
        PixelArtDraw.drawPixelText(c, p, msg, x + pw * 0.5f, y + ph - 16, 10f, 0xffd5efc0, false, true);
        c.restore();
    }

    private void drawFriendsTab(Canvas c, Paint p, GardenPersistence.GameData data,
                                float x, float pw, float bodyT, float bodyB, int scroll,
                                List<CloudGiftClient.FriendEntry> friends, boolean busy) {
        PixelArtDraw.drawPixelText(c, p, "TAP GIFT TO SEND DIRECTLY TO A FRIEND!",
                x + 16, bodyT + 22, 11f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 23, 11f, 0xffffffff, true, true);

        float listT = bodyT + 42f;
        if (friends.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO FRIENDS ADDED YET",
                    x + pw * 0.5f, listT + 56f, 14f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Open ADD FRIEND to browse gardeners or enter a Cloud ID!",
                    x + pw * 0.5f, listT + 84f, 10.5f, 0xffc6e0b8, false, true);
            PixelArtDraw.drawPixelText(c, p, "Your Cloud ID: " + data.cloudId,
                    x + pw * 0.5f, listT + 108f, 11.5f, 0xffffdc64, true, true);
            return;
        }

        int maxVis = 3;
        int start = Math.max(0, Math.min(Math.max(0, friends.size() - maxVis), scroll));
        float rowH = (bodyB - listT - 8f) / maxVis - 4f;

        for (int idx = 0; idx < maxVis; idx++) {
            int r = start + idx;
            if (r >= friends.size()) break;
            CloudGiftClient.FriendEntry f = friends.get(r);
            float iy = listT + idx * (rowH + 4f);
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, x + pw - 56, iy + rowH,
                    0xff253e27, 0xff132014, 0xff466f47, 0xff192a1a, 2f);

            PixelArtDraw.drawFriendsIcon(c, p, x + 22, iy + (rowH - 28f) * 0.5f, 28f);
            PixelArtDraw.drawPixelText(c, p, f.displayName + " (" + f.cloudId + ")",
                    x + 58, iy + rowH * 0.42f, 12f, 0xffffe89e, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "LV.%d  -  %.1f KG HARVESTED", f.level, f.totalKg),
                    x + 58, iy + rowH * 0.78f, 9.5f, 0xffcbe2be, false, false);

            // Direct GIFT button + Remove [X] button
            PixelArtDraw.drawGreenButton(c, p, x + pw - 196, iy + 6, x + pw - 104, iy + rowH - 6, !busy);
            PixelArtDraw.drawPixelText(c, p, "GIFT", x + pw - 150, iy + rowH * 0.63f, 11.5f, 0xffffffff, true, true);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 100, iy + 6, x + pw - 62, iy + rowH - 6, false, busy);
            PixelArtDraw.drawPixelText(c, p, "DEL", x + pw - 81, iy + rowH * 0.63f, 9.5f, 0xffffb3a0, true, true);
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 10.5f, 0xffffffff, true, true);

        boolean canDown = start < friends.size() - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 10.5f, 0xffffffff, true, true);
    }

    private void drawRequestsTab(Canvas c, Paint p, float x, float pw,
                                 float bodyT, float bodyB, int scroll,
                                 List<CloudGiftClient.FriendRequestEntry> incoming,
                                 List<CloudGiftClient.FriendRequestEntry> outgoing,
                                 boolean busy) {
        PixelArtDraw.drawPixelText(c, p,
                "INCOMING: " + incoming.size() + "   |   SENT PENDING: " + outgoing.size(),
                x + 16, bodyT + 22, 11.5f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 23, 11f, 0xffffffff, true, true);

        float listT = bodyT + 42f;
        int totalRows = incoming.size() + outgoing.size();
        if (totalRows == 0) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO PENDING FRIEND REQUESTS",
                    x + pw * 0.5f, listT + 62f, 14f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Send requests in ADD FRIEND or ask friends to add your ID!",
                    x + pw * 0.5f, listT + 90f, 10.5f, 0xffc6e0b8, false, true);
            return;
        }

        int maxVis = 3;
        int start = Math.max(0, Math.min(Math.max(0, totalRows - maxVis), scroll));
        float rowH = (bodyB - listT - 8f) / maxVis - 4f;

        for (int idx = 0; idx < maxVis; idx++) {
            int r = start + idx;
            if (r >= totalRows) break;
            float iy = listT + idx * (rowH + 4f);
            boolean isIncoming = r < incoming.size();
            CloudGiftClient.FriendRequestEntry req = isIncoming
                    ? incoming.get(r)
                    : outgoing.get(r - incoming.size());

            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, x + pw - 56, iy + rowH,
                    isIncoming ? 0xff2b472d : 0xff223824, 0xff132014,
                    isIncoming ? 0xff6fa85c : 0xff466f47, 0xff192a1a, 2f);

            PixelArtDraw.drawPixelText(c, p,
                    (isIncoming ? "[IN] " : "[SENT] ") + req.displayName + " (" + req.cloudId + ")",
                    x + 24, iy + rowH * 0.42f, 12f, isIncoming ? 0xffffe89e : 0xffd5efc0, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    isIncoming ? ("LV." + req.level + " wants to be your farm friend!") : ("Waiting for LV." + req.level + " to accept"),
                    x + 24, iy + rowH * 0.78f, 9.5f, 0xffcbe2be, false, false);

            if (isIncoming) {
                PixelArtDraw.drawGreenButton(c, p, x + pw - 216, iy + 6, x + pw - 122, iy + rowH - 6, !busy);
                PixelArtDraw.drawPixelText(c, p, "ACCEPT", x + pw - 169, iy + rowH * 0.63f, 10.5f, 0xffffffff, true, true);

                PixelArtDraw.drawWoodButton(c, p, x + pw - 118, iy + 6, x + pw - 62, iy + rowH - 6, false, busy);
                PixelArtDraw.drawPixelText(c, p, "NO", x + pw - 90, iy + rowH * 0.63f, 10.5f, 0xffffb3a0, true, true);
            } else {
                PixelArtDraw.drawWoodButton(c, p, x + pw - 154, iy + 6, x + pw - 62, iy + rowH - 6, false, busy);
                PixelArtDraw.drawPixelText(c, p, "CANCEL", x + pw - 108, iy + rowH * 0.63f, 10.5f, 0xffffffff, true, true);
            }
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 10.5f, 0xffffffff, true, true);

        boolean canDown = start < totalRows - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 10.5f, 0xffffffff, true, true);
    }

    private void drawAddFriendTab(Canvas c, Paint p, Bitmap extras, GardenPersistence.GameData data,
                                  float x, float pw, float bodyT, float bodyB, int scroll,
                                  List<CloudGiftClient.DiscoverPlayerEntry> players,
                                  String searchQuery, boolean busy) {
        // Top Action Bar: Search Box | ADD BY ID | REFRESH
        PixelArtDraw.drawPixelFrame(c, p, x + 14, bodyT, x + pw - 238, bodyT + 38f,
                0xff1a2b1c, 0xff0e170f, 0xff466f47, 0xff152417, 2f);
        String qText = (searchQuery == null || searchQuery.isEmpty())
                ? "TAP TO SEARCH USER / ID..."
                : ("FILTER: " + searchQuery);
        PixelArtDraw.drawPixelText(c, p, qText, x + 22, bodyT + 24, 10.5f,
                (searchQuery == null || searchQuery.isEmpty()) ? 0xff9ec796 : 0xffffe89e, false, false);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 232, bodyT, x + pw - 114, bodyT + 38f, true, busy);
        PixelArtDraw.drawPixelText(c, p, "ADD BY ID", x + pw - 173, bodyT + 24, 10.5f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 108, bodyT, x + pw - 14, bodyT + 38f, !busy);
        PixelArtDraw.drawPixelText(c, p, "FIND", x + pw - 61, bodyT + 24, 10.5f, 0xffffffff, true, true);

        float listT = bodyT + 44f;
        if (players.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO GARDENERS MATCH / LOADED YET",
                    x + pw * 0.5f, listT + 56f, 13f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Tap FIND to browse cloud players or ADD BY ID (" + data.cloudId + ")",
                    x + pw * 0.5f, listT + 84f, 10.5f, 0xffc6e0b8, false, true);
            return;
        }

        int maxVis = 3;
        int start = Math.max(0, Math.min(Math.max(0, players.size() - maxVis), scroll));
        float rowH = (bodyB - listT - 8f) / maxVis - 4f;

        for (int idx = 0; idx < maxVis; idx++) {
            int r = start + idx;
            if (r >= players.size()) break;
            CloudGiftClient.DiscoverPlayerEntry u = players.get(r);
            float iy = listT + idx * (rowH + 4f);
            PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, x + pw - 56, iy + rowH,
                    0xff253e27, 0xff132014, 0xff466f47, 0xff192a1a, 2f);

            PixelArtDraw.drawExtraIcon(c, extras, 7, 2, x + 22, iy + (rowH - 26f) * 0.5f, 26, 26, p);
            PixelArtDraw.drawPixelText(c, p, u.displayName + " (" + u.cloudId + ")",
                    x + 54, iy + rowH * 0.42f, 12f, 0xffffe89e, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "LV.%d  -  %.1f KG", u.level, u.totalKg),
                    x + 54, iy + rowH * 0.78f, 9.5f, 0xffcbe2be, false, false);

            if ("FRIEND".equals(u.relation)) {
                PixelArtDraw.drawWoodButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, false, true);
                PixelArtDraw.drawPixelText(c, p, "FRIEND", x + pw - 112, iy + rowH * 0.63f, 10f, 0xffa8f278, true, true);
            } else if ("OUTGOING".equals(u.relation)) {
                PixelArtDraw.drawWoodButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, false, true);
                PixelArtDraw.drawPixelText(c, p, "SENT", x + pw - 112, iy + rowH * 0.63f, 10.5f, 0xffffe582, true, true);
            } else if ("INCOMING".equals(u.relation)) {
                PixelArtDraw.drawGreenButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, !busy);
                PixelArtDraw.drawPixelText(c, p, "ACCEPT", x + pw - 112, iy + rowH * 0.63f, 10.5f, 0xffffffff, true, true);
            } else {
                PixelArtDraw.drawGreenButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, !busy);
                PixelArtDraw.drawPixelText(c, p, "+ ADD", x + pw - 112, iy + rowH * 0.63f, 11f, 0xffffffff, true, true);
            }
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 10.5f, 0xffffffff, true, true);

        boolean canDown = start < players.size() - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 10.5f, 0xffffffff, true, true);
    }
}
