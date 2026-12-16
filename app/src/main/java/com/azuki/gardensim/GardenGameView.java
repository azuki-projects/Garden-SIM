package com.azuki.gardensim;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

public class GardenGameView extends View {
    private static final int COLS = 26;
    private static final int ROWS = 22;
    private static final float TILE_W = 64f;
    private static final float TILE_H = 32f;
    private static final long INTRO_DURATION = 3800L;

    private final Paint paint = new Paint();
    private final Path diamond = new Path();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long createdAt = System.currentTimeMillis();
    private float cameraX;
    private float cameraY;
    private float downX;
    private float downY;
    private float startCameraX;
    private float startCameraY;
    private boolean dragging;
    private boolean introFinished;
    private boolean paused;

    private final Runnable frame = new Runnable() {
        @Override public void run() {
            if (!paused) {
                invalidate();
                handler.postDelayed(this, 33L);
            }
        }
    };

    public GardenGameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        paint.setAntiAlias(false);
        paint.setFilterBitmap(false);
        paint.setDither(false);
        handler.post(frame);
    }

    public void pauseGame() {
        paused = true;
        handler.removeCallbacks(frame);
    }

    public void resumeGame() {
        paused = false;
        handler.removeCallbacks(frame);
        handler.post(frame);
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF18251C);
        if (getWidth() == 0 || getHeight() == 0) return;

        long elapsed = System.currentTimeMillis() - createdAt;
        if (!introFinished && elapsed < INTRO_DURATION) {
            drawLoadingScreen(canvas, elapsed);
            return;
        }
        introFinished = true;
        drawGarden(canvas);
    }

    private void drawLoadingScreen(Canvas canvas, long elapsed) {
        float w = getWidth();
        float h = getHeight();
        float scale = Math.min(w / 960f, h / 540f);
        canvas.save();
        canvas.translate((w - 960f * scale) * 0.5f, (h - 540f * scale) * 0.5f);
        canvas.scale(scale, scale);

        // Pixel-art sky and distant hills.
        fill(canvas, 0, 0, 960, 540, 0xFF79B9E8);
        fill(canvas, 0, 0, 960, 145, 0xFF8CCBF0);
        drawCloud(canvas, 95, 65);
        drawCloud(canvas, 760, 88);
        drawHill(canvas, 0, 190, 390, 300, 0xFF4E9857);
        drawHill(canvas, 530, 175, 960, 310, 0xFF43864D);
        fill(canvas, 0, 285, 960, 255, 0xFF68A94C);
        fill(canvas, 0, 390, 960, 150, 0xFF4D913F);

        // Cottage and windmill silhouettes.
        drawCottage(canvas, 62, 195);
        drawWindmill(canvas, 835, 130);

        // Garden beds, paths and fence.
        fill(canvas, 0, 365, 960, 16, 0xFFB98A52);
        for (int x = 25; x < 960; x += 78) {
            fill(canvas, x, 348, x + 9, 410, 0xFF8B5A36);
            fill(canvas, x - 5, 345, x + 14, 356, 0xFFC58A4D);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 8; col++) {
                int x = 410 + col * 53;
                int y = 315 + row * 42;
                fill(canvas, x, y, x + 35, y + 13, 0xFF80502F);
                fill(canvas, x + 5, y - 8, x + 11, y + 1, 0xFF4A963F);
                fill(canvas, x + 13, y - 12, x + 20, y + 1, 0xFF69B64D);
                fill(canvas, x + 21, y - 7, x + 29, y + 1, 0xFF4A963F);
            }
        }

        // Central wooden title plaque.
        fill(canvas, 190, 55, 770, 224, 0xFF57351F);
        fill(canvas, 202, 43, 758, 214, 0xFF9B5C2F);
        fill(canvas, 214, 55, 746, 202, 0xFFB9783E);
        fill(canvas, 225, 66, 735, 191, 0xFF704126);
        fill(canvas, 232, 72, 728, 185, 0xFF9D6032);

        float pulse = 0.78f + 0.22f * (float)Math.sin(elapsed / 360.0);
        int titleAlpha = (int)(255 * Math.min(1f, elapsed / 600f) * pulse);
        paint.setColor(0xFF69D342);
        paint.setAlpha(titleAlpha);
        paint.setTextSize(78);
        paint.setFakeBoldText(true);
        paint.setShadowLayer(0, 0, 0, 0);
        canvas.drawText("GARDEN", 287, 135, paint);
        paint.setColor(0xFFFFC928);
        paint.setAlpha(titleAlpha);
        paint.setTextSize(70);
        canvas.drawText("SIMULATOR", 247, 198, paint);
        paint.setColor(0xFFFFE9B7);
        paint.setAlpha(titleAlpha);
        paint.setTextSize(17);
        paint.setFakeBoldText(false);
        canvas.drawText("GROW YOUR WORLD, ONE SEED AT A TIME", 302, 218, paint);

        // Seed-to-harvest growth strip.
        fill(canvas, 195, 398, 765, 465, 0xFF583822);
        fill(canvas, 205, 405, 755, 457, 0xFF79502F);
        drawGrowthPlant(canvas, 265, 425, 0);
        drawArrow(canvas, 350, 431);
        drawGrowthPlant(canvas, 425, 425, 1);
        drawArrow(canvas, 510, 431);
        drawGrowthPlant(canvas, 585, 425, 2);
        drawArrow(canvas, 670, 431);
        drawGrowthPlant(canvas, 725, 425, 3);

        // Loading bar with animated fill.
        paint.setColor(0xFF17251B);
        canvas.drawRoundRect(new RectF(270, 477, 690, 510), 7, 7, paint);
        paint.setColor(0xFFF4E8C8);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        canvas.drawRoundRect(new RectF(270, 477, 690, 510), 7, 7, paint);
        paint.setStyle(Paint.Style.FILL);
        float progress = Math.min(0.96f, elapsed / (float)INTRO_DURATION);
        fill(canvas, 279, 486, 279 + 402 * progress, 501, 0xFF56C943);
        paint.setColor(0xFFFFFFFF);
        paint.setTextSize(19);
        paint.setFakeBoldText(true);
        canvas.drawText("LOADING...", 423, 468, paint);

        paint.setColor(0xFF18331D);
        paint.setTextSize(14);
        paint.setFakeBoldText(false);
        canvas.drawText("CREATED BY AZUKI DAN   |   CONTRIBUTORS & IDEA SUPPORTERS", 260, 530, paint);
        canvas.restore();
    }

    private void drawGarden(Canvas canvas) {
        if (cameraX == 0f && cameraY == 0f) {
            float worldCenterX = ((COLS - ROWS) * TILE_W) * 0.25f;
            float worldCenterY = ((COLS + ROWS) * TILE_H) * 0.25f;
            cameraX = getWidth() * 0.5f - worldCenterX;
            cameraY = getHeight() * 0.5f - worldCenterY;
        }
        canvas.save();
        canvas.translate(cameraX, cameraY);
        drawWorld(canvas);
        canvas.restore();
        drawHud(canvas);
    }

    private void drawWorld(Canvas canvas) {
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                float x = (col - row) * TILE_W * 0.5f;
                float y = (col + row) * TILE_H * 0.5f;
                boolean garden = col >= 7 && col <= 18 && row >= 5 && row <= 16;
                boolean unlocked = col >= 9 && col <= 16 && row >= 7 && row <= 14;
                boolean plot = unlocked && col % 2 == 0 && row % 2 == 0;
                int base = ((row + col) & 1) == 0 ? 0xFF4F8748 : 0xFF477D40;
                if (garden) base = ((row + col) & 1) == 0 ? 0xFF8A6744 : 0xFF79583B;
                if (unlocked) base = ((row + col) & 1) == 0 ? 0xFF9A754B : 0xFF896640;
                if (plot) base = 0xFF65472F;
                drawDiamond(canvas, x, y, base, 0xFF29432D);
                drawTileTexture(canvas, x, y, row, col, garden, plot);
                if (plot && ((row + col) % 4 == 0)) drawPlant(canvas, x, y - 8, (row + col) % 3);
            }
        }
    }

    private void drawTileTexture(Canvas canvas, float x, float y, int row, int col,
                                 boolean garden, boolean plot) {
        int seed = Math.abs(row * 31 + col * 17);
        if (plot) {
            paint.setColor(0xFF9A7048);
            canvas.drawRect(x - 13, y - 3, x - 7, y - 1, paint);
            canvas.drawRect(x + 5, y + 4, x + 11, y + 6, paint);
            paint.setColor(0xFF493323);
            canvas.drawRect(x - 17, y + 1, x + 17, y + 3, paint);
        } else if (!garden) {
            paint.setColor(0xFF83AD5A);
            if (seed % 5 == 0) canvas.drawRect(x - 13, y - 2, x - 9, y + 1, paint);
            if (seed % 7 == 0) canvas.drawRect(x + 8, y + 4, x + 11, y + 6, paint);
            if (seed % 11 == 0) {
                paint.setColor(0xFFB7C96B);
                canvas.drawRect(x + 1, y - 7, x + 4, y - 4, paint);
            }
        } else {
            paint.setColor(0xFF354D32);
            if ((row + col) % 3 == 0) canvas.drawRect(x - 4, y - 2, x + 4, y + 2, paint);
        }
    }

    private void drawDiamond(Canvas canvas, float x, float y, int color, int edge) {
        diamond.reset();
        diamond.moveTo(x, y - TILE_H * 0.5f);
        diamond.lineTo(x + TILE_W * 0.5f, y);
        diamond.lineTo(x, y + TILE_H * 0.5f);
        diamond.lineTo(x - TILE_W * 0.5f, y);
        diamond.close();
        paint.setColor(color);
        canvas.drawPath(diamond, paint);
        paint.setColor(edge);
        paint.setStyle(Paint.Style.STROKE);
        canvas.drawPath(diamond, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawPlant(Canvas canvas, float x, float y, int stage) {
        int height = 13 + stage * 3;
        fill(canvas, x - 2, y - 2, x + 2, y + height, 0xFF39723A);
        fill(canvas, x - 3, y - 8, x + 2, y + 2, 0xFF4C9146);
        fill(canvas, x - 10, y - 9, x - 2, y - 5, 0xFF72B957);
        fill(canvas, x - 7, y - 13, x - 2, y - 8, 0xFF72B957);
        fill(canvas, x + 2, y - 13, x + 9, y - 8, 0xFF5DA94B);
        fill(canvas, x + 4, y - 8, x + 8, y - 4, 0xFF5DA94B);
        fill(canvas, x - 6, y - 12, x - 3, y - 10, 0xFFA0D56C);
    }

    private void drawHud(Canvas canvas) {
        fill(canvas, 12, 12, 246, 66, 0xDD17251B);
        paint.setColor(0xFFE4EFCF);
        paint.setTextSize(17);
        paint.setFakeBoldText(true);
        canvas.drawText("GARDEN SIMULATOR", 24, 34, paint);
        paint.setTextSize(10);
        paint.setFakeBoldText(false);
        paint.setColor(0xFFA9C19B);
        canvas.drawText("ISOMETRIC ENGINE  •  DRAG TO MOVE", 24, 52, paint);
        fill(canvas, getWidth() - 118, 12, getWidth() - 12, 52, 0xDD17251B);
        paint.setColor(0xFFB9D99A);
        paint.setTextSize(12);
        canvas.drawText("COINS  100", getWidth() - 104, 37, paint);
        fill(canvas, 12, getHeight() - 38, 184, getHeight() - 10, 0xAA17251B);
        paint.setColor(0xFFC6D7B9);
        paint.setTextSize(10);
        canvas.drawText("PROTOTYPE  •  OFFLINE", 22, getHeight() - 20, paint);
    }

    private void drawCloud(Canvas c, int x, int y) {
        fill(c, x, y + 10, x + 95, y + 34, 0xFFF3F5E8);
        fill(c, x + 18, y, x + 67, y + 27, 0xFFFFFFFF);
        fill(c, x + 54, y + 7, x + 105, y + 34, 0xFFE6F0E9);
    }

    private void drawHill(Canvas c, int x1, int y1, int x2, int y2, int color) {
        paint.setColor(color);
        Path p = new Path();
        p.moveTo(x1, y2);
        p.lineTo(x1, y1 + 75);
        p.lineTo(x1 + (x2 - x1) / 3, y1);
        p.lineTo(x1 + (x2 - x1) * 2 / 3, y1 + 55);
        p.lineTo(x2, y1 + 15);
        p.lineTo(x2, y2);
        p.close();
        c.drawPath(p, paint);
    }

    private void drawCottage(Canvas c, int x, int y) {
        fill(c, x, y + 65, x + 150, y + 180, 0xFFDFC28A);
        fill(c, x - 12, y + 50, x + 160, y + 75, 0xFFB94E35);
        fill(c, x + 15, y + 5, x + 145, y + 65, 0xFFC65A3B);
        fill(c, x + 35, y + 85, x + 70, y + 180, 0xFF80502F);
        fill(c, x + 95, y + 95, x + 125, y + 125, 0xFF4E8BB5);
        fill(c, x + 100, y + 95, x + 104, y + 125, 0xFFE9D8A7);
        fill(c, x + 95, y + 105, x + 125, y + 109, 0xFFE9D8A7);
    }

    private void drawWindmill(Canvas c, int x, int y) {
        fill(c, x + 35, y + 65, x + 92, y + 205, 0xFFE8D5A7);
        fill(c, x + 28, y + 48, x + 99, y + 70, 0xFF8B5737);
        fill(c, x + 56, y + 5, x + 72, y + 58, 0xFF85502E);
        fill(c, x + 8, y + 28, x + 122, y + 40, 0xFF9C6039);
        fill(c, x + 60, y - 24, x + 70, y + 93, 0xFF9C6039);
        fill(c, x + 52, y + 31, x + 78, y + 54, 0xFF57351F);
    }

    private void drawGrowthPlant(Canvas c, int x, int y, int stage) {
        if (stage == 0) {
            fill(c, x - 11, y + 10, x + 11, y + 17, 0xFFB77B42);
            fill(c, x - 7, y + 1, x + 7, y + 9, 0xFF8A4E2A);
            fill(c, x - 4, y - 2, x + 4, y + 5, 0xFFE2AC68);
            return;
        }
        int height = 17 + stage * 8;
        fill(c, x - 3, y - height, x + 3, y + 15, 0xFF39723A);
        fill(c, x - 17, y - height + 5, x - 3, y - height + 14, 0xFF69B64D);
        fill(c, x + 3, y - height + 1, x + 18, y - height + 11, 0xFF4A963F);
        if (stage == 3) {
            fill(c, x - 9, y - 8, x + 10, y + 13, 0xFFE9852D);
            fill(c, x - 4, y - 17, x + 2, y - 5, 0xFF4C9C3F);
            fill(c, x - 13, y - 23, x - 3, y - 13, 0xFF65B84C);
            fill(c, x + 2, y - 25, x + 13, y - 14, 0xFF65B84C);
        }
    }

    private void drawArrow(Canvas c, int x, int y) {
        fill(c, x, y, x + 17, y + 5, 0xFFFFF1D2);
        fill(c, x + 11, y - 5, x + 19, y + 10, 0xFFFFF1D2);
    }

    private void fill(Canvas c, float left, float top, float right, float bottom, int color) {
        paint.setColor(color);
        paint.setAlpha((color >>> 24) & 0xFF);
        paint.setStyle(Paint.Style.FILL);
        paint.clearShadowLayer();
        c.drawRect(left, top, right, bottom, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!introFinished) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (event.getY() < 72) return true;
                dragging = true;
                downX = event.getX();
                downY = event.getY();
                startCameraX = cameraX;
                startCameraY = cameraY;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    cameraX = startCameraX + event.getX() - downX;
                    cameraY = startCameraY + event.getY() - downY;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
            default:
                return true;
        }
    }
}
