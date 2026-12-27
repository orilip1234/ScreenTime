package com.screentime.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.HashMap;
import java.util.Map;

/** Local owner-only database. One row per contiguous set of confirmed website samples. */
public final class WebsiteStore extends SQLiteOpenHelper {
    public WebsiteStore(Context c) { super(c.getApplicationContext(), "website_activity.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE sessions (id INTEGER PRIMARY KEY, domain TEXT NOT NULL, start_ms INTEGER NOT NULL, end_ms INTEGER NOT NULL, CHECK(end_ms > start_ms))");
        db.execSQL("CREATE INDEX sessions_end ON sessions(end_ms)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Database migration required");
    }

    public void append(String domain, long start, long end) {
        if (domain == null || end <= start) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long id = -1;
            try (Cursor c = db.rawQuery("SELECT id FROM sessions WHERE domain = ? AND end_ms = ? ORDER BY id DESC LIMIT 1",
                    new String[]{domain, Long.toString(start)})) {
                if (c.moveToFirst()) id = c.getLong(0);
            }
            ContentValues values = new ContentValues();
            values.put("end_ms", end);
            if (id >= 0) db.update("sessions", values, "id = ?", new String[]{Long.toString(id)});
            else {
                values.put("domain", domain); values.put("start_ms", start);
                db.insertOrThrow("sessions", null, values);
            }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public Map<String, Long> totals(long from, long to) {
        Map<String, Long> result = new HashMap<>();
        String a = Long.toString(from), b = Long.toString(to);
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT domain, SUM(MIN(end_ms, CAST(? AS INTEGER)) - MAX(start_ms, CAST(? AS INTEGER))) " +
                "FROM sessions WHERE end_ms > ? AND start_ms < ? GROUP BY domain",
                new String[]{b, a, a, b})) {
            while (c.moveToNext()) result.put(c.getString(0), c.getLong(1));
        }
        return result;
    }

    public void clear() { getWritableDatabase().delete("sessions", null, null); }
}
