package app.quetta.extension;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.View;
import android.view.Window;

/**
 * Hybrid Liquid Glass renderer for Quetta Browser:
 *   - API 33+: Real AGSL RuntimeShader refraction, dispersion, scatter, specular rim, fingertip glow.
 *   - Backdrop source: throttled downscaled PixelCopy of the Window behind the toolbar pill
 *     (captures Chromium's SurfaceView CompositorView cleanly without turning black!).
 *   - API 29-32 or Tint-Only / Battery-Saver mode: smooth layered translucent glass + specular rim.
 */
public final class LiquidGlassRenderer {
    private static final int BACKDROP_DIVISOR = 6; // 1/6 res -> crisp smooth glass, ~36x fewer pixels

    private final LiquidGlassShader agslShader;
    private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fallbackFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint innerRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clipPath = new Path();
    private final RectF rect = new RectF();
    private final Rect srcRect = new Rect();
    private final int[] loc = new int[2];
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Bitmap backdrop;
    private boolean copyInFlight = false;
    private long lastCopyMs = 0L;
    private boolean avgDark = true;

    public LiquidGlassRenderer() {
        agslShader = LiquidGlassShader.isSupported() ? new LiquidGlassShader() : null;
        rimPaint.setStyle(Paint.Style.STROKE);
        innerRimPaint.setStyle(Paint.Style.STROKE);
    }

    public boolean isNightMode(Context ctx) {
        int ui = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return ui == Configuration.UI_MODE_NIGHT_YES;
    }

    public void maybeCaptureBackdrop(Activity activity, View glassView) {
        if (agslShader == null || activity == null || glassView == null || copyInFlight) return;
        Context ctx = glassView.getContext();
        int mode = LiquidPrefs.getBackdropMode(ctx);
        if (mode == 1) return; // tint-only mode

        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        if (pm != null && pm.isPowerSaveMode() && mode == 0) return;

        int fps = LiquidPrefs.getPixelCopyFps(ctx);
        long minIntervalMs = Math.max(33L, 1000L / Math.max(8, fps));
        long now = SystemClock.uptimeMillis();
        if (now - lastCopyMs < minIntervalMs) return;

        int vw = glassView.getWidth();
        int vh = glassView.getHeight();
        if (vw < 8 || vh < 8) return;

        Window window = activity.getWindow();
        if (window == null) return;
        View decor = window.getDecorView();
        if (decor.getWidth() < 8 || decor.getHeight() < 8) return;

        glassView.getLocationInWindow(loc);
        int left = Math.max(0, loc[0]);
        int top = Math.max(0, loc[1]);
        int right = Math.min(decor.getWidth(), loc[0] + vw);
        int bottom = Math.min(decor.getHeight(), loc[1] + vh);
        if (right - left < 8 || bottom - top < 8) return;

        int bw = Math.max(16, (right - left) / BACKDROP_DIVISOR);
        int bh = Math.max(12, (bottom - top) / BACKDROP_DIVISOR);
        if (backdrop == null || backdrop.getWidth() != bw || backdrop.getHeight() != bh) {
            if (backdrop != null && !backdrop.isRecycled()) {
                backdrop.recycle();
            }
            backdrop = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        }

        srcRect.set(left, top, right, bottom);
        copyInFlight = true;
        lastCopyMs = now;
        try {
            PixelCopy.request(window, srcRect, backdrop, copyResult -> {
                copyInFlight = false;
                if (copyResult == PixelCopy.SUCCESS && backdrop != null && !backdrop.isRecycled()) {
                    avgDark = estimateIsDark(backdrop);
                    glassView.postInvalidateOnAnimation();
                }
            }, mainHandler);
        } catch (Throwable ignored) {
            copyInFlight = false;
        }
    }

    public void draw(Canvas canvas, View view, LiquidJelloPhysics jello) {
        Context ctx = view.getContext();
        float w = view.getWidth();
        float h = view.getHeight();
        if (w <= 0f || h <= 0f) return;

        float density = ctx.getResources().getDisplayMetrics().density;
        float radius = Math.min(h * 0.5f, LiquidPrefs.getCornerRadiusDp(ctx) * density);
        float tintAlpha = LiquidPrefs.getTintAlpha(ctx) / 100f * 0.72f;
        boolean dark = (backdrop != null && !backdrop.isRecycled()) ? avgDark : isNightMode(ctx);

        rect.set(0f, 0f, w, h);
        int mode = LiquidPrefs.getBackdropMode(ctx);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && agslShader != null
                && mode != 1
                && backdrop != null
                && !backdrop.isRecycled()) {
            float refractDepthPx = (LiquidPrefs.getRefractionDepth(ctx) / 100f) * (16f * density);
            float refractBandPx = Math.max(8f * density, Math.min(h * 0.48f, 22f * density));
            float aberration = (LiquidPrefs.getAberration(ctx) / 100f) * 0.28f;
            float scatterPx = (LiquidPrefs.getBlurRadiusDp(ctx) / 40f) * (10f * density);
            float lightX = jello != null ? jello.getLightX(w * 0.28f) : w * 0.28f;
            float lightY = jello != null ? jello.getLightY(-h * 0.55f) : -h * 0.55f;
            float touchX = jello != null ? jello.getTouchX() : w * 0.5f;
            float touchY = jello != null ? jello.getTouchY() : h * 0.5f;
            float touchGlow = jello != null ? jello.getTouchGlow() : 0f;

            agslShader.updateUniforms(
                    backdrop, w, h, radius, refractBandPx, refractDepthPx,
                    aberration, scatterPx, tintAlpha, dark, lightX, lightY, touchX, touchY, touchGlow
            );
            shaderPaint.setShader(agslShader.getShader());
            canvas.drawRect(rect, shaderPaint);
            return;
        }

        // Graceful fallback for API 29-32, tint-only mode, or before first PixelCopy completes.
        clipPath.reset();
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(clipPath);

        int topCol = dark
                ? Color.argb((int) (255 * Math.min(0.86f, 0.48f + tintAlpha * 0.5f)), 24, 27, 36)
                : Color.argb((int) (255 * Math.min(0.90f, 0.58f + tintAlpha * 0.45f)), 244, 247, 255);
        int botCol = dark
                ? Color.argb((int) (255 * Math.min(0.88f, 0.56f + tintAlpha * 0.45f)), 16, 18, 24)
                : Color.argb((int) (255 * Math.min(0.92f, 0.66f + tintAlpha * 0.40f)), 228, 234, 248);
        fallbackFill.setShader(new LinearGradient(0f, 0f, 0f, h, topCol, botCol, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, fallbackFill);

        // Specular rim gradient (lit, not flat dark border).
        float stroke = Math.max(1f, 1.15f * density);
        rimPaint.setStrokeWidth(stroke);
        int rimTop = dark ? 0x6EFFFFFF : 0xCCFFFFFF;
        int rimMid = dark ? 0x1AFFFFFF : 0x44FFFFFF;
        int rimBot = dark ? 0x38A5C8FF : 0x66BBD4FF;
        rimPaint.setShader(new LinearGradient(0f, 0f, w * 0.35f, h, new int[]{rimTop, rimMid, rimBot}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect.left + stroke * 0.5f, rect.top + stroke * 0.5f, rect.right - stroke * 0.5f, rect.bottom - stroke * 0.5f, radius, radius, rimPaint);

        // Subtle inner thickness sheen.
        float innerOff = stroke * 2.0f;
        innerRimPaint.setStrokeWidth(stroke * 0.8f);
        innerRimPaint.setColor(dark ? 0x18FFFFFF : 0x30FFFFFF);
        canvas.drawRoundRect(rect.left + innerOff, rect.top + innerOff, rect.right - innerOff, rect.bottom - innerOff, Math.max(4f, radius - innerOff), Math.max(4f, radius - innerOff), innerRimPaint);

        canvas.restoreToCount(save);
    }

    public void release() {
        if (backdrop != null && !backdrop.isRecycled()) {
            backdrop.recycle();
        }
        backdrop = null;
    }

    private static boolean estimateIsDark(Bitmap bm) {
        int w = bm.getWidth();
        int h = bm.getHeight();
        int stepX = Math.max(1, w / 6);
        int stepY = Math.max(1, h / 4);
        long lumSum = 0L;
        int cnt = 0;
        for (int y = 0; y < h; y += stepY) {
            for (int x = 0; x < w; x += stepX) {
                int c = bm.getPixel(x, y);
                int r = (c >> 16) & 0xFF;
                int g = (c >> 8) & 0xFF;
                int b = c & 0xFF;
                lumSum += (r * 299L + g * 587L + b * 114L) / 1000L;
                cnt++;
            }
        }
        return cnt == 0 || (lumSum / cnt) < 128L;
    }
}
