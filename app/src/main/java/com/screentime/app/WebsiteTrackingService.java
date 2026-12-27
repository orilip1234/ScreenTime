package com.screentime.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** User-enabled, Chrome-only observation of the address bar. No page-content traversal. */
public final class WebsiteTrackingService extends AccessibilityService {
    static final String PREFS = "screen_time";
    static final String WEB_ENABLED = "website_tracking_enabled";
    private static final String CHROME = "com.android.chrome";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private WebsiteStore store;
    private WebsiteSampler sampler;
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            try {
                if (sampler != null) sampler.observe(observeDomain(), System.currentTimeMillis(), SystemClock.elapsedRealtime());
            } catch (RuntimeException ignored) {
                if (sampler != null) sampler.reset();
            } finally {
                handler.postDelayed(this, 2000L);
            }
        }
    };

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        store = new WebsiteStore(this);
        sampler = new WebsiteSampler((domain, start, end) -> writer.execute(() -> {
            if (getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(WEB_ENABLED, false))
                store.append(domain, start, end);
        }));
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    private String observeDomain() {
        if (!getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(WEB_ENABLED, false)) return null;
        PowerManager power = getSystemService(PowerManager.class);
        KeyguardManager lock = getSystemService(KeyguardManager.class);
        if (power == null || !power.isInteractive() || (lock != null && lock.isKeyguardLocked())) return null;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return null;
        try {
            if (!CHROME.contentEquals(root.getPackageName() == null ? "" : root.getPackageName())) return null;
            List<AccessibilityNodeInfo> bars = root.findAccessibilityNodeInfosByViewId(CHROME + ":id/url_bar");
            try {
                for (AccessibilityNodeInfo bar : bars) {
                    // While typing, the URL bar can contain searches or partial uncommitted addresses.
                    if (bar.isVisibleToUser() && !bar.isFocused() && !bar.isPassword()
                            && bar.getText() != null) {
                        return DomainParser.fromAddress(bar.getText().toString());
                    }
                }
                return null; // No accessible address: do not infer a domain.
            } finally { for (AccessibilityNodeInfo bar : bars) bar.recycle(); }
        } finally { root.recycle(); }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        // Polling provides consistent samples; events do not read text or page content.
    }
    @Override public void onInterrupt() { if (sampler != null) sampler.reset(); }
    @Override public void onDestroy() {
        handler.removeCallbacks(ticker);
        if (sampler != null) sampler.reset();
        // Serialized after the final queued append; no DB use after close.
        if (store != null) writer.execute(() -> store.close());
        writer.shutdown();
        super.onDestroy();
    }
}
