package com.screentime.app;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class CloudSync {
    private CloudSync() {}

    public static boolean configured(Context c) { return !FirebaseApp.getApps(c).isEmpty(); }
    public static FirebaseUser user(Context c) {
        return configured(c) ? FirebaseAuth.getInstance().getCurrentUser() : null;
    }

    public static ActivityCategory category(SharedPreferences prefs, String type, String key) {
        return ActivityCategory.parse(prefs.getString("category:" + type + ":" + key, "UNCLASSIFIED"));
    }

    private static List<Map<String, Object>> rows(SharedPreferences prefs, String type, Map<String, Long> values) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, Long> entry : values.entrySet()) {
            Map<String, Object> row = new HashMap<>();
            row.put("id", entry.getKey());
            row.put("durationMs", entry.getValue());
            row.put("category", category(prefs, type, entry.getKey()).name());
            result.add(row);
        }
        return result;
    }

    public interface Callback { void result(boolean success, String message); }
    public static void uploadDay(Context c, String date, String timezone, long from, long to,
                                 Map<String, Long> apps, Map<String, Long> websites,
                                 Callback callback) {
        FirebaseUser user = user(c);
        if (user == null) { callback.result(false, "Sign in before syncing."); return; }
        SharedPreferences prefs = c.getSharedPreferences(WebsiteTrackingService.PREFS, Context.MODE_PRIVATE);
        Map<String, Object> day = new HashMap<>();
        day.put("date", date);
        day.put("timezone", timezone);
        day.put("fromMs", from);
        day.put("toMs", to);
        day.put("coverage", "observed");
        day.put("apps", rows(prefs, "apps", apps));
        day.put("websites", rows(prefs, "websites", websites));
        day.put("updatedAt", FieldValue.serverTimestamp());
        // A single date is updated idempotently; never writes to a different user's path.
        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
                .collection("days").document(date).set(day)
                .addOnSuccessListener(ignored -> callback.result(true, "Today's observed totals synced."))
                .addOnFailureListener(error -> callback.result(false, "Sync failed. Check connection and Firebase rules."));
    }
}
