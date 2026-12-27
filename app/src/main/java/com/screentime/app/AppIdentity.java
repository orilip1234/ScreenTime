package com.screentime.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

/** Resolve identity dynamically for every package observed in usage events. */
final class AppIdentity {
    private final PackageManager manager;
    private final SharedPreferences names;

    AppIdentity(Context context) {
        manager = context.getPackageManager();
        names = context.getSharedPreferences("app_identity", Context.MODE_PRIVATE);
    }

    String label(String packageName) {
        try {
            ApplicationInfo info = manager.getApplicationInfo(packageName, 0);
            CharSequence value = manager.getApplicationLabel(info);
            if (value != null) {
                String label = value.toString().trim();
                if (!label.isEmpty() && !label.equals(packageName)) {
                    if (!label.equals(names.getString(packageName, null)))
                        names.edit().putString(packageName, label).apply();
                    return label;
                }
            }
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {}
        String cached = names.getString(packageName, null);
        // Never invent a display name when Android cannot resolve it.
        return cached == null ? packageName : cached;
    }

    Drawable icon(String packageName) {
        try {
            return manager.getApplicationIcon(packageName);
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) {
            return manager.getDefaultActivityIcon();
        }
    }
}
