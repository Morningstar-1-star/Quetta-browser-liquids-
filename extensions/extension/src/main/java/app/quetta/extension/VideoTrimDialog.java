package app.quetta.extension;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * WhatsApp-style Trim-Before-Download dialog powered by Quetta's own built-in FFmpegBridge
 * (libquettaffmpeg.so). Seeks directly with -ss / -to and stream-copy (-c copy), fetching only
 * the requested segment over HLS (.m3u8) or seekable HTTP MP4 without downloading the full movie.
 */
public final class VideoTrimDialog {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private VideoTrimDialog() {
    }

    public static void show(
            final Activity activity,
            final String videoUrl,
            final String title,
            final String referrer,
            final String cookie,
            final String userAgent
    ) {
        if (activity == null || activity.isFinishing() || videoUrl == null || videoUrl.isEmpty()) return;
        final float d = activity.getResources().getDisplayMetrics().density;
        final boolean dark = (activity.getResources().getConfiguration().uiMode & 0x30) == 0x20;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (18 * d);
        card.setPadding(pad, pad, pad, pad);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                dark ? new int[]{0xEE181C27, 0xF210131C} : new int[]{0xF4F7FAFF, 0xF4E8EEF9}
        );
        bg.setCornerRadius(28 * d);
        bg.setStroke(Math.max(1, (int) (1.2f * d)), dark ? 0x55FFFFFF : 0xCCFFFFFF);
        card.setBackground(bg);

        int fg = dark ? 0xFFF4F7FF : 0xFF141B2D;
        int subFg = dark ? 0xB3C8D4EA : 0xFF4F5D78;

        TextView heading = new TextView(activity);
        heading.setText("\u2702 Trim & Download");
        heading.setTextSize(18f);
        heading.setTextColor(fg);
        card.addView(heading);

        TextView sub = new TextView(activity);
        sub.setText((title == null || title.isEmpty() ? "Video stream" : title) + "\nDownloads only the selected range.");
        sub.setTextSize(12.5f);
        sub.setTextColor(subFg);
        sub.setPadding(0, (int) (4 * d), 0, (int) (12 * d));
        card.addView(sub);

        final TextView rangeLabel = new TextView(activity);
        rangeLabel.setText("00:00:00  \u2192  00:10:00  (10m 00s)");
        rangeLabel.setTextSize(14f);
        rangeLabel.setTextColor(fg);
        rangeLabel.setGravity(Gravity.CENTER);
        rangeLabel.setPadding(0, (int) (4 * d), 0, (int) (8 * d));
        card.addView(rangeLabel);

        // WhatsApp-style interactive range slider
        final RangeSliderView slider = new RangeSliderView(activity, dark);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (54 * d)
        );
        card.addView(slider, sLp);

        // Editable exact HH:MM:SS inputs (for exact movie timestamps like 01:00:30 -> 01:20:30)
        LinearLayout inputRow = new LinearLayout(activity);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setPadding(0, (int) (10 * d), 0, (int) (6 * d));

        final EditText startEdit = makeInput(activity, "00:00:00", "Start", fg, subFg, dark, d);
        final EditText endEdit = makeInput(activity, "00:10:00", "End", fg, subFg, dark, d);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        iLp.setMargins(0, 0, (int) (8 * d), 0);
        inputRow.addView(startEdit, iLp);
        LinearLayout.LayoutParams iLp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inputRow.addView(endEdit, iLp2);
        card.addView(inputRow);

        final int[] totalSecHolder = new int[]{3600}; // updated asynchronously after probe

        slider.setListener((startFrac, endFrac) -> {
            int s = Math.round(totalSecHolder[0] * startFrac);
            int e = Math.round(totalSecHolder[0] * endFrac);
            if (e <= s) e = Math.min(totalSecHolder[0], s + 1);
            String ss = formatSec(s);
            String ee = formatSec(e);
            startEdit.setText(ss);
            endEdit.setText(ee);
            rangeLabel.setText(ss + "  \u2192  " + ee + "  (" + formatDuration(e - s) + ")");
        });

        // Quick preset buttons
        LinearLayout presets = new LinearLayout(activity);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        presets.setPadding(0, (int) (4 * d), 0, (int) (10 * d));
        Button first10 = makeChip(activity, "First 10m", dark, d);
        Button last20 = makeChip(activity, "Last 20m", dark, d);
        Button fullBtn = makeChip(activity, "Full", dark, d);
        first10.setOnClickListener(v -> applyPreset(slider, startEdit, endEdit, rangeLabel, 0, Math.min(600, totalSecHolder[0]), totalSecHolder[0]));
        last20.setOnClickListener(v -> applyPreset(slider, startEdit, endEdit, rangeLabel, Math.max(0, totalSecHolder[0] - 1200), totalSecHolder[0], totalSecHolder[0]));
        fullBtn.setOnClickListener(v -> applyPreset(slider, startEdit, endEdit, rangeLabel, 0, totalSecHolder[0], totalSecHolder[0]));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMargins((int) (2 * d), 0, (int) (2 * d), 0);
        presets.addView(first10, cLp);
        presets.addView(last20, cLp);
        presets.addView(fullBtn, cLp);
        card.addView(presets);

        final CheckBox sendTg = new CheckBox(activity);
        sendTg.setText("Also upload trimmed clip to Telegram Channel");
        sendTg.setTextColor(fg);
        sendTg.setChecked(LiquidPrefs.isTelegramConfigured(activity) && LiquidPrefs.isTelegramAutoSend(activity));
        card.addView(sendTg);

        final ProgressBar progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        card.addView(progress);

        final TextView status = new TextView(activity);
        status.setText("Probing stream duration...");
        status.setTextSize(12f);
        status.setTextColor(subFg);
        status.setPadding(0, (int) (4 * d), 0, (int) (10 * d));
        card.addView(status);

        final CancellationSignal[] cancelHolder = new CancellationSignal[]{null};
        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        final Button cancelBtn = makeChip(activity, "Cancel", dark, d);
        final Button goBtn = makeChip(activity, "Download Trim", dark, d);
        goBtn.setTextColor(0xFFFFFFFF);
        GradientDrawable goBg = new GradientDrawable();
        goBg.setCornerRadius(16 * d);
        goBg.setColor(0xFF2563EB);
        goBtn.setBackground(goBg);

        LinearLayout.LayoutParams aLp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        aLp1.setMargins(0, 0, (int) (6 * d), 0);
        actions.addView(cancelBtn, aLp1);
        actions.addView(goBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f));
        card.addView(actions);

        cancelBtn.setOnClickListener(v -> {
            if (cancelHolder[0] != null) {
                cancelHolder[0].cancel();
            }
            dialog.dismiss();
        });

        goBtn.setOnClickListener(v -> {
            int startSec = parseTime(startEdit.getText().toString());
            int endSec = parseTime(endEdit.getText().toString());
            if (startSec < 0 || endSec <= startSec) {
                Toast.makeText(activity, "Use valid HH:MM:SS timestamps (end > start).", Toast.LENGTH_SHORT).show();
                return;
            }
            goBtn.setEnabled(false);
            progress.setVisibility(View.VISIBLE);
            status.setText("Trimming & downloading " + formatSec(startSec) + " \u2192 " + formatSec(endSec) + "...");
            CancellationSignal sig = new CancellationSignal();
            cancelHolder[0] = sig;

            final boolean uploadToTg = sendTg.isChecked();
            new Thread(() -> runFfmpegTrim(
                    activity, videoUrl, title, referrer, cookie, userAgent,
                    startSec, endSec, sig,
                    (ok, outFile, msg) -> MAIN.post(() -> {
                        progress.setVisibility(View.GONE);
                        goBtn.setEnabled(true);
                        status.setText(msg);
                        if (ok && outFile != null) {
                            Toast.makeText(activity, "Saved: " + outFile.getName(), Toast.LENGTH_LONG).show();
                            if (uploadToTg) {
                                TelegramUploader.uploadFile(activity, outFile, title != null ? title : outFile.getName(), null);
                            }
                        }
                    })
            ), "QuettaLiquid-Trim").start();
        });

        dialog.setContentView(card);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout((int) (activity.getResources().getDisplayMetrics().widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();

        // Async duration probe (HLS playlist #EXTINF sum OR MediaMetadataRetriever header-only)
        new Thread(() -> {
            int detected = probeDurationSeconds(videoUrl, referrer, cookie, userAgent);
            if (detected > 0) {
                MAIN.post(() -> {
                    totalSecHolder[0] = detected;
                    applyPreset(slider, startEdit, endEdit, rangeLabel, 0, Math.min(detected, 1200), detected);
                    status.setText("Detected duration: " + formatSec(detected));
                });
            } else {
                MAIN.post(() -> status.setText("Duration unknown — enter exact HH:MM:SS timestamps."));
            }
        }, "QuettaLiquid-Probe").start();
    }

    private interface TrimCallback {
        void onDone(boolean ok, File outFile, String message);
    }

    private static void runFfmpegTrim(
            Context ctx, String url, String title, String referrer, String cookie, String userAgent,
            int startSec, int endSec, CancellationSignal signal, TrimCallback cb
    ) {
        try {
            File baseDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES);
            File outDir = new File(baseDir, LiquidPrefs.getTrimSubdir(ctx));
            if (!outDir.exists() && !outDir.mkdirs()) {
                outDir = new File(ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES), LiquidPrefs.getTrimSubdir(ctx));
                outDir.mkdirs();
            }
            String safe = (title == null || title.trim().isEmpty() ? "clip" : title.trim())
                    .replaceAll("[^a-zA-Z0-9_-]", "_");
            if (safe.length() > 40) safe = safe.substring(0, 40);
            File outFile = new File(outDir, safe + "_" + startSec + "-" + endSec + ".mp4");

            List<String> cmd = new ArrayList<>();
            cmd.add("-y");
            if (userAgent != null && (userAgent.contains("Mozilla") || userAgent.contains("/"))) {
                cmd.add("-user_agent");
                cmd.add(userAgent);
            }
            StringBuilder headers = new StringBuilder();
            if (referrer != null && (referrer.startsWith("http://") || referrer.startsWith("https://"))) {
                headers.append("Referer: ").append(referrer).append("\r\n");
            }
            if (cookie != null && cookie.contains("=")) {
                headers.append("Cookie: ").append(cookie).append("\r\n");
            }
            if (headers.length() > 0) {
                cmd.add("-headers");
                cmd.add(headers.toString());
            }
            // Input-side -ss before -i tells FFmpeg to seek via HTTP Range / HLS segment list
            // without downloading the skipped portion of the movie!
            cmd.add("-ss");
            cmd.add(formatSec(startSec));
            cmd.add("-to");
            cmd.add(formatSec(endSec));
            cmd.add("-i");
            cmd.add(url);
            cmd.add("-c");
            cmd.add("copy");
            cmd.add("-movflags");
            cmd.add("+faststart");
            cmd.add(outFile.getAbsolutePath());

            Class<?> bridge = Class.forName("net.quetta.ffmpeg.FFmpegBridge");
            Method exec = bridge.getMethod("executeForResult", String[].class, CancellationSignal.class);
            Object result = exec.invoke(null, cmd.toArray(new String[0]), signal);
            int exitCode = -1;
            String output = "";
            if (result != null) {
                Field fCode = result.getClass().getDeclaredField("exitCode");
                fCode.setAccessible(true);
                exitCode = fCode.getInt(result);
                Field fOut = result.getClass().getDeclaredField("output");
                fOut.setAccessible(true);
                Object o = fOut.get(result);
                if (o != null) output = o.toString();
            }
            if (exitCode == 0 && outFile.exists() && outFile.length() > 0L) {
                long mb = Math.max(1L, outFile.length() / (1024L * 1024L));
                cb.onDone(true, outFile, "Done! Saved " + mb + " MB to " + outFile.getParentFile().getName());
            } else {
                String tail = output.length() > 140 ? output.substring(output.length() - 140) : output;
                cb.onDone(false, null, "FFmpeg exited " + exitCode + (tail.isEmpty() ? "" : ": " + tail));
            }
        } catch (Throwable t) {
            cb.onDone(false, null, "Trim failed: " + t.getMessage());
        }
    }

    private static int probeDurationSeconds(String url, String referrer, String cookie, String ua) {
        if (url.toLowerCase(Locale.US).contains(".m3u8")) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                if (referrer != null && !referrer.isEmpty()) conn.setRequestProperty("Referer", referrer);
                if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
                if (ua != null && !ua.isEmpty()) conn.setRequestProperty("User-Agent", ua);
                double sum = 0.0;
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (line.startsWith("#EXTINF:")) {
                            int comma = line.indexOf(',');
                            String num = comma > 8 ? line.substring(8, comma) : line.substring(8);
                            try {
                                sum += Double.parseDouble(num.trim());
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
                if (sum > 1.0) return (int) Math.round(sum);
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            Map<String, String> h = new HashMap<>();
            if (referrer != null && !referrer.isEmpty()) h.put("Referer", referrer);
            if (cookie != null && !cookie.isEmpty()) h.put("Cookie", cookie);
            if (ua != null && !ua.isEmpty()) h.put("User-Agent", ua);
            mmr.setDataSource(url, h);
            String dur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (dur != null) return (int) (Long.parseLong(dur) / 1000L);
        } catch (Throwable ignored) {
        } finally {
            try { mmr.release(); } catch (Throwable ignored) {}
        }
        return -1;
    }

    private static void applyPreset(RangeSliderView slider, EditText startEdit, EditText endEdit, TextView label, int s, int e, int total) {
        int safeTotal = Math.max(1, total);
        slider.setRange(s / (float) safeTotal, e / (float) safeTotal);
        startEdit.setText(formatSec(s));
        endEdit.setText(formatSec(e));
        label.setText(formatSec(s) + "  \u2192  " + formatSec(e) + "  (" + formatDuration(Math.max(0, e - s)) + ")");
    }

    private static EditText makeInput(Context ctx, String text, String hint, int fg, int hintFg, boolean dark, float d) {
        EditText et = new EditText(ctx);
        et.setText(text);
        et.setHint(hint);
        et.setTextColor(fg);
        et.setHintTextColor(hintFg);
        et.setTextSize(13.5f);
        et.setSingleLine(true);
        et.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(14 * d);
        bg.setColor(dark ? 0x33FFFFFF : 0x66FFFFFF);
        bg.setStroke(Math.max(1, (int) d), dark ? 0x44FFFFFF : 0x99FFFFFF);
        et.setBackground(bg);
        et.setPadding((int) (10 * d), (int) (8 * d), (int) (10 * d), (int) (8 * d));
        return et;
    }

    private static Button makeChip(Context ctx, String label, boolean dark, float d) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12.5f);
        b.setTextColor(dark ? 0xFFF2F6FF : 0xFF141B2D);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(14 * d);
        bg.setColor(dark ? 0x28FFFFFF : 0x88FFFFFF);
        bg.setStroke(Math.max(1, (int) d), dark ? 0x44FFFFFF : 0xAAFFFFFF);
        b.setBackground(bg);
        return b;
    }

    static String formatSec(int sec) {
        int s = Math.max(0, sec);
        int h = s / 3600;
        int m = (s % 3600) / 60;
        int r = s % 60;
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, r);
    }

    private static String formatDuration(int sec) {
        int m = sec / 60;
        int r = sec % 60;
        return m + "m " + String.format(Locale.US, "%02d", r) + "s";
    }

    static int parseTime(String text) {
        if (text == null) return -1;
        String[] parts = text.trim().split(":");
        try {
            if (parts.length == 3) {
                return Integer.parseInt(parts[0]) * 3600 + Integer.parseInt(parts[1]) * 60 + Integer.parseInt(parts[2]);
            } else if (parts.length == 2) {
                return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
            } else if (parts.length == 1) {
                return Integer.parseInt(parts[0]);
            }
        } catch (NumberFormatException ignored) {
        }
        return -1;
    }

    /** WhatsApp-style dual-handle timeline trim slider. */
    private static final class RangeSliderView extends View {
        interface Listener {
            void onChanged(float start, float end);
        }

        private final boolean dark;
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private float start = 0f;
        private float end = 0.25f;
        private int dragging = 0; // 0=none, 1=start, 2=end
        private Listener listener;

        RangeSliderView(Context ctx, boolean dark) {
            super(ctx);
            this.dark = dark;
        }

        void setListener(Listener l) {
            this.listener = l;
        }

        void setRange(float s, float e) {
            start = Math.max(0f, Math.min(0.98f, s));
            end = Math.max(start + 0.01f, Math.min(1f, e));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            float pad = 16 * d;
            float trackW = Math.max(1f, getWidth() - pad * 2f);
            float h = getHeight();
            float barH = 28 * d;
            float top = (h - barH) * 0.5f;
            float bot = top + barH;

            trackPaint.setColor(dark ? 0x33FFFFFF : 0x26000000);
            rect.set(pad, top, pad + trackW, bot);
            canvas.drawRoundRect(rect, 10 * d, 10 * d, trackPaint);

            float sx = pad + start * trackW;
            float ex = pad + end * trackW;
            selPaint.setColor(0x553B82F6);
            rect.set(sx, top, ex, bot);
            canvas.drawRoundRect(rect, 8 * d, 8 * d, selPaint);

            selPaint.setStyle(Paint.Style.STROKE);
            selPaint.setStrokeWidth(2.5f * d);
            selPaint.setColor(0xFF60A5FA);
            canvas.drawRoundRect(rect, 8 * d, 8 * d, selPaint);
            selPaint.setStyle(Paint.Style.FILL);

            handlePaint.setColor(0xFFFFFFFF);
            canvas.drawRoundRect(sx - 6 * d, top - 3 * d, sx + 6 * d, bot + 3 * d, 6 * d, 6 * d, handlePaint);
            canvas.drawRoundRect(ex - 6 * d, top - 3 * d, ex + 6 * d, bot + 3 * d, 6 * d, 6 * d, handlePaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            float d = getResources().getDisplayMetrics().density;
            float pad = 16 * d;
            float trackW = Math.max(1f, getWidth() - pad * 2f);
            float frac = Math.max(0f, Math.min(1f, (ev.getX() - pad) / trackW));
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = Math.abs(frac - start) <= Math.abs(frac - end) ? 1 : 2;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    // fall through
                case MotionEvent.ACTION_MOVE:
                    if (dragging == 1) {
                        start = Math.min(frac, end - 0.01f);
                    } else if (dragging == 2) {
                        end = Math.max(frac, start + 0.01f);
                    }
                    invalidate();
                    if (listener != null) listener.onChanged(start, end);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = 0;
                    return true;
                default:
                    return false;
            }
        }
    }
}
