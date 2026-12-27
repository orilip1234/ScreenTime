package com.screentime.app;

/** Compares distinct observations without double-counting them or inventing missing values. */
public final class ChromeCoverage {
    public final Long appMs;
    public final long websitesMs;
    public final Long unattributedMs;
    public final boolean inconsistent;

    public ChromeCoverage(Long appMs, long websitesMs) {
        if (appMs != null && appMs < 0 || websitesMs < 0)
            throw new IllegalArgumentException("Negative duration");
        this.appMs = appMs;
        this.websitesMs = websitesMs;
        inconsistent = appMs != null && websitesMs > appMs;
        unattributedMs = appMs == null || inconsistent ? null : appMs - websitesMs;
    }
}
