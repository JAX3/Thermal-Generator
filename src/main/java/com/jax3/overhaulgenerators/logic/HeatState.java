package com.jax3.overhaulgenerators.logic;

import java.util.Locale;

/** The generator's heat states, coolest first. Where each starts and its efficiency are in the config. */
public enum HeatState {
    OPTIMAL(0xFF5FD35F),
    WARM(0xFFC8D84A),
    HOT(0xFFF2B33D),
    OVERHEATING(0xFFF27A2E),
    CRITICAL(0xFFE8412C),
    SHUTDOWN(0xFFB01E1E);

    public static final int COUNT = values().length;
    private static final HeatState[] VALUES = values();

    /** Text colour for this state in the windows and JEI (ARGB). */
    public final int color;

    HeatState(int color) {
        this.color = color;
    }

    public String key() {
        return "heat_state.overhaulgenerators." + name().toLowerCase(Locale.ROOT);
    }

    public static HeatState byIndex(int index) {
        return VALUES[Math.max(0, Math.min(VALUES.length - 1, index))];
    }

    /** Overheating or hotter: the generator glows and warns. */
    public boolean isOverheated() {
        return ordinal() >= OVERHEATING.ordinal();
    }
}
