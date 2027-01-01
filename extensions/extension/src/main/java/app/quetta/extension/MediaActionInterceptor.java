package app.quetta.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import java.io.File;
import java.lang.reflect.Method;

/**
 * Intercepts Quetta's CloakBridgeImpl.openMedia(...) to offer:
 *   1. Open / Play in Quetta
 *   2. Trim & Download (WhatsApp-style FFmpeg range/HLS downloader — no full file needed!)
 *   3. Send stream link directly to Telegram Channel
 *
 * Uses a ThreadLocal bypass guard so "Open in Quetta" re-enters openMedia cleanly without looping.
 */
public final class MediaActionInterceptor {
    private static final ThreadLocal<Boolean> BYPASS = new ThreadLocal<>();

    private MediaActionInterceptor() {
    }

    public static boolean maybeIntercept(
            final Object bridgeImpl,
            final Context context,
            final String url,
            final String arg2,
            final String arg3,
            final String arg4,
            final String arg5,
            final String arg6
    ) {
        if (Boolean.TRUE.equals(BYPASS.get())) {
            return false;
        }
        if (context == null || url == null || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            return false;
        }
        if (!LiquidPrefs.isTrimAlwaysPrompt(context) && !LiquidPrefs.isTelegramConfigured(context)) {
            return false;
        }
        final Activity activity = LiquidGlassController.findActivity(context);
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return false;
        }

        // Only prompt for video / HLS / media streams.
        String lower = url.toLowerCase();
        boolean isStream = lower.contains(".m3u8") || lower.contains(".mp4") || lower.contains(".mkv")
                || lower.contains(".webm") || lower.contains(".mov") || lower.contains(".mpd")
                || (arg3 != null && arg3.toLowerCase().contains("video"));
        if (!isStream) {
            return false;
        }

        activity.runOnUiThread(() -> {
            String[] items = LiquidPrefs.isTelegramConfigured(activity)
                    ? new String[]{"Play in Quetta", "Trim & Download (No Full File)", "Send Link to Telegram Channel"}
                    : new String[]{"Play in Quetta", "Trim & Download (No Full File)"};
            new AlertDialog.Builder(activity)
                    .setTitle("Quetta Liquid Media")
                    .setItems(items, (d, which) -> {
                        if (which == 0) {
                            invokeOriginal(bridgeImpl, context, url, arg2, arg3, arg4, arg5, arg6);
                        } else if (which == 1) {
                            // arg2..arg6 carry title/mime/referrer/cookie/userAgent in Quetta's openMedia metadata.
                            VideoTrimDialog.show(activity, url, arg2, arg4, arg5, arg6);
                        } else if (which == 2) {
                            TelegramUploader.sendTextOrUrl(activity, url, null);
                        }
                    })
                    .show();
        });
        return true;
    }

    public static void onLocalFileSaved(Context ctx, String path) {
        if (ctx == null || path == null || path.isEmpty()) return;
        if (!LiquidPrefs.isTelegramConfigured(ctx) || !LiquidPrefs.isTelegramAutoSend(ctx)) return;
        File f = new File(path);
        if (f.exists() && f.isFile()) {
            TelegramUploader.uploadFile(ctx, f, f.getName(), null);
        }
    }

    private static void invokeOriginal(
            Object bridgeImpl, Context ctx, String a1, String a2, String a3, String a4, String a5, String a6
    ) {
        BYPASS.set(Boolean.TRUE);
        try {
            Method m = bridgeImpl.getClass().getMethod(
                    "openMedia",
                    Context.class, String.class, String.class, String.class, String.class, String.class, String.class
            );
            m.invoke(bridgeImpl, ctx, a1, a2, a3, a4, a5, a6);
        } catch (Throwable ignored) {
        } finally {
            BYPASS.set(Boolean.FALSE);
        }
    }
}
