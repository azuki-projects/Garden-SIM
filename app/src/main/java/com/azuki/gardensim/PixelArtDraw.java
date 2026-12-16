package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

public final class PixelArtDraw {
    private static final Rect SRC = new Rect();
    private static final Rect DST = new Rect();

    private PixelArtDraw() {}

    public static void drawKenneyTile(Canvas c, Bitmap atlas, int tileId, float x, float y, float w, float h, Paint paint) {
        if (atlas == null || tileId < 0) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        int sx = (tileId % 12) * 16;
        int sy = (tileId / 12) * 16;
        SRC.set(sx, sy, sx + 16, sy + 16);
        DST.set((int) x, (int) y, (int) (x + w), (int) (y + h));
        c.drawBitmap(atlas, SRC, DST, paint);
    }

    public static void drawKenneyRegion(Canvas c, Bitmap atlas, int colStart, int rowStart, int cols, int rows,
                                        float x, float y, float w, float h, Paint paint) {
        if (atlas == null) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        SRC.set(colStart * 16, rowStart * 16, (colStart + cols) * 16, (rowStart + rows) * 16);
        DST.set((int) x, (int) y, (int) (x + w), (int) (y + h));
        c.drawBitmap(atlas, SRC, DST, paint);
    }

    public static void drawExtraTile(Canvas c, Bitmap extras, int tileIndex, float x, float y, float w, float h, Paint paint) {
        if (extras == null || tileIndex < 0) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        int sx = (tileIndex % 8) * 16;
        int sy = (tileIndex / 8) * 16;
        SRC.set(sx, sy, sx + 16, sy + 16);
        DST.set((int) x, (int) y, (int) (x + w), (int) (y + h));
        c.drawBitmap(extras, SRC, DST, paint);
    }

    public static void drawExtraIcon(Canvas c, Bitmap extras, int col, int row, float x, float y, float w, float h, Paint paint) {
        drawExtraTile(c, extras, row * 8 + col, x, y, w, h, paint);
    }

    public static void drawCropStage(Canvas c, Bitmap kenney, Bitmap extras, GardenModels.CropType type,
                                     int stage, float x, float y, float w, float h, Paint paint) {
        // stage: 0=sprout, 1=mid, 2=ripe, 3=item, 4=pouch
        if (type.customArtId >= 0) {
            drawCustomCropStage(c, paint, type.customArtId, stage, x, y, w, h);
            return;
        }
        int tile;
        switch (stage) {
            case 0: tile = type.sproutTile; break;
            case 1: tile = type.midTile; break;
            case 2: tile = type.ripeTile; break;
            case 3: tile = type.itemTile; break;
            default: tile = type.pouchTile; break;
        }
        if (type.useExtrasSheet) {
            drawExtraTile(c, extras, tile, x, y, w, h, paint);
        } else {
            drawKenneyTile(c, kenney, tile, x, y, w, h, paint);
        }
    }

    private static void drawCustomCropStage(Canvas c, Paint p, int artId, int stage,
                                            float x, float y, float w, float h) {
        float u = w / 16f;
        float v = h / 16f;
        // 0=Pineapple (gold), 1=Dragon Fruit (magenta), 2=Starfruit (bright yellow star), 3=Golden Melon (amber-gold)
        int mainCol = artId == 0 ? 0xfff5b935 : (artId == 1 ? 0xffe83d84 : (artId == 2 ? 0xffffea54 : 0xffffcf40));
        int hiCol = artId == 0 ? 0xffffe478 : (artId == 1 ? 0xffff88bc : (artId == 2 ? 0xfffffaad : 0xfffff29e));
        int shCol = artId == 0 ? 0xffb8741e : (artId == 1 ? 0xff9e1c52 : (artId == 2 ? 0xffd1961d : 0xffc78316));
        int leafCol = artId == 1 ? 0xff62d450 : 0xff49ab3c;
        int leafHi = artId == 1 ? 0xff9bf57a : 0xff7ae05e;

        if (stage == 0) {
            // Cute pixel sprout
            fillRect(c, p, x + u * 7f, y + v * 9f, x + u * 9f, y + v * 14f, 0xff3b872e);
            fillRect(c, p, x + u * 4f, y + v * 7f, x + u * 7.5f, y + v * 10f, leafCol);
            fillRect(c, p, x + u * 8.5f, y + v * 6f, x + u * 12f, y + v * 9.5f, leafHi);
            return;
        }
        if (stage == 1) {
            // Leafy mid plant with small bud
            fillRect(c, p, x + u * 4f, y + v * 7f, x + u * 12f, y + v * 14f, 0xff357d2b);
            fillRect(c, p, x + u * 3f, y + v * 5f, x + u * 7f, y + v * 10f, leafCol);
            fillRect(c, p, x + u * 9f, y + v * 5f, x + u * 13f, y + v * 10f, leafHi);
            fillRect(c, p, x + u * 6.5f, y + v * 6f, x + u * 9.5f, y + v * 9.5f, mainCol);
            return;
        }
        if (stage == 4) {
            // Seed pouch
            drawPixelFrame(c, p, x + u * 2.5f, y + v * 2f, x + u * 13.5f, y + v * 14.5f,
                    0xffd6b37c, 0xff281b12, 0xfff4d7a4, 0xff9e7c4e, Math.max(1.2f, u));
            fillRect(c, p, x + u * 3.5f, y + v * 3f, x + u * 12.5f, y + v * 5f, leafCol);
            fillRect(c, p, x + u * 5.2f, y + v * 6.2f, x + u * 10.8f, y + v * 12.0f, 0xff2b1e14);
            fillRect(c, p, x + u * 6f, y + v * 7f, x + u * 10f, y + v * 11f, mainCol);
            fillRect(c, p, x + u * 6.5f, y + v * 7.5f, x + u * 8f, y + v * 9f, hiCol);
            return;
        }

        // stage == 2 (ripe in soil) or stage == 3 (harvested fruit icon)
        float ox = x;
        float oy = (stage == 2) ? y - v * 0.5f : y;
        if (stage == 2) {
            // Vine/base leaves behind fruit
            fillRect(c, p, x + u * 2f, y + v * 10f, x + u * 14f, y + v * 14.5f, 0xff347a29);
            fillRect(c, p, x + u * 3f, y + v * 9f, x + u * 13f, y + v * 12f, leafCol);
        }

        if (artId == 0) {
            // Pineapple: spiky crown + diamond gold body
            fillRect(c, p, ox + u * 6f, oy + v * 1f, ox + u * 10f, oy + v * 5.5f, 0xff2d6b24);
            fillRect(c, p, ox + u * 4f, oy + v * 2.5f, ox + u * 12f, oy + v * 5.5f, leafCol);
            fillRect(c, p, ox + u * 7f, oy + v * 1.2f, ox + u * 9f, oy + v * 4.5f, leafHi);
            drawPixelFrame(c, p, ox + u * 4f, oy + v * 5f, ox + u * 12f, oy + v * 14.2f,
                    mainCol, 0xff3a220c, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 6f, oy + v * 7f, ox + u * 7.2f, oy + v * 8.2f, shCol);
            fillRect(c, p, ox + u * 8.8f, oy + v * 8.5f, ox + u * 10f, oy + v * 9.7f, shCol);
            fillRect(c, p, ox + u * 6f, oy + v * 10.5f, ox + u * 7.2f, oy + v * 11.7f, shCol);
        } else if (artId == 1) {
            // Dragon Fruit: bright magenta body + green flame scales
            drawPixelFrame(c, p, ox + u * 3.5f, oy + v * 3.5f, ox + u * 12.5f, oy + v * 13.8f,
                    mainCol, 0xff420a24, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 6.5f, oy + v * 1.5f, ox + u * 9.5f, oy + v * 4.2f, leafHi);
            fillRect(c, p, ox + u * 2.2f, oy + v * 6.5f, ox + u * 4.5f, oy + v * 8.2f, leafCol);
            fillRect(c, p, ox + u * 11.5f, oy + v * 6.5f, ox + u * 13.8f, oy + v * 8.2f, leafHi);
            fillRect(c, p, ox + u * 2.5f, oy + v * 10f, ox + u * 4.8f, oy + v * 11.5f, leafCol);
            fillRect(c, p, ox + u * 11.2f, oy + v * 10f, ox + u * 13.5f, oy + v * 11.5f, leafCol);
            fillRect(c, p, ox + u * 5.8f, oy + v * 6.5f, ox + u * 7.5f, oy + v * 8.2f, 0xffffe6f2);
        } else if (artId == 2) {
            // Starfruit: glowing 5-point star silhouette
            fillRect(c, p, ox + u * 6.2f, oy + v * 1.5f, ox + u * 9.8f, oy + v * 14f, 0xff4f3206);
            fillRect(c, p, ox + u * 1.8f, oy + v * 5.2f, ox + u * 14.2f, oy + v * 9.2f, 0xff4f3206);
            fillRect(c, p, ox + u * 3.5f, oy + v * 8.5f, ox + u * 12.5f, oy + v * 13.8f, 0xff4f3206);
            fillRect(c, p, ox + u * 6.8f, oy + v * 2.2f, ox + u * 9.2f, oy + v * 13.2f, mainCol);
            fillRect(c, p, ox + u * 2.6f, oy + v * 5.9f, ox + u * 13.4f, oy + v * 8.5f, mainCol);
            fillRect(c, p, ox + u * 4.4f, oy + v * 8.0f, ox + u * 11.6f, oy + v * 12.8f, shCol);
            fillRect(c, p, ox + u * 5.5f, oy + v * 6.5f, ox + u * 10.5f, oy + v * 10.5f, mainCol);
            fillRect(c, p, ox + u * 6.8f, oy + v * 4.5f, ox + u * 8.6f, oy + v * 7.5f, hiCol);
        } else {
            // Golden Melon: plump royal gold melon with stem & sparkles
            fillRect(c, p, ox + u * 7f, oy + v * 1.5f, ox + u * 9f, oy + v * 4.0f, leafCol);
            fillRect(c, p, ox + u * 8.5f, oy + v * 1.8f, ox + u * 11f, oy + v * 3.2f, leafHi);
            drawPixelFrame(c, p, ox + u * 2.8f, oy + v * 3.8f, ox + u * 13.2f, oy + v * 14.0f,
                    mainCol, 0xff472c06, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 5.5f, oy + v * 4.8f, ox + u * 6.6f, oy + v * 13.0f, shCol);
            fillRect(c, p, ox + u * 9.4f, oy + v * 4.8f, ox + u * 10.5f, oy + v * 13.0f, shCol);
            fillRect(c, p, ox + u * 4.2f, oy + v * 5.5f, ox + u * 5.4f, oy + v * 7.2f, 0xffffffff);
            fillRect(c, p, ox + u * 11.8f, oy + v * 2.2f, ox + u * 13.2f, oy + v * 3.6f, 0xffffffaa);
        }
    }

    public static void drawDecorProp(Canvas c, Bitmap kenney, Bitmap extras, GardenModels.DecorType type,
                                     float x, float y, float w, float h, Paint paint) {
        if (type.useExtrasSheet) {
            drawExtraTile(c, extras, type.tileId, x, y, w, h, paint);
        } else {
            drawKenneyTile(c, kenney, type.tileId, x, y, w, h, paint);
        }
    }

    public static void fillRect(Canvas c, Paint p, float l, float t, float r, float b, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRect(l, t, r, b, p);
    }

    public static void strokeRect(Canvas c, Paint p, float l, float t, float r, float b, int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawRect(l, t, r, b, p);
        p.setStyle(Paint.Style.FILL);
    }

    /**
     * Draws a tactile 16-bit pixel-art framed box with dark outer border,
     * top/left highlight bevel, and bottom/right shadow bevel.
     */
    public static void drawPixelFrame(Canvas c, Paint p, float l, float t, float r, float b,
                                      int fillColor, int borderColor, int highlightColor, int shadowColor, float px) {
        // Drop shadow
        fillRect(c, p, l + px, t + px, r + px, b + px, 0x55101812);
        // Outer dark pixel outline (clipped corners)
        fillRect(c, p, l + px, t, r - px, b, borderColor);
        fillRect(c, p, l, t + px, r, b - px, borderColor);
        // Inner body
        fillRect(c, p, l + px, t + px, r - px, b - px, fillColor);
        // Top & left pixel bevel highlight
        fillRect(c, p, l + px, t + px, r - px, t + px * 2, highlightColor);
        fillRect(c, p, l + px, t + px, l + px * 2, b - px, highlightColor);
        // Bottom & right pixel bevel shadow
        fillRect(c, p, l + px, b - px * 2, r - px, b - px, shadowColor);
        fillRect(c, p, r - px * 2, t + px, r - px, b - px, shadowColor);
    }

    public static void drawWoodPanel(Canvas c, Paint p, float l, float t, float r, float b, float px) {
        drawPixelFrame(c, p, l, t, r, b, 0xff2b432b, 0xff162118, 0xff5a854a, 0xff1c2c1d, px);
        // Inner wooden trim
        fillRect(c, p, l + px * 2, t + px * 2, r - px * 2, b - px * 2, 0xff365435);
    }

    public static void drawWoodButton(Canvas c, Paint p, float l, float t, float r, float b, boolean active, boolean disabled) {
        float px = Math.max(2f, Math.min(4f, (b - t) * 0.08f));
        int fill = disabled ? 0xff4c564c : (active ? 0xffd1853f : 0xff9b5d32);
        int hi = disabled ? 0xff6e7a6e : (active ? 0xffffc26e : 0xffc8834b);
        int sh = disabled ? 0xff333a33 : (active ? 0xff8a4c21 : 0xff63371b);
        drawPixelFrame(c, p, l, t, r, b, fill, 0xff1b1410, hi, sh, px);
    }

    public static void drawGreenButton(Canvas c, Paint p, float l, float t, float r, float b, boolean active) {
        float px = Math.max(2f, Math.min(4f, (b - t) * 0.08f));
        int fill = active ? 0xff5fa346 : 0xff3e6b38;
        int hi = active ? 0xff9ae06e : 0xff659e56;
        int sh = active ? 0xff3b6e29 : 0xff244221;
        drawPixelFrame(c, p, l, t, r, b, fill, 0xff142115, hi, sh, px);
    }

    public static void drawPixelText(Canvas c, Paint p, String text, float x, float y, float size,
                                     int color, boolean isTitle, boolean center) {
        p.setTypeface(isTitle ? PixelFontHelper.getTitleFont() : PixelFontHelper.getBodyFont());
        p.setTextSize(size);
        p.setFakeBoldText(false);
        p.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        float shadowOff = Math.max(1.5f, size * 0.09f);
        p.setColor(0xbb141913);
        c.drawText(text, x + shadowOff, y + shadowOff, p);
        p.setColor(color);
        c.drawText(text, x, y, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    public static void drawPixelTextAlpha(Canvas c, Paint p, String text, float x, float y, float size,
                                          int rgb, int alpha, boolean isTitle, boolean center) {
        int a = Math.max(0, Math.min(255, alpha));
        int col = (a << 24) | (rgb & 0x00FFFFFF);
        p.setTypeface(isTitle ? PixelFontHelper.getTitleFont() : PixelFontHelper.getBodyFont());
        p.setTextSize(size);
        p.setFakeBoldText(false);
        p.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        float shadowOff = Math.max(1.5f, size * 0.09f);
        int shadowAlpha = (int) (a * 0.75f);
        p.setColor((shadowAlpha << 24) | 0x141913);
        c.drawText(text, x + shadowOff, y + shadowOff, p);
        p.setColor(col);
        c.drawText(text, x, y, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    public static void drawEnvelopeIcon(Canvas c, Paint p, float x, float y, float w, float h) {
        float px = Math.max(2f, w / 12f);
        drawPixelFrame(c, p, x, y + px * 2, x + w, y + h - px, 0xfff5e4be, 0xff2b1c12, 0xfffff6de, 0xffcfa975, px * 0.75f);
        // Envelope V-flap lines
        fillRect(c, p, x + px * 1.5f, y + px * 3, x + px * 3.5f, y + px * 4.5f, 0xff8d5e37);
        fillRect(c, p, x + w - px * 3.5f, y + px * 3, x + w - px * 1.5f, y + px * 4.5f, 0xff8d5e37);
        fillRect(c, p, x + px * 3.5f, y + px * 4.5f, x + px * 5.2f, y + px * 6f, 0xff8d5e37);
        fillRect(c, p, x + w - px * 5.2f, y + px * 4.5f, x + w - px * 3.5f, y + px * 6f, 0xff8d5e37);
        fillRect(c, p, x + w * 0.5f - px, y + px * 5.8f, x + w * 0.5f + px, y + px * 7.2f, 0xffc9493b);
    }

    public static void drawSettingsIcon(Canvas c, Paint p, float x, float y, float sz) {
        float u = sz / 10f;
        int col = 0xfff5e9c2;
        int dark = 0xff2b3c2c;
        // Gear teeth (top, bottom, left, right, corners)
        fillRect(c, p, x + u * 4, y + u * 0.5f, x + u * 6, y + u * 9.5f, col);
        fillRect(c, p, x + u * 0.5f, y + u * 4, x + u * 9.5f, y + u * 6, col);
        fillRect(c, p, x + u * 2, y + u * 2, x + u * 8, y + u * 8, col);
        // Inner hole
        fillRect(c, p, x + u * 3.6f, y + u * 3.6f, x + u * 6.4f, y + u * 6.4f, dark);
    }

    public static void drawScaleIcon(Canvas c, Paint p, float x, float y, float sz) {
        float u = sz / 10f;
        int col = 0xffa8f278;
        // Outer dashed box + diagonal expand arrows
        fillRect(c, p, x + u * 1, y + u * 1, x + u * 4.5f, y + u * 2.2f, col);
        fillRect(c, p, x + u * 1, y + u * 1, x + u * 2.2f, y + u * 4.5f, col);
        fillRect(c, p, x + u * 5.5f, y + u * 7.8f, x + u * 9, y + u * 9, col);
        fillRect(c, p, x + u * 7.8f, y + u * 5.5f, x + u * 9, y + u * 9, col);
        fillRect(c, p, x + u * 3, y + u * 3, x + u * 7, y + u * 7, 0xffffe57a);
    }

    public static void drawMusicNoteIcon(Canvas c, Paint p, float x, float y, float sz) {
        float u = sz / 10f;
        int col = 0xffffe57a;
        fillRect(c, p, x + u * 3.5f, y + u * 1.5f, x + u * 8.5f, y + u * 3.0f, col);
        fillRect(c, p, x + u * 3.5f, y + u * 1.5f, x + u * 4.8f, y + u * 7.5f, col);
        fillRect(c, p, x + u * 7.2f, y + u * 1.5f, x + u * 8.5f, y + u * 7.0f, col);
        fillRect(c, p, x + u * 1.6f, y + u * 6.4f, x + u * 4.8f, y + u * 8.8f, col);
        fillRect(c, p, x + u * 5.5f, y + u * 5.8f, x + u * 8.5f, y + u * 8.2f, col);
    }

    public static void drawFriendsIcon(Canvas c, Paint p, float x, float y, float sz) {
        float u = sz / 10f;
        // Left farmer (straw hat + green shirt)
        fillRect(c, p, x + u * 0.8f, y + u * 2.0f, x + u * 4.4f, y + u * 3.1f, 0xffefd068);
        fillRect(c, p, x + u * 1.6f, y + u * 3.1f, x + u * 3.6f, y + u * 5.0f, 0xfff5caa0);
        fillRect(c, p, x + u * 1.0f, y + u * 5.2f, x + u * 4.2f, y + u * 8.8f, 0xff7ad45a);
        // Right friend (blue shirt)
        fillRect(c, p, x + u * 5.4f, y + u * 1.6f, x + u * 9.0f, y + u * 2.7f, 0xffd97d42);
        fillRect(c, p, x + u * 6.2f, y + u * 2.7f, x + u * 8.2f, y + u * 4.6f, 0xfff5caa0);
        fillRect(c, p, x + u * 5.6f, y + u * 4.8f, x + u * 8.8f, y + u * 8.8f, 0xff5fa8e8);
    }

    public static void drawChatIcon(Canvas c, Paint p, float x, float y, float sz) {
        float u = sz / 10f;
        drawPixelFrame(c, p, x + u * 0.6f, y + u * 1.2f, x + u * 9.4f, y + u * 7.2f,
                0xfffff6d6, 0xff221912, 0xffffffff, 0xffd2be8a, Math.max(1.5f, u * 0.7f));
        // Speech tail
        fillRect(c, p, x + u * 2.2f, y + u * 7.0f, x + u * 4.2f, y + u * 8.4f, 0xff221912);
        fillRect(c, p, x + u * 2.4f, y + u * 6.8f, x + u * 3.8f, y + u * 7.9f, 0xfffff6d6);
        fillRect(c, p, x + u * 2.0f, y + u * 8.2f, x + u * 3.2f, y + u * 9.2f, 0xff221912);
        // 3 pixel dots inside bubble
        fillRect(c, p, x + u * 2.6f, y + u * 3.7f, x + u * 3.7f, y + u * 4.8f, 0xff497d36);
        fillRect(c, p, x + u * 4.5f, y + u * 3.7f, x + u * 5.6f, y + u * 4.8f, 0xff497d36);
        fillRect(c, p, x + u * 6.4f, y + u * 3.7f, x + u * 7.5f, y + u * 4.8f, 0xff497d36);
    }
}
