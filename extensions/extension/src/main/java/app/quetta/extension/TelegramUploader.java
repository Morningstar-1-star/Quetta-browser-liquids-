package app.quetta.extension;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight zero-dependency Telegram Bot API uploader for sending saved images, clips,
 * and trimmed videos directly to the user's own Telegram channel storage.
 *
 * Security: bot token is read solely from app-private SharedPreferences and never logged.
 * Note: Telegram's standard Bot API enforces a 50 MB direct upload limit per file.
 */
public final class TelegramUploader {
    private static final long MAX_BOT_API_BYTES = 50L * 1024L * 1024L;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface Callback {
        void onComplete(boolean success, String message);
    }

    private TelegramUploader() {
    }

    public static void testConnection(final Context ctx, final String token, final String chatId, final Callback cb) {
        if (token == null || token.trim().isEmpty() || chatId == null || chatId.trim().isEmpty()) {
            if (cb != null) cb.onComplete(false, "Enter both Bot Token and Channel Chat ID.");
            return;
        }
        final String cleanToken = token.trim();
        final String cleanChat = chatId.trim();
        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                String api = "https://api.telegram.org/bot" + cleanToken
                        + "/sendMessage?chat_id=" + URLEncoder.encode(cleanChat, "UTF-8")
                        + "&text=" + URLEncoder.encode("Quetta Liquid connected successfully.", "UTF-8");
                conn = (HttpURLConnection) new URL(api).openConnection();
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(15000);
                int code = conn.getResponseCode();
                String body = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
                boolean ok = code == 200 && body.contains("\"ok\":true");
                String msg = ok ? "Connected! Check your Telegram channel." : "Telegram API error (" + code + ")";
                MAIN.post(() -> { if (cb != null) cb.onComplete(ok, msg); });
            } catch (Throwable t) {
                MAIN.post(() -> { if (cb != null) cb.onComplete(false, "Connection failed: " + t.getClass().getSimpleName()); });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public static void uploadFile(final Context ctx, final File file, final String caption, final Callback cb) {
        if (ctx == null || file == null || !file.exists()) {
            if (cb != null) cb.onComplete(false, "File not found.");
            return;
        }
        if (!LiquidPrefs.isTelegramConfigured(ctx)) {
            if (cb != null) cb.onComplete(false, "Configure Telegram in Liquid Studio first.");
            return;
        }
        if (file.length() > MAX_BOT_API_BYTES) {
            String msg = "File exceeds Telegram Bot API 50 MB limit. Trim it shorter first.";
            toast(ctx, msg);
            if (cb != null) cb.onComplete(false, msg);
            return;
        }

        final String token = LiquidPrefs.getTelegramBotToken(ctx);
        final String chatId = LiquidPrefs.getTelegramChatId(ctx);
        final String name = file.getName().toLowerCase();
        final String endpoint;
        final String field;
        if (name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".png") || name.endsWith(".webp")) {
            endpoint = "sendPhoto";
            field = "photo";
        } else if (name.endsWith(".mp4") || name.endsWith(".mov") || name.endsWith(".mkv") || name.endsWith(".webm")) {
            endpoint = "sendVideo";
            field = "video";
        } else {
            endpoint = "sendDocument";
            field = "document";
        }

        toast(ctx, "Uploading to Telegram: " + file.getName());
        EXECUTOR.execute(() -> {
            String boundary = "----QuettaLiquid" + System.currentTimeMillis();
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://api.telegram.org/bot" + token + "/" + endpoint);
                conn = (HttpURLConnection) url.openConnection();
                conn.setDoOutput(true);
                conn.setDoInput(true);
                conn.setUseCaches(false);
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(120000);
                conn.setChunkedStreamingMode(65536);
                conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                try (DataOutputStream out = new DataOutputStream(conn.getOutputStream())) {
                    writeFormField(out, boundary, "chat_id", chatId);
                    if (caption != null && !caption.isEmpty()) {
                        writeFormField(out, boundary, "caption", caption);
                    }
                    out.writeBytes("--" + boundary + "\r\n");
                    out.writeBytes("Content-Disposition: form-data; name=\"" + field + "\"; filename=\"" + sanitizeFileName(file.getName()) + "\"\r\n");
                    out.writeBytes("Content-Type: application/octet-stream\r\n\r\n");

                    try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(file))) {
                        byte[] buf = new byte[32768];
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                        }
                    }
                    out.writeBytes("\r\n--" + boundary + "--\r\n");
                    out.flush();
                }

                int code = conn.getResponseCode();
                String body = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
                boolean ok = code == 200 && body.contains("\"ok\":true");
                String msg = ok ? "Saved to Telegram channel!" : "Telegram upload failed (" + code + ")";
                toast(ctx, msg);
                MAIN.post(() -> { if (cb != null) cb.onComplete(ok, msg); });
            } catch (Throwable t) {
                String msg = "Telegram upload error: " + t.getClass().getSimpleName();
                toast(ctx, msg);
                MAIN.post(() -> { if (cb != null) cb.onComplete(false, msg); });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    public static void sendTextOrUrl(final Context ctx, final String text, final Callback cb) {
        if (!LiquidPrefs.isTelegramConfigured(ctx) || text == null || text.trim().isEmpty()) {
            if (cb != null) cb.onComplete(false, "Telegram not configured or empty URL.");
            return;
        }
        final String token = LiquidPrefs.getTelegramBotToken(ctx);
        final String chatId = LiquidPrefs.getTelegramChatId(ctx);
        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                String api = "https://api.telegram.org/bot" + token
                        + "/sendMessage?chat_id=" + URLEncoder.encode(chatId, "UTF-8")
                        + "&text=" + URLEncoder.encode(text.trim(), "UTF-8");
                conn = (HttpURLConnection) new URL(api).openConnection();
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(15000);
                int code = conn.getResponseCode();
                String body = readStream(code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream());
                boolean ok = code == 200 && body.contains("\"ok\":true");
                String msg = ok ? "Sent link to Telegram!" : "Telegram error (" + code + ")";
                toast(ctx, msg);
                MAIN.post(() -> { if (cb != null) cb.onComplete(ok, msg); });
            } catch (Throwable t) {
                MAIN.post(() -> { if (cb != null) cb.onComplete(false, "Send failed: " + t.getClass().getSimpleName()); });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static void writeFormField(DataOutputStream out, String boundary, String name, String value) throws Exception {
        out.writeBytes("--" + boundary + "\r\n");
        out.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n");
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.writeBytes("\r\n");
    }

    private static String sanitizeFileName(String s) {
        return s.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String readStream(InputStream in) throws Exception {
        if (in == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return bos.toString("UTF-8");
    }

    private static void toast(final Context ctx, final String msg) {
        MAIN.post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show());
    }
}
