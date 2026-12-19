package com.azuki.gardensim;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LightingColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * Procedural 3D oblique/isometric Canvas rendering primitives for Garden Sim v5.9.0.
 * Renders all farm architecture, soil blocks, seeds, crops, farmer, animals, props,
 * and sprinklers with shaded 3D faces, directional cast shadows, and depth cues.
 */
public final class World3DDraw {

    private static final Path P_PATH = new Path();
    private static final RectF P_OVAL = new RectF();
    private static final Rect P_SRC = new Rect();
    private static final RectF P_DST = new RectF();

    // Cached filters so 3D crop extrusion slices and ground cast shadows allocate zero objects per frame
    private static final ColorFilter CROP_SHADOW_FILTER =
            new PorterDuffColorFilter(0x5c0a170c, PorterDuff.Mode.SRC_IN);
    private static final ColorFilter[] CROP_EXTRUDE_FILTERS = new ColorFilter[]{
            new LightingColorFilter(0xff3c3640, 0x00000000), // deepest back face (cool dark shadow)
            new LightingColorFilter(0xff524b52, 0x00000000),
            new LightingColorFilter(0xff6b6366, 0x00000000),
            new LightingColorFilter(0xff89807c, 0x00000000),
            new LightingColorFilter(0xffaba29a, 0x00000000)  // near-front bevel rim
    };

    private World3DDraw() {}

    public static int shade(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.min(255, Math.max(0, Math.round(((argb >>> 16) & 0xFF) * factor)));
        int g = Math.min(255, Math.max(0, Math.round(((argb >>> 8) & 0xFF) * factor)));
        int b = Math.min(255, Math.max(0, Math.round((argb & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int rgbOrArgb, int alpha) {
        int a = Math.min(255, Math.max(0, alpha));
        return (a << 24) | (rgbOrArgb & 0x00FFFFFF);
    }

    public static void drawQuad(Canvas c, Paint p,
                                float x1, float y1, float x2, float y2,
                                float x3, float y3, float x4, float y4,
                                int fillColor, int strokeColor, float strokeW) {
        P_PATH.reset();
        P_PATH.moveTo(x1, y1);
        P_PATH.lineTo(x2, y2);
        P_PATH.lineTo(x3, y3);
        P_PATH.lineTo(x4, y4);
        P_PATH.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(fillColor);
        c.drawPath(P_PATH, p);
        if (strokeColor != 0 && strokeW > 0f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(strokeW);
            p.setColor(strokeColor);
            c.drawPath(P_PATH, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    public static void drawTri(Canvas c, Paint p,
                               float x1, float y1, float x2, float y2,
                               float x3, float y3,
                               int fillColor, int strokeColor, float strokeW) {
        P_PATH.reset();
        P_PATH.moveTo(x1, y1);
        P_PATH.lineTo(x2, y2);
        P_PATH.lineTo(x3, y3);
        P_PATH.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(fillColor);
        c.drawPath(P_PATH, p);
        if (strokeColor != 0 && strokeW > 0f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(strokeW);
            p.setColor(strokeColor);
            c.drawPath(P_PATH, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    /**
     * Draws a solid 3D oblique prism extruded upward by {@code height} and receding back-right by (dx, dy).
     * Base front-left corner sits at (x, y); front width is {@code w}.
     */
    public static void drawBox3D(Canvas c, Paint p,
                                 float x, float y, float w, float height,
                                 float depthX, float depthY,
                                 int topColor, int frontColor, int sideColor,
                                 int outlineColor, float strokeW) {
        // Right side face
        drawQuad(c, p,
                x + w, y - height,
                x + w + depthX, y - height + depthY,
                x + w + depthX, y + depthY,
                x + w, y,
                sideColor, outlineColor, strokeW);
        // Front face
        drawQuad(c, p,
                x, y - height,
                x + w, y - height,
                x + w, y,
                x, y,
                frontColor, outlineColor, strokeW);
        // Top face
        drawQuad(c, p,
                x + depthX, y - height + depthY,
                x + w + depthX, y - height + depthY,
                x + w, y - height,
                x, y - height,
                topColor, outlineColor, strokeW);
    }

    /**
     * Draws an axis-aligned 3D cube centered at (cx, groundY) with ground-plane depth.
     */
    public static void drawMiniBox(Canvas c, Paint p, float cx, float groundY,
                                   float w, float h, float d, int baseColor, int outline) {
        drawBox3D(c, p, cx - w * 0.5f, groundY, w, h, d * 0.65f, -d * 0.45f,
                shade(baseColor, 1.18f), baseColor, shade(baseColor, 0.72f), outline, 1.1f);
    }

    public static void drawCylinder3D(Canvas c, Paint p, float cx, float bottomY,
                                      float rx, float ry, float height,
                                      int bodyColor, int topColor, int outlineColor) {
        // Body
        p.setStyle(Paint.Style.FILL);
        p.setColor(shade(bodyColor, 0.85f));
        c.drawRect(cx - rx, bottomY - height, cx + rx, bottomY, p);
        // Lit left highlight band
        p.setColor(shade(bodyColor, 1.15f));
        c.drawRect(cx - rx * 0.68f, bottomY - height, cx - rx * 0.08f, bottomY, p);
        // Dark right shadow band
        p.setColor(shade(bodyColor, 0.68f));
        c.drawRect(cx + rx * 0.30f, bottomY - height, cx + rx, bottomY, p);
        // Bottom cap
        P_OVAL.set(cx - rx, bottomY - ry, cx + rx, bottomY + ry);
        p.setColor(shade(bodyColor, 0.82f));
        c.drawOval(P_OVAL, p);
        if (outlineColor != 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f);
            p.setColor(outlineColor);
            c.drawArc(P_OVAL, 0f, 180f, false, p);
            c.drawLine(cx - rx, bottomY - height, cx - rx, bottomY, p);
            c.drawLine(cx + rx, bottomY - height, cx + rx, bottomY, p);
        }
        // Top cap
        P_OVAL.set(cx - rx, bottomY - height - ry, cx + rx, bottomY - height + ry);
        p.setStyle(Paint.Style.FILL);
        p.setColor(topColor);
        c.drawOval(P_OVAL, p);
        if (outlineColor != 0) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f);
            p.setColor(outlineColor);
            c.drawOval(P_OVAL, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    public static void drawShadowOval(Canvas c, Paint p, float cx, float cy, float rx, float ry, int alpha) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(withAlpha(0x0b160d, alpha));
        P_OVAL.set(cx - rx, cy - ry, cx + rx, cy + ry);
        c.drawOval(P_OVAL, p);
    }

    // =========================================================================
    // 3D SOIL PLOT BLOCK
    // =========================================================================
    public static void drawSoilPlot3D(Canvas c, Paint p,
                                      float tlx, float tly, float trx, float try_,
                                      float brx, float bry, float blx, float bly,
                                      boolean watered, boolean fertilized, int variant,
                                      float elapsedSec, boolean selected) {
        float extrude = 9.5f;
        int topCol = watered ? ((variant % 2 == 0) ? 0xff5e3c24 : 0xff563620)
                : ((variant % 2 == 0) ? 0xff9b6a40 : 0xff8f6139);
        int frontCol = watered ? 0xff3b2313 : 0xff664225;
        int sideCol = watered ? 0xff2b180c : 0xff4f321b;
        int rimCol = selected ? 0xffffea70 : (fertilized ? 0xffffd859 : (watered ? 0xff24150c : 0xff3e2715));
        float rimW = selected ? 2.6f : (fertilized ? 2.0f : 1.3f);

        // Soft cast ground shadow under raised dirt block
        drawQuad(c, p,
                blx + 4f, bly + extrude + 2f,
                brx + 6f, bry + extrude + 2f,
                trx + 6f, try_ + extrude + 1f,
                tlx + 4f, tly + extrude + 1f,
                0x4a0e1b0f, 0, 0f);

        // Extruded front dirt face
        drawQuad(c, p,
                blx, bly,
                brx, bry,
                brx, bry + extrude,
                blx, bly + extrude,
                frontCol, 0x991e1209, 1.0f);

        // Extruded right dirt face
        drawQuad(c, p,
                brx, bry,
                trx, try_,
                trx, try_ + extrude,
                brx, bry + extrude,
                sideCol, 0x99160d07, 1.0f);

        // Subtle pebble/strata shading on front face
        p.setStyle(Paint.Style.FILL);
        p.setColor(watered ? 0x55221208 : 0x55845834);
        c.drawRect(blx + 6f, bly + 2f, blx + 14f, bly + 5f, p);
        c.drawRect(brx - 16f, bry + 4f, brx - 8f, bry + 7f, p);

        // Top beveled soil face
        drawQuad(c, p, tlx, tly, trx, try_, brx, bry, blx, bly, topCol, rimCol, rimW);

        // 3D tilled soil furrow ridges across top face
        int furrows = 3;
        for (int f = 1; f <= furrows; f++) {
            float t = f / (float) (furrows + 1);
            float lx = tlx + (blx - tlx) * t;
            float ly = tly + (bly - tly) * t;
            float rx = trx + (brx - trx) * t;
            float ry = try_ + (bry - try_) * t;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.4f);
            p.setColor(watered ? 0xaa362011 : 0x886b4628);
            c.drawLine(lx + 4f, ly, rx - 4f, ry, p);
            p.setStrokeWidth(1.2f);
            p.setColor(watered ? 0x887d5639 : 0x99bc8856);
            c.drawLine(lx + 4f, ly - 1.6f, rx - 4f, ry - 1.6f, p);
        }

        // Wet sheen glints
        if (watered) {
            float phase = (elapsedSec * 2.2f + variant * 0.8f) % 4f;
            float cx = (tlx + trx + blx + brx) * 0.25f;
            float cy = (tly + try_ + bly + bry) * 0.25f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(phase < 2f ? 0x99c8efff : 0x55a8e0ff);
            c.drawOval(cx - 10f, cy - 3f, cx - 2f, cy + 1f, p);
            if (phase > 1.2f) {
                p.setColor(0x88e0f8ff);
                c.drawOval(cx + 4f, cy + 3f, cx + 11f, cy + 6f, p);
            }
        }

        // Fertilized golden corner stakes
        if (fertilized) {
            p.setStyle(Paint.Style.FILL);
            float[] sx = {tlx + 5f, trx - 5f, brx - 5f, blx + 5f};
            float[] sy = {tly + 4f, try_ + 4f, bry - 3f, bly - 3f};
            for (int k = 0; k < 4; k++) {
                drawMiniBox(c, p, sx[k], sy[k], 3.6f, 6.5f, 3.0f, 0xffffd859, 0xaa66480a);
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    // =========================================================================
    // 3D SEEDS & VOLUMETRIC EXTRUDED CROPS + Z-SORTED 3D MUTATION RINGS
    // =========================================================================
    public static void drawCrop3D(Canvas c, Paint p, Bitmap kenney, Bitmap extras,
                                  GardenModels.CropType ct, int stage,
                                  float centerX, float groundY,
                                  float size, long mutationsMask,
                                  float elapsedSec, int seedOffset, boolean ripe) {
        boolean prevAA = p.isAntiAlias();
        boolean prevFilter = p.isFilterBitmap();
        ColorFilter prevCF = p.getColorFilter();
        p.setAntiAlias(true);
        p.setFilterBitmap(true);

        // Pre-scan mutations for primary/secondary colors and count
        int mutColor = 0xffffe566;
        int secColor = 0xffffffff;
        int mutCount = 0;
        if (mutationsMask != 0L) {
            for (GardenModels.MutationType mt : GardenModels.MutationType.values()) {
                if ((mutationsMask & mt.bit()) != 0L) {
                    if (mutCount == 0) secColor = mt.secondaryColor;
                    mutColor = mt.primaryColor;
                    mutCount++;
                }
            }
        }

        float midY = groundY - size * 0.34f;
        float ringRx = size * 0.56f;
        float ringRy = size * 0.19f;
        int orbCount = Math.min(4, Math.max(2, mutCount));

        // 1. Back half of Z-sorted 3D Mutation Aura Ring(s) & rear orbiting orbs
        if (mutationsMask != 0L) {
            drawMutationRingHalf(c, p, centerX, midY, ringRx, ringRy, mutColor, secColor,
                    mutCount, orbCount, elapsedSec, seedOffset, true);
        }

        // 2. Soft ambient occlusion contact shadow on the 3D soil surface
        float shRx = size * (stage == 0 ? 0.34f : (stage == 1 ? 0.42f : 0.48f));
        float shRy = shRx * 0.32f;
        drawShadowOval(c, p, centerX + 2.5f, groundY + 1.8f, shRx, shRy, stage == 0 ? 105 : 135);

        if (stage == 0) {
            // 3D Raised Tilled Mound + 3 Plump 3D Seed Kernels + Curved Seedling
            float moundRx = size * 0.36f;
            float moundRy = size * 0.14f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff3d2312);
            P_OVAL.set(centerX - moundRx, groundY - moundRy * 0.85f + 2.5f,
                    centerX + moundRx, groundY + moundRy * 0.95f + 2.5f);
            c.drawOval(P_OVAL, p);
            p.setColor(0xff6b4225);
            P_OVAL.set(centerX - moundRx * 0.92f, groundY - moundRy * 1.15f,
                    centerX + moundRx * 0.92f, groundY + moundRy * 0.65f);
            c.drawOval(P_OVAL, p);
            p.setColor(0xff8e5c34);
            c.drawOval(centerX - moundRx * 0.58f, groundY - moundRy * 0.92f,
                    centerX + moundRx * 0.25f, groundY - moundRy * 0.10f, p);

            // 3 plump tilted 3D seeds with drop shadow and specular ridge
            for (int m = -1; m <= 1; m++) {
                float mx = centerX + m * size * 0.18f;
                float my = groundY + (m == 0 ? -size * 0.06f : size * 0.02f);
                drawShadowOval(c, p, mx + 1.0f, my + 2.0f, size * 0.095f, size * 0.045f, 110);
                c.save();
                c.rotate(m * 24f - 10f, mx, my);
                // Darker shaded bottom half of seed
                p.setColor(0xff9a6d2e);
                c.drawOval(mx - size * 0.08f, my - size * 0.055f, mx + size * 0.08f, my + size * 0.055f, p);
                // Sunlit top body
                p.setColor(0xffe9c676);
                c.drawOval(mx - size * 0.072f, my - size * 0.065f, mx + size * 0.065f, my + size * 0.028f, p);
                // Crisp specular highlight
                p.setColor(0xfffff5cf);
                c.drawOval(mx - size * 0.045f, my - size * 0.052f, mx + size * 0.015f, my - size * 0.020f, p);
                c.restore();
            }

            // Curved 3D emerald seedling stem with twin shaded leaves
            float sway = (float) Math.sin(elapsedSec * 3.6f + seedOffset) * size * 0.055f;
            float tipX = centerX + sway;
            float tipY = groundY - size * 0.44f;
            // Stem shadow edge
            P_PATH.reset();
            P_PATH.moveTo(centerX, groundY - 2f);
            P_PATH.quadTo(centerX - size * 0.04f, groundY - size * 0.24f, tipX, tipY);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(Math.max(3.2f, size * 0.095f));
            p.setColor(0xff2b6d24);
            c.drawPath(P_PATH, p);
            // Sunlit stem core
            p.setStrokeWidth(Math.max(1.8f, size * 0.052f));
            p.setColor(0xff7ee052);
            c.drawPath(P_PATH, p);
            p.setStyle(Paint.Style.FILL);

            // Left 3D angled leaf
            c.save();
            c.translate(tipX, tipY + size * 0.04f);
            c.rotate(-32f + sway * 1.4f);
            p.setColor(0xff2e7625);
            c.drawOval(-size * 0.22f, -size * 0.045f, 1f, size * 0.095f, p);
            p.setColor(0xff84e858);
            c.drawOval(-size * 0.21f, -size * 0.075f, 0f, size * 0.045f, p);
            p.setColor(0xffc9ff9a);
            c.drawOval(-size * 0.16f, -size * 0.058f, -size * 0.06f, -size * 0.018f, p);
            c.restore();

            // Right 3D angled leaf
            c.save();
            c.translate(tipX, tipY + size * 0.06f);
            c.rotate(28f + sway * 1.4f);
            p.setColor(0xff286820);
            c.drawOval(-1f, -size * 0.042f, size * 0.21f, size * 0.092f, p);
            p.setColor(0xff72d84a);
            c.drawOval(0f, -size * 0.070f, size * 0.20f, size * 0.042f, p);
            c.restore();
        } else {
            float swaySkew = (float) Math.sin(elapsedSec * (ripe ? 3.8f : 2.5f) + seedOffset * 0.7f)
                    * (ripe ? 0.048f : 0.025f);
            float breathe = ripe ? 1.0f + (float) Math.sin(elapsedSec * 3.6f + seedOffset) * 0.032f : 1.0f;
            float lift = ripe ? (float) Math.abs(Math.sin(elapsedSec * 3.1f + seedOffset)) * 2.4f : 0f;
            float drawL = -size * 0.5f;
            float drawT = -size * 0.88f - lift;

            // 3. Real-shape cast ground shadow silhouette skewed along sun direction
            p.setFilterBitmap(false);
            p.setColorFilter(CROP_SHADOW_FILTER);
            c.save();
            c.translate(centerX + size * 0.09f, groundY + 1.2f);
            c.skew(-0.62f, 0f);
            c.scale(1.06f, 0.34f);
            PixelArtDraw.drawCropStage(c, kenney, extras, ct, stage, drawL, drawT, size, size, p);
            c.restore();
            p.setColorFilter(null);

            // 4. Sculpted 3D raised earth collar mound wrapping the stem base
            float collarRx = size * 0.28f;
            float collarRy = size * 0.105f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff341e10);
            P_OVAL.set(centerX - collarRx, groundY - collarRy * 0.6f + 2f,
                    centerX + collarRx, groundY + collarRy * 1.1f + 2f);
            c.drawOval(P_OVAL, p);
            p.setColor(0xff684023);
            P_OVAL.set(centerX - collarRx * 0.9f, groundY - collarRy * 1.05f,
                    centerX + collarRx * 0.9f, groundY + collarRy * 0.72f);
            c.drawOval(P_OVAL, p);
            // Tiny 3D dirt clods anchoring the base
            p.setColor(0xff8c5a32);
            c.drawCircle(centerX - collarRx * 0.55f, groundY + 1.5f, Math.max(1.8f, size * 0.042f), p);
            c.drawCircle(centerX + collarRx * 0.48f, groundY + 2.2f, Math.max(1.5f, size * 0.036f), p);

            // Warm soft backlight glow behind ripe crops so they pop off the soil
            if (ripe) {
                float glowPulse = 0.55f + 0.45f * (float) Math.sin(elapsedSec * 4.5f + seedOffset);
                p.setColor(withAlpha(mutationsMask != 0L ? mutColor : 0xffffe98a, (int) (34 + glowPulse * 28)));
                c.drawCircle(centerX, groundY - size * 0.44f - lift, size * 0.46f, p);
            }

            // 5. True shaded 5-slice volumetric 3D voxel extrusion (root-anchored sway)
            float depthScale = Math.max(0.75f, Math.min(1.65f, size / 44f));
            float stepX = 1.45f * depthScale;
            float stepY = -1.05f * depthScale;

            c.save();
            c.translate(centerX, groundY);
            c.skew(swaySkew, 0f);
            c.scale(1.0f / breathe * 0.5f + 0.5f, breathe);

            // Draw back-to-front shaded solid side slices using real ColorFilters!
            int slices = CROP_EXTRUDE_FILTERS.length;
            for (int s = 0; s < slices; s++) {
                float dist = (slices - s);
                p.setColorFilter(CROP_EXTRUDE_FILTERS[s]);
                c.save();
                c.translate(stepX * dist, stepY * dist);
                PixelArtDraw.drawCropStage(c, kenney, extras, ct, stage, drawL, drawT, size, size, p);
                c.restore();
            }

            // Primary crisp sunlit front face (no filter = vivid original art!)
            p.setColorFilter(null);
            p.setAlpha(255);
            PixelArtDraw.drawCropStage(c, kenney, extras, ct, stage, drawL, drawT, size, size, p);

            // Crisp sunlit diamond sparkle on ripe crops
            if (ripe) {
                p.setStyle(Paint.Style.FILL);
                float spPulse = 0.45f + 0.55f * (float) Math.sin(elapsedSec * 6.0f + seedOffset);
                float sx = -size * 0.18f;
                float sy = drawT + size * 0.25f;
                float sr = 3.0f + spPulse * 2.4f;
                p.setColor(withAlpha(0xfffffae0, (int) (spPulse * 225)));
                P_PATH.reset();
                P_PATH.moveTo(sx, sy - sr);
                P_PATH.lineTo(sx + sr * 0.36f, sy - sr * 0.36f);
                P_PATH.lineTo(sx + sr, sy);
                P_PATH.lineTo(sx + sr * 0.36f, sy + sr * 0.36f);
                P_PATH.lineTo(sx, sy + sr);
                P_PATH.lineTo(sx - sr * 0.36f, sy + sr * 0.36f);
                P_PATH.lineTo(sx - sr, sy);
                P_PATH.lineTo(sx - sr * 0.36f, sy - sr * 0.36f);
                P_PATH.close();
                c.drawPath(P_PATH, p);
            }
            c.restore();
        }

        // 6. Front half of Z-sorted 3D Mutation Aura Ring(s) & front orbiting orbs
        if (mutationsMask != 0L) {
            drawMutationRingHalf(c, p, centerX, midY, ringRx, ringRy, mutColor, secColor,
                    mutCount, orbCount, elapsedSec, seedOffset, false);
        }

        p.setColorFilter(prevCF);
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
        p.setFilterBitmap(prevFilter);
    }

    private static void drawMutationRingHalf(Canvas c, Paint p, float cx, float midY,
                                             float rx, float ry, int primaryColor, int secondaryColor,
                                             int mutCount, int orbCount, float elapsedSec,
                                             int seedOffset, boolean backHalf) {
        float startAng = backHalf ? 180f : 0f;
        int ringAlpha = backHalf ? 135 : 225;

        // Primary tilted orbital ring + its Z-sorted glossy orbiting energy orbs
        c.save();
        c.rotate(-10f, cx, midY);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(backHalf ? 1.8f : 2.5f);
        p.setColor(withAlpha(primaryColor, ringAlpha));
        P_OVAL.set(cx - rx, midY - ry, cx + rx, midY + ry);
        c.drawArc(P_OVAL, startAng, 180f, false, p);

        p.setStyle(Paint.Style.FILL);
        for (int o = 0; o < orbCount; o++) {
            float ang = elapsedSec * (2.6f + o * 0.38f) + seedOffset + o * (float) (Math.PI * 2.0 / orbCount);
            float sinA = (float) Math.sin(ang);
            boolean isBack = sinA < 0f;
            if (isBack != backHalf) continue;
            float ox = cx + (float) Math.cos(ang) * rx;
            float oy = midY + sinA * ry;
            float orbR = isBack ? 2.6f : 3.6f;
            int oc = (o % 2 == 0) ? primaryColor : secondaryColor;
            p.setColor(withAlpha(oc, isBack ? 185 : 245));
            c.drawCircle(ox, oy, orbR, p);
            p.setColor(withAlpha(0xffffffff, isBack ? 150 : 230));
            c.drawCircle(ox - orbR * 0.3f, oy - orbR * 0.3f, orbR * 0.42f, p);
        }

        // Secondary intersecting ring for multi-mutation crops
        if (mutCount >= 2) {
            c.rotate(26f, cx, midY);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(backHalf ? 1.4f : 2.0f);
            p.setColor(withAlpha(secondaryColor, backHalf ? 115 : 205));
            P_OVAL.set(cx - rx * 0.90f, midY - ry * 1.15f, cx + rx * 0.90f, midY + ry * 1.15f);
            c.drawArc(P_OVAL, startAng, 180f, false, p);
        }
        c.restore();
        p.setStyle(Paint.Style.FILL);
    }

    // =========================================================================
    // 3D BARN + GRAIN SILO
    // =========================================================================
    public static void drawBarn3D(Canvas c, Paint p, float l, float t, float r, float b) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        float w = r - l;
        float wallH = (b - t) * 0.62f;
        float depthX = 22f;
        float depthY = -16f;
        float baseY = b;

        // Ground contact shadow
        drawShadowOval(c, p, (l + r) * 0.5f + 16f, baseY + 6f, w * 0.72f, 18f, 105);

        // Attached 3D cylindrical Grain Silo behind right side
        float siloCx = r + 14f;
        float siloY = baseY - 4f;
        drawShadowOval(c, p, siloCx + 6f, siloY + 4f, 19f, 9f, 90);
        drawCylinder3D(c, p, siloCx, siloY, 16f, 6.5f, wallH * 1.18f, 0xffc6ccd0, 0xffdde4e8, 0xff3b4248);
        // Metal bands on silo
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(0xff5a6670);
        for (int band = 1; band <= 3; band++) {
            float by = siloY - band * wallH * 0.30f;
            P_OVAL.set(siloCx - 16f, by - 5.5f, siloCx + 16f, by + 5.5f);
            c.drawArc(P_OVAL, 0f, 180f, false, p);
        }
        // Silo dome cap
        p.setStyle(Paint.Style.FILL);
        P_OVAL.set(siloCx - 16.5f, siloY - wallH * 1.18f - 17f, siloCx + 16.5f, siloY - wallH * 1.18f + 9f);
        p.setColor(0xff7f8e98);
        c.drawArc(P_OVAL, 180f, 180f, true, p);
        p.setColor(0xffa9b8c2);
        c.drawOval(siloCx - 11f, siloY - wallH * 1.18f - 13f, siloCx + 2f, siloY - wallH * 1.18f - 3f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.3f);
        p.setColor(0xff2c3338);
        c.drawArc(P_OVAL, 180f, 180f, true, p);
        p.setStyle(Paint.Style.FILL);

        // Stone foundation base
        drawBox3D(c, p, l - 2f, baseY, w + 4f, 8f, depthX, depthY,
                0xff9aa0a6, 0xff7b8085, 0xff5a5e63, 0xff2b2e30, 1.2f);

        // Main red timber barn walls
        drawBox3D(c, p, l, baseY - 8f, w, wallH, depthX, depthY,
                0xffb8352a, 0xffaa2e24, 0xff781f18, 0xff2c120f, 1.5f);

        // Vertical timber planks on front wall
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.0f);
        p.setColor(0x5542110c);
        for (float px = l + 10f; px < r - 4f; px += 10f) {
            c.drawLine(px, baseY - 8f - wallH, px, baseY - 8f, p);
        }

        // Front gable triangle
        float ridgeY = baseY - 8f - wallH - (b - t) * 0.42f;
        float midX = (l + r) * 0.5f;
        drawTri(c, p, l, baseY - 8f - wallH, r, baseY - 8f - wallH, midX, ridgeY,
                0xff9d2920, 0xff2c120f, 1.4f);

        // Right sloped 3D shingled roof plane
        drawQuad(c, p,
                midX, ridgeY,
                midX + depthX + 2f, ridgeY + depthY,
                r + depthX + 6f, baseY - 8f - wallH + depthY + 4f,
                r + 6f, baseY - 8f - wallH + 4f,
                0xff522922, 0xff26120e, 1.5f);
        // Roof shingle rows
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.0f);
        p.setColor(0x55844a3f);
        for (int s = 1; s <= 4; s++) {
            float ft = s / 5f;
            float sx0 = midX + (r + 6f - midX) * ft;
            float sy0 = ridgeY + (baseY - 8f - wallH + 4f - ridgeY) * ft;
            c.drawLine(sx0, sy0, sx0 + depthX + 2f, sy0 + depthY, p);
        }
        // Left sloped roof overhang trim
        drawQuad(c, p,
                midX - 1f, ridgeY - 3f,
                midX + depthX + 2f, ridgeY + depthY - 3f,
                l + depthX - 5f, baseY - 8f - wallH + depthY + 4f,
                l - 6f, baseY - 8f - wallH + 4f,
                0xff72392d, 0xff26120e, 1.2f);
        // Front white fascia trim V
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.2f);
        p.setColor(0xfff2e6cf);
        c.drawLine(l - 5f, baseY - 8f - wallH + 3f, midX, ridgeY - 1f, p);
        c.drawLine(r + 5f, baseY - 8f - wallH + 3f, midX, ridgeY - 1f, p);

        // Hayloft window in gable
        float lw = 16f, lh = 14f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff2b1c12);
        c.drawRect(midX - lw * 0.5f, ridgeY + 14f, midX + lw * 0.5f, ridgeY + 14f + lh, p);
        p.setColor(0xffd9b04a);
        c.drawRect(midX - lw * 0.5f + 2f, ridgeY + 14f + lh - 6f, midX + lw * 0.5f - 2f, ridgeY + 14f + lh - 1f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.0f);
        p.setColor(0xfff2e6cf);
        c.drawRect(midX - lw * 0.5f, ridgeY + 14f, midX + lw * 0.5f, ridgeY + 14f + lh, p);

        // Double barn doors with white X cross-braces
        float dw = w * 0.52f;
        float dh = wallH * 0.62f;
        float dl = midX - dw * 0.5f;
        float dt = baseY - 8f - dh;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff6b1d17);
        c.drawRect(dl, dt, dl + dw, baseY - 8f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f);
        p.setColor(0xfff2e6cf);
        c.drawRect(dl, dt, dl + dw, baseY - 8f, p);
        c.drawLine(midX, dt, midX, baseY - 8f, p);
        c.drawLine(dl, dt, midX, baseY - 8f, p);
        c.drawLine(midX, dt, dl, baseY - 8f, p);
        c.drawLine(midX, dt, dl + dw, baseY - 8f, p);
        c.drawLine(dl + dw, dt, midX, baseY - 8f, p);

        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
    }

    // =========================================================================
    // 3D STORAGE HOUSE + PRODUCE CRATES
    // =========================================================================
    public static void drawStorage3D(Canvas c, Paint p, Bitmap kenney, float l, float t, float r, float b) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        float w = r - l;
        float wallH = (b - t) * 0.58f;
        float depthX = 20f;
        float depthY = -14f;
        float baseY = b;

        drawShadowOval(c, p, (l + r) * 0.5f + 12f, baseY + 6f, w * 0.68f, 16f, 100);

        // Stone base
        drawBox3D(c, p, l - 2f, baseY, w + 4f, 9f, depthX, depthY,
                0xff949a9e, 0xff707578, 0xff515559, 0xff282b2e, 1.2f);

        // Warm timber walls
        drawBox3D(c, p, l, baseY - 9f, w, wallH, depthX, depthY,
                0xffd6b385, 0xffb88c58, 0xff85623b, 0xff302112, 1.4f);

        // Pitched slate-blue 3D roof
        float midX = (l + r) * 0.5f;
        float ridgeY = baseY - 9f - wallH - (b - t) * 0.32f;
        drawTri(c, p, l, baseY - 9f - wallH, r, baseY - 9f - wallH, midX, ridgeY,
                0xffa67a4c, 0xff302112, 1.3f);
        drawQuad(c, p,
                midX, ridgeY,
                midX + depthX + 2f, ridgeY + depthY,
                r + depthX + 5f, baseY - 9f - wallH + depthY + 4f,
                r + 5f, baseY - 9f - wallH + 4f,
                0xff364c62, 0xff1c2732, 1.4f);
        drawQuad(c, p,
                midX, ridgeY - 2f,
                midX + depthX + 2f, ridgeY + depthY - 2f,
                l + depthX - 5f, baseY - 9f - wallH + depthY + 4f,
                l - 5f, baseY - 9f - wallH + 4f,
                0xff4a6984, 0xff1c2732, 1.2f);

        // Door + awning
        float dw = w * 0.44f;
        float dh = wallH * 0.62f;
        float dl = midX - dw * 0.5f;
        float dt = baseY - 9f - dh;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff52341c);
        c.drawRect(dl, dt, dl + dw, baseY - 9f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.0f);
        p.setColor(0xff2c1a0d);
        c.drawRect(dl, dt, dl + dw, baseY - 9f, p);

        // Striped porch awning
        drawQuad(c, p,
                dl - 5f, dt + 2f,
                dl + dw + 5f, dt + 2f,
                dl + dw + 9f, dt + 12f,
                dl - 9f, dt + 12f,
                0xffd6563c, 0xff3b1810, 1.1f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xfffcf2d9);
        c.drawRect(dl, dt + 4f, dl + 6f, dt + 11f, p);
        c.drawRect(dl + 14f, dt + 4f, dl + 20f, dt + 11f, p);

        // Side crates stacked in 3D
        drawMiniBox(c, p, l + 10f, baseY + 2f, 16f, 12f, 14f, 0xffc89152, 0xff402914);
        drawMiniBox(c, p, r - 11f, baseY + 2f, 15f, 10f, 13f, 0xffa8743c, 0xff3d2511);
        drawMiniBox(c, p, r - 10f, baseY - 8f, 12f, 9f, 10f, 0xffd9a45f, 0xff3d2511);

        p.setAntiAlias(prevAA);
    }

    // =========================================================================
    // 3D HARVEST ALL STAND
    // =========================================================================
    public static void drawHarvestStand3D(Canvas c, Paint p, float l, float t, float r, float b, float elapsedSec) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        float w = r - l;
        float baseY = b;
        float counterH = 26f;
        float roofY = t + 14f;
        float depthX = 16f;
        float depthY = -11f;

        drawShadowOval(c, p, (l + r) * 0.5f + 8f, baseY + 5f, w * 0.65f, 13f, 95);

        // Back timber posts
        drawBox3D(c, p, l + depthX + 2f, baseY + depthY, 6f, baseY - roofY, 3f, -2f,
                0xff9c6a38, 0xff7c5128, 0xff5a3a1c, 0xff26180b, 1.0f);
        drawBox3D(c, p, r + depthX - 8f, baseY + depthY, 6f, baseY - roofY, 3f, -2f,
                0xff9c6a38, 0xff7c5128, 0xff5a3a1c, 0xff26180b, 1.0f);

        // 3D wooden counter
        drawBox3D(c, p, l, baseY, w, counterH, depthX, depthY,
                0xffd6a064, 0xffa86f38, 0xff7c4e24, 0xff2a190a, 1.3f);

        // Glowing produce & gold coin baskets on counter
        drawMiniBox(c, p, l + w * 0.25f, baseY - counterH + 2f, 16f, 8f, 10f, 0xff6ee04e, 0xff244d19);
        drawMiniBox(c, p, l + w * 0.54f, baseY - counterH + 2f, 16f, 8f, 10f, 0xffff9e38, 0xff5e2c0b);
        drawMiniBox(c, p, l + w * 0.80f, baseY - counterH + 2f, 14f, 9f, 10f, 0xffe85252, 0xff4d1414);

        // Front timber posts
        drawBox3D(c, p, l + 2f, baseY, 6f, baseY - roofY, 3f, -2f,
                0xffb87e42, 0xff8c5a2c, 0xff663f1e, 0xff26180b, 1.0f);
        drawBox3D(c, p, r - 8f, baseY, 6f, baseY - roofY, 3f, -2f,
                0xffb87e42, 0xff8c5a2c, 0xff663f1e, 0xff26180b, 1.0f);

        // Slanted 3D striped awning canopy
        int stripes = 5;
        float sw = (w + 10f) / stripes;
        for (int s = 0; s < stripes; s++) {
            float sx0 = l - 5f + s * sw;
            int col = (s % 2 == 0) ? 0xff2ea64c : 0xfffff0cf;
            drawQuad(c, p,
                    sx0 + depthX, roofY + depthY - 8f,
                    sx0 + sw + depthX, roofY + depthY - 8f,
                    sx0 + sw, roofY + 6f,
                    sx0, roofY + 6f,
                    col, 0xff222e1f, 0.9f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(shade(col, 0.84f));
            c.drawRect(sx0, roofY + 6f, sx0 + sw, roofY + 12f, p);
        }

        // Bobbing golden coin badge floating above stall
        float coinBob = (float) Math.sin(elapsedSec * 4f) * 2.5f;
        float cx = (l + r) * 0.5f + depthX * 0.35f;
        float cy = roofY - 12f + coinBob;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffd84d);
        c.drawCircle(cx, cy, 8.5f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        p.setColor(0xff6b470c);
        c.drawCircle(cx, cy, 8.5f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xfffffae0);
        c.drawCircle(cx - 2.5f, cy - 2.5f, 2.2f, p);

        p.setAntiAlias(prevAA);
    }

    // =========================================================================
    // 3D ARTICULATED VOXEL FARMER
    // =========================================================================
    public static void drawFarmer3D(Canvas c, Paint p, float fx, float groundY,
                                    boolean walking, float walkPhase, boolean facingLeft,
                                    GardenModels.Tool activeTool, float elapsedSec) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        float dir = facingLeft ? -1f : 1f;
        float stride = walking ? (float) Math.sin(walkPhase * 8.5f) : 0f;
        float bob = walking ? Math.abs((float) Math.sin(walkPhase * 8.5f)) * 4.5f
                : (float) Math.sin(elapsedSec * 2.8f) * 1.4f;

        // Ground shadow
        drawShadowOval(c, p, fx + 2f, groundY + 2f, 13f, 5.5f, 115);

        // Legs / Boots
        drawMiniBox(c, p, fx - 4f - stride * 4.5f, groundY - bob * 0.2f, 6f, 11f, 6f, 0xff3b5b9e, 0xff192338);
        drawMiniBox(c, p, fx + 4f + stride * 4.5f, groundY - bob * 0.2f, 6f, 11f, 6f, 0xff334f8c, 0xff192338);

        // Torso (red plaid shirt + blue overalls)
        float torsoY = groundY - 10f - bob;
        drawMiniBox(c, p, fx, torsoY, 15f, 14f, 10f, 0xffcc4236, 0xff3a1712);
        // Overall bib front
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff3b5b9e);
        c.drawRect(fx - 5f, torsoY - 10f, fx + 5f, torsoY, p);
        p.setColor(0xffffdd55);
        c.drawCircle(fx - 3f, torsoY - 9f, 1.3f, p);
        c.drawCircle(fx + 3f, torsoY - 9f, 1.3f, p);

        // Arms
        drawMiniBox(c, p, fx - 10f, torsoY - 2f + stride * 3f, 5f, 10f, 5f, 0xfff0c29c, 0xff4d3222);
        drawMiniBox(c, p, fx + 10f, torsoY - 2f - stride * 3f, 5f, 10f, 5f, 0xfff0c29c, 0xff4d3222);

        // Held 3D tool indicator in right/active hand
        float handX = fx + dir * 13f;
        float handY = torsoY - 5f - stride * 3f;
        if (activeTool == GardenModels.Tool.WATER) {
            drawMiniBox(c, p, handX, handY + 2f, 8f, 6f, 6f, 0xff3daee8, 0xff123c52);
        } else if (activeTool == GardenModels.Tool.CLEAR) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.2f);
            p.setColor(0xff784f2a);
            c.drawLine(handX, handY + 4f, handX + dir * 6f, handY - 9f, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffb4c2cc);
            c.drawRect(handX + dir * 5f - 4f, handY - 11f, handX + dir * 5f + 4f, handY - 7f, p);
        }

        // Head
        float headY = torsoY - 14f;
        drawMiniBox(c, p, fx, headY, 13f, 12f, 11f, 0xfff5cba4, 0xff4d3222);
        // Eyes
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff261b16);
        float eyeShift = dir * 1.5f;
        c.drawCircle(fx - 2.6f + eyeShift, headY - 5.5f, 1.4f, p);
        c.drawCircle(fx + 2.6f + eyeShift, headY - 5.5f, 1.4f, p);

        // 3D Straw Sun Hat
        float hatY = headY - 12f;
        P_OVAL.set(fx - 13.5f, hatY - 2f, fx + 13.5f, hatY + 5f);
        p.setColor(0xffdab14e);
        c.drawOval(P_OVAL, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f);
        p.setColor(0xff5e4213);
        c.drawOval(P_OVAL, p);
        drawCylinder3D(c, p, fx, hatY + 1f, 8f, 3f, 6.5f, 0xffe8c25d, 0xfff2d27a, 0xff5e4213);
        // Red hat ribbon
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f);
        p.setColor(0xffcc362b);
        P_OVAL.set(fx - 8.2f, hatY - 2.2f, fx + 8.2f, hatY + 3.2f);
        c.drawArc(P_OVAL, 0f, 180f, false, p);

        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
    }

    // =========================================================================
    // 3D BARNYARD ANIMALS
    // =========================================================================
    public static void drawAnimal3D(Canvas c, Paint p, GardenModels.AnimalEntity a,
                                    float ax, float ay, float elapsedSec) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        float bob = Math.abs((float) Math.sin(elapsedSec * 4.5f + a.bobPhase)) * 3.0f;
        float dir = a.vx < 0f ? -1f : 1f;

        drawShadowOval(c, p, ax + 2f, ay + 2f, 14f, 6f, 95);

        if (a.spriteId == 120) {
            // 3D Sheep
            drawMiniBox(c, p, ax - 5f, ay, 4f, 7f, 4f, 0xff3b3532, 0xff1c1816);
            drawMiniBox(c, p, ax + 5f, ay, 4f, 7f, 4f, 0xff3b3532, 0xff1c1816);
            drawMiniBox(c, p, ax, ay - 6f - bob, 20f, 13f, 14f, 0xfff5f1e6, 0xff70695b);
            drawMiniBox(c, p, ax + dir * 11f, ay - 10f - bob, 9f, 9f, 8f, 0xff423b38, 0xff1c1816);
        } else if (a.spriteId == 121) {
            // 3D Cow
            drawMiniBox(c, p, ax - 6f, ay, 4.5f, 9f, 4.5f, 0xffdcd5c8, 0xff474139);
            drawMiniBox(c, p, ax + 6f, ay, 4.5f, 9f, 4.5f, 0xffdcd5c8, 0xff474139);
            drawMiniBox(c, p, ax, ay - 8f - bob, 24f, 15f, 15f, 0xfff7f3ea, 0xff474139);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xff38332e);
            c.drawOval(ax - 5f, ay - 19f - bob, ax + 2f, ay - 12f - bob, p);
            drawMiniBox(c, p, ax + dir * 13f, ay - 13f - bob, 10f, 10f, 9f, 0xffebe4d8, 0xff474139);
            p.setColor(0xfff2a8ad);
            c.drawRect(ax + dir * 13f - 4f, ay - 16f - bob, ax + dir * 13f + 4f, ay - 13f - bob, p);
        } else {
            // 3D Chicken
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffde9826);
            c.drawRect(ax - 3f, ay - 4f, ax - 1f, ay, p);
            c.drawRect(ax + 1f, ay - 4f, ax + 3f, ay, p);
            drawMiniBox(c, p, ax, ay - 3f - bob, 12f, 10f, 10f, 0xfffaf6eb, 0xff6e6556);
            p.setColor(0xffd93829);
            c.drawRect(ax + dir * 3f - 2f, ay - 16f - bob, ax + dir * 3f + 2f, ay - 12f - bob, p);
            p.setColor(0xffffb830);
            c.drawRect(ax + dir * 6f, ay - 11f - bob, ax + dir * 9.5f, ay - 8.5f - bob, p);
        }

        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
    }

    // =========================================================================
    // 3D DECOR PROPS (ALL 9 TYPES)
    // =========================================================================
    public static void drawDecorProp3D(Canvas c, Paint p, GardenModels.DecorType type,
                                       float cx, float groundY, float sz, float elapsedSec) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        drawShadowOval(c, p, cx + 2f, groundY + 2f, sz * 0.44f, sz * 0.17f, 95);

        switch (type) {
            case PICKET_FENCE:
                drawMiniBox(c, p, cx - sz * 0.30f, groundY, 6f, sz * 0.62f, 6f, 0xffc69458, 0xff3d2611);
                drawMiniBox(c, p, cx + sz * 0.30f, groundY, 6f, sz * 0.62f, 6f, 0xffc69458, 0xff3d2611);
                drawMiniBox(c, p, cx, groundY - sz * 0.18f, sz * 0.85f, 5f, 4f, 0xffd9aa6e, 0xff3d2611);
                drawMiniBox(c, p, cx, groundY - sz * 0.42f, sz * 0.85f, 5f, 4f, 0xffd9aa6e, 0xff3d2611);
                break;
            case FLOWER_PATCH:
                drawMiniBox(c, p, cx, groundY, sz * 0.82f, 7f, sz * 0.60f, 0xff5a8a36, 0xff284017);
                int[] fc = {0xffff5c8a, 0xffffe052, 0xffa878ff, 0xffff9438};
                for (int i = 0; i < 4; i++) {
                    float fx = cx + ((i % 2 == 0) ? -1 : 1) * sz * 0.20f;
                    float fy = groundY - 8f + (i < 2 ? -3f : 2f);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(fc[i]);
                    c.drawCircle(fx, fy, 4.4f, p);
                    p.setColor(0xfffff8a6);
                    c.drawCircle(fx, fy, 1.8f, p);
                }
                break;
            case SUNFLOWER:
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3.5f);
                p.setColor(0xff4a8f31);
                c.drawLine(cx, groundY, cx + (float) Math.sin(elapsedSec * 2.5f) * 2f, groundY - sz * 0.72f, p);
                float sx = cx + (float) Math.sin(elapsedSec * 2.5f) * 2f;
                float sy = groundY - sz * 0.75f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xffffcf38);
                c.drawCircle(sx, sy, sz * 0.26f, p);
                p.setColor(0xff5a3519);
                c.drawCircle(sx, sy, sz * 0.13f, p);
                break;
            case HAY_BALE:
                drawMiniBox(c, p, cx, groundY, sz * 0.76f, sz * 0.46f, sz * 0.52f, 0xffe0b248, 0xff5c4211);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.0f);
                p.setColor(0xff8c5a20);
                c.drawLine(cx - sz * 0.18f, groundY - sz * 0.46f, cx - sz * 0.18f, groundY, p);
                c.drawLine(cx + sz * 0.18f, groundY - sz * 0.46f, cx + sz * 0.18f, groundY, p);
                break;
            case BERRY_BUSH:
                drawMiniBox(c, p, cx, groundY, sz * 0.72f, sz * 0.44f, sz * 0.56f, 0xff3b782e, 0xff193b14);
                drawMiniBox(c, p, cx, groundY - sz * 0.28f, sz * 0.52f, sz * 0.28f, sz * 0.42f, 0xff4fa03d, 0xff193b14);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xffd92e54);
                c.drawCircle(cx - 6f, groundY - 12f, 2.8f, p);
                c.drawCircle(cx + 5f, groundY - 15f, 2.8f, p);
                c.drawCircle(cx + 2f, groundY - 8f, 2.5f, p);
                break;
            case WATER_BARREL:
                drawCylinder3D(c, p, cx, groundY, sz * 0.30f, sz * 0.13f, sz * 0.58f,
                        0xff8c562c, 0xff4898cc, 0xff2b180b);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.8f);
                p.setColor(0xff3c4248);
                P_OVAL.set(cx - sz * 0.30f, groundY - sz * 0.44f, cx + sz * 0.30f, groundY - sz * 0.26f);
                c.drawArc(P_OVAL, 0f, 180f, false, p);
                break;
            case GARDEN_LANTERN:
                drawMiniBox(c, p, cx, groundY, 7f, sz * 0.56f, 6f, 0xff3d444d, 0xff191d21);
                float ly = groundY - sz * 0.58f;
                float glow = 0.72f + 0.28f * (float) Math.sin(elapsedSec * 4.5f);
                p.setStyle(Paint.Style.FILL);
                p.setColor(withAlpha(0xffffd866, (int) (70 * glow)));
                c.drawCircle(cx, ly - 5f, sz * 0.55f, p);
                drawMiniBox(c, p, cx, ly, 12f, 12f, 10f, 0xffffea88, 0xff3d3011);
                drawMiniBox(c, p, cx, ly - 12f, 15f, 4f, 13f, 0xff343b42, 0xff14181c);
                break;
            case PINE_TREE:
                drawMiniBox(c, p, cx, groundY, 10f, sz * 0.34f, 8f, 0xff6e4425, 0xff2c1a0d);
                drawTri(c, p, cx - sz * 0.50f, groundY - sz * 0.24f, cx + sz * 0.50f, groundY - sz * 0.24f,
                        cx, groundY - sz * 0.88f, 0xff2d6b34, 0xff17381b, 1.3f);
                drawTri(c, p, cx - sz * 0.40f, groundY - sz * 0.52f, cx + sz * 0.40f, groundY - sz * 0.52f,
                        cx, groundY - sz * 1.12f, 0xff3d8842, 0xff17381b, 1.3f);
                drawTri(c, p, cx - sz * 0.28f, groundY - sz * 0.80f, cx + sz * 0.28f, groundY - sz * 0.80f,
                        cx, groundY - sz * 1.32f, 0xff52a854, 0xff17381b, 1.2f);
                break;
            case STONE_PILE:
                drawMiniBox(c, p, cx - 6f, groundY + 1f, 16f, 10f, 12f, 0xff8a9299, 0xff363b40);
                drawMiniBox(c, p, cx + 8f, groundY + 2f, 13f, 8f, 10f, 0xff70777d, 0xff2c3034);
                drawMiniBox(c, p, cx + 1f, groundY - 6f, 11f, 8f, 9f, 0xffa6b0b8, 0xff363b40);
                break;
        }
        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
    }

    // =========================================================================
    // 3D SPRINKLER WITH ROTATING NOZZLES & ARCING WATER JETS
    // =========================================================================
    public static void drawSprinkler3D(Canvas c, Paint p, GardenModels.SprinklerType type,
                                       float sx, float groundY, float sz, float elapsedSec) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        drawShadowOval(c, p, sx + 1.5f, groundY + 2f, sz * 0.42f, sz * 0.16f, 100);

        // Metallic pedestal base
        drawCylinder3D(c, p, sx, groundY, sz * 0.26f, sz * 0.11f, sz * 0.22f,
                0xff6c7880, type.primaryColor, 0xff1c2429);
        // Vertical riser stem
        drawCylinder3D(c, p, sx, groundY - sz * 0.18f, sz * 0.10f, sz * 0.05f, sz * 0.34f,
                type.primaryColor, type.accentColor, 0xff1c2429);

        float headY = groundY - sz * 0.52f;
        float ang = elapsedSec * 4.2f;
        // Rotating cross nozzle arms
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.2f);
        p.setColor(0xffdfe8ee);
        for (int arm = 0; arm < 2; arm++) {
            float a = ang + arm * (float) (Math.PI * 0.5);
            float dx = (float) Math.cos(a) * sz * 0.34f;
            float dy = (float) Math.sin(a) * sz * 0.14f;
            c.drawLine(sx - dx, headY - dy, sx + dx, headY + dy, p);
        }
        // Center cap
        p.setStyle(Paint.Style.FILL);
        p.setColor(type.accentColor);
        c.drawCircle(sx, headY, 3.8f, p);

        // Arcing 3D water spray droplets
        for (int d = 0; d < 6; d++) {
            float dt = (elapsedSec * 2.2f + d / 6f) % 1.0f;
            float a = ang + d * (float) (Math.PI / 3.0);
            float r = dt * sz * 0.95f;
            float wx = sx + (float) Math.cos(a) * r;
            float wy = headY + (float) Math.sin(a) * r * 0.42f - (4f * dt * (1f - dt) * 14f);
            p.setColor(withAlpha(type.accentColor, (int) ((1f - dt) * 210f)));
            c.drawCircle(wx, wy, 2.2f, p);
        }

        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
    }
}
