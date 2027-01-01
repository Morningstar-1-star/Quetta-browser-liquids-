package app.quetta.extension;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/**
 * In-app Quetta Liquid Studio control center.
 * Accessible via long-press on the toolbar pill or the floating "Liquid Studio" button in Settings.
 */
public final class LiquidStudioDialog {
    private LiquidStudioDialog() {
    }

    public static void show(final Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        final float d = activity.getResources().getDisplayMetrics().density;
        final boolean dark = (activity.getResources().getConfiguration().uiMode & 0x30) == 0x20;
        final int fg = dark ? 0xFFF3F6FF : 0xFF141B2D;
        final int subFg = dark ? 0xB3C6D2E8 : 0xFF4F5D78;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        ScrollView scroll = new ScrollView(activity);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (18 * d);
        card.setPadding(p, p, p, p);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                dark ? new int[]{0xEE141824, 0xF50E1119} : new int[]{0xF6F6F9FF, 0xF6E6EEFA}
        );
        bg.setCornerRadius(28 * d);
        bg.setStroke(Math.max(1, (int) (1.2f * d)), dark ? 0x55FFFFFF : 0xDDFFFFFF);
        card.setBackground(bg);

        TextView title = new TextView(activity);
        title.setText("\u2728 Quetta Liquid Studio");
        title.setTextSize(20f);
        title.setTextColor(fg);
        card.addView(title);

        TextView desc = new TextView(activity);
        desc.setText("Live Liquid Glass optics, debloat toggles, uBlock Origin, Telegram storage & video trim.");
        desc.setTextSize(12f);
        desc.setTextColor(subFg);
        desc.setPadding(0, (int) (4 * d), 0, (int) (12 * d));
        card.addView(desc);

        // --- Liquid Glass Optics ---
        addSectionHeader(card, "Liquid Glass UI (Safari Pill & Chrome)", fg, d);
        addSwitch(card, activity, "Enable Liquid Glass UI", LiquidPrefs.KEY_GLASS_ENABLED, true, fg, d, v -> LiquidGlassController.refreshAll());
        addSwitch(card, activity, "Jello Touch Physics & Pointer Glow", LiquidPrefs.KEY_JELLO_ENABLED, true, fg, d, null);
        addSlider(card, activity, "Refraction Depth", LiquidPrefs.KEY_REFRACTION_DEPTH, 48, 100, fg, subFg, d);
        addSlider(card, activity, "Interior Frost / Scatter", LiquidPrefs.KEY_BLUR_RADIUS, 16, 40, fg, subFg, d);
        addSlider(card, activity, "Chromatic Dispersion", LiquidPrefs.KEY_ABERRATION, 30, 100, fg, subFg, d);
        addSlider(card, activity, "Glass Tint Opacity", LiquidPrefs.KEY_TINT_ALPHA, 28, 100, fg, subFg, d);
        addSlider(card, activity, "Squircle Corner Radius (dp)", LiquidPrefs.KEY_CORNER_RADIUS_DP, 26, 38, fg, subFg, d);
        addSlider(card, activity, "Live Backdrop FPS Cap", LiquidPrefs.KEY_PIXELCOPY_FPS, 18, 30, fg, subFg, d);

        // --- Debloat & Privacy ---
        addSectionHeader(card, "Hide Features & Debloat", fg, d);
        addSwitch(card, activity, "Hide Quetta Email Mask", LiquidPrefs.KEY_HIDE_EMAIL_MASK, true, fg, d, null);
        addSwitch(card, activity, "Hide Quetta Cloud / Sync", LiquidPrefs.KEY_HIDE_CLOUD, true, fg, d, null);
        addSwitch(card, activity, "Hide About Section", LiquidPrefs.KEY_HIDE_ABOUT, true, fg, d, null);
        addSwitch(card, activity, "Hide Show Reader", LiquidPrefs.KEY_HIDE_SHOW_READER, true, fg, d, null);
        addSwitch(card, activity, "Disable Built-in Ad Blocker (use uBlock)", LiquidPrefs.KEY_DISABLE_BUILTIN_ADBLOCK, true, fg, d, null);

        // --- uBlock Origin ---
        addSectionHeader(card, "Ad Blocker (uBlock Origin " + UBlockInstaller.UBLOCK_VERSION + ")", fg, d);
        Button uboBtn = makeButton(activity, "Reinstall / Trigger uBlock Origin CRX", dark, d);
        uboBtn.setOnClickListener(v -> UBlockInstaller.forceReinstall(activity));
        card.addView(uboBtn);

        // --- Telegram Channel Storage ---
        addSectionHeader(card, "Telegram Channel Storage", fg, d);
        addSwitch(card, activity, "Enable Telegram Saving", LiquidPrefs.KEY_TG_ENABLED, false, fg, d, null);
        addSwitch(card, activity, "Auto-upload saved clips/images", LiquidPrefs.KEY_TG_AUTO_SEND, false, fg, d, null);

        final EditText tokenInput = makeInput(activity, LiquidPrefs.getTelegramBotToken(activity), "Bot Token (123456:ABC...)", fg, subFg, dark, d, true);
        final EditText chatInput = makeInput(activity, LiquidPrefs.getTelegramChatId(activity), "Channel Chat ID (-100... or @channel)", fg, subFg, dark, d, false);
        card.addView(tokenInput);
        card.addView(chatInput);

        Button tgSaveTest = makeButton(activity, "Save & Test Telegram Connection", dark, d);
        tgSaveTest.setOnClickListener(v -> {
            String tok = tokenInput.getText().toString().trim();
            String cid = chatInput.getText().toString().trim();
            LiquidPrefs.putString(activity, LiquidPrefs.KEY_TG_BOT_TOKEN, tok);
            LiquidPrefs.putString(activity, LiquidPrefs.KEY_TG_CHAT_ID, cid);
            TelegramUploader.testConnection(activity, tok, cid, (ok, msg) ->
                    Toast.makeText(activity, msg, Toast.LENGTH_LONG).show());
        });
        card.addView(tgSaveTest);

        // --- Video Trim Before Download ---
        addSectionHeader(card, "Video Trim Downloader (FFmpeg)", fg, d);
        addSwitch(card, activity, "Prompt Trim on Video/HLS Links", LiquidPrefs.KEY_TRIM_ALWAYS_PROMPT, true, fg, d, null);
        final EditText urlInput = makeInput(activity, "", "Paste .m3u8 or .mp4 URL to trim...", fg, subFg, dark, d, false);
        card.addView(urlInput);
        Button trimBtn = makeButton(activity, "\u2702 Open Video Trim Studio", dark, d);
        trimBtn.setOnClickListener(v -> {
            String u = urlInput.getText().toString().trim();
            if (u.startsWith("http://") || u.startsWith("https://")) {
                VideoTrimDialog.show(activity, u, "trimmed_video", null, null, null);
            } else {
                Toast.makeText(activity, "Paste a direct http(s) video or .m3u8 URL.", Toast.LENGTH_SHORT).show();
            }
        });
        card.addView(trimBtn);

        Button close = makeButton(activity, "Done & Apply", dark, d);
        GradientDrawable closeBg = new GradientDrawable();
        closeBg.setCornerRadius(16 * d);
        closeBg.setColor(0xFF2563EB);
        close.setBackground(closeBg);
        close.setTextColor(0xFFFFFFFF);
        close.setOnClickListener(v -> {
            LiquidPrefs.putString(activity, LiquidPrefs.KEY_TG_BOT_TOKEN, tokenInput.getText().toString().trim());
            LiquidPrefs.putString(activity, LiquidPrefs.KEY_TG_CHAT_ID, chatInput.getText().toString().trim());
            LiquidGlassController.refreshAll();
            dialog.dismiss();
        });
        card.addView(close);

        scroll.addView(card);
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    (int) (activity.getResources().getDisplayMetrics().widthPixels * 0.94f),
                    (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.86f)
            );
        }
        dialog.show();
    }

    private static void addSectionHeader(LinearLayout parent, String text, int fg, float d) {
        TextView tv = new TextView(parent.getContext());
        tv.setText(text);
        tv.setTextSize(13.5f);
        tv.setTextColor(0xFF60A5FA);
        tv.setPadding(0, (int) (14 * d), 0, (int) (6 * d));
        parent.addView(tv);
    }

    private interface BoolCb {
        void onChange(boolean v);
    }

    private static void addSwitch(LinearLayout parent, Context ctx, String label, String key, boolean def, int fg, float d, BoolCb cb) {
        Switch sw = new Switch(ctx);
        sw.setText(label);
        sw.setTextColor(fg);
        sw.setTextSize(13f);
        sw.setChecked(LiquidPrefs.prefs(ctx).getBoolean(key, def));
        sw.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
        sw.setOnCheckedChangeListener((b, v) -> {
            LiquidPrefs.putBool(ctx, key, v);
            if (cb != null) cb.onChange(v);
        });
        parent.addView(sw);
    }

    private static void addSlider(LinearLayout parent, Context ctx, String label, String key, int def, int max, int fg, int subFg, float d) {
        int val = LiquidPrefs.prefs(ctx).getInt(key, def);
        final TextView tv = new TextView(ctx);
        tv.setText(label + ": " + val);
        tv.setTextSize(12.5f);
        tv.setTextColor(subFg);
        parent.addView(tv);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max);
        sb.setProgress(Math.min(max, Math.max(0, val)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                tv.setText(label + ": " + progress);
                if (fromUser) {
                    LiquidPrefs.putInt(ctx, key, progress);
                    LiquidGlassController.refreshAll();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        sb.setPadding(0, (int) (2 * d), 0, (int) (8 * d));
        parent.addView(sb);
    }

    private static EditText makeInput(Context ctx, String val, String hint, int fg, int hintFg, boolean dark, float d, boolean secret) {
        EditText et = new EditText(ctx);
        et.setText(val);
        et.setHint(hint);
        et.setTextColor(fg);
        et.setHintTextColor(hintFg);
        et.setTextSize(13f);
        et.setSingleLine(true);
        if (secret) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(14 * d);
        bg.setColor(dark ? 0x26FFFFFF : 0x66FFFFFF);
        bg.setStroke(Math.max(1, (int) d), dark ? 0x44FFFFFF : 0x99FFFFFF);
        et.setBackground(bg);
        int hp = (int) (12 * d);
        int vp = (int) (9 * d);
        et.setPadding(hp, vp, hp, vp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, (int) (4 * d), 0, (int) (6 * d));
        et.setLayoutParams(lp);
        return et;
    }

    private static Button makeButton(Context ctx, String label, boolean dark, float d) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(dark ? 0xFFF3F6FF : 0xFF141B2D);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(16 * d);
        bg.setColor(dark ? 0x2EFFFFFF : 0x99FFFFFF);
        bg.setStroke(Math.max(1, (int) d), dark ? 0x55FFFFFF : 0xBBFFFFFF);
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, (int) (6 * d), 0, (int) (6 * d));
        b.setLayoutParams(lp);
        return b;
    }
}
