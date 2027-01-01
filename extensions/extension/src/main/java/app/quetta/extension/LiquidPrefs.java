package app.quetta.extension;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Centralized local preferences for Quetta Liquid Studio.
 * All secrets (e.g., Telegram Bot Token) stay solely in app-private SharedPreferences.
 */
public final class LiquidPrefs {
    private static final String PREFS_NAME = "quetta_liquid_prefs";

    // Liquid Glass optical settings
    public static final String KEY_GLASS_ENABLED = "glass_enabled";
    public static final String KEY_REFRACTION_DEPTH = "glass_refraction_depth";     // 0..100 (maps to px)
    public static final String KEY_BLUR_RADIUS = "glass_blur_radius";               // 0..40 dp
    public static final String KEY_ABERRATION = "glass_aberration";                 // 0..100 (0.0..0.35)
    public static final String KEY_TINT_ALPHA = "glass_tint_alpha";                 // 0..100 (0.0..0.75)
    public static final String KEY_CORNER_RADIUS_DP = "glass_corner_radius_dp";     // 12..36 dp
    public static final String KEY_JELLO_ENABLED = "glass_jello_enabled";
    public static final String KEY_BACKDROP_MODE = "glass_backdrop_mode";           // 0=hybrid, 1=tint_only, 2=pixelcopy
    public static final String KEY_PIXELCOPY_FPS = "glass_pixelcopy_fps";           // 10..30
    public static final String KEY_FLOATING_MARGIN_DP = "glass_floating_margin_dp"; // 0..20 dp

    // Debloat / UI hiding toggles
    public static final String KEY_HIDE_EMAIL_MASK = "hide_email_mask";
    public static final String KEY_HIDE_CLOUD = "hide_cloud";
    public static final String KEY_HIDE_ABOUT = "hide_about";
    public static final String KEY_HIDE_SHOW_READER = "hide_show_reader";
    public static final String KEY_DISABLE_BUILTIN_ADBLOCK = "disable_builtin_adblock";

    // uBlock Origin
    public static final String KEY_UBLOCK_INSTALLED_VER = "ublock_installed_version";

    // Telegram Channel Storage
    public static final String KEY_TG_ENABLED = "tg_enabled";
    public static final String KEY_TG_BOT_TOKEN = "tg_bot_token";
    public static final String KEY_TG_CHAT_ID = "tg_chat_id";
    public static final String KEY_TG_AUTO_SEND = "tg_auto_send";

    // Video Trim Downloader
    public static final String KEY_TRIM_ALWAYS_PROMPT = "trim_always_prompt";
    public static final String KEY_TRIM_SUBDIR = "trim_subdir";

    private LiquidPrefs() {
    }

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isGlassEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_GLASS_ENABLED, true);
    }

    public static int getRefractionDepth(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_REFRACTION_DEPTH, 48), 0, 100);
    }

    public static int getBlurRadiusDp(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_BLUR_RADIUS, 16), 0, 40);
    }

    public static int getAberration(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_ABERRATION, 30), 0, 100);
    }

    public static int getTintAlpha(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_TINT_ALPHA, 28), 0, 100);
    }

    public static int getCornerRadiusDp(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_CORNER_RADIUS_DP, 26), 10, 38);
    }

    public static int getFloatingMarginDp(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_FLOATING_MARGIN_DP, 10), 0, 20);
    }

    public static boolean isJelloEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_JELLO_ENABLED, true);
    }

    public static int getBackdropMode(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_BACKDROP_MODE, 0), 0, 2);
    }

    public static int getPixelCopyFps(Context ctx) {
        return clamp(prefs(ctx).getInt(KEY_PIXELCOPY_FPS, 18), 8, 30);
    }

    public static boolean isHideEmailMask(Context ctx) {
        return prefs(ctx).getBoolean(KEY_HIDE_EMAIL_MASK, true);
    }

    public static boolean isHideCloud(Context ctx) {
        return prefs(ctx).getBoolean(KEY_HIDE_CLOUD, true);
    }

    public static boolean isHideAbout(Context ctx) {
        return prefs(ctx).getBoolean(KEY_HIDE_ABOUT, true);
    }

    public static boolean isHideShowReader(Context ctx) {
        return prefs(ctx).getBoolean(KEY_HIDE_SHOW_READER, true);
    }

    public static boolean isDisableBuiltinAdblock(Context ctx) {
        return prefs(ctx).getBoolean(KEY_DISABLE_BUILTIN_ADBLOCK, true);
    }

    public static boolean isTelegramEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_TG_ENABLED, false);
    }

    public static boolean isTelegramAutoSend(Context ctx) {
        return prefs(ctx).getBoolean(KEY_TG_AUTO_SEND, false);
    }

    public static String getTelegramBotToken(Context ctx) {
        return prefs(ctx).getString(KEY_TG_BOT_TOKEN, "").trim();
    }

    public static String getTelegramChatId(Context ctx) {
        return prefs(ctx).getString(KEY_TG_CHAT_ID, "").trim();
    }

    public static boolean isTelegramConfigured(Context ctx) {
        return isTelegramEnabled(ctx)
                && !getTelegramBotToken(ctx).isEmpty()
                && !getTelegramChatId(ctx).isEmpty();
    }

    public static boolean isTrimAlwaysPrompt(Context ctx) {
        return prefs(ctx).getBoolean(KEY_TRIM_ALWAYS_PROMPT, true);
    }

    public static String getTrimSubdir(Context ctx) {
        String val = prefs(ctx).getString(KEY_TRIM_SUBDIR, "QuettaLiquid").trim();
        return val.isEmpty() ? "QuettaLiquid" : val.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    public static String getInstalledUBlockVersion(Context ctx) {
        return prefs(ctx).getString(KEY_UBLOCK_INSTALLED_VER, "");
    }

    public static void setInstalledUBlockVersion(Context ctx, String version) {
        prefs(ctx).edit().putString(KEY_UBLOCK_INSTALLED_VER, version).apply();
    }

    public static void putBool(Context ctx, String key, boolean value) {
        prefs(ctx).edit().putBoolean(key, value).apply();
    }

    public static void putInt(Context ctx, String key, int value) {
        prefs(ctx).edit().putInt(key, value).apply();
    }

    public static void putString(Context ctx, String key, String value) {
        prefs(ctx).edit().putString(key, value == null ? "" : value).apply();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
