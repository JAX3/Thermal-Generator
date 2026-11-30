package com.jax3.overhaulgenerators.blockentity;

import java.util.Locale;

/** What the generator is doing this tick (shown in its window). */
public enum RunStatus {
    NO_FUEL(0xFFAEB4C6),
    RUNNING(0xFF5FD35F),
    BUFFER_FULL(0xFF5DA9FF),
    OUTPUT_BLOCKED(0xFFF2B33D),
    SHUTDOWN(0xFFE8412C);

    private static final RunStatus[] VALUES = values();
    public final int color;

    RunStatus(int color) {
        this.color = color;
    }

    public String key() {
        return "status.overhaulgenerators." + name().toLowerCase(Locale.ROOT);
    }

    public static RunStatus byIndex(int index) {
        return VALUES[Math.max(0, Math.min(VALUES.length - 1, index))];
    }
}
