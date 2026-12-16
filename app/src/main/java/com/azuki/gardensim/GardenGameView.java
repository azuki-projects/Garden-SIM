package com.azuki.gardensim;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

public class GardenGameView extends View {
    private static final int COLS = 26;
    private static final int ROWS = 22;
    private static final float TILE_W = 64f;
    private static final float TILE_H = 32f;

    private final Paint paint = new Paint();
    private final Path diamond = new Path();
    private float cameraX;
    private float cameraY;
    private float downX;
    private float downY;
    private float startCameraX;
    private float startCameraY;
    private boolean dragging;
    private boolean paused;

    public GardenGameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        paint.setAntiAlias(false);
        paint.setFilterBitmap(false);
        paint.setDither(false);
    }

    public void pauseGame() { paused = true; }
    public void resumeGame() { paused = false; invalidate(); }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF18251C);
        if (getWidth() == 0 || getHeight() == 0) return;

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
                drawPixelDetails(canvas, x, y, row, col, garden, plot);

                if (plot && ((row + col) % 4 == 0)) {
                    drawPlant(canvas, x, y - 8, (row + col) % 3);
                }
            }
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

    private void drawPixelDetails(Canvas canvas, float x, float y, int row, int col,
                                  boolean garden, boolean plot) {
        if (plot) {
            paint.setColor(0xFF9A7048);
            canvas.drawRect(x - 13, y - 3, x - 7, y - 1, paint);
            canvas.drawRect(x + 5, y + 4, x + 11, y + 6, paint);
            paint.setColor(0xFF493323);
            canvas.drawRect(x - 17, y + 1, x + 17, y + 3, paint);
        } else if (!garden && (row * 7 + col * 11) % 9 == 0) {
            paint.setColor(0xFF83AD5A);
            canvas.drawRect(x - 13, y - 2, x - 9, y + 1, paint);
            canvas.drawRect(x + 8, y + 4, x + 11, y + 6, paint);
        } else if (garden && (row + col) % 3 == 0) {
            paint.setColor(0xFF354D32);
            canvas.drawRect(x - 4, y - 2, x + 4, y + 2, paint);
        }
    }

    private void drawPlant(Canvas canvas, float x, float y, int stage) {
        paint.setColor(0xFF39723A);
        canvas.drawRect(x - 2, y - 2, x + 2, y + 13 + stage * 3, paint);
        paint.setColor(0xFF4C9146);
        canvas.drawRect(x - 3, y - 8, x + 2, y + 2, paint);
        paint.setColor(0xFF72B957);
        canvas.drawRect(x - 10, y - 9, x - 2, y - 5, paint);
        canvas.drawRect(x - 7, y - 13, x - 2, y - 8, paint);
        paint.setColor(0xFF5DA94B);
        canvas.drawRect(x + 2, y - 13, x + 9, y - 8, paint);
        canvas.drawRect(x + 4, y - 8, x + 8, y - 4, paint);
        paint.setColor(0xFFA0D56C);
        canvas.drawRect(x - 6, y - 12, x - 3, y - 10, paint);
    }

    private void drawHud(Canvas canvas) {
        paint.setColor(0xDD17251B);
        canvas.drawRoundRect(new RectF(12, 12, 246, 66), 8, 8, paint);
        paint.setColor(0xFFE4EFCF);
        paint.setTextSize(17);
        paint.setFakeBoldText(true);
        canvas.drawText("GARDEN SIMULATOR", 24, 34, paint);
        paint.setTextSize(10);
        paint.setFakeBoldText(false);
        paint.setColor(0xFFA9C19B);
        canvas.drawText("ISOMETRIC ENGINE  •  DRAG TO MOVE", 24, 52, paint);

        paint.setColor(0xDD17251B);
        canvas.drawRoundRect(new RectF(getWidth() - 118, 12, getWidth() - 12, 52), 7, 7, paint);
        paint.setColor(0xFFB9D99A);
        paint.setTextSize(12);
        canvas.drawText("COINS  100", getWidth() - 104, 37, paint);

        paint.setColor(0xAA17251B);
        canvas.drawRoundRect(new RectF(12, getHeight() - 38, 184, getHeight() - 10), 6, 6, paint);
        paint.setColor(0xFFC6D7B9);
        paint.setTextSize(10);
        canvas.drawText("PROTOTYPE  •  OFFLINE", 22, getHeight() - 20, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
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
