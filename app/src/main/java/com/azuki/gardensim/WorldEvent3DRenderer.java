package com.azuki.gardensim;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.List;

/**
 * Renders ALL 35 WorldEventType events (regular 0..29 AND admin-exclusive limited 30..34)
 * plus ambient weather effects as 3D world-anchored phenomena directly over the farm plots.
 * Zero full-screen overlays: panning or zooming keeps every cloud, bolt, beam, tornado,
 * rainbow, meteor, aurora ribbon, and vortex locked to its plot coordinates.
 */
public final class WorldEvent3DRenderer {

    private static final RectF OVAL = new RectF();
    private static final DashPathEffect RING_DASH = new DashPathEffect(new float[]{6f, 7f}, 0f);

    private WorldEvent3DRenderer() {}

    public static void drawPlotEvents3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                        GardenPersistence.GameData data,
                                        List<GardenModels.WorldPhenomenon> phenomena,
                                        float elapsedSec) {
        boolean prevAA = p.isAntiAlias();
        p.setAntiAlias(true);
        long nowMs = System.currentTimeMillis();

        // Fallback ambient weather anchored ONLY over the 10x5 plot bed when no events are active
        if ((phenomena == null || phenomena.isEmpty())
                && (data.activeEvents == null || data.activeEvents.isEmpty())) {
            GardenModels.WeatherType weather = GardenModels.WeatherType.values()[data.weatherIndex];
            if (weather != GardenModels.WeatherType.SUNNY) {
                drawPlotWeatherAmbient(c, p, wr, weather, elapsedSec);
            }
            p.setStyle(Paint.Style.FILL);
            p.setAntiAlias(prevAA);
            return;
        }

        if (phenomena != null) {
            for (GardenModels.WorldPhenomenon ph : phenomena) {
                if (nowMs >= ph.expiresAtMs) continue;
                float sx = wr.gridToScreenX(ph.gridX, ph.gridY);
                float sy = wr.gridToScreenY(ph.gridY);
                float radiusPlots = ph.type.isLimited
                        ? Math.max(0.8f, ph.type.radiusPlots)
                        : 1.95f;
                float rx = radiusPlots * wr.plotW;
                float ry = radiusPlots * wr.plotH * 0.78f;

                drawPhenomenon3D(c, p, wr, ph, sx, sy, rx, ry, elapsedSec);
            }
        }

        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        p.setAntiAlias(prevAA);
    }

    private static void drawPlotWeatherAmbient(Canvas c, Paint p, GardenWorldRenderer wr,
                                               GardenModels.WeatherType weather, float elapsedSec) {
        float cx = wr.gridToScreenX(5.0f, 2.5f);
        float cy = wr.gridToScreenY(2.5f);
        float bw = wr.plotW * 5.2f;
        float bh = wr.plotH * 2.6f;

        if (weather == GardenModels.WeatherType.RAINY) {
            // Soft plot-anchored rain cloud deck + diagonal rain over plot bed only
            drawCloudCluster3D(c, p, cx, cy - wr.plotH * 2.9f, wr.plotW * 3.8f, 24f, 0x993e566e, 0x88b8d6ed, elapsedSec);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f);
            p.setColor(0x99a9e1ff);
            for (int r = 0; r < 28; r++) {
                float u = (r * 0.37f + elapsedSec * 0.09f) % 1.0f;
                float dropT = (elapsedSec * 1.45f + r * 0.23f) % 1.0f;
                float gx = 0.2f + u * 9.6f;
                float gy = 0.2f + ((r * 0.61f) % 4.6f);
                float tx = wr.gridToScreenX(gx, gy);
                float ty = wr.gridToScreenY(gy);
                float startY = ty - wr.plotH * 2.6f;
                float dy = startY + dropT * (ty - startY);
                float dx = tx - (1f - dropT) * 18f;
                c.drawLine(dx, dy, dx - 6f, dy + 13f, p);
            }
        } else if (weather == GardenModels.WeatherType.GOLDEN_HOUR) {
            // Warm diagonal sunbeam cone hitting only the plot bed
            OVAL.set(cx - bw * 0.85f, cy - bh * 0.85f, cx + bw * 0.85f, cy + bh * 0.85f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x1effc852);
            c.drawOval(OVAL, p);
            for (int b = 0; b < 3; b++) {
                float bx = wr.gridToScreenX(2.0f + b * 3.0f, 2.5f);
                World3DDraw.drawQuad(c, p,
                        bx - 42f, cy - wr.plotH * 3.8f,
                        bx + 12f, cy - wr.plotH * 3.8f,
                        bx + 68f, cy + bh * 0.7f,
                        bx - 22f, cy + bh * 0.7f,
                        0x18ffe07a, 0, 0f);
            }
        } else if (weather == GardenModels.WeatherType.STARRY_NIGHT) {
            // Soft twilight ellipse tethered over the plots + floating firefly stars
            OVAL.set(cx - bw, cy - bh * 0.95f, cx + bw, cy + bh * 0.95f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x2e121c44);
            c.drawOval(OVAL, p);
            for (int s = 0; s < 14; s++) {
                float gx = 0.4f + ((s * 2.3f + (float) Math.sin(elapsedSec * 0.4f + s) * 0.6f) % 9.2f);
                float gy = 0.4f + ((s * 1.7f) % 4.2f);
                float sx = wr.gridToScreenX(gx, gy);
                float sy = wr.gridToScreenY(gy) - 18f - (s % 4) * 24f;
                int a = (int) (130 + 115 * Math.sin(elapsedSec * 3.5f + s));
                p.setColor(World3DDraw.withAlpha(0xffe97d, a));
                c.drawCircle(sx, sy, 2.4f, p);
            }
        }
    }

    private static void drawPhenomenon3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                         GardenModels.WorldPhenomenon ph,
                                         float sx, float sy, float rx, float ry,
                                         float elapsedSec) {
        GardenModels.WorldEventType et = ph.type;
        float phase = elapsedSec * 3.4f + ph.seed * 0.71f;
        int col = et.mutation.primaryColor;
        int sec = et.mutation.secondaryColor;

        // Ground radius rings intentionally hidden (invisible radius) per user request.

        // 5 Admin-Exclusive Limited 3D Phenomena
        if (et == GardenModels.WorldEventType.ADMIN_TORNADO) {
            drawTornado3D(c, p, wr, sx, sy, phase, elapsedSec);
            return;
        }
        if (et == GardenModels.WorldEventType.ADMIN_SUPER_THUNDER) {
            drawSuperThunder3D(c, p, wr, sx, sy, rx, ry, ph.seed, elapsedSec, 0x42d9ff, 0xffffe8);
            return;
        }
        if (et == GardenModels.WorldEventType.ADMIN_SOLAR_ERUPTION) {
            drawSolarPillar3D(c, p, wr, sx, sy, rx, ry, phase, elapsedSec, 0xff7722, 0xffeb7a);
            return;
        }
        if (et == GardenModels.WorldEventType.ADMIN_METEOR_IMPACT) {
            drawMeteorCrater3D(c, p, wr, sx, sy, rx, ry, ph.seed, elapsedSec);
            return;
        }
        if (et == GardenModels.WorldEventType.ADMIN_VOID_VORTEX) {
            drawVoidVortex3D(c, p, wr, sx, sy, elapsedSec, 0xc85cff, 0x78e8ff);
            return;
        }

        // Regular & OP World Events (0..29) — ALL rendered in 3D on the map plots!
        switch (et) {
            case RAINSTORM:
            case THUNDERSTORM:
            case QUANTUM_STORM:
            case OMEGA_TEMPEST:
            case RAINBOW_PRISM: {
                int cloudBody = (et == GardenModels.WorldEventType.THUNDERSTORM) ? 0xcc2b394d
                        : (et == GardenModels.WorldEventType.OMEGA_TEMPEST) ? 0xcc38234f
                        : (et == GardenModels.WorldEventType.QUANTUM_STORM) ? 0xcc1c3c54 : 0xb8526e8a;
                float cloudY = sy - wr.plotH * 2.55f;
                if (et == GardenModels.WorldEventType.RAINBOW_PRISM) {
                    drawRainbowArc3D(c, p, sx, sy, rx * 0.95f, wr.plotH * 2.35f);
                }
                drawCloudCluster3D(c, p, sx, cloudY, rx * 0.86f, 22f, cloudBody, World3DDraw.withAlpha(col, 160), elapsedSec);
                // 3D rain column strictly beneath cloud onto plots
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(et == GardenModels.WorldEventType.RAINSTORM ? 1.7f : 2.1f);
                int dropCol = (et == GardenModels.WorldEventType.OMEGA_TEMPEST) ? 0xccff78e0
                        : (et == GardenModels.WorldEventType.QUANTUM_STORM) ? 0xcc5ef6ff : 0xaad0eeff;
                p.setColor(dropCol);
                for (int r = 0; r < 22; r++) {
                    float a = (r * 0.43f + elapsedSec * 0.25f) % 1.0f;
                    float dx = sx + (a - 0.5f) * rx * 1.45f;
                    float t = (elapsedSec * 1.85f + r * 0.29f) % 1.0f;
                    float dy = cloudY + 12f + t * (sy - cloudY - 10f);
                    c.drawLine(dx, dy, dx - 6f, dy + 14f, p);
                }
                if (et == GardenModels.WorldEventType.THUNDERSTORM
                        || et == GardenModels.WorldEventType.QUANTUM_STORM
                        || et == GardenModels.WorldEventType.OMEGA_TEMPEST) {
                    if (((int) (elapsedSec * 3.5f + ph.seed)) % 7 == 0) {
                        drawSuperThunder3D(c, p, wr, sx, sy, rx * 0.72f, ry * 0.72f, ph.seed, elapsedSec, col, sec);
                    }
                }
                break;
            }
            case FROST_CHILL:
            case BLIZZARD_GUST: {
                float cloudY = sy - wr.plotH * 2.35f;
                drawCloudCluster3D(c, p, sx, cloudY, rx * 0.85f, 20f, 0xc8a6c8e0, 0xd8f0fcff, elapsedSec);
                p.setStyle(Paint.Style.FILL);
                int flakes = (et == GardenModels.WorldEventType.BLIZZARD_GUST) ? 26 : 16;
                for (int f = 0; f < flakes; f++) {
                    float t = (elapsedSec * (et == GardenModels.WorldEventType.BLIZZARD_GUST ? 0.95f : 0.55f) + f * 0.17f) % 1.0f;
                    float fx = sx + ((f * 0.37f) % 1.0f - 0.5f) * rx * 1.5f + (float) Math.sin(elapsedSec * 2.4f + f) * 10f;
                    float fy = cloudY + 10f + t * (sy - cloudY);
                    p.setColor(f % 2 == 0 ? 0xe6f0fcff : 0xcc9ee8ff);
                    c.drawCircle(fx, fy, 2.4f + (f % 2), p);
                }
                break;
            }
            case GOLDEN_HOUR:
            case SOLAR_FLARE:
            case HYPERION_DAWN:
            case CHRONO_SURGE:
            case DIVINE_BLESSING: {
                drawSolarPillar3D(c, p, wr, sx, sy, rx, ry, phase, elapsedSec, col, sec);
                if (et == GardenModels.WorldEventType.CHRONO_SURGE || et == GardenModels.WorldEventType.DIVINE_BLESSING) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.0f);
                    p.setColor(World3DDraw.withAlpha(sec, 185));
                    float ringY = sy - wr.plotH * 1.1f + (float) Math.sin(elapsedSec * 2.6f) * 8f;
                    OVAL.set(sx - rx * 0.65f, ringY - ry * 0.32f, sx + rx * 0.65f, ringY + ry * 0.32f);
                    c.drawOval(OVAL, p);
                }
                break;
            }
            case METEOR_SHOWER:
            case SUPERNOVA_BURST:
            case CELESTIAL_ECLIPSE:
            case BLOOD_MOON:
            case STARRY_NIGHT: {
                // Floating 3D celestial orb anchored above the plot zone
                float orbY = sy - wr.plotH * 2.25f + (float) Math.sin(elapsedSec * 1.8f + ph.seed) * 6f;
                p.setStyle(Paint.Style.FILL);
                p.setColor(World3DDraw.withAlpha(col, 60));
                c.drawCircle(sx, orbY, 34f, p);
                p.setColor(World3DDraw.withAlpha(col, 225));
                c.drawCircle(sx, orbY, 20f, p);
                if (et == GardenModels.WorldEventType.CELESTIAL_ECLIPSE) {
                    p.setColor(0xff140b24);
                    c.drawCircle(sx + 2f, orbY - 1f, 16f, p);
                } else {
                    p.setColor(World3DDraw.withAlpha(sec, 195));
                    c.drawCircle(sx - 6f, orbY - 6f, 6.5f, p);
                }
                // Orbiting shooting meteors/stars falling onto the plot area
                for (int m = 0; m < 6; m++) {
                    float t = (elapsedSec * 0.9f + m * 0.31f + ph.seed * 0.1f) % 1.0f;
                    float mx = sx + (m - 2.5f) * rx * 0.28f - (1f - t) * 28f;
                    float my = orbY + t * (sy - orbY);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(2.4f);
                    p.setColor(World3DDraw.withAlpha(sec, (int) ((1f - t * 0.5f) * 210)));
                    c.drawLine(mx - 10f, my - 14f, mx, my, p);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(World3DDraw.withAlpha(col, 230));
                    c.drawCircle(mx, my, 3.0f, p);
                }
                break;
            }
            case AURORA_SKIES:
            case INFINITY_AURORA:
            case GENESIS_OVERDRIVE: {
                // 3D shimmering aurora ribbon arches tethered above the plot bed
                int[] cols = (et == GardenModels.WorldEventType.GENESIS_OVERDRIVE)
                        ? new int[]{0x88ff69c4, 0x88ffd259, 0x8866ff9e, 0x8866e8ff}
                        : new int[]{0x8854ffad, 0x8866e0ff, 0x88b085ff};
                float baseY = sy - wr.plotH * 1.9f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(8f);
                for (int b = 0; b < cols.length; b++) {
                    p.setColor(cols[b]);
                    float wave = (float) Math.sin(elapsedSec * 1.6f + b * 1.3f) * 10f;
                    OVAL.set(sx - rx * 0.85f, baseY - 24f + b * 11f + wave, sx + rx * 0.85f, baseY + 26f + b * 11f + wave);
                    c.drawArc(OVAL, 195f, 150f, false, p);
                }
                drawOrbitingMotes3D(c, p, sx, sy, rx, ry, col, sec, elapsedSec, 14);
                break;
            }
            case VOID_RIFT:
            case SINGULARITY_WELL:
            case ASTRAL_CONVERGENCE: {
                drawVoidVortex3D(c, p, wr, sx, sy, elapsedSec, col, sec);
                break;
            }
            default: {
                // Honey, Sakura, Mist, Spore, Gale, Mirage, Ash Fall: swirling 3D mote dome over plots
                drawOrbitingMotes3D(c, p, sx, sy, rx, ry, col, sec, elapsedSec, 18);
                if (et == GardenModels.WorldEventType.MORNING_MIST) {
                    p.setStyle(Paint.Style.FILL);
                    OVAL.set(sx - rx * 0.9f, sy - ry * 0.55f, sx + rx * 0.9f, sy + ry * 0.55f);
                    p.setColor(0x2cd2fff2);
                    c.drawOval(OVAL, p);
                }
                break;
            }
        }
    }

    private static void drawCloudCluster3D(Canvas c, Paint p, float cx, float cy,
                                           float width, float height, int bodyCol, int rimCol, float elapsedSec) {
        float drift = (float) Math.sin(elapsedSec * 0.9f) * 6f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(World3DDraw.shade(bodyCol, 0.78f));
        c.drawOval(cx + drift - width * 0.52f, cy - height * 0.3f, cx + drift + width * 0.52f, cy + height * 0.85f, p);
        p.setColor(bodyCol);
        c.drawOval(cx + drift - width * 0.42f, cy - height * 0.75f, cx + drift + width * 0.08f, cy + height * 0.45f, p);
        c.drawOval(cx + drift - width * 0.08f, cy - height * 0.9f, cx + drift + width * 0.45f, cy + height * 0.4f, p);
        p.setColor(World3DDraw.withAlpha(rimCol, 90));
        c.drawOval(cx + drift - width * 0.28f, cy - height * 0.82f, cx + drift + width * 0.22f, cy - height * 0.1f, p);
    }

    private static void drawRainbowArc3D(Canvas c, Paint p, float cx, float groundY, float rx, float ry) {
        int[] cols = {0x55ff5c8a, 0x55ffb84d, 0x55ffff66, 0x556bff8e, 0x5566e0ff, 0x55b885ff};
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5.5f);
        for (int i = 0; i < cols.length; i++) {
            float inset = i * 5.2f;
            p.setColor(cols[i]);
            OVAL.set(cx - rx + inset, groundY - ry + inset, cx + rx - inset, groundY + ry * 0.45f);
            c.drawArc(OVAL, 180f, 180f, false, p);
        }
    }

    private static void drawOrbitingMotes3D(Canvas c, Paint p, float sx, float sy,
                                            float rx, float ry, int col, int sec,
                                            float elapsedSec, int count) {
        p.setStyle(Paint.Style.FILL);
        for (int m = 0; m < count; m++) {
            float t = (elapsedSec * 0.7f + m * 0.19f) % 1.0f;
            float ang = elapsedSec * (1.2f + (m % 3) * 0.35f) + m * (float) (Math.PI * 2.0 / count);
            float dist = 0.25f + 0.65f * ((m % 4) / 3f);
            float mx = sx + (float) Math.cos(ang) * rx * dist;
            float my = sy + (float) Math.sin(ang) * ry * dist - t * 65f;
            int a = (int) (Math.sin(t * Math.PI) * 215f);
            p.setColor(World3DDraw.withAlpha(m % 2 == 0 ? col : sec, a));
            c.drawCircle(mx, my, 2.5f + (m % 2), p);
        }
    }

    private static void drawTornado3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                      float sx, float sy, float phase, float elapsedSec) {
        p.setStyle(Paint.Style.FILL);
        OVAL.set(sx - wr.plotW * 0.72f, sy - wr.plotH * 0.25f, sx + wr.plotW * 0.72f, sy + wr.plotH * 0.30f);
        p.setColor(0x661b2630);
        c.drawOval(OVAL, p);

        for (int d = 0; d < 3; d++) {
            float dw = wr.plotW * (0.45f + d * 0.24f) + (float) Math.sin(phase * 1.9f + d) * 6f;
            float dh = wr.plotH * (0.14f + d * 0.06f);
            OVAL.set(sx - dw, sy - dh * 0.5f, sx + dw, sy + dh * 0.7f);
            p.setColor(d == 0 ? 0x888ea2b0 : 0x44b8ccd8);
            c.drawOval(OVAL, p);
        }

        int layers = 13;
        float topH = wr.plotH * 3.15f;
        for (int l = 0; l < layers; l++) {
            float t = l / (float) (layers - 1);
            float ly = sy - t * topH;
            float sway = (float) Math.sin(phase * 1.35f - t * 3.2f) * (10f + t * 18f);
            float lx = sx + sway;
            float lw = (wr.plotW * 0.17f) + (float) Math.pow(t, 1.45) * (wr.plotW * 1.05f);
            float lh = Math.max(8f, lw * 0.36f);
            int alpha = (int) (145 - t * 30);
            int ringCol = (l % 2 == 0) ? 0x728fa4 : 0x5c7385;
            OVAL.set(lx - lw, ly - lh, lx + lw, ly + lh);
            p.setColor(World3DDraw.withAlpha(ringCol, alpha));
            c.drawOval(OVAL, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f);
            p.setColor(World3DDraw.withAlpha(0xd6eefc, alpha / 2));
            c.drawOval(OVAL, p);
            p.setStyle(Paint.Style.FILL);
        }

        float topSway = (float) Math.sin(phase * 1.35f - 3.2f) * 28f;
        drawCloudCluster3D(c, p, sx + topSway, sy - topH, wr.plotW * 3.2f, 28f, 0xc824323f, 0x888ab8d4, elapsedSec);

        for (int m = 0; m < 16; m++) {
            float mt = m / 16f;
            float my = sy - mt * topH * 0.85f;
            float ang = elapsedSec * (5.2f - mt * 2.1f) + m * 1.1f;
            float orbR = wr.plotW * (0.28f + mt * 0.72f);
            float mx = sx + (float) Math.sin(phase * 1.35f - mt * 3.0f) * (10f + mt * 16f)
                    + (float) Math.cos(ang) * orbR;
            my += (float) Math.sin(ang) * orbR * 0.25f;
            p.setColor(m % 3 == 0 ? 0xd888d46e : (m % 3 == 1 ? 0xd8d8f6ff : 0xcc9e7b52));
            c.drawCircle(mx, my, 2.3f + (1f - mt) * 1.6f, p);
        }
    }

    private static void drawSuperThunder3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                           float sx, float sy, float rx, float ry,
                                           int seed, float elapsedSec, int outerRgb, int coreRgb) {
        float pulse = Math.abs((float) Math.sin(elapsedSec * 7.5f + seed));
        float skyY = sy - wr.plotH * 3.4f;
        drawCloudCluster3D(c, p, sx, skyY + 8f, wr.plotW * 2.3f, 20f, 0xcc202c3b, outerRgb, elapsedSec);
        float curX = sx + (float) Math.sin(seed * 2.1f) * wr.plotW * 0.28f;
        float curY = skyY + 12f;
        p.setStyle(Paint.Style.STROKE);
        int segs = 7;
        for (int s = 1; s <= segs; s++) {
            float t = s / (float) segs;
            float nx = sx + (s == segs ? 0f : (float) Math.sin(elapsedSec * 18f + s * 2.3f + seed) * 14f * (1f - t));
            float ny = skyY + 12f + t * (sy - skyY - 12f);
            p.setStrokeWidth(7.5f);
            p.setColor(World3DDraw.withAlpha(outerRgb, (int) (80 + 110 * pulse)));
            c.drawLine(curX, curY, nx, ny, p);
            p.setStrokeWidth(3.0f);
            p.setColor(World3DDraw.withAlpha(coreRgb, (int) (170 + 85 * pulse)));
            c.drawLine(curX, curY, nx, ny, p);
            if (s == 3 || s == 5) {
                float fx = nx + (s == 3 ? -26f : 28f);
                float fy = ny + 26f;
                p.setStrokeWidth(2.4f);
                p.setColor(World3DDraw.withAlpha(outerRgb, 190));
                c.drawLine(nx, ny, fx, fy, p);
            }
            curX = nx;
            curY = ny;
        }
        float shock = (elapsedSec * 1.4f + seed * 0.2f) % 1.0f;
        OVAL.set(sx - rx * shock, sy - ry * shock, sx + rx * shock, sy + ry * shock);
        p.setStrokeWidth(2.8f);
        p.setColor(World3DDraw.withAlpha(outerRgb, (int) ((1f - shock) * 210f)));
        c.drawOval(OVAL, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xdcffffff);
        c.drawCircle(sx, sy, 6f + 4f * pulse, p);
    }

    private static void drawSolarPillar3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                          float sx, float sy, float rx, float ry,
                                          float phase, float elapsedSec, int outerRgb, int coreRgb) {
        p.setStyle(Paint.Style.FILL);
        float wPulse = 1f + 0.14f * (float) Math.sin(phase * 2.2f);
        float colW = wr.plotW * 0.52f * wPulse;
        OVAL.set(sx - colW, sy - wr.plotH * 3.1f, sx + colW, sy + wr.plotH * 0.18f);
        p.setColor(World3DDraw.withAlpha(outerRgb, 0x36));
        c.drawOval(OVAL, p);
        OVAL.set(sx - colW * 0.45f, sy - wr.plotH * 2.9f, sx + colW * 0.45f, sy + wr.plotH * 0.10f);
        p.setColor(World3DDraw.withAlpha(coreRgb, 0x6e));
        c.drawOval(OVAL, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.3f);
        for (int r = 0; r < 2; r++) {
            float rt = (elapsedSec * 0.9f + r * 0.5f) % 1.0f;
            OVAL.set(sx - rx * rt, sy - ry * rt, sx + rx * rt, sy + ry * rt);
            p.setColor(World3DDraw.withAlpha(outerRgb, (int) ((1f - rt) * 190f)));
            c.drawOval(OVAL, p);
        }
    }

    private static void drawMeteorCrater3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                           float sx, float sy, float rx, float ry,
                                           int seed, float elapsedSec) {
        float cycle = (elapsedSec * 0.72f + seed * 0.31f) % 1.0f;
        p.setStyle(Paint.Style.FILL);
        OVAL.set(sx - wr.plotW * 0.55f, sy - wr.plotH * 0.26f, sx + wr.plotW * 0.55f, sy + wr.plotH * 0.26f);
        p.setColor(0x993a1912);
        c.drawOval(OVAL, p);
        OVAL.inset(wr.plotW * 0.14f, wr.plotH * 0.08f);
        p.setColor(0xccff6e24);
        c.drawOval(OVAL, p);

        if (cycle < 0.48f) {
            float ft = cycle / 0.48f;
            float mx = sx - (1f - ft) * wr.plotW * 2.4f;
            float my = sy - (1f - ft) * wr.plotH * 3.6f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(8f);
            p.setColor(0xaaff7028);
            c.drawLine(mx - 42f, my - 64f, mx, my, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffff5226);
            c.drawCircle(mx, my, 12f, p);
            p.setColor(0xffffea88);
            c.drawCircle(mx, my, 6.5f, p);
        } else {
            float st = (cycle - 0.48f) / 0.52f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3.2f);
            OVAL.set(sx - rx * st, sy - ry * st, sx + rx * st, sy + ry * st);
            p.setColor(World3DDraw.withAlpha(0xff8838, (int) ((1f - st) * 230f)));
            c.drawOval(OVAL, p);
        }
    }

    private static void drawVoidVortex3D(Canvas c, Paint p, GardenWorldRenderer wr,
                                         float sx, float sy, float elapsedSec,
                                         int outerRgb, int sparkRgb) {
        p.setStyle(Paint.Style.FILL);
        float liftY = sy - wr.plotH * 0.42f;
        OVAL.set(sx - wr.plotW * 0.72f, liftY - wr.plotH * 0.48f, sx + wr.plotW * 0.72f, liftY + wr.plotH * 0.48f);
        p.setColor(0xcc180828);
        c.drawOval(OVAL, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3.0f);
        p.setColor(World3DDraw.withAlpha(outerRgb, 220));
        c.drawOval(OVAL, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xee07020c);
        c.drawCircle(sx, liftY, Math.min(wr.plotW, wr.plotH) * 0.28f, p);
        for (int k = 0; k < 14; k++) {
            float ang = elapsedSec * 3.6f + k * (float) (Math.PI * 2.0 / 14.0);
            float dist = (0.35f + 0.55f * ((k % 3) / 2f)) * wr.plotW;
            float kx = sx + (float) Math.cos(ang) * dist;
            float ky = liftY + (float) Math.sin(ang) * dist * 0.58f;
            p.setColor(World3DDraw.withAlpha(k % 2 == 0 ? outerRgb : sparkRgb, 225));
            c.drawCircle(kx, ky, 2.7f, p);
        }
    }
}
