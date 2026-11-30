package com.jax3.overhaulgenerators.logic;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Number formatting for the windows, tooltips and JEI. */
public final class Format {
    private static final ThreadLocal<DecimalFormat> GROUPED = ThreadLocal.withInitial(() -> new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)));
    private static final ThreadLocal<DecimalFormat> DECIMAL = ThreadLocal.withInitial(() -> new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    private Format() {
    }

    /** 100000 → "100,000". */
    public static String grouped(long value) {
        return GROUPED.get().format(value);
    }

    /** A milli value as a decimal: 1200 → "1.2", 80000 → "80". */
    public static String milli(long milli) {
        return DECIMAL.get().format(milli / 1000.0);
    }

    /** A permille factor as a multiplier: 1750 → "×1.75". */
    public static String factor(int permille) {
        return "×" + DECIMAL.get().format(permille / 1000.0);
    }

    /** A permille value as a percentage: 850 → "85%". */
    public static String percent(int permille) {
        return DECIMAL.get().format(permille / 10.0) + "%";
    }

    /** Ticks as seconds: 1600 → "80s". */
    public static String seconds(long ticks) {
        return DECIMAL.get().format(ticks / 20.0) + "s";
    }
}
