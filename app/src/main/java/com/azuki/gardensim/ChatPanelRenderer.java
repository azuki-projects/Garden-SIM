package com.azuki.gardensim;

import android.graphics.Canvas;
import android.graphics.Paint;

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
        PixelArtDraw.drawPixelText(c, p, "GLOBAL FARM CHAT", x + 48, y + 36, 15.5f, 0xffffe8a4, true, false);

        GardenPanelRenderer.drawPopupHeaderControls(c, p, x + pw, y, ps);

        // Top info strip: Name button | Cooldown info | REFRESH button
        float topY = y + 58f;
        float topH = 34f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, topY, x + pw - 130, topY + topH,
                0xff223824, 0xff121e14, 0xff466f47, 0xff182819, 2f);
        PixelArtDraw.drawPixelText(c, p,
                "AS: " + data.displayName + " (" + data.cloudId + ")  |  TAP TO RENAME",
                x + 22, topY + 22, 10f, 0xffffe599, true, false);

        PixelArtDraw.drawGreenButton(c, p, x + pw - 124, topY, x + pw - 14, topY + topH, !busy);
        PixelArtDraw.drawPixelText(c, p, "REFRESH", x + pw - 69, topY + 22, 10.5f, 0xffffffff, true, true);

        // Chat message feed
        float listT = topY + topH + 6f;
        float inputY = y + ph - 74f;
        float listB = inputY - 6f;

        if (messages.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, listB,
                    0xff1e3220, 0xff111d13, 0xff446a45, 0xff162618, 2f);
            PixelArtDraw.drawChatIcon(c, p, x + pw * 0.5f - 22f, listT + 38f, 44f);
            PixelArtDraw.drawPixelText(c, p, "NO GLOBAL MESSAGES YET",
                    x + pw * 0.5f, listT + 106f, 14f, 0xffffe8a4, true, true);
            PixelArtDraw.drawPixelText(c, p, "Be the first farmer to say hello (5s cooldown between messages)!",
                    x + pw * 0.5f, listT + 130f, 10.5f, 0xffc6e0b8, false, true);
        } else {
            int maxVis = 4;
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
                PixelArtDraw.drawPixelText(c, p, header, x + 22, iy + rowH * 0.38f,
                        10.5f, isMe ? 0xffffe57a : 0xff9ef07a, true, false);
                PixelArtDraw.drawPixelText(c, p, timeStr, x + pw - 82, iy + rowH * 0.38f,
                        9f, 0xffa8c89e, false, true);

                String body = m.message == null ? "" : m.message;
                int maxChars = pw > 540f ? 62 : 48;
                if (body.length() > maxChars) {
                    body = body.substring(0, maxChars - 3) + "...";
                }
                PixelArtDraw.drawPixelText(c, p, body, x + 22, iy + rowH * 0.78f,
                        11f, 0xffffffff, false, false);
            }

            PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listT, x + pw - 14, listT + 56, start > 0, start == 0);
            PixelArtDraw.drawPixelText(c, p, "UP", x + pw - 32, listT + 34, 10.5f, 0xffffffff, true, true);

            boolean canDown = start < maxScroll;
            PixelArtDraw.drawWoodButton(c, p, x + pw - 50, listB - 56, x + pw - 14, listB, canDown, !canDown);
            PixelArtDraw.drawPixelText(c, p, "DN", x + pw - 32, listB - 22, 10.5f, 0xffffffff, true, true);
        }

        // Compose Bar: [TAP TO TYPE MESSAGE...] [SEND / WAIT Xs]
        float inputH = 38f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, inputY, x + pw - 138, inputY + inputH,
                0xff162417, 0xff0d150e, 0xff5a8a5b, 0xff172719, 2f);
        String draftShown = (chatDraft == null || chatDraft.trim().isEmpty())
                ? "TAP HERE TO CHAT (5s COOLDOWN)..."
                : chatDraft.trim();
        int maxDraftChars = pw > 540f ? 44 : 32;
        if (draftShown.length() > maxDraftChars) {
            draftShown = draftShown.substring(0, maxDraftChars - 3) + "...";
        }
        boolean hasDraft = chatDraft != null && !chatDraft.trim().isEmpty();
        PixelArtDraw.drawPixelText(c, p, draftShown, x + 22, inputY + 24,
                10.5f, hasDraft ? 0xffffffff : 0xff9ec796, false, false);

        boolean cooling = cooldownRemainingMs > 0L;
        int waitSec = (int) Math.ceil(cooldownRemainingMs / 1000.0);
        String btnText = busy ? "SENDING" : (cooling ? ("WAIT " + waitSec + "s") : "SEND");
        if (cooling || busy) {
            PixelArtDraw.drawWoodButton(c, p, x + pw - 132, inputY, x + pw - 14, inputY + inputH, false, true);
        } else {
            PixelArtDraw.drawGreenButton(c, p, x + pw - 132, inputY, x + pw - 14, inputY + inputH, true);
        }
        PixelArtDraw.drawPixelText(c, p, btnText, x + pw - 73, inputY + 24,
                11.5f, (cooling || busy) ? 0xffffd888 : 0xffffffff, true, true);

        // Bottom Status Bar
        PixelArtDraw.fillRect(c, p, x + 12, y + ph - 30, x + pw - 12, y + ph - 10, 0xaa172619);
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
        PixelArtDraw.drawPixelText(c, p, msg, x + pw * 0.5f, y + ph - 16, 10f,
                cooling ? 0xffffdc7a : 0xffd5efc0, false, true);

        c.restore();
    }
}
