package com.azuki.gardensim;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public final class PixelFontHelper {
    private static Typeface titleFont;
    private static Typeface bodyFont;

    private PixelFontHelper() {}

    public static void init(Context context) {
        if (titleFont == null) {
            titleFont = loadFont(context, R.font.silkscreen, "silkscreen.ttf", Typeface.DEFAULT_BOLD);
        }
        if (bodyFont == null) {
            bodyFont = loadFont(context, R.font.pixelify_sans, "pixelify_sans.ttf", Typeface.MONOSPACE);
        }
    }

    private static Typeface loadFont(Context context, int resId, String cacheName, Typeface fallback) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Typeface tf = context.getResources().getFont(resId);
                if (tf != null) return tf;
            }
            File outFile = new File(context.getCacheDir(), cacheName);
            if (!outFile.exists()) {
                try (InputStream in = context.getResources().openRawResource(resId);
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                }
            }
            return Typeface.createFromFile(outFile);
        } catch (Exception ignored) {
            return fallback;
        }
    }

    public static Typeface getTitleFont() {
        return titleFont != null ? titleFont : Typeface.DEFAULT_BOLD;
    }

    public static Typeface getBodyFont() {
        return bodyFont != null ? bodyFont : Typeface.MONOSPACE;
    }
}
