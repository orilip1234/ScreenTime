package com.screentime.app;

public enum ActivityCategory {
    PRODUCTIVE("Productive", 0xFF16846E),
    NEUTRAL("Neutral", 0xFF778CA0),
    UNPRODUCTIVE("Unproductive", 0xFFD77254),
    UNCLASSIFIED("Unclassified", 0xFFABB5BC);

    public final String label;
    public final int color;
    ActivityCategory(String label, int color) { this.label = label; this.color = color; }

    public static ActivityCategory parse(String value) {
        try { return valueOf(value); }
        catch (Exception ignored) { return UNCLASSIFIED; }
    }
}
