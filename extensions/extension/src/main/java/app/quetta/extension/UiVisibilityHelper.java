package app.quetta.extension;

import android.content.Context;
import android.view.View;

/**
 * Hides Quetta 2.2.8 UI elements matching verified R.id values from resources.arsc
 * according to live LiquidPrefs toggles (Show Reader, About, Email Mask, Cloud/Sync, Ad Blocker).
 */
public final class UiVisibilityHelper {
    // Verified resource IDs from QuettaBrowser-2.2.8-156032-arm64-v8a.apk
    public static final int ID_ABOUT = 0x7f010017;
    public static final int ID_ABOUT_PAGE_LAYOUT = 0x7f010018;
    public static final int ID_ABOUT_CHROME_MENU_ID = 0x7f010019;

    public static final int ID_CM_SHOW_READER = 0x7f0104b9;
    public static final int ID_AUTO_READER_CONTAINER = 0x7f010206;
    public static final int ID_AUTO_READER_PAGE_LAYOUT = 0x7f010207;
    public static final int ID_AUTO_READER_PAGE_SWITCH = 0x7f010208;

    public static final int ID_AD_BLOCKER_SWITCH_CONTAINER = 0x7f0100b3;
    public static final int ID_ADBLOCK_SETTINGS = 0x7f0100ce;
    public static final int ID_ADBLOCK_STATISTICS_CARD = 0x7f0100cf;

    public static final int ID_CLOUD_SAVE = 0x7f0104b4;
    public static final int ID_CLOUD_TAB = 0x7f0104b8;
    public static final int ID_SYNC_ACCOUNT_HEADER = 0x7f0113f8;

    public static final int ID_EMAIL_MASK_ACTION_CARD = 0x7f0107cc;
    public static final int ID_EMAIL_MASK_ACCOUNT_FILTER = 0x7f0107c8;

    public static final int ID_APP_MENU_CONTENT_CONTAINER = 0x7f01018d;
    public static final int ID_LOCATION_BAR = 0x7f010bfc;

    private static final int[] ABOUT_IDS = {ID_ABOUT, ID_ABOUT_PAGE_LAYOUT};
    private static final int[] READER_IDS = {
            ID_CM_SHOW_READER, ID_AUTO_READER_CONTAINER,
            ID_AUTO_READER_PAGE_LAYOUT, ID_AUTO_READER_PAGE_SWITCH
    };
    private static final int[] EMAIL_MASK_IDS = {
            ID_EMAIL_MASK_ACTION_CARD, ID_EMAIL_MASK_ACCOUNT_FILTER
    };
    private static final int[] CLOUD_IDS = {
            ID_CLOUD_SAVE, ID_CLOUD_TAB, ID_SYNC_ACCOUNT_HEADER
    };
    private static final int[] ADBLOCK_IDS = {
            ID_AD_BLOCKER_SWITCH_CONTAINER, ID_ADBLOCK_SETTINGS, ID_ADBLOCK_STATISTICS_CARD
    };

    private UiVisibilityHelper() {
    }

    public static void apply(View root) {
        if (root == null) return;
        Context ctx = root.getContext();
        if (LiquidPrefs.isHideAbout(ctx)) hideIds(root, ABOUT_IDS);
        if (LiquidPrefs.isHideShowReader(ctx)) hideIds(root, READER_IDS);
        if (LiquidPrefs.isHideEmailMask(ctx)) hideIds(root, EMAIL_MASK_IDS);
        if (LiquidPrefs.isHideCloud(ctx)) hideIds(root, CLOUD_IDS);
        if (LiquidPrefs.isDisableBuiltinAdblock(ctx)) hideIds(root, ADBLOCK_IDS);
    }

    public static boolean shouldHideView(View view) {
        if (view == null) return false;
        Context ctx = view.getContext();
        String cls = view.getClass().getName();
        if (LiquidPrefs.isHideCloud(ctx) && (cls.contains("SettingsSyncAccountView") || cls.contains("SyncBackupSettingsView"))) {
            return true;
        }
        if (LiquidPrefs.isHideEmailMask(ctx) && (cls.contains("EmailMask") || cls.contains("emailmask"))) {
            return true;
        }
        return false;
    }

    public static void hideIfMatched(View view) {
        if (shouldHideView(view)) {
            view.setVisibility(View.GONE);
        }
    }

    public static boolean shouldBlockShowReaderKey(Context ctx, String key) {
        return key != null && "CustomizeMenuShowReaderSwitch".equals(key)
                && (ctx == null || LiquidPrefs.isHideShowReader(ctx));
    }

    public static boolean maskShowReader(String key, boolean value) {
        if ("CustomizeMenuShowReaderSwitch".equals(key)) {
            return false;
        }
        return value;
    }

    public static void triggerUBlockFromView(View view) {
        if (view != null && view.getContext() != null) {
            UBlockInstaller.installIfNeeded(view.getContext());
        }
    }

    public static boolean shouldBlockEmailMask(Context ctx) {
        return ctx == null || LiquidPrefs.isHideEmailMask(ctx);
    }

    private static void hideIds(View root, int[] ids) {
        for (int id : ids) {
            View v = root.findViewById(id);
            if (v != null && v.getVisibility() != View.GONE) {
                v.setVisibility(View.GONE);
            }
        }
    }
}
