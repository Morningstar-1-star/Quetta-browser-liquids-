package app.quetta.extension;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Critically-damped spring physics ("jello" squash & stretch + pointer light follow)
 * inspired by SwiftUI LiquidGlassJello and interactive lens demos.
 */
public final class LiquidJelloPhysics {
    private static final float STIFFNESS = 340f;
    private static final float DAMPING = 22f;
    private static final float FRAME_DT = 1f / 60f;

    private final View target;
    private final Runnable onFrame;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private float sx = 1f, sy = 1f;
    private float vsx = 0f, vsy = 0f;
    private float targetSx = 1f, targetSy = 1f;
    private float touchGlow = 0f, targetGlow = 0f;
    private float lightX = 0f, lightY = -40f;
    private float touchX = 0f, touchY = 0f;
    private long lastTickMs = 0L;
    private boolean running = false;

    private final Runnable step = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            long now = SystemClock.uptimeMillis();
            float dt = lastTickMs == 0L ? FRAME_DT : Math.min(0.033f, (now - lastTickMs) / 1000f);
            lastTickMs = now;

            float ax = (targetSx - sx) * STIFFNESS - vsx * DAMPING;
            float ay = (targetSy - sy) * STIFFNESS - vsy * DAMPING;
            vsx += ax * dt;
            vsy += ay * dt;
            sx += vsx * dt;
            sy += vsy * dt;
            touchGlow += (targetGlow - touchGlow) * Math.min(1f, dt * 14f);

            target.setScaleX(sx);
            target.setScaleY(sy);
            if (onFrame != null) {
                onFrame.run();
            }

            boolean settled = Math.abs(sx - targetSx) < 0.001f
                    && Math.abs(sy - targetSy) < 0.001f
                    && Math.abs(vsx) < 0.005f
                    && Math.abs(vsy) < 0.005f
                    && Math.abs(touchGlow - targetGlow) < 0.01f;
            if (settled) {
                sx = targetSx;
                sy = targetSy;
                touchGlow = targetGlow;
                target.setScaleX(sx);
                target.setScaleY(sy);
                running = false;
                lastTickMs = 0L;
                if (onFrame != null) {
                    onFrame.run();
                }
            } else {
                handler.postDelayed(this, 16L);
            }
        }
    };

    public LiquidJelloPhysics(View target, Runnable onFrame) {
        this.target = target;
        this.onFrame = onFrame;
    }

    public void onTouch(MotionEvent ev, boolean enabled) {
        if (!enabled) {
            targetSx = 1f;
            targetSy = 1f;
            targetGlow = 0f;
            return;
        }
        float w = Math.max(1f, target.getWidth());
        float h = Math.max(1f, target.getHeight());
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchX = ev.getX();
                touchY = ev.getY();
                lightX = touchX;
                lightY = touchY - h * 0.6f;
                targetSx = 1.032f;
                targetSy = 0.968f;
                targetGlow = 1f;
                startLoop();
                break;
            case MotionEvent.ACTION_MOVE:
                touchX = ev.getX();
                touchY = ev.getY();
                float nx = Math.max(-1f, Math.min(1f, (touchX / w - 0.5f) * 2f));
                float ny = Math.max(-1f, Math.min(1f, (touchY / h - 0.5f) * 2f));
                lightX = touchX;
                lightY = touchY - h * 0.5f;
                targetSx = 1.028f + Math.abs(nx) * 0.014f;
                targetSy = 0.972f + Math.abs(ny) * 0.018f;
                targetGlow = 1f;
                startLoop();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                targetSx = 1f;
                targetSy = 1f;
                targetGlow = 0f;
                startLoop();
                break;
            default:
                break;
        }
    }

    private void startLoop() {
        if (!running) {
            running = true;
            lastTickMs = 0L;
            handler.post(step);
        }
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(step);
        target.setScaleX(1f);
        target.setScaleY(1f);
    }

    public float getLightX(float fallbackX) {
        return touchGlow > 0.02f ? lightX : fallbackX;
    }

    public float getLightY(float fallbackY) {
        return touchGlow > 0.02f ? lightY : fallbackY;
    }

    public float getTouchX() {
        return touchX;
    }

    public float getTouchY() {
        return touchY;
    }

    public float getTouchGlow() {
        return touchGlow;
    }
}
