package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;

public final class PixelArtDraw {
    private static final Rect SRC = new Rect();
    private static final Rect DST = new Rect();

    private static final int BARN_W = 48;
    private static final int BARN_H = 64;
    private static final int SOIL_W = 28;
    private static final int SOIL_H = 24;
    private static final int SOIL_VARIANTS = 4;

    private static Bitmap barnBitmap;
    private static final Bitmap[] soilDryBitmaps = new Bitmap[SOIL_VARIANTS];
    private static final Bitmap[] soilWetBitmaps = new Bitmap[SOIL_VARIANTS];
    private static Bitmap exoticCropsAtlas;
    private static Bitmap sprinklersAtlas;
    private static Bitmap storageBuildingBitmap;
    private static Bitmap harvestStandBitmap;
    private static Bitmap mutationsAtlas;
    private static Bitmap emojisAtlas;

    private PixelArtDraw() {}

    public static void setExoticCropsAtlas(Bitmap atlas) {
        exoticCropsAtlas = atlas;
    }

    public static void setSprinklersAtlas(Bitmap atlas) {
        sprinklersAtlas = atlas;
    }

    public static void setStorageBuildingBitmap(Bitmap bmp) {
        storageBuildingBitmap = bmp;
    }

    public static void setHarvestStandBitmap(Bitmap bmp) {
        harvestStandBitmap = bmp;
    }

    public static void setMutationsAtlas(Bitmap atlas) {
        mutationsAtlas = atlas;
    }

    public static void setEmojisAtlas(Bitmap atlas) {
        emojisAtlas = atlas;
    }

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
            if (exoticCropsAtlas != null && type.customArtId < 49) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFFFFFFF);
                paint.setAlpha(255);
                int col = Math.max(0, Math.min(4, stage));
                int sx = col * 32;
                int sy = type.customArtId * 32;
                SRC.set(sx, sy, sx + 32, sy + 32);
                DST.set((int) x, (int) y, (int) (x + w), (int) (y + h));
                c.drawBitmap(exoticCropsAtlas, SRC, DST, paint);
                return;
            }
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
        // 0=Pineapple, 1=Dragon Fruit, 2=Starfruit, 3=Golden Melon,
        // 4=Durian, 5=Mangosteen, 6=Royal Truffle, 7=Crystal Berry, 8=Moon Peach,
        // 9=Saffron Bloom, 10=Sunburst Citrus, 11=Emerald Fig, 12=Phoenix Pepper, 13=Celestial Lotus
        int mainCol;
        int hiCol;
        int shCol;
        int leafCol;
        int leafHi;
        switch (artId) {
            case 0:
                mainCol = 0xfff5b935; hiCol = 0xffffe478; shCol = 0xffb8741e;
                leafCol = 0xff49ab3c; leafHi = 0xff7ae05e;
                break;
            case 1:
                mainCol = 0xffe83d84; hiCol = 0xffff88bc; shCol = 0xff9e1c52;
                leafCol = 0xff62d450; leafHi = 0xff9bf57a;
                break;
            case 2:
                mainCol = 0xffffea54; hiCol = 0xfffffaad; shCol = 0xffd1961d;
                leafCol = 0xff49ab3c; leafHi = 0xff7ae05e;
                break;
            case 3:
                mainCol = 0xffffcf40; hiCol = 0xfffff29e; shCol = 0xffc78316;
                leafCol = 0xff49ab3c; leafHi = 0xff7ae05e;
                break;
            case 4: // Durian
                mainCol = 0xffa6b83e; hiCol = 0xffdce374; shCol = 0xff66751d;
                leafCol = 0xff4b8c32; leafHi = 0xff77c44f;
                break;
            case 5: // Mangosteen
                mainCol = 0xff73277a; hiCol = 0xffb85ec2; shCol = 0xff45124a;
                leafCol = 0xff52b541; leafHi = 0xff89e86b;
                break;
            case 6: // Royal Truffle
                mainCol = 0xff6b432b; hiCol = 0xffb58157; shCol = 0xff3b2113;
                leafCol = 0xff8f6f3b; leafHi = 0xffd4ae63;
                break;
            case 7: // Crystal Berry
                mainCol = 0xff45d1f5; hiCol = 0xffccf7ff; shCol = 0xff1e78b0;
                leafCol = 0xff4cb8a8; leafHi = 0xff8df5e2;
                break;
            case 8: // Moon Peach
                mainCol = 0xffebb8f0; hiCol = 0xffffebff; shCol = 0xffa86eb3;
                leafCol = 0xff65b592; leafHi = 0xff9ef0c8;
                break;
            case 9: // Saffron Bloom
                mainCol = 0xff9b4de0; hiCol = 0xffd4a3ff; shCol = 0xff5c2196;
                leafCol = 0xff459e3c; leafHi = 0xff78d968;
                break;
            case 10: // Sunburst Citrus
                mainCol = 0xffff9124; hiCol = 0xffffdf75; shCol = 0xffc4530c;
                leafCol = 0xff3ea638; leafHi = 0xff74de5d;
                break;
            case 11: // Emerald Fig
                mainCol = 0xff3eb86b; hiCol = 0xff9cf5b2; shCol = 0xff1e7540;
                leafCol = 0xff4ca840; leafHi = 0xff84e36f;
                break;
            case 12: // Phoenix Pepper
                mainCol = 0xfff03c26; hiCol = 0xffffc547; shCol = 0xff96150c;
                leafCol = 0xff4ea638; leafHi = 0xff87db5e;
                break;
            default: // 13 = Celestial Lotus
                mainCol = 0xffff94c8; hiCol = 0xffffeff8; shCol = 0xffbf4b8b;
                leafCol = 0xff45b89a; leafHi = 0xff8cf2d5;
                break;
        }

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
        } else if (artId == 3) {
            // Golden Melon: plump royal gold melon with stem & sparkles
            fillRect(c, p, ox + u * 7f, oy + v * 1.5f, ox + u * 9f, oy + v * 4.0f, leafCol);
            fillRect(c, p, ox + u * 8.5f, oy + v * 1.8f, ox + u * 11f, oy + v * 3.2f, leafHi);
            drawPixelFrame(c, p, ox + u * 2.8f, oy + v * 3.8f, ox + u * 13.2f, oy + v * 14.0f,
                    mainCol, 0xff472c06, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 5.5f, oy + v * 4.8f, ox + u * 6.6f, oy + v * 13.0f, shCol);
            fillRect(c, p, ox + u * 9.4f, oy + v * 4.8f, ox + u * 10.5f, oy + v * 13.0f, shCol);
            fillRect(c, p, ox + u * 4.2f, oy + v * 5.5f, ox + u * 5.4f, oy + v * 7.2f, 0xffffffff);
            fillRect(c, p, ox + u * 11.8f, oy + v * 2.2f, ox + u * 13.2f, oy + v * 3.6f, 0xffffffaa);
        } else if (artId == 4) {
            // Durian: spiky oval olive-gold husk + stem
            fillRect(c, p, ox + u * 7.2f, oy + v * 1.4f, ox + u * 8.8f, oy + v * 3.8f, 0xff5c3d1b);
            fillRect(c, p, ox + u * 2.4f, oy + v * 5.5f, ox + u * 13.6f, oy + v * 7.0f, shCol);
            fillRect(c, p, ox + u * 2.0f, oy + v * 8.8f, ox + u * 14.0f, oy + v * 10.3f, shCol);
            drawPixelFrame(c, p, ox + u * 3.2f, oy + v * 3.6f, ox + u * 12.8f, oy + v * 14.0f,
                    mainCol, 0xff363d0e, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 5.4f, oy + v * 6.2f, ox + u * 7.2f, oy + v * 8.0f, hiCol);
            fillRect(c, p, ox + u * 8.8f, oy + v * 9.0f, ox + u * 10.6f, oy + v * 11.0f, hiCol);
            fillRect(c, p, ox + u * 5.6f, oy + v * 10.5f, ox + u * 7.4f, oy + v * 12.0f, 0xffffe97a);
        } else if (artId == 5) {
            // Mangosteen: royal purple orb with bright 4-petal green calyx
            drawPixelFrame(c, p, ox + u * 3.2f, oy + v * 4.4f, ox + u * 12.8f, oy + v * 14.0f,
                    mainCol, 0xff2b0930, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 6.8f, oy + v * 1.4f, ox + u * 9.2f, oy + v * 4.8f, 0xff453118);
            fillRect(c, p, ox + u * 4.0f, oy + v * 3.4f, ox + u * 12.0f, oy + v * 5.4f, leafCol);
            fillRect(c, p, ox + u * 5.5f, oy + v * 3.0f, ox + u * 10.5f, oy + v * 4.8f, leafHi);
            fillRect(c, p, ox + u * 5.0f, oy + v * 6.8f, ox + u * 6.6f, oy + v * 8.5f, 0xfff7d4ff);
        } else if (artId == 6) {
            // Royal Truffle: gnarled marbled luxury truffle with gold flecks
            drawPixelFrame(c, p, ox + u * 2.8f, oy + v * 4.0f, ox + u * 13.2f, oy + v * 13.8f,
                    mainCol, 0xff241208, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 4.4f, oy + v * 3.0f, ox + u * 11.4f, oy + v * 5.2f, mainCol);
            fillRect(c, p, ox + u * 5.0f, oy + v * 6.0f, ox + u * 6.8f, oy + v * 7.6f, 0xffffdb75);
            fillRect(c, p, ox + u * 8.8f, oy + v * 7.5f, ox + u * 10.6f, oy + v * 9.2f, 0xffffdb75);
            fillRect(c, p, ox + u * 6.2f, oy + v * 10.2f, ox + u * 8.2f, oy + v * 11.8f, hiCol);
        } else if (artId == 7) {
            // Crystal Berry: faceted sapphire-cyan crystal berry cluster + sparkles
            fillRect(c, p, ox + u * 5.5f, oy + v * 2.0f, ox + u * 10.5f, oy + v * 4.6f, leafCol);
            fillRect(c, p, ox + u * 7.0f, oy + v * 1.4f, ox + u * 9.0f, oy + v * 3.5f, leafHi);
            drawPixelFrame(c, p, ox + u * 2.6f, oy + v * 4.8f, ox + u * 8.6f, oy + v * 11.8f,
                    mainCol, 0xff0d3c63, hiCol, shCol, Math.max(1.1f, u * 0.8f));
            drawPixelFrame(c, p, ox + u * 7.4f, oy + v * 4.8f, ox + u * 13.4f, oy + v * 11.8f,
                    mainCol, 0xff0d3c63, hiCol, shCol, Math.max(1.1f, u * 0.8f));
            drawPixelFrame(c, p, ox + u * 4.8f, oy + v * 7.6f, ox + u * 11.2f, oy + v * 14.2f,
                    mainCol, 0xff0d3c63, hiCol, shCol, Math.max(1.1f, u * 0.8f));
            fillRect(c, p, ox + u * 6.4f, oy + v * 9.0f, ox + u * 8.0f, oy + v * 10.8f, 0xffffffff);
            fillRect(c, p, ox + u * 12.2f, oy + v * 2.2f, ox + u * 13.8f, oy + v * 3.8f, 0xffffffff);
        } else if (artId == 8) {
            // Moon Peach: luminescent lavender-rose heart peach + crescent gleam
            fillRect(c, p, ox + u * 7.4f, oy + v * 1.8f, ox + u * 11.2f, oy + v * 4.0f, leafHi);
            drawPixelFrame(c, p, ox + u * 2.8f, oy + v * 3.8f, ox + u * 13.2f, oy + v * 14.0f,
                    mainCol, 0xff4e2259, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 7.2f, oy + v * 4.6f, ox + u * 8.6f, oy + v * 11.0f, shCol);
            fillRect(c, p, ox + u * 4.2f, oy + v * 5.6f, ox + u * 6.2f, oy + v * 8.2f, 0xffffffff);
            fillRect(c, p, ox + u * 9.6f, oy + v * 6.5f, ox + u * 11.4f, oy + v * 9.2f, 0xffffc2df);
            fillRect(c, p, ox + u * 12.0f, oy + v * 1.8f, ox + u * 13.4f, oy + v * 3.2f, 0xfffff7ad);
        } else if (artId == 9) {
            // Saffron Bloom: violet petals with vivid crimson-gold stigmas
            fillRect(c, p, ox + u * 6.8f, oy + v * 9.5f, ox + u * 9.2f, oy + v * 14.5f, leafCol);
            drawPixelFrame(c, p, ox + u * 2.2f, oy + v * 5.2f, ox + u * 13.8f, oy + v * 11.2f,
                    mainCol, 0xff300d54, hiCol, shCol, Math.max(1.1f, u * 0.85f));
            drawPixelFrame(c, p, ox + u * 4.8f, oy + v * 2.8f, ox + u * 11.2f, oy + v * 10.6f,
                    mainCol, 0xff300d54, hiCol, shCol, Math.max(1.1f, u * 0.85f));
            fillRect(c, p, ox + u * 6.4f, oy + v * 2.0f, ox + u * 7.6f, oy + v * 6.8f, 0xffff3b28);
            fillRect(c, p, ox + u * 8.4f, oy + v * 2.0f, ox + u * 9.6f, oy + v * 6.8f, 0xffffcc33);
        } else if (artId == 10) {
            // Sunburst Citrus: radiant tangerine-gold citrus with emerald leaf & sunrays
            fillRect(c, p, ox + u * 7.4f, oy + v * 1.4f, ox + u * 11.8f, oy + v * 3.8f, leafHi);
            drawPixelFrame(c, p, ox + u * 2.6f, oy + v * 3.6f, ox + u * 13.4f, oy + v * 14.2f,
                    mainCol, 0xff6e2500, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 5.0f, oy + v * 5.6f, ox + u * 7.0f, oy + v * 7.6f, 0xfffff7ad);
            fillRect(c, p, ox + u * 7.4f, oy + v * 8.0f, ox + u * 10.8f, oy + v * 10.6f, hiCol);
            fillRect(c, p, ox + u * 1.4f, oy + v * 7.2f, ox + u * 2.4f, oy + v * 8.8f, 0xffffea6e);
            fillRect(c, p, ox + u * 13.6f, oy + v * 7.2f, ox + u * 14.6f, oy + v * 8.8f, 0xffffea6e);
        } else if (artId == 11) {
            // Emerald Fig: jade teardrop fig with ruby jewel center
            fillRect(c, p, ox + u * 6.8f, oy + v * 1.4f, ox + u * 9.2f, oy + v * 4.2f, leafHi);
            drawPixelFrame(c, p, ox + u * 4.8f, oy + v * 3.6f, ox + u * 11.2f, oy + v * 7.8f,
                    mainCol, 0xff104223, hiCol, shCol, Math.max(1.1f, u * 0.85f));
            drawPixelFrame(c, p, ox + u * 3.0f, oy + v * 6.0f, ox + u * 13.0f, oy + v * 14.0f,
                    mainCol, 0xff104223, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            fillRect(c, p, ox + u * 6.0f, oy + v * 8.4f, ox + u * 10.0f, oy + v * 12.0f, 0xffe02b5b);
            fillRect(c, p, ox + u * 6.8f, oy + v * 9.2f, ox + u * 8.4f, oy + v * 10.8f, 0xffffb5c8);
        } else if (artId == 12) {
            // Phoenix Pepper: fiery crimson-gold curved chili + ember sparks
            fillRect(c, p, ox + u * 6.8f, oy + v * 1.6f, ox + u * 9.4f, oy + v * 4.4f, leafHi);
            drawPixelFrame(c, p, ox + u * 4.2f, oy + v * 4.0f, ox + u * 11.6f, oy + v * 10.6f,
                    mainCol, 0xff4f0904, hiCol, shCol, Math.max(1.2f, u * 0.9f));
            drawPixelFrame(c, p, ox + u * 5.8f, oy + v * 9.2f, ox + u * 12.2f, oy + v * 14.0f,
                    mainCol, 0xff4f0904, hiCol, shCol, Math.max(1.1f, u * 0.8f));
            fillRect(c, p, ox + u * 5.6f, oy + v * 5.6f, ox + u * 7.6f, oy + v * 8.4f, 0xffffe55c);
            fillRect(c, p, ox + u * 2.0f, oy + v * 3.0f, ox + u * 3.4f, oy + v * 4.4f, 0xffffce47);
            fillRect(c, p, ox + u * 12.6f, oy + v * 5.0f, ox + u * 14.0f, oy + v * 6.4f, 0xffffea75);
        } else {
            // 13 = Celestial Lotus: layered pearl-pink blossom + star-gold core
            fillRect(c, p, ox + u * 2.2f, oy + v * 10.2f, ox + u * 13.8f, oy + v * 13.8f, leafCol);
            drawPixelFrame(c, p, ox + u * 2.4f, oy + v * 5.4f, ox + u * 13.6f, oy + v * 11.6f,
                    mainCol, 0xff661645, hiCol, shCol, Math.max(1.1f, u * 0.85f));
            drawPixelFrame(c, p, ox + u * 4.8f, oy + v * 2.6f, ox + u * 11.2f, oy + v * 10.6f,
                    hiCol, 0xff661645, 0xffffffff, mainCol, Math.max(1.1f, u * 0.85f));
            fillRect(c, p, ox + u * 6.6f, oy + v * 5.8f, ox + u * 9.4f, oy + v * 8.6f, 0xffffe663);
            fillRect(c, p, ox + u * 2.0f, oy + v * 2.0f, ox + u * 3.4f, oy + v * 3.4f, 0xfffff7ad);
            fillRect(c, p, ox + u * 12.6f, oy + v * 2.0f, ox + u * 14.0f, oy + v * 3.4f, 0xfffff7ad);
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

    private static final Typeface NORMAL_REGULAR = Typeface.SANS_SERIF;
    private static final Typeface NORMAL_BOLD = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);

    public static void drawPixelText(Canvas c, Paint p, String text, float x, float y, float size,
                                     int color, boolean isTitle, boolean center) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        p.setTypeface(isTitle ? NORMAL_BOLD : NORMAL_REGULAR);
        p.setTextSize(size);
        p.setFakeBoldText(false);
        p.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        float shadowOff = Math.max(1.2f, size * 0.07f);
        p.setColor(0xbb141913);
        c.drawText(text, x + shadowOff, y + shadowOff, p);
        p.setColor(color);
        c.drawText(text, x, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        p.setAntiAlias(prevAA);
    }

    public static void drawPixelTextAlpha(Canvas c, Paint p, String text, float x, float y, float size,
                                          int rgb, int alpha, boolean isTitle, boolean center) {
        int a = Math.max(0, Math.min(255, alpha));
        int col = (a << 24) | (rgb & 0x00FFFFFF);
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        p.setTypeface(isTitle ? NORMAL_BOLD : NORMAL_REGULAR);
        p.setTextSize(size);
        p.setFakeBoldText(false);
        p.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        float shadowOff = Math.max(1.2f, size * 0.07f);
        int shadowAlpha = (int) (a * 0.75f);
        p.setColor((shadowAlpha << 24) | 0x141913);
        c.drawText(text, x + shadowOff, y + shadowOff, p);
        p.setColor(col);
        c.drawText(text, x, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        p.setAntiAlias(prevAA);
    }

    public static void drawPixelTitleText(Canvas c, Paint p, String text, float x, float y, float size,
                                          int color, boolean center) {
        p.setTypeface(PixelFontHelper.getTitleFont());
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

    public static void drawNormalText(Canvas c, Paint p, String text, float x, float y, float size,
                                      int color, boolean bold, boolean center) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        p.setTypeface(bold ? NORMAL_BOLD : NORMAL_REGULAR);
        p.setTextSize(size);
        p.setFakeBoldText(false);
        p.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        float shadowOff = Math.max(1.2f, size * 0.07f);
        p.setColor(0xaa111711);
        c.drawText(text, x + shadowOff, y + shadowOff, p);
        p.setColor(color);
        c.drawText(text, x, y, p);
        p.setTextAlign(Paint.Align.LEFT);
        p.setAntiAlias(prevAA);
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

    public static void drawBarnBuilding(Canvas c, Paint paint, float l, float t, float r, float b) {
        Bitmap bmp = getOrCreateBarnBitmap();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        SRC.set(0, 0, BARN_W, BARN_H);
        DST.set((int) l, (int) t, (int) r, (int) b);
        c.drawBitmap(bmp, SRC, DST, paint);
    }

    public static void drawStorageBuilding(Canvas c, Bitmap kenneyFallback, Paint paint, float l, float t, float r, float b) {
        if (storageBuildingBitmap != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(255);
            SRC.set(0, 0, storageBuildingBitmap.getWidth(), storageBuildingBitmap.getHeight());
            DST.set((int) l, (int) t, (int) r, (int) b);
            c.drawBitmap(storageBuildingBitmap, SRC, DST, paint);
            return;
        }
        drawKenneyRegion(c, kenneyFallback, 9, 7, 3, 4, l, t, r - l, b - t, paint);
    }

    public static void drawHarvestStand(Canvas c, Paint paint, float l, float t, float r, float b) {
        if (harvestStandBitmap != null) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFFFFFFF);
            paint.setAlpha(255);
            SRC.set(0, 0, harvestStandBitmap.getWidth(), harvestStandBitmap.getHeight());
            DST.set((int) l, (int) t, (int) r, (int) b);
            c.drawBitmap(harvestStandBitmap, SRC, DST, paint);
            return;
        }
        drawWoodPanel(c, paint, l, t, r, b, 3f);
        drawPixelText(c, paint, "1M", (l + r) * 0.5f, (t + b) * 0.55f, 15f, 0xffffe582, true, true);
    }

    public static void drawSoilPlot(Canvas c, Paint paint, float l, float t, float r, float b,
                                    boolean watered, int variantSeed) {
        int idx = Math.abs(variantSeed) % SOIL_VARIANTS;
        Bitmap bmp = getOrCreateSoilBitmap(watered, idx);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(255);
        SRC.set(0, 0, SOIL_W, SOIL_H);
        DST.set((int) l, (int) t, (int) r, (int) b);
        c.drawBitmap(bmp, SRC, DST, paint);
    }

    private static Bitmap getOrCreateBarnBitmap() {
        if (barnBitmap != null) return barnBitmap;
        Bitmap bmp = Bitmap.createBitmap(BARN_W, BARN_H, Bitmap.Config.ARGB_8888);

        final int outline = 0xff1e130f;
        final int groundShadow = 0x55122011;

        // Stone foundation palette
        final int stoneMortar = 0xff3b3532;
        final int stoneDark = 0xff5a544f;
        final int stoneMid = 0xff7b736c;
        final int stoneLight = 0xff9f968c;
        final int mossCol = 0xff4d7533;

        // Barn red plank siding palette
        final int redShadow = 0xff541711;
        final int redSeam = 0xff661c15;
        final int redDark = 0xff80251c;
        final int redMid = 0xff9f3023;
        final int redLight = 0xffba3e2e;
        final int redHighlight = 0xffce513e;

        // Cream / oak painted trim palette
        final int trimShadow = 0xff967d57;
        final int trimMid = 0xffd5be95;
        final int trimLight = 0xfff3e5c6;

        // Weathered dark slate-cedar shingle roof palette
        final int roofOutline = 0xff1d1614;
        final int roofDeep = 0xff362925;
        final int roofDark = 0xff4a3933;
        final int roofMid = 0xff5e4941;
        final int roofLight = 0xff745c52;
        final int roofLichen = 0xff4f6145;

        // Iron hardware
        final int ironDark = 0xff262930;
        final int ironHi = 0xff68707d;

        // 1. Soft ground shadow underneath & right-side overhang
        for (int y = 59; y < 64; y++) {
            int xStart = (y == 63) ? 4 : 2;
            int xEnd = (y == 63) ? 44 : 46;
            for (int x = xStart; x < xEnd; x++) {
                bmp.setPixel(x, y, groundShadow);
            }
        }

        // 2. Main barn body silhouette (x = 4..43, y = 26..59)
        for (int y = 26; y <= 59; y++) {
            for (int x = 4; x <= 43; x++) {
                if (x == 4 || x == 43 || y == 59) {
                    bmp.setPixel(x, y, outline);
                } else if (y >= 55) {
                    // Cobblestone foundation
                    if (y == 55) {
                        bmp.setPixel(x, y, stoneMortar);
                    } else {
                        int stoneIdx = (x + (y % 2) * 3) % 6;
                        int col;
                        if (stoneIdx == 0) col = stoneMortar;
                        else if (stoneIdx == 1 || stoneIdx == 2) col = stoneLight;
                        else if (stoneIdx == 3 || stoneIdx == 4) col = stoneMid;
                        else col = stoneDark;
                        if (y == 58) col = stoneDark;
                        if (y == 58 && (x == 6 || x == 7 || x == 39 || x == 40)) col = mossCol;
                        bmp.setPixel(x, y, col);
                    }
                } else {
                    // Vertical painted wooden planks (width 3px)
                    int relX = x - 5;
                    boolean isSeam = (relX % 3 == 0);
                    int plankIdx = relX / 3;
                    int base;
                    if (y <= 29) {
                        base = redShadow; // Deep under-eave cast shadow
                    } else if (isSeam) {
                        base = redSeam;
                    } else {
                        int tone = (plankIdx * 3 + y / 7) % 4;
                        if (tone == 0) base = redLight;
                        else if (tone == 1 || tone == 2) base = redMid;
                        else base = redDark;
                        if (x <= 8 || x >= 40) base = redDark; // Corner depth
                        if ((y == 33 || y == 48) && relX % 3 == 1) base = redSeam; // Nail heads
                    }
                    bmp.setPixel(x, y, base);
                }
            }
        }

        // Corner vertical oak/cream trim boards
        for (int y = 27; y <= 55; y++) {
            bmp.setPixel(5, y, trimMid);
            bmp.setPixel(6, y, y <= 29 ? trimShadow : trimLight);
            bmp.setPixel(41, y, y <= 29 ? trimShadow : trimMid);
            bmp.setPixel(42, y, trimShadow);
        }

        // 3. Gambrel Gable Front Wall (triangular/stepped peak above y = 26)
        // Profile from y = 10..26:
        // y = 10..15: half-width widens from 2 to 11 (x = 24 - hw .. 23 + hw)
        // y = 16..26: half-width widens from 11 to 18 (x = 24 - hw .. 23 + hw)
        for (int y = 10; y <= 26; y++) {
            int hw = barnGableHalfWidth(y);
            int gxL = 23 - hw;
            int gxR = 24 + hw;
            for (int x = gxL; x <= gxR; x++) {
                int relX = x - 5;
                if (x <= gxL + 1 || x >= gxR - 1) {
                    bmp.setPixel(x, y, (x <= gxL + 1) ? trimLight : trimMid);
                } else if (relX % 3 == 0) {
                    bmp.setPixel(x, y, redSeam);
                } else {
                    int tone = ((relX / 3) + y / 5) % 3;
                    bmp.setPixel(x, y, tone == 0 ? redLight : (tone == 1 ? redMid : redHighlight));
                }
            }
        }

        // Horizontal beam dividing gable from lower wall (y = 28..29)
        for (int x = 6; x <= 41; x++) {
            bmp.setPixel(x, 28, trimShadow);
            bmp.setPixel(x, 29, trimMid);
        }

        // 4. Shingled Gambrel Roof Overhang (left/right slopes + top ridge)
        for (int y = 8; y <= 28; y++) {
            int hw = barnGableHalfWidth(y);
            int roofOuterL = Math.max(1, 23 - hw - 4);
            int roofInnerL = 23 - hw;
            int roofInnerR = 24 + hw;
            int roofOuterR = Math.min(46, 24 + hw + 4);

            // Top peak cap at y = 8..9
            if (y <= 9) {
                for (int x = roofOuterL; x <= roofOuterR; x++) {
                    if (y == 8 || x == roofOuterL || x == roofOuterR) {
                        bmp.setPixel(x, y, roofOutline);
                    } else {
                        bmp.setPixel(x, y, roofLight);
                    }
                }
                continue;
            }

            // Left roof slope
            for (int x = roofOuterL; x <= roofInnerL; x++) {
                if (x == roofOuterL || x == roofInnerL) {
                    bmp.setPixel(x, y, roofOutline);
                } else {
                    bmp.setPixel(x, y, pickShingleColor(x, y, true,
                            roofDeep, roofDark, roofMid, roofLight, roofLichen));
                }
            }
            // Right roof slope
            for (int x = roofInnerR; x <= roofOuterR; x++) {
                if (x == roofInnerR || x == roofOuterR) {
                    bmp.setPixel(x, y, roofOutline);
                } else {
                    bmp.setPixel(x, y, pickShingleColor(x, y, false,
                            roofDeep, roofDark, roofMid, roofLight, roofLichen));
                }
            }
        }
        // Bottom eave edge along outer roof overhang (y = 28..29)
        for (int x = 1; x <= 6; x++) {
            bmp.setPixel(x, 28, roofOutline);
            bmp.setPixel(x, 27, roofDeep);
        }
        for (int x = 41; x <= 46; x++) {
            bmp.setPixel(x, 28, roofOutline);
            bmp.setPixel(x, 27, roofDeep);
        }
        // Gable bargeboard highlight right inside roof slope
        for (int y = 10; y <= 27; y++) {
            int hw = barnGableHalfWidth(y);
            int gxL = 23 - hw;
            int gxR = 24 + hw;
            if (gxL >= 2 && gxL < BARN_W) bmp.setPixel(gxL, y, trimLight);
            if (gxR >= 0 && gxR < BARN_W - 1) bmp.setPixel(gxR, y, trimShadow);
        }

        // 5. Rooftop Cupola Vent + Weathervane (x = 20..27, y = 0..9)
        // Weathervane spire
        bmp.setPixel(23, 0, ironHi);
        bmp.setPixel(24, 0, ironDark);
        bmp.setPixel(22, 1, ironHi);
        bmp.setPixel(23, 1, ironDark);
        bmp.setPixel(24, 1, ironDark);
        bmp.setPixel(25, 1, ironHi);
        bmp.setPixel(23, 2, ironDark);
        bmp.setPixel(24, 2, ironDark);
        // Little peaked cupola roof
        for (int x = 21; x <= 26; x++) bmp.setPixel(x, 3, roofOutline);
        for (int x = 20; x <= 27; x++) bmp.setPixel(x, 4, (x == 20 || x == 27) ? roofOutline : roofLight);
        for (int x = 19; x <= 28; x++) bmp.setPixel(x, 5, (x == 19 || x == 28) ? roofOutline : roofMid);
        // Cupola louvered body
        for (int y = 6; y <= 8; y++) {
            bmp.setPixel(20, y, outline);
            bmp.setPixel(21, y, trimLight);
            for (int x = 22; x <= 25; x++) {
                bmp.setPixel(x, y, (y == 7) ? 0xff2b1b14 : trimMid);
            }
            bmp.setPixel(26, y, trimShadow);
            bmp.setPixel(27, y, outline);
        }

        // 6. Hayloft Hoist Beam + Double Hayloft Doors (x = 17..30, y = 17..27)
        // Pulley beam jutting out at y = 12..15
        for (int x = 22; x <= 25; x++) bmp.setPixel(x, 12, trimLight);
        for (int x = 22; x <= 25; x++) bmp.setPixel(x, 13, trimShadow);
        bmp.setPixel(23, 14, ironDark);
        bmp.setPixel(24, 14, ironHi);
        bmp.setPixel(23, 15, ironDark);

        // Hayloft frame & interior golden hay
        final int hayDark = 0xff9f6f1b;
        final int hayMid = 0xffd6a234;
        final int hayLight = 0xfff5d462;
        for (int y = 17; y <= 27; y++) {
            for (int x = 17; x <= 30; x++) {
                if (x == 17 || x == 30 || y == 17 || y == 27) {
                    bmp.setPixel(x, y, (y == 17 || x == 17) ? trimLight : trimShadow);
                } else if (x <= 21) {
                    // Left loft shutter door (closed with diagonal brace)
                    boolean brace = (x - 18 == (y - 18) / 2);
                    bmp.setPixel(x, y, brace ? trimMid : (x == 21 ? outline : redDark));
                } else if (x >= 27) {
                    // Right loft shutter swung slightly ajar
                    bmp.setPixel(x, y, x == 27 ? outline : trimMid);
                } else {
                    // Warm dark loft opening with stacked hay at bottom
                    if (y >= 22) {
                        int straw = (x * 3 + y * 5) % 4;
                        bmp.setPixel(x, y, straw == 0 ? hayLight : (straw <= 2 ? hayMid : hayDark));
                    } else {
                        bmp.setPixel(x, y, 0xff24130d);
                    }
                }
            }
        }

        // 7. Main Double Barn Doors (x = 13..34, y = 34..56)
        // Outer cream frame + sill
        for (int y = 34; y <= 55; y++) {
            for (int x = 13; x <= 34; x++) {
                boolean border = (y == 34 || x == 13 || x == 34);
                if (border) {
                    bmp.setPixel(x, y, (y == 34 || x == 13) ? trimLight : trimShadow);
                } else if (y == 35) {
                    bmp.setPixel(x, y, outline);
                } else if (x == 23 || x == 24) {
                    // Center door gap & latch
                    bmp.setPixel(x, y, (y == 45 || y == 46) ? ironHi : outline);
                } else {
                    // Left door leaf (14..22), Right door leaf (25..33)
                    int lx = (x < 23) ? (x - 14) : (x - 25); // 0..8
                    int ly = y - 36; // 0..19
                    boolean outerTrim = (lx == 0 || lx == 8 || ly == 0 || ly == 19);
                    boolean midRail = (ly == 9 || ly == 10);
                    // X-brace inside upper & lower halves
                    int halfY = (ly < 10) ? ly : (ly - 10);
                    boolean diag1 = Math.abs(lx - halfY) <= 0;
                    boolean diag2 = Math.abs((8 - lx) - halfY) <= 0;
                    if (outerTrim || midRail || diag1 || diag2) {
                        bmp.setPixel(x, y, (lx == 0 || ly == 0) ? trimLight : trimMid);
                    } else {
                        int plank = (lx % 2 == 0) ? redMid : redDark;
                        bmp.setPixel(x, y, plank);
                    }
                }
            }
        }
        // Stone threshold sill under main doors
        for (int x = 13; x <= 34; x++) {
            bmp.setPixel(x, 56, stoneLight);
            bmp.setPixel(x, 57, stoneMid);
        }
        // Forged iron strap hinges on left & right door outer edges
        int[] hingeRows = {38, 39, 51, 52};
        for (int hy : hingeRows) {
            for (int dx = 0; dx < 3; dx++) {
                bmp.setPixel(14 + dx, hy, dx == 2 ? ironHi : ironDark);
                bmp.setPixel(33 - dx, hy, dx == 2 ? ironHi : ironDark);
            }
        }

        // 8. Cozy Amber-Lit Side Windows (left: x=7..11, right: x=36..40, y=38..45)
        drawBarnWindow(bmp, 7, 38, trimLight, trimShadow, outline);
        drawBarnWindow(bmp, 36, 38, trimLight, trimShadow, outline);

        // 9. Ground-level Barn Accents (Hay bale bottom-left, wooden barrel bottom-right)
        // Mini golden hay bale (x = 5..10, y = 52..57)
        for (int y = 52; y <= 57; y++) {
            for (int x = 5; x <= 10; x++) {
                if (x == 5 || x == 10 || y == 52 || y == 57) {
                    bmp.setPixel(x, y, outline);
                } else if (x == 7 && y >= 53 && y <= 56) {
                    bmp.setPixel(x, y, 0xff754f22); // Twine tie
                } else {
                    bmp.setPixel(x, y, (y == 53) ? hayLight : ((x + y) % 2 == 0 ? hayMid : hayDark));
                }
            }
        }
        // Wooden water barrel / milk churn (x = 37..41, y = 51..57)
        for (int y = 51; y <= 57; y++) {
            for (int x = 37; x <= 41; x++) {
                if (x == 37 || x == 41 || y == 51 || y == 57) {
                    bmp.setPixel(x, y, outline);
                } else if (y == 53 || y == 55) {
                    bmp.setPixel(x, y, ironDark); // Iron hoops
                } else {
                    bmp.setPixel(x, y, (x == 38) ? 0xffb87b44 : 0xff8a5529);
                }
            }
        }

        barnBitmap = bmp;
        return barnBitmap;
    }

    private static int barnGableHalfWidth(int y) {
        if (y <= 15) {
            // Upper gentler slope: y=8..15 -> hw 2..11
            return 2 + ((y - 8) * 9) / 7;
        }
        // Lower steeper slope: y=16..28 -> hw 11..19
        return 11 + ((y - 16) * 8) / 12;
    }

    private static int pickShingleColor(int x, int y, boolean leftSide,
                                        int deep, int dark, int mid, int light, int lichen) {
        int row = y / 3;
        boolean rowBottom = (y % 3 == 2);
        int tabShift = (row % 2 == 0) ? 0 : 2;
        boolean joint = ((x + tabShift) % 4 == 0);
        if (rowBottom) return deep;
        if (joint) return dark;
        if ((x * 7 + y * 13) % 19 == 0) return lichen;
        if (leftSide) {
            // Left slope gets warm morning sunlight
            return ((x + row) % 3 == 0) ? light : mid;
        } else {
            return ((x + row) % 4 == 0) ? mid : dark;
        }
    }

    private static void drawBarnWindow(Bitmap bmp, int wx, int wy, int trimLight, int trimShadow, int outline) {
        final int glassGlow = 0xffffd873;
        final int glassWarm = 0xffe69c35;
        final int mullion = 0xff4a311e;
        for (int y = wy; y <= wy + 7; y++) {
            for (int x = wx; x <= wx + 4; x++) {
                if (x == wx || x == wx + 4 || y == wy || y == wy + 7) {
                    bmp.setPixel(x, y, (y == wy + 7) ? trimLight : trimShadow);
                } else if (x == wx + 2 || y == wy + 3) {
                    bmp.setPixel(x, y, mullion);
                } else {
                    bmp.setPixel(x, y, (y < wy + 3) ? glassGlow : glassWarm);
                }
            }
        }
        // Dark outer outline top & sides
        for (int x = wx; x <= wx + 4; x++) bmp.setPixel(x, wy - 1, outline);
    }

    private static Bitmap getOrCreateSoilBitmap(boolean watered, int variant) {
        Bitmap[] cache = watered ? soilWetBitmaps : soilDryBitmaps;
        if (cache[variant] != null) return cache[variant];

        Bitmap bmp = Bitmap.createBitmap(SOIL_W, SOIL_H, Bitmap.Config.ARGB_8888);

        // Organic tilled soil palettes
        final int rimDark = watered ? 0xff1e1008 : 0xff3b2313;
        final int rimHi = watered ? 0xff623b23 : 0xffa8774b;
        final int rimShadow = watered ? 0xff28150b : 0xff4d2f1a;

        final int ridgeCrest = watered ? 0xff694026 : 0xffb38152;
        final int ridgeTop = watered ? 0xff59351f : 0xffa17045;
        final int loamMid = watered ? 0xff452716 : 0xff855733;
        final int loamDeep = watered ? 0xff381e10 : 0xff73492a;
        final int furrowShadow = watered ? 0xff241209 : 0xff56341d;
        final int clodDark = watered ? 0xff1b0d06 : 0xff432614;
        final int speckWarm = watered ? 0xff74492d : 0xffc08f5f;
        final int pebbleCol = watered ? 0xff4f5961 : 0xff938b81;

        // Wet specular & micro-puddle colors
        final int puddleDeep = 0xff295770;
        final int puddleMid = 0xff4080a3;
        final int puddleGlint = 0xff9ae0ff;
        final int dampSheen = 0xff6a94ad;

        for (int y = 0; y < SOIL_H; y++) {
            for (int x = 0; x < SOIL_W; x++) {
                // Rounded corners so plot beds sit cleanly in meadow grass
                boolean isCorner = (x == 0 || x == SOIL_W - 1) && (y == 0 || y == SOIL_H - 1);
                if (isCorner) {
                    bmp.setPixel(x, y, 0x00000000);
                    continue;
                }

                // Deterministic micro-hash per pixel & variant
                int h = (x * 73856093) ^ (y * 19349663) ^ ((variant + 1) * 83492791);
                h = (h ^ (h >>> 13)) * 1274126177;
                int roll = (h >>> 24) & 0xff;

                // Outer 1px organic earthen rim
                if (x == 0 || x == SOIL_W - 1 || y == 0 || y == SOIL_H - 1) {
                    bmp.setPixel(x, y, rimDark);
                    continue;
                }
                if (y == 1) {
                    bmp.setPixel(x, y, (roll < 70) ? ridgeTop : rimHi);
                    continue;
                }
                if (y == SOIL_H - 2) {
                    bmp.setPixel(x, y, (roll < 60) ? furrowShadow : rimShadow);
                    continue;
                }
                if (x == 1 || x == SOIL_W - 2) {
                    bmp.setPixel(x, y, (x == 1) ? loamMid : rimShadow);
                    continue;
                }

                // 4 horizontal plowed furrows with slight natural undulation
                int wave = ((x + variant * 3) % 7 < 2) ? 1 : 0;
                int fy = (y - 2 + wave) % 5; // 0=trough, 1=lower slope, 2=crest, 3=upper mid, 4=slope

                int col;
                if (fy == 0) {
                    col = furrowShadow;
                    if (watered) {
                        // Puddles collect in the recessed furrow troughs!
                        boolean puddleZone = ((x + variant * 5 + (y / 5) * 7) % 11) < 5;
                        if (puddleZone) {
                            if (roll < 42) col = puddleGlint;
                            else if (roll < 155) col = puddleMid;
                            else col = puddleDeep;
                        } else if (roll < 35) {
                            col = dampSheen;
                        }
                    } else if (roll < 28) {
                        col = clodDark;
                    }
                } else if (fy == 2) {
                    if (roll < 95) col = ridgeCrest;
                    else if (roll < 210) col = ridgeTop;
                    else col = speckWarm;
                    if (watered && roll >= 232) {
                        // Crisp moisture sheen along wet furrow crests
                        col = dampSheen;
                    }
                } else if (fy == 1) {
                    col = (roll < 140) ? loamDeep : loamMid;
                    if (watered && roll < 20) col = puddleDeep;
                } else if (fy == 3) {
                    col = (roll < 120) ? ridgeTop : loamMid;
                } else {
                    col = (roll < 140) ? loamMid : loamDeep;
                }

                // Natural dirt clods, crumbs & occasional pebble
                if (fy != 0) {
                    if (roll > 246) col = pebbleCol;
                    else if (roll < 14) col = clodDark;
                    else if (!watered && roll > 236) col = speckWarm;
                }

                bmp.setPixel(x, y, col);
            }
        }

        cache[variant] = bmp;
        return bmp;
    }

    public static void drawMutationIcon(Canvas c, Paint p, GardenModels.MutationType mut,
                                        float x, float y, float sz, float elapsedSec) {
        if (mut == null) return;
        if (mutationsAtlas != null) {
            boolean prevAA = p.isAntiAlias();
            boolean prevFilter = p.isFilterBitmap();
            p.setAntiAlias(true);
            p.setFilterBitmap(true);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(255);
            int frame = (elapsedSec > 0f && (((int) (elapsedSec * 4f)) % 2 == 1)) ? 1 : 0;
            int sx = frame * 32;
            int sy = mut.ordinal() * 32;
            if (sy + 32 <= mutationsAtlas.getHeight()) {
                SRC.set(sx, sy, sx + 32, sy + 32);
                DST.set((int) x, (int) y, (int) (x + sz), (int) (y + sz));
                c.drawBitmap(mutationsAtlas, SRC, DST, p);
                p.setAntiAlias(prevAA);
                p.setFilterBitmap(prevFilter);
                return;
            }
            p.setAntiAlias(prevAA);
            p.setFilterBitmap(prevFilter);
        }
        fillRect(c, p, x + sz * 0.2f, y + sz * 0.2f, x + sz * 0.8f, y + sz * 0.8f, mut.primaryColor);
    }

    /**
     * Renders realistic PNG sprite overlays + dynamic glowing particle effects over crops for all 35 mutations.
     */
    public static void drawMutationOverlay(Canvas c, Paint p, long mutationsMask,
                                           float x, float y, float w, float h,
                                           float elapsedSec, int seed) {
        long clean = mutationsMask & GardenModels.MUTATION_MASK_ALL;
        if (clean == 0L || w <= 2f || h <= 2f) return;

        boolean prevAA = p.isAntiAlias();
        boolean prevFilter = p.isFilterBitmap();
        p.setAntiAlias(true);
        p.setFilterBitmap(true);

        float cx = x + w * 0.5f;
        float cy = y + h * 0.5f;
        float phase = elapsedSec * 3.0f + seed * 0.67f;

        // 1. Soft atmospheric radial aura per active mutation (capped visually for clean stacking)
        int drawnAuras = 0;
        GardenModels.MutationType[] allMuts = GardenModels.MutationType.values();
        for (GardenModels.MutationType m : allMuts) {
            if ((clean & m.bit()) == 0L) continue;
            if (drawnAuras < 3) {
                float pulse = elapsedSec > 0f ? (float) (0.75 + 0.25 * Math.sin(phase + m.ordinal())) : 0.9f;
                int auraAlpha = (int) (34 * pulse);
                p.setStyle(Paint.Style.FILL);
                p.setColor((m.primaryColor & 0x00FFFFFF) | (auraAlpha << 24));
                c.drawCircle(cx, cy, Math.max(w, h) * (0.48f - drawnAuras * 0.06f), p);
                drawnAuras++;
            }
        }

        // 2. Layered PNG sprite sheet overlays (2-frame animated 32x32 RGBA sprites)
        if (mutationsAtlas != null) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            int maxLayers = 8;
            int layer = 0;
            int atlasH = mutationsAtlas.getHeight();
            for (int i = allMuts.length - 1; i >= 0 && layer < maxLayers; i--) {
                GardenModels.MutationType m = allMuts[i];
                if ((clean & m.bit()) == 0L) continue;
                int frame = (elapsedSec > 0f && (((int) (elapsedSec * 4.2f + seed + i)) % 2 == 1)) ? 1 : 0;
                int sx = frame * 32;
                int sy = i * 32;
                if (sy + 32 > atlasH) continue;
                float bob = elapsedSec > 0f ? (float) Math.sin(phase * 1.15f + i) * (h * 0.035f) : 0f;
                float pad = w * 0.04f;
                SRC.set(sx, sy, sx + 32, sy + 32);
                DST.set((int) (x - pad), (int) (y - pad + bob),
                        (int) (x + w + pad), (int) (y + h + pad + bob));
                p.setAlpha(layer == 0 ? 235 : 195);
                c.drawBitmap(mutationsAtlas, SRC, DST, p);
                layer++;
            }
            p.setAlpha(255);
        }

        // 3. Realistic animated micro-particles & highlights over crop
        float rBase = Math.min(w, h);
        for (GardenModels.MutationType m : allMuts) {
            if ((clean & m.bit()) == 0L) continue;
            float t = elapsedSec > 0f ? ((elapsedSec * 1.6f + m.ordinal() * 0.31f + seed * 0.17f) % 1.0f) : 0.35f;
            float px = x + w * (0.20f + 0.60f * ((m.ordinal() * 37 + seed * 13) % 10) / 10f);
            float py = y + h * (0.82f - t * 0.65f);
            int pAlpha = (int) ((elapsedSec > 0f ? (1f - Math.abs(t - 0.5f) * 1.6f) : 0.85f) * 210f);
            pAlpha = Math.max(40, Math.min(230, pAlpha));
            p.setStyle(Paint.Style.FILL);
            p.setColor((m.secondaryColor & 0x00FFFFFF) | (pAlpha << 24));
            c.drawCircle(px, py, Math.max(1.4f, rBase * 0.045f), p);
        }

        p.setAlpha(255);
        p.setAntiAlias(prevAA);
        p.setFilterBitmap(prevFilter);
    }

    /**
     * Renders one of the 5 tiered Garden Sprinklers using bundled 32x32 pixel-art asset (or fallback).
     */
    public static void drawSprinklerSprite(Canvas c, Paint p, GardenModels.SprinklerType type,
                                           float x, float y, float w, float h, float elapsedSec) {
        if (type == null || w <= 2f || h <= 2f) return;
        if (sprinklersAtlas != null) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(255);
            int frame = (elapsedSec > 0f && (((int) (elapsedSec * 7f)) % 2 == 1)) ? 1 : 0;
            int sx = frame * 32;
            int sy = type.ordinal() * 32;
            SRC.set(sx, sy, sx + 32, sy + 32);
            DST.set((int) x, (int) y, (int) (x + w), (int) (y + h));
            c.drawBitmap(sprinklersAtlas, SRC, DST, p);
            return;
        }
        float u = w / 16f;
        float v = h / 16f;

        // Ground shadow
        fillRect(c, p, x + u * 3.5f, y + v * 13.0f, x + u * 12.5f, y + v * 15.0f, 0x55122014);

        // Dark pixel outline frame for tank & nozzle
        fillRect(c, p, x + u * 4.5f, y + v * 6.0f, x + u * 11.5f, y + v * 14.0f, 0xff1c1614);
        fillRect(c, p, x + u * 6.0f, y + v * 2.5f, x + u * 10.0f, y + v * 6.5f, 0xff1c1614);

        // Base feet / stakes
        fillRect(c, p, x + u * 3.5f, y + v * 12.0f, x + u * 12.5f, y + v * 13.5f, 0xff3d474d);

        // Tier-colored cylindrical body + shading
        fillRect(c, p, x + u * 5.2f, y + v * 6.8f, x + u * 10.8f, y + v * 12.5f, type.primaryColor);
        fillRect(c, p, x + u * 5.2f, y + v * 6.8f, x + u * 7.2f, y + v * 12.5f, type.accentColor);
        // Band trim
        fillRect(c, p, x + u * 5.2f, y + v * 9.0f, x + u * 10.8f, y + v * 10.4f, 0xff2b3338);

        // Top neck & rotating sprinkler arms
        fillRect(c, p, x + u * 6.8f, y + v * 3.2f, x + u * 9.2f, y + v * 6.8f, 0xff6e7f8a);
        boolean spinStep = elapsedSec > 0f && (((int) (elapsedSec * 7f)) % 2 == 1);
        float armSpan = spinStep ? 3.2f : 5.4f;
        fillRect(c, p, x + u * (8f - armSpan), y + v * 2.2f, x + u * (8f + armSpan), y + v * 3.6f, 0xff1c1614);
        fillRect(c, p, x + u * (8.4f - armSpan), y + v * 2.5f, x + u * (7.6f + armSpan), y + v * 3.3f, type.accentColor);

        // Animated water spray glints on live world sprites
        if (elapsedSec > 0f) {
            int sprayPhase = ((int) (elapsedSec * 8f)) % 4;
            float s1 = u * (2.5f + sprayPhase * 1.1f);
            fillRect(c, p, x + u * 8f - s1, y + v * (1.2f + (sprayPhase % 2) * 0.8f),
                    x + u * 8f - s1 + u * 1.4f, y + v * (2.4f + (sprayPhase % 2) * 0.8f), 0xd07ee6ff);
            fillRect(c, p, x + u * 8f + s1 - u * 1.4f, y + v * (1.4f + ((sprayPhase + 1) % 2) * 0.8f),
                    x + u * 8f + s1, y + v * (2.6f + ((sprayPhase + 1) % 2) * 0.8f), 0xd0c7f7ff);
        }
    }

    public static void drawScrollBarLine(Canvas c, Paint p,
                                         float trackL, float trackT, float trackR, float trackB,
                                         float scrollPx, float maxScrollPx, float viewportH, float contentH) {
        float trackH = Math.max(20f, trackB - trackT);
        fillRect(c, p, trackL, trackT, trackR, trackB, 0xbb142116);
        strokeRect(c, p, trackL, trackT, trackR, trackB, 0xff3b593c, 1f);
        if (maxScrollPx <= 1f || contentH <= viewportH) {
            fillRect(c, p, trackL + 1.5f, trackT + 2f, trackR - 1.5f, trackB - 2f, 0x77629457);
            return;
        }
        float ratio = Math.max(0.12f, Math.min(1.0f, viewportH / Math.max(1f, contentH)));
        float thumbH = Math.max(24f, Math.min(trackH - 4f, trackH * ratio));
        float prog = Math.max(0f, Math.min(1f, scrollPx / maxScrollPx));
        float thumbT = trackT + 2f + (trackH - 4f - thumbH) * prog;
        float thumbB = thumbT + thumbH;
        fillRect(c, p, trackL + 1f, thumbT, trackR - 1f, thumbB, 0xff7cc949);
        fillRect(c, p, trackL + 1.5f, thumbT + 1.5f, trackL + (trackR - trackL) * 0.45f, thumbB - 1.5f, 0xffb3ef7c);
    }

    public static void drawMedalBadge(Canvas c, Paint p, int rank, float cx, float cy, float size) {
        float r = size * 0.44f;
        int mainCol;
        int hiCol;
        int shCol;
        int ribbonCol;
        if (rank == 1) {
            mainCol = 0xffffc933; hiCol = 0xfffff4a8; shCol = 0xffb8790b; ribbonCol = 0xffd94141;
        } else if (rank == 2) {
            mainCol = 0xffcfdce6; hiCol = 0xffffffff; shCol = 0xff7e8f9e; ribbonCol = 0xff4988d6;
        } else {
            mainCol = 0xffd48244; hiCol = 0xffffbe85; shCol = 0xff7d3d16; ribbonCol = 0xff4d9e4b;
        }
        // Top ribbon tails
        fillRect(c, p, cx - r * 0.55f, cy - r * 1.05f, cx - r * 0.12f, cy - r * 0.25f, ribbonCol);
        fillRect(c, p, cx + r * 0.12f, cy - r * 1.05f, cx + r * 0.55f, cy - r * 0.25f, ribbonCol);
        // Dark outer rim
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff1b1712);
        c.drawCircle(cx, cy + r * 0.08f, r + 1.8f, p);
        // Base medal disc
        p.setColor(shCol);
        c.drawCircle(cx, cy + r * 0.08f, r, p);
        p.setColor(mainCol);
        c.drawCircle(cx - r * 0.06f, cy + r * 0.02f, r * 0.86f, p);
        p.setColor(hiCol);
        c.drawCircle(cx - r * 0.28f, cy - r * 0.22f, r * 0.34f, p);
        // Rank label
        drawPixelText(c, p, String.valueOf(rank), cx, cy + r * 0.38f, Math.max(10f, size * 0.44f),
                0xff22160a, true, true);
    }

    public static void drawEmoji(Canvas c, Paint p, GardenModels.PixelEmoji emoji, float x, float y, float sz) {
        if (emoji == null) return;
        if (emojisAtlas != null) {
            boolean prevAA = p.isAntiAlias();
            boolean prevFilter = p.isFilterBitmap();
            p.setAntiAlias(false);
            p.setFilterBitmap(false);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(255);
            int sx = emoji.spriteCol * 32;
            SRC.set(sx, 0, sx + 32, 32);
            DST.set((int) x, (int) y, (int) (x + sz), (int) (y + sz));
            c.drawBitmap(emojisAtlas, SRC, DST, p);
            p.setAntiAlias(prevAA);
            p.setFilterBitmap(prevFilter);
            return;
        }
        fillRect(c, p, x, y, x + sz, y + sz, 0xffffd859);
    }

    private static java.util.List<String> tokenizeRich(String text) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (text == null || text.isEmpty()) return out;
        int n = text.length();
        int i = 0;
        StringBuilder cur = new StringBuilder();
        while (i < n) {
            char ch = text.charAt(i);
            if (ch == ':') {
                GardenModels.PixelEmoji matched = null;
                for (GardenModels.PixelEmoji e : GardenModels.PixelEmoji.values()) {
                    if (text.startsWith(e.code, i)) {
                        matched = e;
                        break;
                    }
                }
                if (matched != null) {
                    if (cur.length() > 0) {
                        out.add(cur.toString());
                        cur.setLength(0);
                    }
                    out.add(matched.code);
                    i += matched.code.length();
                    continue;
                }
            }
            cur.append(ch);
            i++;
        }
        if (cur.length() > 0) {
            out.add(cur.toString());
        }
        return out;
    }

    public static float measureRichLineWidth(Paint p, String line, float textSize, boolean bold) {
        if (line == null || line.isEmpty()) return 0f;
        p.setAntiAlias(true);
        p.setTypeface(bold ? NORMAL_BOLD : NORMAL_REGULAR);
        p.setTextSize(textSize);
        p.setFakeBoldText(false);
        float emojiSz = textSize * 1.18f;
        float w = 0f;
        for (String tok : tokenizeRich(line)) {
            if (GardenModels.PixelEmoji.findByCode(tok) != null) {
                w += emojiSz + 2f;
            } else {
                w += p.measureText(tok);
            }
        }
        return w;
    }

    public static java.util.List<String> wrapRichLines(Paint p, String text, float maxWidth, float textSize, boolean bold) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (text == null || text.isEmpty()) {
            lines.add("");
            return lines;
        }
        p.setAntiAlias(true);
        p.setTypeface(bold ? NORMAL_BOLD : NORMAL_REGULAR);
        p.setTextSize(textSize);
        p.setFakeBoldText(false);
        float emojiSz = textSize * 1.18f;
        float spaceW = p.measureText(" ");

        // Break into atomic pieces: spaces, emoji tokens, or non-space words
        java.util.List<String> atoms = new java.util.ArrayList<>();
        for (String tok : tokenizeRich(text)) {
            if (GardenModels.PixelEmoji.findByCode(tok) != null) {
                atoms.add(tok);
            } else {
                int len = tok.length();
                int pos = 0;
                while (pos < len) {
                    if (tok.charAt(pos) == ' ') {
                        atoms.add(" ");
                        pos++;
                    } else {
                        int end = pos;
                        while (end < len && tok.charAt(end) != ' ') end++;
                        atoms.add(tok.substring(pos, end));
                        pos = end;
                    }
                }
            }
        }

        StringBuilder cur = new StringBuilder();
        float curW = 0f;
        for (String atom : atoms) {
            boolean isEmoji = GardenModels.PixelEmoji.findByCode(atom) != null;
            if (" ".equals(atom)) {
                if (cur.length() > 0 && curW + spaceW <= maxWidth) {
                    cur.append(' ');
                    curW += spaceW;
                } else if (cur.length() > 0) {
                    lines.add(cur.toString());
                    cur.setLength(0);
                    curW = 0f;
                }
                continue;
            }
            float aw = isEmoji ? (emojiSz + 2f) : p.measureText(atom);
            if (cur.length() > 0 && curW + aw > maxWidth) {
                lines.add(cur.toString());
                cur.setLength(0);
                curW = 0f;
            }
            if (!isEmoji && aw > maxWidth) {
                // Split very long continuous word cleanly across lines
                for (int i = 0; i < atom.length(); i++) {
                    String ch = atom.substring(i, i + 1);
                    float cw = p.measureText(ch);
                    if (cur.length() > 0 && curW + cw > maxWidth) {
                        lines.add(cur.toString());
                        cur.setLength(0);
                        curW = 0f;
                    }
                    cur.append(ch);
                    curW += cw;
                }
            } else {
                cur.append(atom);
                curW += aw;
            }
        }
        if (cur.length() > 0 || lines.isEmpty()) {
            lines.add(cur.toString());
        }
        return lines;
    }

    public static void drawRichLine(Canvas c, Paint p, String line, float x, float y,
                                    float textSize, int color, boolean bold) {
        if (line == null || line.isEmpty()) return;
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        p.setTypeface(bold ? NORMAL_BOLD : NORMAL_REGULAR);
        p.setTextSize(textSize);
        p.setFakeBoldText(false);
        p.setTextAlign(Paint.Align.LEFT);
        float shadowOff = Math.max(1.2f, textSize * 0.07f);
        float emojiSz = textSize * 1.18f;
        float curX = x;
        for (String tok : tokenizeRich(line)) {
            GardenModels.PixelEmoji emoji = GardenModels.PixelEmoji.findByCode(tok);
            if (emoji != null) {
                drawEmoji(c, p, emoji, curX + 1f, y - emojiSz * 0.84f, emojiSz);
                p.setAntiAlias(true);
                p.setTypeface(bold ? NORMAL_BOLD : NORMAL_REGULAR);
                p.setTextSize(textSize);
                curX += emojiSz + 2f;
            } else {
                p.setColor(0xbb141913);
                c.drawText(tok, curX + shadowOff, y + shadowOff, p);
                p.setColor(color);
                c.drawText(tok, curX, y, p);
                curX += p.measureText(tok);
            }
        }
        p.setAntiAlias(prevAA);
    }

    public static void drawPadlockIcon(Canvas c, Paint p, float x, float y, float sz, boolean locked) {
        if (sz <= 2f) return;
        float u = sz / 16f;
        int shackleCol = locked ? 0xffe4ecf2 : 0xffa6b8a8;
        int bodyCol = locked ? 0xffffcb47 : 0xff738775;
        int bodyHi = locked ? 0xfffff099 : 0xffa0b8a2;
        int bodySh = locked ? 0xffc7851c : 0xff49574b;
        int keyCol = locked ? 0xff3b240c : 0xff263028;
        // Shackle
        if (locked) {
            fillRect(c, p, x + 4.5f * u, y + 1.5f * u, x + 11.5f * u, y + 3.2f * u, shackleCol);
            fillRect(c, p, x + 4.0f * u, y + 2.5f * u, x + 5.8f * u, y + 7.5f * u, shackleCol);
            fillRect(c, p, x + 10.2f * u, y + 2.5f * u, x + 12.0f * u, y + 7.5f * u, shackleCol);
        } else {
            // Open shackle shifted right/up
            fillRect(c, p, x + 9.0f * u, y + 0.8f * u, x + 14.5f * u, y + 2.5f * u, shackleCol);
            fillRect(c, p, x + 8.6f * u, y + 1.8f * u, x + 10.4f * u, y + 7.2f * u, shackleCol);
            fillRect(c, p, x + 13.0f * u, y + 1.8f * u, x + 14.8f * u, y + 5.2f * u, shackleCol);
        }
        // Body
        fillRect(c, p, x + 2.5f * u, y + 6.8f * u, x + 13.5f * u, y + 14.8f * u, 0xff181c17);
        fillRect(c, p, x + 3.2f * u, y + 7.4f * u, x + 12.8f * u, y + 14.0f * u, bodyCol);
        fillRect(c, p, x + 3.2f * u, y + 7.4f * u, x + 12.8f * u, y + 8.8f * u, bodyHi);
        fillRect(c, p, x + 3.2f * u, y + 12.6f * u, x + 12.8f * u, y + 14.0f * u, bodySh);
        // Keyhole
        fillRect(c, p, x + 7.1f * u, y + 9.4f * u, x + 8.9f * u, y + 11.1f * u, keyCol);
        fillRect(c, p, x + 7.4f * u, y + 10.8f * u, x + 8.6f * u, y + 12.5f * u, keyCol);
    }
}
