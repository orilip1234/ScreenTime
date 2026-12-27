package com.screentime.app;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;
import java.util.Map;

public final class UsageReader {
    private UsageReader() {}

    public static boolean hasAccess(Context c) {
        AppOpsManager appOps = c.getSystemService(AppOpsManager.class);
        return appOps != null && appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    public static Map<String, Long> totals(Context c, long from, long to) {
        if (!hasAccess(c)) throw new IllegalStateException("Usage access is disabled");
        UsageStatsManager manager = c.getSystemService(UsageStatsManager.class);
        if (manager == null) throw new IllegalStateException("Usage events unavailable");
        // Seed state from the previous 24 hours when the OS still retains those events.
        long lookback = Math.max(0L, from - 86_400_000L);
        UsageEvents events = manager.queryEvents(lookback, to);
        if (events == null) throw new IllegalStateException("Usage events unavailable");
        ActivityTotals reducer = new ActivityTotals(from, to);
        UsageEvents.Event event = new UsageEvents.Event();
        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            long at = event.getTimeStamp();
            String pkg = event.getPackageName(), cls = event.getClassName();
            switch (event.getEventType()) {
                case UsageEvents.Event.ACTIVITY_RESUMED:
                    reducer.event(ActivityTotals.Kind.RESUME, pkg, cls, at); break;
                case UsageEvents.Event.ACTIVITY_PAUSED:
                case UsageEvents.Event.ACTIVITY_STOPPED:
                    reducer.event(ActivityTotals.Kind.PAUSE, pkg, cls, at); break;
                case UsageEvents.Event.SCREEN_INTERACTIVE:
                    reducer.screen(true, at); break;
                case UsageEvents.Event.SCREEN_NON_INTERACTIVE:
                    reducer.screen(false, at); break;
                case UsageEvents.Event.KEYGUARD_SHOWN:
                    reducer.keyguard(true, at); break;
                case UsageEvents.Event.KEYGUARD_HIDDEN:
                    reducer.keyguard(false, at); break;
                case UsageEvents.Event.DEVICE_SHUTDOWN:
                    reducer.event(ActivityTotals.Kind.STOP, null, null, at); break;
            }
        }
        return reducer.finish();
    }
}
