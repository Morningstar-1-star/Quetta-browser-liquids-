package app.quetta.extension;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;

/**
 * Installs the bundled official uBlock Origin CRX (gorhill/uBlock v1.78.2) via Quetta's own
 * CloakBridgeImpl.preInstallExtension(Context, String, String) on a background thread.
 *
 * Replaces Quetta's bundled q30_from_quetta.crx / q30_from_translator.crx loader in Ltv4;->run().
 */
public final class UBlockInstaller {
    public static final String UBLOCK_ASSET_NAME = "ublock_origin.crx";
    // Computed directly from uBlock0_1.78.2.chromium.crx CRX3 signed header data.
    public static final String UBLOCK_EXT_ID = "fkgkibajhfbepljeaefdnfnegdcjomkh";
    public static final String UBLOCK_VERSION = "1.78.2";

    private static volatile boolean sRunning = false;

    private UBlockInstaller() {
    }

    public static void installIfNeeded(final Context context) {
        if (context == null || sRunning) return;
        final Context app = context.getApplicationContext();
        String installed = LiquidPrefs.getInstalledUBlockVersion(app);
        if (UBLOCK_VERSION.equals(installed)) {
            return;
        }
        sRunning = true;
        new Thread(() -> {
            try {
                boolean ok = extractAndInstall(app);
                if (ok) {
                    LiquidPrefs.setInstalledUBlockVersion(app, UBLOCK_VERSION);
                    toast(app, "uBlock Origin " + UBLOCK_VERSION + " queued for install");
                }
            } catch (Throwable t) {
                toast(app, "uBlock install skipped: " + t.getMessage());
            } finally {
                sRunning = false;
            }
        }, "QuettaLiquid-uBO").start();
    }

    public static void forceReinstall(final Context context) {
        if (context == null) return;
        LiquidPrefs.setInstalledUBlockVersion(context, "");
        installIfNeeded(context);
    }

    private static boolean extractAndInstall(Context app) throws Exception {
        File dir = new File(app.getFilesDir(), "extensions");
        if (!dir.exists() && !dir.mkdirs()) {
            return false;
        }
        File outFile = new File(dir, UBLOCK_ASSET_NAME);

        // Try dedicated ublock_origin.crx first, fall back to overwritten q30_from_quetta.crx slot.
        InputStream opened;
        try {
            opened = app.getAssets().open(UBLOCK_ASSET_NAME);
        } catch (Exception ignored) {
            opened = app.getAssets().open("q30_from_quetta.crx");
        }
        try (InputStream in = opened;
             FileOutputStream out = new FileOutputStream(outFile)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        }

        if (outFile.length() < 1024L) {
            return false;
        }

        // Invoke org.chromium.chrome.browser.CloakBridgeImpl.getInstance().preInstallExtension(...)
        Class<?> bridgeCls = Class.forName("org.chromium.chrome.browser.CloakBridgeImpl");
        Method getInstance = bridgeCls.getMethod("getInstance");
        Object bridge = getInstance.invoke(null);
        if (bridge == null) {
            return false;
        }
        Method preInstall = bridge.getClass().getMethod(
                "preInstallExtension", Context.class, String.class, String.class
        );
        preInstall.invoke(bridge, app, UBLOCK_EXT_ID, outFile.getAbsolutePath());
        return true;
    }

    private static void toast(final Context ctx, final String msg) {
        new Handler(Looper.getMainLooper()).post(
                () -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        );
    }
}
