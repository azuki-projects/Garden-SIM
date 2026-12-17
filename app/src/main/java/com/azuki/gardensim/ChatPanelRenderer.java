package com.azuki.gardensim;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class ChatPanelRenderer {
    private static final SimpleDateFormat TIME_FMT = new SimpleDateFormat("HH:mm", Locale.US);

    public void draw(Canvas c, Paint p, GardenPersistence.GameData data, int w, int h,
                     int scrollOffset, List<CloudGiftClient.ChatMessage> messages,
                     String chatDraft, long cooldownRemainingMs,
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
        PixelArtDraw.drawChatIcon(c, p, x + 14, y + 14, 28f);
        PixelArtDraw.drawNormalText(c, p, "GLOBAL FARM CHAT", x + 48, y + 36, 17.5f, 0xffffe8a4, true, false);

        GardenPanelRenderer.drawPopupHeaderControls(c, p, x + pw, y, ps);

        // Top info strip: Name edit box | REFRESH button
        float topY = y + 56f;
        float topH = 38f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, topY, x + pw - 130, topY + topH,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawNormalText(c, p,
                "NAME: " + data.displayName + " (" + data.cloudId + ") [EDIT]",
                x + 22, topY + 24, 13.5f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 124, topY, x + pw - 14, topY + topH, !busy);
        PixelArtDraw.drawNormalText(c, p, "REFRESH", x + pw - 69, topY + 24, 13.5f, 0xffffffff, true, true);

        // Chat message feed
        float listT = topY + topH + 6f;
        float inputY = y + ph - 78f;
        float listB = inputY - 6f;

        if (messages.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, listB,
                    0xff1e3220, 0xff111d13, 0xff446a45, 0xff162618, 2f);
            PixelArtDraw.drawChatIcon(c, p, x + pw * 0.5f - 22f, listT + 30f, 44f);
            PixelArtDraw.drawNormalText(c, p, "NO GLOBAL MESSAGES YET",
                    x + pw * 0.5f, listT + 100f, 17f, 0xffffe8a4, true, true);
            PixelArtDraw.drawNormalText(c, p, "Tap below to chat! (5s cooldown)",
                    x + pw * 0.5f, listT + 128f, 14.5f, 0xffc6e0b8, false, true);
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
                String header = (isMe ? "[YOU] " : "") + m.senderDisplayName + " (Lv." + m.senderLevel + ")";
                PixelArtDraw.drawNormalText(c, p, header, x + 22, iy + 20f,
                        14f, isMe ? 0xffffe57a : 0xff9ef07a, true, false);
                PixelArtDraw.drawNormalText(c, p, timeStr, x + pw - 82, iy + 20f,
                        12.5f, 0xffa8c89e, false, true);

                String body = m.message == null ? "" : m.message;
                String[] lines = wrapTwoLines(p, body, pw - 92f, 15.5f);
                PixelArtDraw.drawNormalText(c, p, lines[0], x + 22, iy + 40f,
                        15.5f, 0xffffffff, false, false);
                if (lines[1] != null && !lines[1].isEmpty()) {
                    PixelArtDraw.drawNormalText(c, p, lines[1], x + 22, iy + 58f,
                            15.5f, 0xffffffff, false, false);
                }
            }

            PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 58, start > 0, start == 0);
            PixelArtDraw.drawNormalText(c, p, "UP", x + pw - 32, listT + 35, 12.5f, 0xffffffff, true, true);

            boolean canDown = start < maxScroll;
            PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listB - 58, x + pw - 14, listB, canDown, !canDown);
            PixelArtDraw.drawNormalText(c, p, "DN", x + pw - 32, listB - 23, 12.5f, 0xffffffff, true, true);
        }

        // Compose Bar: [TAP TO TYPE MESSAGE...] [SEND / WAIT Xs]
        float inputH = 42f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, inputY, x + pw - 138, inputY + inputH,
                0xff162417, 0xff0d150e, 0xff5a8a5b, 0xff172719, 2f);
        boolean hasDraft = chatDraft != null && !chatDraft.trim().isEmpty();
        String draftShown = hasDraft ? chatDraft.trim() : "TAP TO TYPE MESSAGE...";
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

        // Bottom Status Bar
        PixelArtDraw.fillRect(c, p, x + 12, y + ph - 31, x + pw - 12, y + ph - 9, 0xaa172619);
        String msg;
        if (busy) {
            msg = "SENDING MESSAGE TO GLOBAL CHAT...";
        } else if (cooling) {
            msg = "COOLDOWN: WAIT " + waitSec + "s BEFORE NEXT MESSAGE";
        } else if (statusMessage != null && !statusMessage.isEmpty()) {
            msg = statusMessage;
        } else {
            msg = "GLOBAL CHAT READY - CAN CHAT EVERY 5 SECONDS";
        }
        PixelArtDraw.drawNormalText(c, p, msg, x + pw * 0.5f, y + ph - 14, 12.5f,
                cooling ? 0xffffdc7a : 0xffd5efc0, false, true);

        c.restore();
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
