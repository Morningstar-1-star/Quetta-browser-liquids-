package app.quetta.extension;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/**
 * Attaches a Safari-style floating Liquid Glass surface behind Quetta's toolbar/address pill
 * (CloakToolbarPhone) and styles dialogs, bottom sheets, menus, and settings screens to match.
 *
 * Uses a dedicated GlassBackgroundView child at index 0 inside CloakToolbarPhone so the native
 * omnibox text, tab switcher button, and extension icons stay 100% interactive and sharp above it.
 * Long-pressing the toolbar pill opens Quetta Liquid Studio.
 */
public final class LiquidGlassController {
    private static final String GLASS_TAG = "quetta_liquid_glass_bg";
    private static final String STUDIO_ROW_TAG = "quetta_liquid_studio_row";
    private static final WeakHashMap<View, WeakReference<GlassAttachment>> ATTACHMENTS = new WeakHashMap<>();

    private LiquidGlassController() {
    }

    public static void attachToolbar(final View toolbar) {
        if (toolbar == null || !(toolbar instanceof ViewGroup)) return;
        final ViewGroup group = (ViewGroup) toolbar;
        final Context ctx = toolbar.getContext();

        // Hide Email Mask / Cloud / About / Reader / AdBlocker controls when toggled.
        UiVisibilityHelper.apply(toolbar);

        GlassAttachment existing = getAttachment(toolbar);
        if (existing != null) {
            existing.refresh();
            return;
        }

        if (!LiquidPrefs.isGlassEnabled(ctx)) {
            return;
        }

        final Activity activity = findActivity(ctx);
        GlassAttachment attachment = new GlassAttachment(group, activity);
        ATTACHMENTS.put(toolbar, new WeakReference<>(attachment));
        attachment.install();
    }

    public static void refreshToolbar(View toolbar) {
        GlassAttachment att = getAttachment(toolbar);
        if (att != null) {
            att.refresh();
        } else if (toolbar != null) {
            attachToolbar(toolbar);
        }
    }

    public static void refreshAll() {
        for (WeakReference<GlassAttachment> ref : ATTACHMENTS.values()) {
            GlassAttachment att = ref.get();
            if (att != null) {
                att.refresh();
            }
        }
    }

    public static void styleSheetOrMenu(View root) {
        if (root == null) return;
        UiVisibilityHelper.apply(root);
        Context ctx = root.getContext();
        if (!LiquidPrefs.isGlassEnabled(ctx)) return;

        boolean dark = (ctx.getResources().getConfiguration().uiMode & 0x30) == 0x20;
        float d = ctx.getResources().getDisplayMetrics().density;
        float r = Math.min(28f * d, LiquidPrefs.getCornerRadiusDp(ctx) * d);
        float alphaScale = 0.72f + (LiquidPrefs.getTintAlpha(ctx) / 100f) * 0.20f;

        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                dark
                        ? new int[]{Color.argb((int) (255 * Math.min(0.92f, alphaScale)), 20, 23, 31),
                        Color.argb((int) (255 * Math.min(0.95f, alphaScale + 0.04f)), 13, 15, 21)}
                        : new int[]{Color.argb((int) (255 * Math.min(0.94f, alphaScale + 0.04f)), 248, 250, 255),
                        Color.argb((int) (255 * Math.min(0.96f, alphaScale + 0.06f)), 234, 240, 250)}
        );
        gd.setCornerRadius(r);
        gd.setStroke(Math.max(1, (int) (1.1f * d)), dark ? 0x44FFFFFF : 0xB8FFFFFF);

        View menuContainer = root.findViewById(UiVisibilityHelper.ID_APP_MENU_CONTENT_CONTAINER);
        if (menuContainer != null) {
            menuContainer.setBackground(gd);
            menuContainer.setElevation(10f * d);
        } else if (root instanceof ViewGroup) {
            Drawable bg = root.getBackground();
            if (bg == null || bg instanceof ColorDrawable) {
                root.setBackground(gd);
            }
        }
    }

    public static void onSettingsResumed(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        final View decor = activity.getWindow() != null ? activity.getWindow().getDecorView() : null;
        if (decor == null) return;

        decor.post(() -> {
            UiVisibilityHelper.apply(decor);
            injectLiquidStudioBanner(activity, decor);
            if (LiquidPrefs.isGlassEnabled(activity)) {
                styleSettingsBackdrop(activity, decor);
            }
        });
    }

    public static void onFragmentViewCreated(final View root) {
        if (root == null) return;
        root.post(() -> UiVisibilityHelper.apply(root));
    }

    private static void styleSettingsBackdrop(Activity activity, View decor) {
        boolean dark = (activity.getResources().getConfiguration().uiMode & 0x30) == 0x20;
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                dark
                        ? new int[]{0xFF0A0D14, 0xFF101522, 0xFF090B10}
                        : new int[]{0xFFF0F4FC, 0xFFE6EEFA, 0xFFF5F8FF}
        );
        if (decor.getBackground() instanceof ColorDrawable) {
            decor.setBackground(bg);
        }
    }

    private static void injectLiquidStudioBanner(final Activity activity, View decor) {
        if (decor.findViewWithTag(STUDIO_ROW_TAG) != null) return;
        View root = activity.findViewById(android.R.id.content);
        if (!(root instanceof FrameLayout)) return;
        FrameLayout content = (FrameLayout) root;

        float d = activity.getResources().getDisplayMetrics().density;
        boolean dark = (activity.getResources().getConfiguration().uiMode & 0x30) == 0x20;

        LinearLayout pill = new LinearLayout(activity);
        pill.setTag(STUDIO_ROW_TAG);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding((int) (16 * d), (int) (10 * d), (int) (16 * d), (int) (10 * d));

        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                dark ? new int[]{0xD91A2233, 0xD9141A26} : new int[]{0xE6FFFFFF, 0xE6E9F0FF}
        );
        gd.setCornerRadius(24 * d);
        gd.setStroke(Math.max(1, (int) (1.2f * d)), dark ? 0x66A8C9FF : 0xCCFFFFFF);
        pill.setBackground(gd);
        pill.setElevation(8 * d);

        TextView label = new TextView(activity);
        label.setText("\u2728 Liquid Studio");
        label.setTextSize(13.5f);
        label.setTextColor(dark ? 0xFFF1F5FF : 0xFF141B2D);
        pill.addView(label);

        pill.setOnClickListener(v -> LiquidStudioDialog.show(activity));

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END
        );
        lp.setMargins((int) (16 * d), (int) (16 * d), (int) (16 * d), (int) (24 * d));
        content.addView(pill, lp);
    }

    private static GlassAttachment getAttachment(View v) {
        WeakReference<GlassAttachment> ref = ATTACHMENTS.get(v);
        return ref != null ? ref.get() : null;
    }

    static Activity findActivity(Context ctx) {
        Context c = ctx;
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) return (Activity) c;
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    private static final class GlassAttachment implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
        private final ViewGroup toolbar;
        private final Activity activity;
        private final LiquidGlassRenderer renderer = new LiquidGlassRenderer();
        private final GlassBackgroundView glassView;
        private final LiquidJelloPhysics jello;
        private ViewTreeObserver observer;

        GlassAttachment(ViewGroup toolbar, Activity activity) {
            this.toolbar = toolbar;
            this.activity = activity;
            this.glassView = new GlassBackgroundView(toolbar.getContext(), renderer);
            this.glassView.setTag(GLASS_TAG);
            this.jello = new LiquidJelloPhysics(toolbar, this.glassView::invalidate);
            this.glassView.setJello(this.jello);
        }

        void install() {
            // Strip opaque stock background so the refracting glass layer shows through cleanly.
            toolbar.setBackgroundColor(Color.TRANSPARENT);
            toolbar.setClipToPadding(false);
            toolbar.setClipChildren(false);

            float d = toolbar.getResources().getDisplayMetrics().density;
            int margin = (int) (LiquidPrefs.getFloatingMarginDp(toolbar.getContext()) * d);

            ViewGroup.LayoutParams existingLp = toolbar.getLayoutParams();
            if (existingLp instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) existingLp;
                mlp.leftMargin = Math.max(mlp.leftMargin, margin);
                mlp.rightMargin = Math.max(mlp.rightMargin, margin);
                mlp.bottomMargin = Math.max(mlp.bottomMargin, (int) (margin * 0.6f));
                toolbar.setLayoutParams(mlp);
            }
            toolbar.setElevation(Math.max(toolbar.getElevation(), 10f * d));

            // Remove stale glass child if re-installed.
            View old = toolbar.findViewWithTag(GLASS_TAG);
            if (old != null) {
                toolbar.removeView(old);
            }

            ViewGroup.LayoutParams bgLp;
            if (toolbar instanceof FrameLayout) {
                bgLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );
            } else {
                bgLp = new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );
            }
            toolbar.addView(glassView, 0, bgLp);

            // Make direct stock location bar background subtle & translucent so pill looks unified.
            View locBar = toolbar.findViewById(UiVisibilityHelper.ID_LOCATION_BAR);
            if (locBar != null) {
                locBar.setBackgroundColor(Color.TRANSPARENT);
            }

            // Touch hook for jello physics (never consumes touch events!).
            toolbar.setOnTouchListener((v, ev) -> {
                jello.onTouch(ev, LiquidPrefs.isJelloEnabled(v.getContext()));
                return false;
            });

            // Long-press on empty toolbar pill opens Liquid Studio.
            toolbar.setOnLongClickListener(v -> {
                if (activity != null) {
                    LiquidStudioDialog.show(activity);
                    return true;
                }
                return false;
            });

            toolbar.addOnAttachStateChangeListener(this);
            observer = toolbar.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.addOnPreDrawListener(this);
            }
            refresh();
        }

        void refresh() {
            boolean enabled = LiquidPrefs.isGlassEnabled(toolbar.getContext());
            glassView.setVisibility(enabled ? View.VISIBLE : View.GONE);
            if (enabled) {
                toolbar.setBackgroundColor(Color.TRANSPARENT);
                View locBar = toolbar.findViewById(UiVisibilityHelper.ID_LOCATION_BAR);
                if (locBar != null) {
                    locBar.setBackgroundColor(Color.TRANSPARENT);
                }
                renderer.maybeCaptureBackdrop(activity, glassView);
            }
            glassView.invalidate();
        }

        @Override
        public boolean onPreDraw() {
            if (LiquidPrefs.isGlassEnabled(toolbar.getContext()) && toolbar.getVisibility() == View.VISIBLE) {
                renderer.maybeCaptureBackdrop(activity, glassView);
            }
            return true;
        }

        @Override
        public void onViewAttachedToWindow(View v) {
            if (observer == null || !observer.isAlive()) {
                observer = v.getViewTreeObserver();
                if (observer.isAlive()) observer.addOnPreDrawListener(this);
            }
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            if (observer != null && observer.isAlive()) {
                observer.removeOnPreDrawListener(this);
            }
            jello.stop();
            renderer.release();
        }
    }

    private static final class GlassBackgroundView extends View {
        private final LiquidGlassRenderer renderer;
        private LiquidJelloPhysics jello;

        GlassBackgroundView(Context ctx, LiquidGlassRenderer renderer) {
            super(ctx);
            this.renderer = renderer;
            setWillNotDraw(false);
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setJello(LiquidJelloPhysics jello) {
            this.jello = jello;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (LiquidPrefs.isGlassEnabled(getContext())) {
                renderer.draw(canvas, this, jello);
            }
        }
    }
}
