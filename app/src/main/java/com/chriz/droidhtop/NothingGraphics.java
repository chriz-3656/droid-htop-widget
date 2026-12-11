package com.chriz.droidhtop;

import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Generates Nothing OS style dot-matrix typography, LED dot meters, and scaled app icon bitmaps.
 */
public final class NothingGraphics {

    public static final int COLOR_NOTHING_RED = 0xFFD71921;
    public static final int COLOR_WHITE = 0xFFF4F4F4;
    public static final int COLOR_DIM_DOT = 0xFF282A2F;
    public static final int COLOR_AMBER = 0xFFD29922;
    public static final int COLOR_GREEN = 0xFF3FB950;

    private static final Map<Character, int[]> FONT_5X7 = new HashMap<>();

    static {
        FONT_5X7.put('D', new int[]{0x1E, 0x11, 0x11, 0x11, 0x11, 0x11, 0x1E});
        FONT_5X7.put('R', new int[]{0x1E, 0x11, 0x11, 0x1E, 0x14, 0x12, 0x11});
        FONT_5X7.put('O', new int[]{0x0E, 0x11, 0x11, 0x11, 0x11, 0x11, 0x0E});
        FONT_5X7.put('I', new int[]{0x0E, 0x04, 0x04, 0x04, 0x04, 0x04, 0x0E});
        FONT_5X7.put('H', new int[]{0x11, 0x11, 0x11, 0x1F, 0x11, 0x11, 0x11});
        FONT_5X7.put('T', new int[]{0x1F, 0x04, 0x04, 0x04, 0x04, 0x04, 0x04});
        FONT_5X7.put('P', new int[]{0x1E, 0x11, 0x11, 0x1E, 0x10, 0x10, 0x10});
        FONT_5X7.put('·', new int[]{0x00, 0x00, 0x00, 0x04, 0x00, 0x00, 0x00});
        FONT_5X7.put('.', new int[]{0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x04});
        FONT_5X7.put(' ', new int[]{0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00});
    }

    private NothingGraphics() {
    }

    /**
     * Render a crisp dot-matrix text bitmap (e.g. "DROID·HTOP").
     */
    public static Bitmap drawDotMatrixText(String text, int color, int accentDotColor, int stepPx) {
        String up = text.toUpperCase(Locale.US);
        int colsPerChar = 5;
        int gapCols = 1;
        int totalCols = Math.max(1, up.length() * (colsPerChar + gapCols) - gapCols);
        int width = totalCols * stepPx + stepPx;
        int height = 7 * stepPx + stepPx;

        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius = stepPx * 0.38f;

        int colOffset = 0;
        for (int idx = 0; idx < up.length(); idx++) {
            char ch = up.charAt(idx);
            int[] glyph = FONT_5X7.get(ch);
            if (glyph != null) {
                paint.setColor(ch == '·' ? accentDotColor : color);
                for (int r = 0; r < 7; r++) {
                    int rowBits = glyph[r];
                    for (int c = 0; c < 5; c++) {
                        if ((rowBits & (1 << (4 - c))) != 0) {
                            float cx = (colOffset + c + 0.5f) * stepPx;
                            float cy = (r + 0.5f) * stepPx;
                            canvas.drawCircle(cx, cy, radius, paint);
                        }
                    }
                }
            }
            colOffset += colsPerChar + gapCols;
        }
        return bmp;
    }

    /**
     * Render a Nothing-style LED dot progress bar (e.g. 14 circular dots).
     */
    public static Bitmap drawDotBar(int percent, int dotCount, int widthPx, int heightPx, int activeColor) {
        int clamped = Math.max(0, Math.min(100, percent));
        int count = Math.max(4, dotCount);
        int activeDots = (int) Math.round((clamped / 100.0) * count);
        if (clamped > 0 && activeDots == 0) {
            activeDots = 1;
        }

        Bitmap bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float spacing = widthPx / (float) count;
        float radius = Math.min(heightPx * 0.36f, spacing * 0.33f);
        float cy = heightPx * 0.5f;

        for (int i = 0; i < count; i++) {
            paint.setColor(i < activeDots ? activeColor : COLOR_DIM_DOT);
            float cx = spacing * (i + 0.5f);
            canvas.drawCircle(cx, cy, radius, paint);
        }
        return bmp;
    }

    public static int thresholdColor(int percent, int warnAt, int critAt) {
        if (percent >= critAt) {
            return COLOR_NOTHING_RED;
        }
        if (percent >= warnAt) {
            return COLOR_AMBER;
        }
        return COLOR_WHITE;
    }

    /**
     * Convert an app icon drawable into a compact square bitmap safe for RemoteViews.
     */
    public static Bitmap loadAppIconBitmap(PackageManager pm, String pkg, int sizePx) {
        try {
            Drawable d = pm.getApplicationIcon(pkg);
            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            d.setBounds(0, 0, sizePx, sizePx);
            d.draw(canvas);
            return bmp;
        } catch (Throwable ignored) {
            Bitmap fallback = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(fallback);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF282A2F);
            canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx * 0.4f, p);
            return fallback;
        }
    }
}
