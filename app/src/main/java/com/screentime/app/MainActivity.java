package com.screentime.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BG = 0xFFF4F7F6, WHITE = 0xFFFFFFFF, INK = 0xFF172A27,
            MUTED = 0xFF60736E, LINE = 0xFFE1E9E6, ACCENT = 0xFF176C60, SOFT = 0xFFE2F1ED;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private WebsiteStore websiteStore;
    private LinearLayout content, tabBar;
    private int tab = 1, days = 1, request = 0;
    private boolean syncing = false;
    private String cloudMessage = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(WebsiteTrackingService.PREFS, MODE_PRIVATE);
        websiteStore = new WebsiteStore(this);
        if (state != null) { tab = state.getInt("tab", 1); days = state.getInt("days", 1); }
        LinearLayout screen = column();
        screen.setBackgroundColor(BG);
        setContentView(screen);
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = column();
        content.setPadding(dp(20), dp(22), dp(20), dp(20));
        scroll.addView(content);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        tabBar = row();
        tabBar.setPadding(dp(12), dp(8), dp(12), dp(10));
        tabBar.setBackgroundColor(WHITE);
        screen.addView(tabBar, new LinearLayout.LayoutParams(-1, -2));
    }

    @Override protected void onResume() { super.onResume(); if (content != null) show(); }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tab", tab); out.putInt("days", days); super.onSaveInstanceState(out);
    }
    @Override protected void onDestroy() {
        request++;
        io.execute(() -> websiteStore.close());
        io.shutdown();
        super.onDestroy();
    }

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setLineSpacing(dp(2), 1);
        return t;
    }
    private GradientDrawable bg(int color, int corner) {
        GradientDrawable b = new GradientDrawable(); b.setColor(color); b.setCornerRadius(dp(corner)); return b;
    }
    private void add(LinearLayout parent, View view, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top); parent.addView(view, lp);
    }
    private LinearLayout card() {
        LinearLayout l = column();
        l.setBackground(bg(WHITE, 18)); l.setPadding(dp(16), dp(15), dp(16), dp(15));
        return l;
    }
    private TextView action(String label, boolean prominent, Runnable callback) {
        TextView b = text(label, 14, prominent ? WHITE : ACCENT, true);
        b.setGravity(Gravity.CENTER); b.setMinHeight(dp(48));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setBackground(bg(prominent ? ACCENT : SOFT, 12));
        b.setFocusable(true); b.setOnClickListener(v -> callback.run());
        return b;
    }

    private void nav() {
        tabBar.removeAllViews();
        String[] labels = {"Apps", "Websites", "Settings"};
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            TextView item = text(labels[i], 14, tab == i ? ACCENT : MUTED, tab == i);
            item.setGravity(Gravity.CENTER); item.setMinHeight(dp(48));
            if (tab == i) item.setBackground(bg(SOFT, 12));
            item.setOnClickListener(v -> { tab = index; show(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMargins(dp(3),0,dp(3),0);
            tabBar.addView(item, p);
        }
    }

    private boolean websiteServiceEnabled() {
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        if (manager == null) return false;
        ComponentName target = new ComponentName(this, WebsiteTrackingService.class);
        for (AccessibilityServiceInfo info : manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
            if (target.equals(ComponentName.unflattenFromString(info.getId()))) return true;
        }
        return false;
    }

    private void show() {
        int generation = ++request;
        nav(); content.removeAllViews();
        add(content, text("ScreenTime", 16, ACCENT, true), 0);
        add(content, text(tab == 0 ? "App activity" : tab == 1 ? "Website activity" : "Settings", 30, INK, true), 5);
        if (tab == 2) { settings(); return; }

        LinearLayout dateRow = row();
        String[] range = {"Today", "7 days", "30 days"}; int[] lengths = {1, 7, 30};
        for (int i = 0; i < range.length; i++) {
            final int length = lengths[i];
            TextView pill = text(range[i], 13, days == length ? WHITE : MUTED, true);
            pill.setGravity(Gravity.CENTER); pill.setMinHeight(dp(44));
            pill.setBackground(bg(days == length ? ACCENT : WHITE, 12));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMargins(dp(2),0,dp(2),0);
            dateRow.addView(pill, p); pill.setOnClickListener(v -> { days = length; show(); });
        }
        add(content, dateRow, 18);

        boolean web = tab == 1;
        if (!web && !UsageReader.hasAccess(this)) {
            LinearLayout box = card();
            add(box, text("Enable usage access", 18, INK, true), 0);
            add(box, text("Android needs to allow ScreenTime to read foreground app events.", 14, MUTED, false), 8);
            add(box, action("Open usage access settings", true, () -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))), 14);
            add(content, box, 18);
            return;
        }
        if (web && (!prefs.getBoolean(WebsiteTrackingService.WEB_ENABLED, false) || !websiteServiceEnabled())) {
            LinearLayout box = card();
            add(box, text("Website tracking is off", 18, INK, true), 0);
            add(box, text("Enable optional Chrome tracking in settings. Only visible website domains are stored.", 14, MUTED, false), 7);
            add(box, action("Set up website tracking", true, () -> { tab = 2; show(); }), 12);
            add(content, box, 18);
        }
        ProgressBar loading = new ProgressBar(this);
        add(content, loading, 22);
        final long to = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        final long from = LocalDate.now(zone).minusDays(days - 1).atStartOfDay(zone).toInstant().toEpochMilli();
        io.execute(() -> {
            try {
                Map<String, Long> result = web ? websiteStore.totals(from, to) : UsageReader.totals(this, from, to);
                runOnUiThread(() -> {
                    if (generation != request || isFinishing() || isDestroyed()) return;
                    content.removeView(loading);
                    renderTotals(result, web, days);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (generation != request || isFinishing() || isDestroyed()) return;
                    content.removeView(loading);
                    add(content, text("Activity could not be loaded. Check permissions and try again.", 14, MUTED, false), 16);
                    add(content, action("Retry", false, this::show), 10);
                });
            }
        });
    }

    private static String duration(long millis) {
        long mins = millis / 60_000L;
        if (mins == 0 && millis > 0) return "<1m";
        return mins < 60 ? mins + "m" : (mins / 60) + "h " + (mins % 60) + "m";
    }

    private String appLabel(String pkg) {
        try {
            ApplicationInfo info = getPackageManager().getApplicationInfo(pkg, 0);
            return getPackageManager().getApplicationLabel(info).toString();
        } catch (Exception ignored) { return pkg; }
    }

    private void renderTotals(Map<String, Long> totals, boolean web, int range) {
        String type = web ? "websites" : "apps";
        long total = 0;
        EnumMap<ActivityCategory, Long> breakdown = new EnumMap<>(ActivityCategory.class);
        for (ActivityCategory cat : ActivityCategory.values()) breakdown.put(cat, 0L);
        for (Map.Entry<String, Long> e : totals.entrySet()) {
            total += e.getValue();
            ActivityCategory cat = CloudSync.category(prefs, type, e.getKey());
            breakdown.put(cat, breakdown.get(cat) + e.getValue());
        }
        LinearLayout summary = card();
        add(summary, text(web ? "Observed website time" : "Observed foreground time", 14, MUTED, false), 0);
        add(summary, text(duration(total), 42, INK, true), 6);
        String count = totals.size() + (web ? " websites" : " apps");
        add(summary, text(count + "  ·  " + (range == 1 ? "Today" : "Last " + range + " days"), 14, MUTED, false), 2);
        if (total > 0) {
            LinearLayout bar = row(); bar.setBackground(bg(LINE, 6)); bar.setClipToOutline(true);
            for (ActivityCategory cat : ActivityCategory.values()) if (breakdown.get(cat) > 0) {
                View segment = new View(this); segment.setBackgroundColor(cat.color);
                bar.addView(segment, new LinearLayout.LayoutParams(0, dp(12), (float) (long) breakdown.get(cat)));
            }
            add(summary, bar, 18);
        }
        for (ActivityCategory cat : ActivityCategory.values()) {
            LinearLayout legend = row();
            View dot = new View(this); dot.setBackground(bg(cat.color, 5));
            legend.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));
            TextView label = text(cat.label, 13, MUTED, false);
            LinearLayout.LayoutParams labelP = new LinearLayout.LayoutParams(0, -2, 1);
            labelP.leftMargin = dp(8); legend.addView(label, labelP);
            legend.addView(text(duration(breakdown.get(cat)), 13, INK, true));
            add(summary, legend, 9);
        }
        add(content, summary, 18);
        add(content, text(web ? "Websites" : "Apps", 21, INK, true), 25);

        if (totals.isEmpty()) {
            add(content, text("No observed activity in this period.", 14, MUTED, false), 12);
        } else {
            List<Map.Entry<String, Long>> entries = new ArrayList<>(totals.entrySet());
            entries.sort((a,b) -> {
                int difference = Long.compare(b.getValue(), a.getValue());
                return difference == 0 ? a.getKey().compareTo(b.getKey()) : difference;
            });
            LinearLayout list = card();
            for (int i = 0; i < entries.size(); i++) {
                Map.Entry<String, Long> item = entries.get(i);
                String key = item.getKey(), label = web ? key : appLabel(key);
                ActivityCategory category = CloudSync.category(prefs, type, key);
                if (i > 0) {
                    View rule = new View(this); rule.setBackgroundColor(LINE);
                    LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, dp(1)); line.topMargin = dp(12);
                    list.addView(rule, line);
                }
                LinearLayout itemRow = row();
                LinearLayout names = column();
                TextView title = text(label, 15, INK, true); title.setMaxLines(2);
                add(names, title, 0); add(names, text(category.label + "  ·  Edit", 12, category.color, false), 3);
                itemRow.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
                itemRow.addView(text(duration(item.getValue()), 15, INK, true));
                itemRow.setMinimumHeight(dp(50));
                itemRow.setOnClickListener(v -> editCategory(type, key, label));
                add(list, itemRow, i > 0 ? 7 : 0);
                FrameLayout background = new FrameLayout(this); background.setBackground(bg(LINE, 3)); background.setClipToOutline(true);
                View bar = new View(this); bar.setBackgroundColor(category.color);
                background.addView(bar, new FrameLayout.LayoutParams(1, -1));
                float share = total > 0 ? (float) item.getValue() / total : 0;
                background.post(() -> { FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) bar.getLayoutParams();
                    p.width = Math.max(dp(2), Math.round(background.getWidth() * share)); bar.setLayoutParams(p); });
                LinearLayout.LayoutParams progress = new LinearLayout.LayoutParams(-1, dp(4)); progress.topMargin = dp(5);
                list.addView(background, progress);
            }
            add(content, list, 12);
        }
        add(content, text(web
                ? "Chrome only. Hidden address bars, unsupported pages and unknown intervals are omitted. Website time overlaps app time; do not add the totals."
                : "Estimated from available Android usage events. Older periods may be incomplete; simultaneous apps are not counted twice.",
                12, MUTED, false), 18);
        add(content, action("Refresh", false, this::show), 14);
    }

    private void editCategory(String type, String key, String label) {
        ActivityCategory[] cats = ActivityCategory.values();
        String[] labels = new String[cats.length];
        for (int i=0; i<cats.length; i++) labels[i]=cats[i].label;
        new AlertDialog.Builder(this).setTitle(label)
                .setSingleChoiceItems(labels, CloudSync.category(prefs, type, key).ordinal(), (dialog, which) -> {
                    prefs.edit().putString("category:" + type + ":" + key, cats[which].name()).apply();
                    dialog.dismiss(); show();
                }).setNegativeButton("Cancel", null).show();
    }

    private void settings() {
        boolean usage = UsageReader.hasAccess(this);
        boolean requested = prefs.getBoolean(WebsiteTrackingService.WEB_ENABLED, false);
        boolean service = websiteServiceEnabled();

        LinearLayout permissions = card();
        add(permissions, text("Tracking", 19, INK, true), 0);
        add(permissions, text("App usage access: " + (usage ? "Enabled" : "Not enabled"), 14, MUTED, false), 10);
        add(permissions, action("Manage app usage access", !usage, () -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))), 9);
        add(permissions, text("Website tracking: " + (requested && service ? "Enabled" : "Off"), 14, MUTED, false), 20);
        add(permissions, text("Optional Chrome tracking saves visible domains and approximate time, not full URLs, searches, passwords or page contents.", 13, MUTED, false), 5);
        add(permissions, action(requested ? "Pause website tracking" : "Enable website tracking", !requested, () -> {
            if (requested) { prefs.edit().putBoolean(WebsiteTrackingService.WEB_ENABLED, false).apply(); show(); }
            else showConsent();
        }), 10);
        add(permissions, action("Open accessibility settings", false, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))), 8);
        add(content, permissions, 17);

        LinearLayout cloud = card();
        add(cloud, text("Firebase", 19, INK, true), 0);
        if (!CloudSync.configured(this)) {
            add(cloud, text("Not configured", 15, MUTED, true), 9);
            add(cloud, text("The app works offline. Add your Firebase configuration to the Android project to enable private cloud storage.", 13, MUTED, false), 7);
        } else {
            FirebaseUser user = CloudSync.user(this);
            add(cloud, text(user == null ? "Not signed in" : "Signed in as " + (user.getEmail() == null ? "owner" : user.getEmail()), 14, INK, false), 10);
            if (user == null) add(cloud, action("Sign in to Firebase", true, this::signIn), 12);
            else {
                add(cloud, text("Only an explicit sync uploads today's observed app and website totals. Existing website sessions remain local.", 13, MUTED, false), 7);
                TextView sync = action(syncing ? "Syncing…" : "Sync today", true, this::syncToday);
                sync.setEnabled(!syncing);
                add(cloud, sync, 12);
                add(cloud, action("Sign out", false, () -> { if (!syncing) { FirebaseAuth.getInstance().signOut(); cloudMessage = ""; show(); } }), 8);
            }
        }
        if (!cloudMessage.isEmpty()) add(cloud, text(cloudMessage, 13, MUTED, false), 8);
        add(content, cloud, 14);
        add(content, text("ScreenTime 0.1.0", 12, MUTED, false), 22);
    }

    private void showConsent() {
        new AlertDialog.Builder(this).setTitle("Enable website tracking?")
                .setMessage("ScreenTime will inspect Chrome's visible address bar using Android Accessibility. It records domain names and estimated durations only. Unsupported or hidden addresses are left unknown. You can pause it whenever you want.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Enable", (d, w) -> {
                    prefs.edit().putBoolean(WebsiteTrackingService.WEB_ENABLED, true).apply();
                    show(); startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }).show();
    }

    private void signIn() {
        LinearLayout form = column(); form.setPadding(dp(20), dp(8), dp(20), dp(8));
        EditText email = new EditText(this); email.setHint("Email"); email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = new EditText(this); password.setHint("Password"); password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        add(form, email, 0); add(form, password, 8);
        new AlertDialog.Builder(this).setTitle("Firebase account").setView(form).setNegativeButton("Cancel", null)
                .setPositiveButton("Sign in", (dialog, which) -> {
                    String address = email.getText().toString().trim(), secret = password.getText().toString();
                    if (address.isEmpty() || secret.isEmpty()) { cloudMessage = "Enter your email and password."; show(); return; }
                    password.setText("");
                    FirebaseAuth.getInstance().signInWithEmailAndPassword(address, secret)
                            .addOnSuccessListener(r -> { if (!isDestroyed()) { cloudMessage = "Signed in."; show(); } })
                            .addOnFailureListener(e -> { if (!isDestroyed()) { cloudMessage = "Sign-in failed. Check the owner account and Firebase configuration."; show(); } });
                }).show();
    }

    private void syncToday() {
        if (syncing || CloudSync.user(this) == null) return;
        if (!UsageReader.hasAccess(this)) { cloudMessage = "Enable app usage access before syncing."; show(); return; }
        syncing = true; cloudMessage = ""; show();
        ZoneId zone = ZoneId.systemDefault();
        LocalDate date = LocalDate.now(zone);
        long start = date.atStartOfDay(zone).toInstant().toEpochMilli(), end = System.currentTimeMillis();
        io.execute(() -> {
            try {
                Map<String, Long> apps = UsageReader.totals(this, start, end);
                Map<String, Long> websites = websiteStore.totals(start, end);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    CloudSync.uploadDay(this, date.toString(), zone.getId(), start, end, apps, websites,
                            (success, message) -> {
                                if (!isDestroyed()) { syncing = false; cloudMessage = message; show(); }
                            });
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isDestroyed()) { syncing = false; cloudMessage = "Activity could not be loaded for sync."; show(); }
                });
            }
        });
    }
}
