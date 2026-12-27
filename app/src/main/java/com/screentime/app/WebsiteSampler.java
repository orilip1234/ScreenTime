package com.screentime.app;

/** Counts only consecutive, identical, recent observations. Unknown gaps are not inferred. */
public final class WebsiteSampler {
    public interface Sink { void record(String domain, long start, long end); }
    private final Sink sink;
    private String previous;
    private long lastWall;
    private long lastMonotonic;
    private static final long MAX_GAP_MS = 6000L;

    public WebsiteSampler(Sink sink) { this.sink = sink; }

    public void observe(String domain, long wall, long monotonic) {
        long duration = monotonic - lastMonotonic;
        long wallDuration = wall - lastWall;
        if (domain != null && domain.equals(previous) && duration > 0
                && duration <= MAX_GAP_MS && wallDuration > 0
                && Math.abs(wallDuration - duration) <= 1000) {
            sink.record(domain, lastWall, wall);
        }
        previous = domain;
        lastWall = wall;
        lastMonotonic = monotonic;
    }

    public void reset() { previous = null; }
}
