package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class FriendsPanelRenderer {
    public static final int SUB_FRIENDS = 0;
    public static final int SUB_REQUESTS = 1;
    public static final int SUB_ADD_FRIEND = 2;

    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm", Locale.US);

    public void draw(Canvas c, Paint p, Bitmap extras,
                     GardenPersistence.GameData data, int w, int h,
                     int subTab, int scrollOffset,
                     List<CloudGiftClient.FriendEntry> friends,
                     List<CloudGiftClient.FriendRequestEntry> incoming,
                     List<CloudGiftClient.FriendRequestEntry> outgoing,
                     List<CloudGiftClient.DiscoverPlayerEntry> discoverPlayers,
                     String searchQuery,
                     CloudGiftClient.FriendEntry activeDmFriend,
                     int dmScrollOffset,
                     List<CloudGiftClient.ChatMessage> dmMessages,
                     String dmDraft, long dmCooldownRemainingMs,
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

        if (activeDmFriend != null) {
            PixelArtDraw.drawChatIcon(c, p, x + 14, y + 14, 28f);
            String titleName = activeDmFriend.displayName == null ? "FRIEND" : activeDmFriend.displayName.toUpperCase(Locale.US);
            if (titleName.length() > 16) titleName = titleName.substring(0, 14) + "..";
            PixelArtDraw.drawNormalText(c, p, "CHAT: " + titleName, x + 48, y + 36, 16.5f, 0xffffe8a4, true, false);
            GardenPanelRenderer.drawPopupHeaderControls(c, p, x + pw, y, ps);

            drawPrivateChatView(c, p, data, x, y, pw, ph, activeDmFriend, dmScrollOffset,
                    dmMessages, dmDraft, dmCooldownRemainingMs, statusMessage, busy);
            c.restore();
            return;
        }

        PixelArtDraw.drawFriendsIcon(c, p, x + 14, y + 14, 28f);
        PixelArtDraw.drawPixelText(c, p, "FRIENDS & PRIVATE CHAT", x + 48, y + 36, 16.5f, 0xffffe8a4, true, false);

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
            PixelArtDraw.drawPixelText(c, p, subTitles[i], tx + tabW * 0.5f, tabY + 26f, 12.5f, col, true, true);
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
        PixelArtDraw.drawPixelText(c, p, msg, x + pw * 0.5f, y + ph - 15, 11.5f, 0xffd5efc0, false, true);
        c.restore();
    }

    private void drawFriendsTab(Canvas c, Paint p, GardenPersistence.GameData data,
                                float x, float pw, float bodyT, float bodyB, int scroll,
                                List<CloudGiftClient.FriendEntry> friends, boolean busy) {
        PixelArtDraw.drawPixelText(c, p, "TAP CHAT OR GIFT WITH YOUR FRIENDS!",
                x + 16, bodyT + 22, 12f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 23, 12f, 0xffffffff, true, true);

        float listT = bodyT + 42f;
        if (friends.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO FRIENDS ADDED YET",
                    x + pw * 0.5f, listT + 56f, 15.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Open ADD FRIEND to browse gardeners or enter a Cloud ID!",
                    x + pw * 0.5f, listT + 84f, 11.8f, 0xffc6e0b8, false, true);
            PixelArtDraw.drawPixelText(c, p, "Your Cloud ID: " + data.cloudId,
                    x + pw * 0.5f, listT + 108f, 13f, 0xffffdc64, true, true);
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
            String fName = f.displayName == null ? "Gardener" : f.displayName;
            if (fName.length() > 14) fName = fName.substring(0, 12) + "..";
            PixelArtDraw.drawPixelText(c, p, fName + " (" + f.cloudId + ")",
                    x + 56, iy + rowH * 0.42f, 12.2f, 0xffffe89e, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "LV.%d  -  %.1f KG", f.level, f.totalKg),
                    x + 56, iy + rowH * 0.78f, 11f, 0xffcbe2be, false, false);

            // Private CHAT + Direct GIFT + Remove DEL buttons
            PixelArtDraw.drawGreenButton(c, p, x + pw - 246, iy + 6, x + pw - 178, iy + rowH - 6, !busy);
            PixelArtDraw.drawPixelText(c, p, "CHAT", x + pw - 212, iy + rowH * 0.63f, 11.5f, 0xffa8ff8e, true, true);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 174, iy + 6, x + pw - 106, iy + rowH - 6, !busy, busy);
            PixelArtDraw.drawPixelText(c, p, "GIFT", x + pw - 140, iy + rowH * 0.63f, 11.5f, 0xffffffff, true, true);

            PixelArtDraw.drawWoodButton(c, p, x + pw - 102, iy + 6, x + pw - 62, iy + rowH - 6, false, busy);
            PixelArtDraw.drawPixelText(c, p, "DEL", x + pw - 82, iy + rowH * 0.63f, 10.5f, 0xffffb3a0, true, true);
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 11.5f, 0xffffffff, true, true);

        boolean canDown = start < friends.size() - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 11.5f, 0xffffffff, true, true);
    }

    private void drawRequestsTab(Canvas c, Paint p, float x, float pw,
                                 float bodyT, float bodyB, int scroll,
                                 List<CloudGiftClient.FriendRequestEntry> incoming,
                                 List<CloudGiftClient.FriendRequestEntry> outgoing,
                                 boolean busy) {
        PixelArtDraw.drawPixelText(c, p,
                "INCOMING: " + incoming.size() + "   |   SENT PENDING: " + outgoing.size(),
                x + 16, bodyT + 22, 12.2f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 134, bodyT, x + pw - 14, bodyT + 36, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 74, bodyT + 23, 12f, 0xffffffff, true, true);

        float listT = bodyT + 42f;
        int totalRows = incoming.size() + outgoing.size();
        if (totalRows == 0) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO PENDING FRIEND REQUESTS",
                    x + pw * 0.5f, listT + 62f, 15.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Send requests in ADD FRIEND or ask friends to add your ID!",
                    x + pw * 0.5f, listT + 90f, 11.8f, 0xffc6e0b8, false, true);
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
                    x + 24, iy + rowH * 0.42f, 12.8f, isIncoming ? 0xffffe89e : 0xffd5efc0, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    isIncoming ? ("LV." + req.level + " wants to be your farm friend!") : ("Waiting for LV." + req.level + " to accept"),
                    x + 24, iy + rowH * 0.78f, 11f, 0xffcbe2be, false, false);

            if (isIncoming) {
                PixelArtDraw.drawGreenButton(c, p, x + pw - 216, iy + 6, x + pw - 122, iy + rowH - 6, !busy);
                PixelArtDraw.drawPixelText(c, p, "ACCEPT", x + pw - 169, iy + rowH * 0.63f, 11.5f, 0xffffffff, true, true);

                PixelArtDraw.drawWoodButton(c, p, x + pw - 118, iy + 6, x + pw - 62, iy + rowH - 6, false, busy);
                PixelArtDraw.drawPixelText(c, p, "NO", x + pw - 90, iy + rowH * 0.63f, 11.5f, 0xffffb3a0, true, true);
            } else {
                PixelArtDraw.drawWoodButton(c, p, x + pw - 154, iy + 6, x + pw - 62, iy + rowH - 6, false, busy);
                PixelArtDraw.drawPixelText(c, p, "CANCEL", x + pw - 108, iy + rowH * 0.63f, 11.5f, 0xffffffff, true, true);
            }
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 11.5f, 0xffffffff, true, true);

        boolean canDown = start < totalRows - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 11.5f, 0xffffffff, true, true);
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
        PixelArtDraw.drawPixelText(c, p, qText, x + 22, bodyT + 24, 11.5f,
                (searchQuery == null || searchQuery.isEmpty()) ? 0xff9ec796 : 0xffffe89e, false, false);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 232, bodyT, x + pw - 114, bodyT + 38f, true, busy);
        PixelArtDraw.drawPixelText(c, p, "ADD BY ID", x + pw - 173, bodyT + 24, 11.5f, 0xffffffff, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 108, bodyT, x + pw - 14, bodyT + 38f, !busy);
        PixelArtDraw.drawPixelText(c, p, "FIND", x + pw - 61, bodyT + 24, 12f, 0xffffffff, true, true);

        float listT = bodyT + 44f;
        if (players.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, bodyB,
                    0xff223824, 0xff121e14, 0xff446a45, 0xff182819, 2f);
            PixelArtDraw.drawPixelText(c, p, "NO GARDENERS MATCH / LOADED YET",
                    x + pw * 0.5f, listT + 56f, 14.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Tap FIND to browse cloud players or ADD BY ID (" + data.cloudId + ")",
                    x + pw * 0.5f, listT + 84f, 11.8f, 0xffc6e0b8, false, true);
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
                    x + 54, iy + rowH * 0.42f, 12.8f, 0xffffe89e, true, false);
            PixelArtDraw.drawPixelText(c, p,
                    String.format(Locale.US, "LV.%d  -  %.1f KG", u.level, u.totalKg),
                    x + 54, iy + rowH * 0.78f, 11f, 0xffcbe2be, false, false);

            if ("FRIEND".equals(u.relation)) {
                PixelArtDraw.drawWoodButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, false, true);
                PixelArtDraw.drawPixelText(c, p, "FRIEND", x + pw - 112, iy + rowH * 0.63f, 11.2f, 0xffa8f278, true, true);
            } else if ("OUTGOING".equals(u.relation)) {
                PixelArtDraw.drawWoodButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, false, true);
                PixelArtDraw.drawPixelText(c, p, "SENT", x + pw - 112, iy + rowH * 0.63f, 11.5f, 0xffffe582, true, true);
            } else if ("INCOMING".equals(u.relation)) {
                PixelArtDraw.drawGreenButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, !busy);
                PixelArtDraw.drawPixelText(c, p, "ACCEPT", x + pw - 112, iy + rowH * 0.63f, 11.5f, 0xffffffff, true, true);
            } else {
                PixelArtDraw.drawGreenButton(c, p, x + pw - 162, iy + 6, x + pw - 62, iy + rowH - 6, !busy);
                PixelArtDraw.drawPixelText(c, p, "+ ADD", x + pw - 112, iy + rowH * 0.63f, 12f, 0xffffffff, true, true);
            }
        }

        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 50, start > 0, start == 0);
        PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 31, 11.5f, 0xffffffff, true, true);

        boolean canDown = start < players.size() - maxVis;
        PixelArtDraw.drawWoodButton(c, p, x + pw - 50, bodyB - 52, x + pw - 14, bodyB - 2, canDown, !canDown);
        PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, bodyB - 21, 11.5f, 0xffffffff, true, true);
    }

    private void drawPrivateChatView(Canvas c, Paint p, GardenPersistence.GameData data,
                                     float x, float y, float pw, float ph,
                                     CloudGiftClient.FriendEntry friend, int scrollOffset,
                                     List<CloudGiftClient.ChatMessage> messages,
                                     String dmDraft, long cooldownRemainingMs,
                                     String statusMessage, boolean busy) {
        // Sub-header: [< BACK] [Friend ID / Level] [GIFT] [SYNC]
        float topY = y + 56f;
        float topH = 38f;
        PixelArtDraw.drawWoodButton(c, p, x + 14, topY, x + 94, topY + topH, false, false);
        PixelArtDraw.drawNormalText(c, p, "< BACK", x + 54, topY + 24, 12.5f, 0xffffe8a4, true, true);

        PixelArtDraw.drawPixelFrame(c, p, x + 98, topY, x + pw - 196, topY + topH,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawNormalText(c, p,
                friend.cloudId + " | LV." + friend.level + " PRIVATE",
                x + 106, topY + 24, 12.2f, 0xffcbe2be, true, false);

        PixelArtDraw.drawWoodButton(c, p, x + pw - 192, topY, x + pw - 118, topY + topH, !busy, busy);
        PixelArtDraw.drawNormalText(c, p, "GIFT", x + pw - 155, topY + 24, 12.5f, 0xffffe582, true, true);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 114, topY, x + pw - 14, topY + topH, !busy);
        PixelArtDraw.drawNormalText(c, p, "REFRESH", x + pw - 64, topY + 24, 12.5f, 0xffffffff, true, true);

        float listT = topY + topH + 6f;
        float inputY = y + ph - 78f;
        float listB = inputY - 6f;

        if (messages == null || messages.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, listB,
                    0xff1e3220, 0xff111d13, 0xff446a45, 0xff162618, 2f);
            PixelArtDraw.drawChatIcon(c, p, x + pw * 0.5f - 22f, listT + 30f, 44f);
            PixelArtDraw.drawNormalText(c, p, "NO PRIVATE MESSAGES YET",
                    x + pw * 0.5f, listT + 100f, 16.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawNormalText(c, p, "Tap below to message " + friend.displayName + " privately!",
                    x + pw * 0.5f, listT + 128f, 14f, 0xffc6e0b8, false, true);
        } else {
            int maxVis = 3;
            int total = messages.size();
            int maxScroll = Math.max(0, total - maxVis);
            int start = Math.max(0, Math.min(maxScroll, scrollOffset));
            float rowH = (listB - listT) / maxVis - 4f;

            for (int idx = 0; idx < maxVis; idx++) {
                int r = start + idx;
                if (r >= total) break;
                CloudGiftClient.ChatMessage m = messages.get(r);
                boolean isMe = data.cloudId != null && data.cloudId.equalsIgnoreCase(m.senderCloudId);
                float iy = listT + idx * (rowH + 4f);

                PixelArtDraw.drawPixelFrame(c, p, x + 14, iy, x + pw - 56, iy + rowH,
                        isMe ? 0xff2b472d : 0xff1f3422,
                        0xff121e14,
                        isMe ? 0xff7fb85c : 0xff436844,
                        0xff162618, 2f);

                String timeStr = TIME_FMT.format(new Date(m.createdAtMs));
                String header = isMe ? "YOU" : (m.senderDisplayName + " (Lv." + m.senderLevel + ")");
                PixelArtDraw.drawNormalText(c, p, header, x + 22, iy + 20f,
                        13.8f, isMe ? 0xffffe57a : 0xff9ef07a, true, false);
                PixelArtDraw.drawNormalText(c, p, timeStr, x + pw - 82, iy + 20f,
                        12.5f, 0xffa8c89e, false, true);

                String body = m.message == null ? "" : m.message;
                String[] lines = wrapTwoLines(p, body, pw - 92f, 15.2f);
                PixelArtDraw.drawNormalText(c, p, lines[0], x + 22, iy + 40f,
                        15.2f, 0xffffffff, false, false);
                if (lines[1] != null && !lines[1].isEmpty()) {
                    PixelArtDraw.drawNormalText(c, p, lines[1], x + 22, iy + 58f,
                            15.2f, 0xffffffff, false, false);
                }
            }

            PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 58, start > 0, start == 0);
            PixelArtDraw.drawNormalText(c, p, "UP", x + pw - 32, listT + 35, 12.5f, 0xffffffff, true, true);

            boolean canDown = start < maxScroll;
            PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listB - 58, x + pw - 14, listB, canDown, !canDown);
            PixelArtDraw.drawNormalText(c, p, "DN", x + pw - 32, listB - 23, 12.5f, 0xffffffff, true, true);
        }

        // Compose Bar
        float inputH = 42f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, inputY, x + pw - 138, inputY + inputH,
                0xff162417, 0xff0d150e, 0xff5a8a5b, 0xff172719, 2f);
        boolean hasDraft = dmDraft != null && !dmDraft.trim().isEmpty();
        String draftShown = hasDraft ? dmDraft.trim() : "TAP TO TYPE PRIVATE MESSAGE...";
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.SANS_SERIF);
        p.setTextSize(14.5f);
        float maxDraftW = (pw - 138f) - 32f;
        while (draftShown.length() > 6 && p.measureText(draftShown) > maxDraftW) {
            if (hasDraft) {
                draftShown = "..." + draftShown.substring(4);
            } else {
                draftShown = draftShown.substring(0, draftShown.length() - 4) + "...";
            }
        }
        p.setAntiAlias(prevAA);
        PixelArtDraw.drawNormalText(c, p, draftShown, x + 22, inputY + 26f,
                14.5f, hasDraft ? 0xffffffff : 0xff9ec796, false, false);

        boolean cooling = cooldownRemainingMs > 0L;
        int waitSec = (int) Math.ceil(cooldownRemainingMs / 1000.0);
        String btnText = busy ? "SENDING" : (cooling ? ("WAIT " + waitSec + "s") : "SEND");
        if (cooling || busy) {
            PixelArtDraw.drawWoodButton(c, p, x + pw - 132, inputY, x + pw - 14, inputY + inputH, false, true);
        } else {
            PixelArtDraw.drawGreenButton(c, p, x + pw - 132, inputY, x + pw - 14, inputY + inputH, true);
        }
        PixelArtDraw.drawNormalText(c, p, btnText, x + pw - 73, inputY + 26f,
                14.5f, (cooling || busy) ? 0xffffd888 : 0xffffffff, true, true);

        PixelArtDraw.fillRect(c, p, x + 12, y + ph - 30, x + pw - 12, y + ph - 10, 0xaa172619);
        String msg = busy ? "SYNCING PRIVATE CHAT..."
                : (cooling ? ("COOLDOWN: WAIT " + waitSec + "s")
                : (statusMessage != null && !statusMessage.isEmpty() ? statusMessage
                : ("PRIVATE CHAT WITH " + friend.displayName.toUpperCase(Locale.US))));
        PixelArtDraw.drawNormalText(c, p, msg, x + pw * 0.5f, y + ph - 14, 12f,
                cooling ? 0xffffdc7a : 0xffd5efc0, false, true);
    }

    private static String[] wrapTwoLines(Paint p, String text, float maxWidth, float textSize) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        p.setTypeface(Typeface.SANS_SERIF);
        p.setTextSize(textSize);
        if (text == null) {
            p.setAntiAlias(prevAA);
            return new String[]{"", null};
        }
        String s = text.trim();
        if (s.isEmpty() || p.measureText(s) <= maxWidth) {
            p.setAntiAlias(prevAA);
            return new String[]{s, null};
        }
        int split = s.length();
        while (split > 1 && p.measureText(s.substring(0, split)) > maxWidth) {
            split--;
        }
        int space = s.lastIndexOf(' ', split);
        if (space > 4) {
            split = space;
        }
        String line1 = s.substring(0, split).trim();
        String rest = s.substring(split).trim();
        if (p.measureText(rest) > maxWidth) {
            while (rest.length() > 4 && p.measureText(rest + "...") > maxWidth) {
                rest = rest.substring(0, rest.length() - 1);
            }
            rest = rest.trim() + "...";
        }
        p.setAntiAlias(prevAA);
        return new String[]{line1, rest};
    }
}
