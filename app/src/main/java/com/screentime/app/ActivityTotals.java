package com.screentime.app;

import java.util.HashMap;
import java.util.Map;

/** Non-overlapping foreground estimates from an ordered Android usage-event stream. */
public final class ActivityTotals {
    public enum Kind { RESUME, PAUSE, LOCK, UNLOCK, STOP }
    private final long start;
    private final long end;
    private final Map<String, Long> totals = new HashMap<>();
    private String activePackage, activeClass;
    private long since;
    private boolean blocked = false;
    private boolean screenOff = false, locked = false;

    public ActivityTotals(long start, long end) {
        if (end < start) throw new IllegalArgumentException("Invalid time range");
        this.start = start; this.end = end;
    }

    private void close(long at) {
        if (activePackage != null && !blocked) {
            long duration = Math.min(at, end) - Math.max(since, start);
            if (duration > 0) totals.merge(activePackage, duration, Long::sum);
        }
        activePackage = null; activeClass = null;
    }

    public void event(Kind kind, String pkg, String cls, long at) {
        if (at > end) return;
        switch (kind) {
            case RESUME:
                close(at);
                if (!blocked && pkg != null && !pkg.isEmpty()) {
                    activePackage = pkg; activeClass = cls; since = at;
                }
                break;
            case PAUSE:
                if (pkg != null && pkg.equals(activePackage)
                        && (cls == null || activeClass == null || cls.equals(activeClass))) close(at);
                break;
            case LOCK: // Screen off or keyguard shown; callers use distinct methods when possible.
                close(at); blocked = true; break;
            case UNLOCK:
                close(at); blocked = false; break;
            case STOP:
                close(at); break;
        }
    }

    public void screen(boolean interactive, long at) {
        if (at > end) return;
        // A repeated screen-on event should not truncate an otherwise valid session.
        if (!interactive) close(at);
        screenOff = !interactive;
        blocked = screenOff || locked;
    }

    public void keyguard(boolean showing, long at) {
        if (at > end) return;
        if (showing) close(at);
        locked = showing;
        blocked = screenOff || locked;
    }

    public Map<String, Long> finish() { close(end); return new HashMap<>(totals); }
}
