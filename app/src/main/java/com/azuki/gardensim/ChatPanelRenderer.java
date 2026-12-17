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

    public float computePopupWidth(Paint p, int w, List<CloudGiftClient.ChatMessage> messages, String chatDraft) {
        float minW = Math.min(540f, w - 28f);
        float maxW = Math.min(w - 18f, 780f);
        if (maxW <= minW) return minW;
        float neededTextW = 0f;
        if (chatDraft != null && !chatDraft.trim().isEmpty()) {
            neededTextW = Math.max(neededTextW, PixelArtDraw.measureRichLineWidth(p, chatDraft.trim(), 14.5f, false) + 180f);
        }
        if (messages != null) {
            for (CloudGiftClient.ChatMessage m : messages) {
                if (m == null || m.message == null) continue;
                float lw = PixelArtDraw.measureRichLineWidth(p, m.message, 15.2f, false) + 86f;
                if (lw > neededTextW) neededTextW = lw;
            }
        }
        return Math.max(minW, Math.min(maxW, neededTextW));
    }

    public float computeMaxScroll(Paint p, int w, int h, List<CloudGiftClient.ChatMessage> messages, String chatDraft) {
        if (messages == null || messages.isEmpty()) return 0f;
        float pw = computePopupWidth(p, w, messages, chatDraft);
        float ph = Math.min(380f, h - 134f);
        float y = (h - ph) * 0.5f - 8f;
        float listT = y + 56f + 38f + 6f;
        float inputY = y + ph - 78f;
        float emojiTop = inputY - 36f;
        float listB = emojiTop - 5f;
        float contentH = measureTotalMessagesHeight(p, messages, pw - 68f);
        return Math.max(0f, contentH - (listB - listT));
    }

    private float measureTotalMessagesHeight(Paint p, List<CloudGiftClient.ChatMessage> messages, float textMaxW) {
        float total = 0f;
        for (CloudGiftClient.ChatMessage m : messages) {
            List<String> lines = PixelArtDraw.wrapRichLines(p, m.message == null ? "" : m.message, textMaxW, 15.2f, false);
            float cardH = 30f + Math.max(1, lines.size()) * 19f + 8f;
            total += cardH + 5f;
        }
        return total;
    }

    public void draw(Canvas c, Paint p, GardenPersistence.GameData data, int w, int h,
                     float scrollPx, List<CloudGiftClient.ChatMessage> messages,
                     String chatDraft, long cooldownRemainingMs,
                     String statusMessage, boolean busy) {

        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x880c140e);
        float ps = Math.max(0.75f, Math.min(1.30f, data.popupUiScale));
        c.save();
        c.scale(ps, ps, w * 0.5f, h * 0.5f);

        float pw = computePopupWidth(p, w, messages, chatDraft);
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
        float emojiTop = inputY - 36f;
        float listB = emojiTop - 5f;

        if (messages.isEmpty()) {
            PixelArtDraw.drawPixelFrame(c, p, x + 14, listT, x + pw - 14, listB,
                    0xff1e3220, 0xff111d13, 0xff446a45, 0xff162618, 2f);
            PixelArtDraw.drawChatIcon(c, p, x + pw * 0.5f - 22f, listT + 16f, 44f);
            PixelArtDraw.drawNormalText(c, p, "NO GLOBAL MESSAGES YET",
                    x + pw * 0.5f, listT + 84f, 16.5f, 0xffffe8a4, true, true);
            PixelArtDraw.drawNormalText(c, p, "Tap below to chat! Tap any pixel emoji to insert.",
                    x + pw * 0.5f, listT + 110f, 13.5f, 0xffc6e0b8, false, true);
        } else {
            float cardR = x + pw - 32f;
            float textMaxW = (cardR - (x + 22f)) - 14f;
            float contentH = measureTotalMessagesHeight(p, messages, textMaxW);
            float viewH = listB - listT;
            float maxScroll = Math.max(0f, contentH - viewH);
            float scroll = Math.max(0f, Math.min(maxScroll, scrollPx));

            c.save();
            c.clipRect(x + 12f, listT, x + pw - 28f, listB);
            float curY = listT - scroll;
            for (int r = 0; r < messages.size(); r++) {
                CloudGiftClient.ChatMessage m = messages.get(r);
                String body = m.message == null ? "" : m.message;
                List<String> lines = PixelArtDraw.wrapRichLines(p, body, textMaxW, 15.2f, false);
                float cardH = 30f + Math.max(1, lines.size()) * 19f + 8f;
                if (curY + cardH >= listT - 4f && curY <= listB + 4f) {
                    boolean isMe = data.cloudId != null && data.cloudId.equalsIgnoreCase(m.senderCloudId);
                    PixelArtDraw.drawPixelFrame(c, p, x + 14, curY, cardR, curY + cardH,
                            isMe ? 0xff2b472d : 0xff1f3422,
                            0xff121e14,
                            isMe ? 0xff7fb85c : 0xff436844,
                            0xff162618, 2f);

                    String timeStr = TIME_FMT.format(new Date(m.createdAtMs));
                    String header = (isMe ? "[YOU] " : "") + m.senderDisplayName + " (Lv." + m.senderLevel + ")";
                    PixelArtDraw.drawNormalText(c, p, header, x + 22, curY + 20f,
                            13.8f, isMe ? 0xffffe57a : 0xff9ef07a, true, false);
                    PixelArtDraw.drawNormalText(c, p, timeStr, cardR - 34f, curY + 20f,
                            12.2f, 0xffa8c89e, false, true);

                    float ly = curY + 41f;
                    for (String ln : lines) {
                        PixelArtDraw.drawRichLine(c, p, ln, x + 22, ly, 15.2f, 0xffffffff, false);
                        ly += 19f;
                    }
                }
                curY += cardH + 5f;
            }
            c.restore();

            PixelArtDraw.drawScrollBarLine(c, p, x + pw - 23f, listT, x + pw - 15f, listB,
                    scroll, maxScroll, viewH, contentH);
        }

        // 10 Built-in Pixel Emoji Picker Strip
        GardenModels.PixelEmoji[] emojis = GardenModels.PixelEmoji.values();
        float eGap = 4f;
        float eSlotW = (pw - 28f - eGap * (emojis.length - 1)) / emojis.length;
        for (int i = 0; i < emojis.length; i++) {
            float ex = x + 14f + i * (eSlotW + eGap);
            PixelArtDraw.drawPixelFrame(c, p, ex, emojiTop, ex + eSlotW, emojiTop + 32f,
                    0xff223824, 0xff111d13, 0xff4c754d, 0xff172719, 1.5f);
            float iconSz = Math.min(24f, Math.min(eSlotW - 4f, 24f));
            PixelArtDraw.drawEmoji(c, p, emojis[i], ex + (eSlotW - iconSz) * 0.5f, emojiTop + (32f - iconSz) * 0.5f, iconSz);
        }

        // Compose Bar: [TAP TO TYPE MESSAGE...] [SEND / WAIT Xs]
        float inputH = 42f;
        PixelArtDraw.drawPixelFrame(c, p, x + 14, inputY, x + pw - 138, inputY + inputH,
                0xff162417, 0xff0d150e, 0xff5a8a5b, 0xff172719, 2f);
        boolean hasDraft = chatDraft != null && !chatDraft.trim().isEmpty();
        String draftShown = hasDraft ? chatDraft.trim() : "TAP TO TYPE MESSAGE...";
        float maxDraftW = (pw - 138f) - 32f;
        while (draftShown.length() > 8 && PixelArtDraw.measureRichLineWidth(p, draftShown, 14.5f, false) > maxDraftW) {
            if (hasDraft) {
                draftShown = "..." + draftShown.substring(4);
            } else {
                draftShown = draftShown.substring(0, draftShown.length() - 4) + "...";
            }
        }
        PixelArtDraw.drawRichLine(c, p, draftShown, x + 22, inputY + 26f,
                14.5f, hasDraft ? 0xffffffff : 0xff9ec796, false);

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
            msg = "GLOBAL CHAT READY - UP TO 400 CHARS + 10 PIXEL EMOJIS";
        }
        PixelArtDraw.drawNormalText(c, p, msg, x + pw * 0.5f, y + ph - 14, 12.5f,
                cooling ? 0xffffdc7a : 0xffd5efc0, false, true);

        c.restore();
    }
}
