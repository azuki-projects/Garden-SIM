package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

import java.util.List;

public final class LoadingSceneRenderer {

    private static final String[] LOADING_TIPS = {
            "TILLING HEIRLOOM GARDEN SOIL...",
            "WATERING SPROUTS FOR FASTER GROWTH...",
            "CALIBRATING HARVEST WEIGHT SCALES...",
            "CHECKING TODAY'S MARKET PRICE SURGE...",
            "WAKING UP BARNYARD FRIENDS...",
            "POLISHING PIXEL-ART CROPS..."
    };

    private final List<GardenModels.LoadingPlant> plants = GardenModels.createLoadingPlants();
    private final Rect src = new Rect();
    private final Rect dst = new Rect();

    private float enterBtnL, enterBtnT, enterBtnR, enterBtnB;
    private float whatsNewBtnL, whatsNewBtnT, whatsNewBtnR, whatsNewBtnB;
    private float creditsBtnL, creditsBtnT, creditsBtnR, creditsBtnB;
    private float newBannerL, newBannerT, newBannerR, newBannerB;
    private float closeCreditsL, closeCreditsT, closeCreditsR, closeCreditsB;
    private float closeWhatsNewL, closeWhatsNewT, closeWhatsNewR, closeWhatsNewB;
    private boolean showCreditsModal = false;
    private boolean showWhatsNewModal = false;

    public boolean isShowingCredits() {
        return showCreditsModal;
    }

    public void setShowCreditsModal(boolean show) {
        this.showCreditsModal = show;
    }

    public boolean isShowingWhatsNew() {
        return showWhatsNewModal;
    }

    public void setShowWhatsNewModal(boolean show) {
        this.showWhatsNewModal = show;
    }

    public void draw(Canvas c, Paint p, Bitmap backdrop, Bitmap kenney, Bitmap extras,
                     int w, int h, float elapsedSec, float loadProgress) {
        // 1. Pixelated PNG backdrop (center-crop, nearest neighbor)
        if (backdrop != null) {
            float bw = backdrop.getWidth();
            float bh = backdrop.getHeight();
            float viewAspect = w / (float) h;
            float imgAspect = bw / bh;
            int sx0 = 0, sy0 = 0, sw = (int) bw, sh = (int) bh;
            if (imgAspect > viewAspect) {
                sw = (int) (bh * viewAspect);
                sx0 = ((int) bw - sw) / 2;
            } else {
                sh = (int) (bw / viewAspect);
                sy0 = ((int) bh - sh) / 2;
            }
            src.set(sx0, sy0, sx0 + sw, sy0 + sh);
            dst.set(0, 0, w, h);
            c.drawBitmap(backdrop, src, dst, p);
            // Soft warm tint for readability
            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0x26101e12);
        } else {
            PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0xff355c36);
        }

        // 2. Animated drifting pixel clouds / sun shimmer
        for (int i = 0; i < 4; i++) {
            float cx = ((elapsedSec * (14f + i * 5f) + i * w * 0.28f) % (w + 160f)) - 80f;
            float cy = h * (0.10f + (i % 2) * 0.08f);
            PixelArtDraw.fillRect(c, p, cx, cy, cx + 64, cy + 16, 0x33fff5d6);
            PixelArtDraw.fillRect(c, p, cx + 12, cy - 8, cx + 52, cy, 0x33fff5d6);
        }

        // 3. Background growing plants row across the meadow!
        float gardenY = h * 0.65f;
        float plotSize = Math.max(44f, Math.min(68f, w / 13.5f));
        for (GardenModels.LoadingPlant lp : plants) {
            float px = lp.xRatio * w - plotSize * 0.5f;
            float py = gardenY + ((int) (lp.xRatio * 10) % 2) * (plotSize * 0.16f);

            // 3D extruded soil block under each background plant
            float stX = px;
            float stY = py + plotSize * 0.44f;
            float skew = 6f;
            World3DDraw.drawSoilPlot3D(c, p,
                    stX + skew, stY, stX + plotSize + skew, stY,
                    stX + plotSize - skew, stY + plotSize * 0.62f,
                    stX - skew, stY + plotSize * 0.62f,
                    false, (int) (lp.xRatio * 10) % 3 == 0, (int) (lp.xRatio * 10), elapsedSec, false);

            // Cycle growth smoothly from 0 -> 1 -> hold ripe -> repeat
            float cycle = (elapsedSec * lp.speed + lp.phaseOffset) % 1.35f;
            float g = Math.min(1.0f, cycle);
            int stage;
            float scale;
            if (g < 0.22f) {
                stage = 0;
                scale = 0.62f + (g / 0.22f) * 0.16f;
            } else if (g < 0.62f) {
                stage = 1;
                scale = 0.78f + ((g - 0.22f) / 0.40f) * 0.16f;
            } else {
                stage = 2;
                scale = 0.96f + (float) Math.sin(elapsedSec * 4.5f + lp.phaseOffset * 8f) * 0.04f;
            }
            float cw = plotSize * scale;
            GardenModels.CropType ct = GardenModels.CropType.values()[lp.cropOrdinal % GardenModels.CropType.values().length];
            World3DDraw.drawCrop3D(c, p, kenney, extras, ct, stage,
                    px + plotSize * 0.5f, stY + plotSize * 0.36f, cw,
                    stage == 2 && ((int) (lp.xRatio * 10) % 4 == 0) ? GardenModels.MutationType.AURORA.bit() : 0L,
                    elapsedSec, (int) (lp.xRatio * 100), stage == 2);

            // Tiny sparkle above ripe plants
            if (stage == 2 && ((int) ((elapsedSec * 5f + lp.phaseOffset * 10f)) % 3 == 0)) {
                float sx = px + plotSize * 0.75f;
                float sy = py - plotSize * 0.10f;
                PixelArtDraw.fillRect(c, p, sx, sy, sx + 4, sy + 4, 0xffffea82);
            }
        }

        // Fluttering golden fireflies / pollen motes
        for (int i = 0; i < 12; i++) {
            float fx = (float) ((Math.sin(elapsedSec * 0.6f + i * 1.9f) * 0.45f + 0.5f) * w);
            float fy = gardenY - 24f + (float) (Math.cos(elapsedSec * 1.4f + i * 2.3f) * 32f);
            int alpha = (int) (130 + 120 * Math.sin(elapsedSec * 3.5f + i));
            PixelArtDraw.fillRect(c, p, fx, fy, fx + 4, fy + 4, (alpha << 24) | 0xfff088);
        }

        // 4. Title Plaque
        float titleW = Math.min(w * 0.76f, 540f);
        float titleH = Math.min(h * 0.28f, 118f);
        float tx = (w - titleW) * 0.5f;
        float ty = h * 0.08f;
        PixelArtDraw.drawPixelFrame(c, p, tx, ty, tx + titleW, ty + titleH,
                0xee243d27, 0xff141f16, 0xff6da352, 0xff192b1b, 4f);
        PixelArtDraw.fillRect(c, p, tx + 8, ty + 8, tx + titleW - 8, ty + titleH - 8, 0x44714a2e);

        float iconSz = Math.min(48f, titleH * 0.50f);
        float floatBob = (float) Math.sin(elapsedSec * 3.2f) * 3f;
        PixelArtDraw.drawCropStage(c, kenney, extras, GardenModels.CropType.CARROT, 3,
                tx + 18, ty + (titleH - iconSz) * 0.5f + floatBob, iconSz, iconSz, p);
        PixelArtDraw.drawCropStage(c, kenney, extras, GardenModels.CropType.PUMPKIN, 3,
                tx + titleW - 18 - iconSz, ty + (titleH - iconSz) * 0.5f - floatBob, iconSz, iconSz, p);

        float titleTextSize = Math.max(20f, Math.min(34f, titleW * 0.062f));
        PixelArtDraw.drawPixelTitleText(c, p, "GARDEN SIMULATOR", w * 0.5f, ty + titleH * 0.50f,
                titleTextSize, 0xffffe89e, true);
        PixelArtDraw.drawPixelText(c, p, "COZY PIXEL FARM  •  WEIGHT & HARVEST EDITION", w * 0.5f, ty + titleH * 0.78f,
                Math.max(12.5f, titleTextSize * 0.45f), 0xffc6e8a9, false, true);

        // Version pill on top-right of Title Plaque
        String verTag = "v" + BuildConfig.VERSION_NAME;
        float vPillW = 70f;
        float vPillH = 22f;
        float vPillL = tx + titleW - vPillW - 8f;
        float vPillT = ty - 10f;
        PixelArtDraw.drawPixelFrame(c, p, vPillL, vPillT, vPillL + vPillW, vPillT + vPillH,
                0xff477d33, 0xff141f16, 0xff8ce063, 0xff284d1b, 2f);
        PixelArtDraw.drawPixelText(c, p, verTag, vPillL + vPillW * 0.5f, vPillT + 15.5f,
                12f, 0xfffff2a6, true, true);

        // 5. Loading Bar + Dynamic Fading Text OR Enter / Credits Buttons
        float barW = Math.min(w * 0.64f, 440f);
        float barH = 26f;
        float barX = (w - barW) * 0.5f;
        float barY = h * 0.43f;

        if (loadProgress < 1.0f) {
            // Dynamic fading status message
            float tipDuration = 1.15f;
            int tipIdx = ((int) (elapsedSec / tipDuration)) % LOADING_TIPS.length;
            float localT = (elapsedSec % tipDuration) / tipDuration; // 0..1
            // Smooth fade in (0..0.25), hold (0.25..0.75), fade out (0.75..1.0)
            float fade;
            if (localT < 0.25f) fade = localT / 0.25f;
            else if (localT > 0.75f) fade = (1.0f - localT) / 0.25f;
            else fade = 1.0f;
            int textAlpha = (int) (Math.max(0.05f, fade) * 255f);

            PixelArtDraw.drawPixelTextAlpha(c, p, LOADING_TIPS[tipIdx], w * 0.5f, barY - 14f,
                    Math.max(13f, w * 0.019f), 0xfff5f0d6, textAlpha, false, true);

            // Pixel progress bar track
            PixelArtDraw.drawPixelFrame(c, p, barX, barY, barX + barW, barY + barH,
                    0xff1f2b20, 0xff101811, 0xff465c44, 0xff151e15, 3f);
            float fillW = Math.max(8f, (barW - 10f) * Math.min(1f, loadProgress));
            PixelArtDraw.fillRect(c, p, barX + 5, barY + 5, barX + 5 + fillW, barY + barH - 5, 0xff7cc949);
            PixelArtDraw.fillRect(c, p, barX + 5, barY + 5, barX + 5 + fillW, barY + 10, 0xffb3ef7c);

            // 3D walking farmer riding along progress bar!
            World3DDraw.drawFarmer3D(c, p,
                    barX + 5 + fillW, barY + 2f,
                    true, elapsedSec * 1.8f, false, GardenModels.Tool.WATER, elapsedSec);

            String pctText = (int) (loadProgress * 100f) + "%";
            PixelArtDraw.drawPixelText(c, p, pctText, w * 0.5f, barY + barH + 22f,
                    14f, 0xffffe38f, true, true);
        } else {
            // Dynamic fading "TAP TO ENTER GARDEN" & CREDITS buttons
            float pulse = (float) (0.55f + 0.45f * Math.sin(elapsedSec * 3.8f));
            int pulseAlpha = (int) (pulse * 255f);

            float btnW = Math.min(280f, w * 0.42f);
            float btnH = 48f;
            enterBtnL = w * 0.5f - btnW * 0.5f;
            enterBtnT = barY - 12f;
            enterBtnR = enterBtnL + btnW;
            enterBtnB = enterBtnT + btnH;
            PixelArtDraw.drawGreenButton(c, p, enterBtnL, enterBtnT, enterBtnR, enterBtnB, true);
            PixelArtDraw.drawPixelTextAlpha(c, p, "ENTER GARDEN", w * 0.5f, enterBtnT + 31f,
                    18f, 0xfffff2bc, Math.max(165, pulseAlpha), true, true);

            float rowW = Math.min(340f, w - 36f);
            float halfBtnW = (rowW - 12f) * 0.5f;
            float cBtnH = 38f;
            whatsNewBtnL = w * 0.5f - rowW * 0.5f;
            whatsNewBtnT = enterBtnB + 12f;
            whatsNewBtnR = whatsNewBtnL + halfBtnW;
            whatsNewBtnB = whatsNewBtnT + cBtnH;
            PixelArtDraw.drawWoodButton(c, p, whatsNewBtnL, whatsNewBtnT, whatsNewBtnR, whatsNewBtnB, true, false);
            PixelArtDraw.drawPixelText(c, p, "NEW IN v" + BuildConfig.VERSION_NAME,
                    (whatsNewBtnL + whatsNewBtnR) * 0.5f, whatsNewBtnT + 24f, 13f, 0xfffff2bc, true, true);

            creditsBtnL = whatsNewBtnR + 12f;
            creditsBtnT = whatsNewBtnT;
            creditsBtnR = creditsBtnL + halfBtnW;
            creditsBtnB = creditsBtnT + cBtnH;
            PixelArtDraw.drawWoodButton(c, p, creditsBtnL, creditsBtnT, creditsBtnR, creditsBtnB, false, false);
            PixelArtDraw.drawPixelText(c, p, "CREDITS",
                    (creditsBtnL + creditsBtnR) * 0.5f, creditsBtnT + 24f, 13.5f, 0xffffe8b0, true, true);
        }

        // 6. Always-visible "NEW IN v<version>" Banner + Credits Footer Strip
        float footW = Math.min(w - 32f, 520f);
        float footH = 30f;
        float fx = (w - footW) * 0.5f;
        float fy = h - footH - 10f;

        newBannerL = fx;
        newBannerT = fy - 32f;
        newBannerR = fx + footW;
        newBannerB = fy - 5f;
        PixelArtDraw.fillRect(c, p, newBannerL, newBannerT, newBannerR, newBannerB, 0xd8213a23);
        PixelArtDraw.strokeRect(c, p, newBannerL, newBannerT, newBannerR, newBannerB, 0xff7cc949, 2f);
        PixelArtDraw.drawPixelText(c, p,
                "NEW IN v" + BuildConfig.VERSION_NAME + ": Complete 3D World • 3D Plot Events • Saved Admin Session  (Tap)",
                w * 0.5f, newBannerT + 18f, 11.0f, 0xfffff0a8, true, true);

        PixelArtDraw.fillRect(c, p, fx, fy, fx + footW, fy + footH, 0xcc18281a);
        PixelArtDraw.strokeRect(c, p, fx, fy, fx + footW, fy + footH, 0xff496e46, 2f);
        PixelArtDraw.drawPixelText(c, p, "A GAME BY AZUKI DAN  •  SPRITES: KENNEY TINY FARM (CC0)",
                w * 0.5f, fy + 20f, 12.8f, 0xffe4efc8, false, true);

        // 7. Modals (if open)
        if (showWhatsNewModal) {
            drawWhatsNewModal(c, p, extras, w, h);
        } else if (showCreditsModal) {
            drawCreditsModal(c, p, kenney, extras, w, h);
        }
    }

    public void drawWhatsNewModal(Canvas c, Paint p, Bitmap extras, int w, int h) {
        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0xaa0b130d);
        float mw = Math.min(520f, w - 36f);
        float mh = Math.min(310f, h - 36f);
        float mx = (w - mw) * 0.5f;
        float my = (h - mh) * 0.5f;
        PixelArtDraw.drawWoodPanel(c, p, mx, my, mx + mw, my + mh, 4f);
        PixelArtDraw.fillRect(c, p, mx + 8, my + 8, mx + mw - 8, my + 52, 0xff70472c);

        PixelArtDraw.drawExtraIcon(c, extras, 5, 2, mx + 16, my + 14, 30, 30, p);
        PixelArtDraw.drawPixelText(c, p, "WHAT'S NEW IN v" + BuildConfig.VERSION_NAME,
                mx + 54, my + 37, 17f, 0xffffe8a2, true, false);

        closeWhatsNewL = mx + mw - 46;
        closeWhatsNewT = my + 12;
        closeWhatsNewR = mx + mw - 12;
        closeWhatsNewB = my + 46;
        PixelArtDraw.drawWoodButton(c, p, closeWhatsNewL, closeWhatsNewT, closeWhatsNewR, closeWhatsNewB, true, false);
        PixelArtDraw.drawPixelText(c, p, "X", (closeWhatsNewL + closeWhatsNewR) * 0.5f,
                closeWhatsNewT + 24f, 15f, 0xffffffff, true, true);

        float cy = my + 82f;
        PixelArtDraw.drawPixelText(c, p, "1. Complete 3D Farm World", mx + 24, cy, 14.5f, 0xffa8f57b, true, false);
        PixelArtDraw.drawPixelText(c, p, "3D Barn + Silo, Storage, Soil Blocks, Seeds, Crops, Farmer, Animals & Props!",
                mx + 24, cy + 20f, 11.6f, 0xfff2f6ea, false, false);

        PixelArtDraw.drawPixelText(c, p, "2. All 35 Events Anchored On Map Plots", mx + 24, cy + 56f, 14.5f, 0xffa8f57b, true, false);
        PixelArtDraw.drawPixelText(c, p, "No screen overlays — clouds, rain, lightning, aurora & tornadoes sit on plots!",
                mx + 24, cy + 76f, 11.6f, 0xfff2f6ea, false, false);

        PixelArtDraw.drawPixelText(c, p, "3. Saved Admin Panel Session", mx + 24, cy + 112f, 14.5f, 0xffa8f57b, true, false);
        PixelArtDraw.drawPixelText(c, p, "Your admin unlock stays saved securely across restarts until you tap LOCK.",
                mx + 24, cy + 132f, 11.6f, 0xfff2f6ea, false, false);

        PixelArtDraw.drawPixelText(c, p, "Tap anywhere to close", w * 0.5f, my + mh - 24f,
                13f, 0xffd7f3b4, false, true);
    }

    public void drawCreditsModal(Canvas c, Paint p, Bitmap kenney, Bitmap extras, int w, int h) {
        drawCreditsModal(c, p, kenney, extras, w, h, 1.0f, false);
    }

    public void drawCreditsModal(Canvas c, Paint p, Bitmap kenney, Bitmap extras, int w, int h,
                                 float popupScale, boolean showScaleControls) {
        PixelArtDraw.fillRect(c, p, 0, 0, w, h, 0xaa0b130d);
        float ps = Math.max(0.75f, Math.min(1.30f, popupScale));
        c.save();
        c.scale(ps, ps, w * 0.5f, h * 0.5f);

        float mw = Math.min(500f, w - 36f);
        float mh = Math.min(320f, h - 36f);
        float mx = (w - mw) * 0.5f;
        float my = (h - mh) * 0.5f;
        PixelArtDraw.drawWoodPanel(c, p, mx, my, mx + mw, my + mh, 4f);
        PixelArtDraw.fillRect(c, p, mx + 8, my + 8, mx + mw - 8, my + 52, 0xff70472c);

        PixelArtDraw.drawPixelText(c, p, "GAME CREDITS", mx + 22, my + 37, 18f, 0xffffe8a2, true, false);

        if (showScaleControls) {
            GardenPanelRenderer.drawPopupHeaderControls(c, p, mx + mw, my, ps);
            closeCreditsL = mx + mw - 54;
            closeCreditsT = my + 10;
            closeCreditsR = mx + mw - 10;
            closeCreditsB = my + 48;
        } else {
            closeCreditsL = mx + mw - 46;
            closeCreditsT = my + 12;
            closeCreditsR = mx + mw - 12;
            closeCreditsB = my + 46;
            PixelArtDraw.drawWoodButton(c, p, closeCreditsL, closeCreditsT, closeCreditsR, closeCreditsB, true, false);
            PixelArtDraw.drawPixelText(c, p, "X", (closeCreditsL + closeCreditsR) * 0.5f, closeCreditsT + 24f, 15f, 0xffffffff, true, true);
        }

        // Decorative pixel sprites
        PixelArtDraw.drawKenneyTile(c, kenney, 109, mx + 24, my + 68, 42, 42, p);
        PixelArtDraw.drawExtraIcon(c, extras, 6, 0, mx + mw - 66, my + 68, 42, 42, p);

        float cy = my + 86f;
        PixelArtDraw.drawPixelText(c, p, "CREATED & DESIGNED BY", w * 0.5f, cy, 12.5f, 0xffb7d89d, false, true);
        PixelArtDraw.drawPixelText(c, p, "AZUKI DAN", w * 0.5f, cy + 23f, 19f, 0xffffdf7a, true, true);

        PixelArtDraw.drawPixelText(c, p, "PIXEL ART TILESHEET", w * 0.5f, cy + 54f, 12.5f, 0xffb7d89d, false, true);
        PixelArtDraw.drawPixelText(c, p, "Kenney Tiny Farm (CC0 1.0 Public Domain)", w * 0.5f, cy + 73f, 14f, 0xffffffff, false, true);

        PixelArtDraw.drawPixelText(c, p, "TYPOGRAPHY, AUDIO & CLOUD", w * 0.5f, cy + 104f, 12.5f, 0xffb7d89d, false, true);
        PixelArtDraw.drawPixelText(c, p, "Silkscreen Title & Clean UI • Node.js & MongoDB", w * 0.5f, cy + 123f, 13.5f, 0xffffffff, false, true);

        PixelArtDraw.drawPixelText(c, p, "Thank you for growing with us!", w * 0.5f, my + mh - 24f, 14f, 0xffd7f3b4, false, true);
        c.restore();
    }

    /**
     * Handles tap on the loading/title screen.
     * Returns: 0 = nothing, 1 = enter game, 2 = toggled credits
     */
    public int handleTap(float x, float y, float loadProgress) {
        if (showWhatsNewModal) {
            showWhatsNewModal = false;
            return 2;
        }
        if (showCreditsModal) {
            if (x >= closeCreditsL - 8 && x <= closeCreditsR + 8 && y >= closeCreditsT - 8 && y <= closeCreditsB + 8) {
                showCreditsModal = false;
                return 2;
            }
            return 2;
        }
        if (x >= newBannerL - 6 && x <= newBannerR + 6 && y >= newBannerT - 6 && y <= newBannerB + 6) {
            showWhatsNewModal = true;
            return 2;
        }
        if (loadProgress >= 1.0f) {
            if (x >= whatsNewBtnL - 6 && x <= whatsNewBtnR + 6 && y >= whatsNewBtnT - 6 && y <= whatsNewBtnB + 6) {
                showWhatsNewModal = true;
                return 2;
            }
            if (x >= creditsBtnL - 6 && x <= creditsBtnR + 6 && y >= creditsBtnT - 6 && y <= creditsBtnB + 6) {
                showCreditsModal = true;
                return 2;
            }
            if (x >= enterBtnL - 10 && x <= enterBtnR + 10 && y >= enterBtnT - 10 && y <= enterBtnB + 10) {
                return 1;
            }
            // Allow tapping anywhere on the open screen once loaded to enter
            return 1;
        }
        return 0;
    }
}
