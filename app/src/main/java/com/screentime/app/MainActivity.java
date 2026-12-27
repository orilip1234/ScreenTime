package com.screentime.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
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
    private static final String CHROME = "com.android.chrome";
    private static final int APPS = 0, CHROME_DETAIL = 1, SETTINGS = 2;
    private LinearLayout content, tabBar, header;
    private ScrollView scroll;
    private AppIdentity identity;
    private int tab = APPS, days = 1, request = 0;
    private String appQuery = "", siteQuery = "";
    private boolean syncing = false;
    private String cloudMessage = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(WebsiteTrackingService.PREFS, MODE_PRIVATE);
        websiteStore = new WebsiteStore(this);
        identity = new AppIdentity(this);
        if (state != null) { tab = state.getInt("tab", APPS); days = state.getInt("days", 1); }
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        LinearLayout screen = column();
        screen.setBackgroundColor(BG);
        screen.setFocusableInTouchMode(true);
        setContentView(screen);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        screen.requestFocus();
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        header = row();
        header.setPadding(dp(20), dp(12), dp(20), dp(10));
        header.setBackgroundColor(BG);
        screen.addView(header, new LinearLayout.LayoutParams(-1, -2));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = column();
        content.setPadding(dp(20), dp(4), dp(20), dp(20));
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
        String[] labels = {"Activity", "Settings"};
        for (int i = 0; i < labels.length; i++) {
            int index = i == 0 ? APPS : SETTINGS;
            boolean selected = index == APPS ? tab != SETTINGS : tab == SETTINGS;
            TextView item = text(labels[i], 14, selected ? ACCENT : MUTED, selected);
            item.setGravity(Gravity.CENTER); item.setMinHeight(dp(48));
            if (selected) item.setBackground(bg(SOFT, 12));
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

    @Override public void onBackPressed() {
        if (tab != APPS) { tab = APPS; show(); }
        else super.onBackPressed();
    }

    private void show() {
        int generation = ++request;
        nav(); content.removeAllViews(); header.removeAllViews();
        scroll.scrollTo(0, 0);
        content.setFocusableInTouchMode(true);
        content.requestFocus();
        if (tab == CHROME_DETAIL) {
            TextView back = action("‹", false, () -> { tab = APPS; show(); });
            back.setContentDescription("Back to app activity");
            header.addView(back, new LinearLayout.LayoutParams(dp(48), -2));
            TextView heading = text("Chrome", 28, INK, true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.leftMargin = dp(12); header.addView(heading, p);
        } else {
            header.addView(text(tab == SETTINGS ? "Settings" : "Activity", 30, INK, true),
                    new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (tab == SETTINGS) { settings(); return; }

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
        add(content, dateRow, 5);

        final boolean detail = tab == CHROME_DETAIL;
        final boolean usageEnabled = UsageReader.hasAccess(this);
        if (!usageEnabled && !detail) {
            LinearLayout box = card();
            add(box, text("Enable usage access", 18, INK, true), 0);
            add(box, action("Open usage access settings", true, () -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))), 12);
            add(content, box, 14);
        }
        if (detail && (!prefs.getBoolean(WebsiteTrackingService.WEB_ENABLED, false) || !websiteServiceEnabled())) {
            LinearLayout box = card();
            add(box, text("Website tracking is off", 18, INK, true), 0);
            add(box, action("Set up website tracking", true, () -> { tab = SETTINGS; show(); }), 10);
            add(content, box, 14);
        }
        ProgressBar loading = new ProgressBar(this);
        add(content, loading, 22);
        final long to = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        final long from = LocalDate.now(zone).minusDays(days - 1).atStartOfDay(zone).toInstant().toEpochMilli();
        io.execute(() -> {
            Map<String, Long> apps = null, sites = null;
            if (usageEnabled) {
                try { apps = UsageReader.totals(this, from, to); }
                catch (Exception ignored) {}
            }
            try { sites = websiteStore.totals(from, to); }
            catch (Exception ignored) {}
            Map<String, Long> appResult = apps, siteResult = sites;
            runOnUiThread(() -> {
                if (generation != request || isFinishing() || isDestroyed()) return;
                content.removeView(loading);
                if (detail) renderChrome(appResult, siteResult);
                else renderApps(appResult, siteResult);
            });
        });
    }

    private static String duration(long millis) {
        long mins = millis / 60_000L;
        if (mins == 0 && millis > 0) return Math.max(1, millis / 1000L) + "s";
        return mins < 60 ? mins + "m" : (mins / 60) + "h " + (mins % 60) + "m";
    }

    private static long sum(Map<String, Long> values) {
        long total = 0;
        if (values != null) for (long value : values.values()) total += value;
        return total;
    }

    private void categoryBreakdown(LinearLayout target, Map<String, Long> values, String type) {
        EnumMap<ActivityCategory, Long> breakdown = new EnumMap<>(ActivityCategory.class);
        for (ActivityCategory cat : ActivityCategory.values()) breakdown.put(cat, 0L);
        long total = sum(values);
        for (Map.Entry<String, Long> e : values.entrySet()) {
            ActivityCategory cat = CloudSync.category(prefs, type, e.getKey());
            breakdown.put(cat, breakdown.get(cat) + e.getValue());
        }
        if (total > 0) {
            LinearLayout bar = row(); bar.setBackground(bg(LINE, 6)); bar.setClipToOutline(true);
            for (ActivityCategory cat : ActivityCategory.values()) if (breakdown.get(cat) > 0) {
                View segment = new View(this); segment.setBackgroundColor(cat.color);
                bar.addView(segment, new LinearLayout.LayoutParams(0, dp(12), (float) (long) breakdown.get(cat)));
            }
            add(target, bar, 16);
        }
        for (ActivityCategory cat : ActivityCategory.values()) {
            LinearLayout legend = row();
            View dot = new View(this); dot.setBackground(bg(cat.color, 5));
            legend.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));
            TextView label = text(cat.label, 13, MUTED, false);
            LinearLayout.LayoutParams labelP = new LinearLayout.LayoutParams(0, -2, 1);
            labelP.leftMargin = dp(8); legend.addView(label, labelP);
            legend.addView(text(duration(breakdown.get(cat)), 13, INK, true));
            add(target, legend, 8);
        }
    }

    private void renderApps(Map<String, Long> apps, Map<String, Long> sites) {
        if (apps != null) {
            LinearLayout summary = card();
            add(summary, text("Observed screen time", 14, MUTED, false), 0);
            add(summary, text(duration(sum(apps)), 40, INK, true), 6);
            add(summary, text(apps.size() + " apps  ·  " + (days == 1 ? "Today" : "Last " + days + " days"), 13, MUTED, false), 2);
            categoryBreakdown(summary, apps, "apps");
            add(content, summary, 14);
        } else if (UsageReader.hasAccess(this)) {
            add(content, text("App activity could not be loaded.", 14, MUTED, false), 14);
        }
        add(content, text("Apps", 21, INK, true), 22);
        Map<String, Long> rows = new HashMap<>();
        if (apps != null) rows.putAll(apps);
        // Keep browser detail available when Android's app events are unavailable.
        rows.putIfAbsent(CHROME, 0L);
        renderList(rows, false, sites, apps == null || !apps.containsKey(CHROME));
        add(content, text("App totals include Chrome. Website activity is a breakdown, not additional screen time.", 12, MUTED, false), 16);
        add(content, action("Refresh", false, this::show), 12);
    }

    private void renderChrome(Map<String, Long> apps, Map<String, Long> sites) {
        Long chromeMs = apps == null ? null : apps.getOrDefault(CHROME, 0L);
        LinearLayout summary = card();
        add(summary, text("Chrome screen time", 14, MUTED, false), 0);
        add(summary, text(chromeMs == null ? "Unavailable" : duration(chromeMs), 38, INK, true), 6);
        if (sites != null) {
            ChromeCoverage coverage = new ChromeCoverage(chromeMs, sum(sites));
            metric(summary, "Observed websites", duration(coverage.websitesMs), ACCENT);
            if (coverage.unattributedMs != null) {
                metric(summary, "Unattributed Chrome time", duration(coverage.unattributedMs), MUTED);
                if (chromeMs > 0) {
                    FrameLayout bar = new FrameLayout(this); bar.setBackground(bg(LINE, 5)); bar.setClipToOutline(true);
                    View observed = new View(this); observed.setBackgroundColor(ACCENT);
                    bar.addView(observed, new FrameLayout.LayoutParams(0, -1));
                    float share = (float) coverage.websitesMs / chromeMs;
                    bar.post(() -> {
                        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) observed.getLayoutParams();
                        p.width = Math.round(bar.getWidth() * share); observed.setLayoutParams(p);
                    });
                    addFixed(summary, bar, 10, 12);
                    add(summary, text(Math.round(100.0 * coverage.websitesMs / chromeMs) + "% attributed", 12, MUTED, false), 6);
                }
            } else if (coverage.inconsistent) {
                add(summary, text("Website observations exceed available Chrome app time. The two sources are shown separately.", 12, MUTED, false), 9);
            }
            add(summary, action("Edit Chrome category", false, () -> editCategory("apps", CHROME, identity.label(CHROME))), 14);
        } else {
            add(summary, text("Website data is unavailable.", 14, MUTED, false), 10);
        }
        add(content, summary, 14);
        if (sites != null) {
            if (!sites.isEmpty()) {
                LinearLayout categories = card();
                add(categories, text("Website categories", 16, INK, true), 0);
                categoryBreakdown(categories, sites, "websites");
                add(content, categories, 14);
            }
            add(content, text("Websites (" + sites.size() + ")", 21, INK, true), 22);
            renderList(sites, true, null, false);
        }
        add(content, text("Chrome only. Hidden or unreadable addresses are not attributed to a website.", 12, MUTED, false), 16);
        add(content, action("Refresh", false, this::show), 12);
    }

    private void metric(LinearLayout box, String name, String value, int color) {
        LinearLayout L = row();
        L.addView(text(name, 13, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
        L.addView(text(value, 14, color, true));
        add(box, L, 12);
    }

    private void addFixed(LinearLayout parent, View view, int height, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(height)); p.topMargin = dp(top);
        parent.addView(view, p);
    }

    private void renderList(Map<String, Long> rows, boolean web, Map<String, Long> sites, boolean chromeUnknown) {
        String type = web ? "websites" : "apps";
        List<Map.Entry<String, Long>> entries = new ArrayList<>(rows.entrySet());
        entries.sort((a,b) -> {
            int difference = Long.compare(b.getValue(), a.getValue());
            return difference == 0 ? a.getKey().compareTo(b.getKey()) : difference;
        });
        Map<String, String> labels = new HashMap<>();
        for (Map.Entry<String, Long> e : entries)
            labels.put(e.getKey(), web ? e.getKey() : identity.label(e.getKey()));
        EditText search = new EditText(this);
        search.setSingleLine(); search.setTextSize(14);
        search.setHint(web ? "Search websites" : "Search apps");
        search.setContentDescription(web ? "Search websites" : "Search apps");
        search.setTextColor(INK); search.setHintTextColor(MUTED);
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setBackground(bg(WHITE, 12)); search.setText(web ? siteQuery : appQuery);
        add(content, search, 10);
        LinearLayout list = card(); add(content, list, 10);
        Runnable rebuild = () -> {
            list.removeAllViews();
            String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            long total = sum(rows);
            int shown = 0;
            for (Map.Entry<String, Long> item : entries) {
                String key = item.getKey(), label = labels.get(key);
                if (!query.isEmpty() && !label.toLowerCase(Locale.ROOT).contains(query)
                        && !key.toLowerCase(Locale.ROOT).contains(query)) continue;
                ActivityCategory category = CloudSync.category(prefs, type, key);
                if (shown++ > 0) { View rule = new View(this); rule.setBackgroundColor(LINE); addFixed(list, rule, 1, 10); }
                LinearLayout itemRow = row();
                if (!web) {
                    ImageView icon = new ImageView(this); icon.setImageDrawable(identity.icon(key));
                    icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    LinearLayout.LayoutParams iconP = new LinearLayout.LayoutParams(dp(36), dp(36)); iconP.rightMargin = dp(12);
                    itemRow.addView(icon, iconP);
                }
                LinearLayout names = column();
                TextView title = text(label, 15, INK, true); title.setMaxLines(2);
                add(names, title, 0);
                boolean chrome = !web && CHROME.equals(key);
                String sub = chrome ? (sites == null ? "Website activity" : sites.size() + " websites") + "  ·  " + category.label
                        : category.label + "  ·  Edit";
                add(names, text(sub, 12, category.color, false), 3);
                itemRow.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
                itemRow.addView(text(chrome && chromeUnknown ? "—" : duration(item.getValue()), 15, INK, true));
                if (chrome) { TextView arrow = text(" ›", 22, ACCENT, true); itemRow.addView(arrow); }
                itemRow.setMinimumHeight(dp(52));
                itemRow.setOnClickListener(v -> {
                    if (chrome) { tab = CHROME_DETAIL; siteQuery = ""; show(); }
                    else editCategory(type, key, label);
                });
                if (chrome) itemRow.setOnLongClickListener(v -> { editCategory(type, key, label); return true; });
                add(list, itemRow, shown > 1 ? 5 : 0);
                if (item.getValue() > 0 && total > 0) {
                    FrameLayout track = new FrameLayout(this); track.setBackground(bg(LINE, 3)); track.setClipToOutline(true);
                    View fill = new View(this); fill.setBackgroundColor(category.color);
                    track.addView(fill, new FrameLayout.LayoutParams(0, -1));
                    float share = (float) item.getValue() / total;
                    track.post(() -> {
                        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) fill.getLayoutParams();
                        p.width = Math.max(dp(2), Math.round(track.getWidth() * share)); fill.setLayoutParams(p);
                    });
                    addFixed(list, track, 4, 5);
                }
            }
            if (shown == 0) add(list, text(query.isEmpty() ? "No observed activity yet." : "No matching results.", 14, MUTED, false), 2);
        };
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int count, int after) {}
            public void onTextChanged(CharSequence s, int st, int before, int count) {
                if (web) siteQuery = s.toString(); else appQuery = s.toString();
                rebuild.run();
            }
            public void afterTextChanged(Editable e) {}
        });
        rebuild.run();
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
        add(permissions, text("Website tracking: " + (requested && service ? "Enabled" : requested ? "Accessibility permission needed" : "Paused"), 14, MUTED, false), 20);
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
        add(content, text("ScreenTime 0.2.0", 12, MUTED, false), 22);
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
