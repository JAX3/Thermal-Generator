package com.jax3.overhaulgenerators.logic;

import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.StackingMode;

/**
 * How several upgrades of one kind combine. The k-th upgrade of a kind (counting from 0) works with weight
 * {@code wₖ = diminishingReturnsᵏ}, so with returns of 0.8 the second works at 80%, the third at 64%. Each weighted
 * bonus is rounded to a whole permille once, then the rest is integer maths.
 */
public final class UpgradeEffects {
    private UpgradeEffects() {
    }

    /** The weighted share of a per-upgrade value for the k-th upgrade, rounded to whole units. */
    public static int weighted(int value, double diminishing, int k) {
        return (int) Math.min(Integer.MAX_VALUE, Math.round(value * Math.pow(diminishing, k)));
    }

    /** The sum of a per-upgrade value over {@code count} upgrades with diminishing returns. */
    public static int sum(int count, int value, double diminishing) {
        long total = 0;
        for (int k = 0; k < count; k++) total += weighted(value, diminishing, k);
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    /** A Super Charger factor (energy, fuel or heat) in permille for {@code count} chargers. */
    public static int chargerFactor(int count, int bonusPermille, StackingMode mode, double diminishing) {
        if (mode == StackingMode.ADDITIVE) return (int) Math.min(Integer.MAX_VALUE, 1000L + sum(count, bonusPermille, diminishing));
        long factor = 1000;
        for (int k = 0; k < count; k++) {
            factor = factor * (1000L + weighted(bonusPermille, diminishing, k)) / 1000L;
            if (factor > Integer.MAX_VALUE) return Integer.MAX_VALUE;
        }
        return (int) factor;
    }

    public static int chargerEnergy(int count, Settings s) {
        return chargerFactor(count, s.chargerEnergyPermille(), s.chargerStacking(), s.chargerDiminishing());
    }

    public static int chargerFuel(int count, Settings s) {
        return chargerFactor(count, s.chargerFuelPermille(), s.chargerStacking(), s.chargerDiminishing());
    }

    public static int chargerHeat(int count, Settings s) {
        return chargerFactor(count, s.chargerHeatPermille(), s.chargerStacking(), s.chargerDiminishing());
    }

    /** The fuel factor of {@code wateredCoolers} Water Coolers with water: {@code (1 − saving·w₀)(1 − saving·w₁)…}. */
    public static int coolerFuel(int wateredCoolers, Settings s) {
        long factor = 1000;
        for (int k = 0; k < wateredCoolers; k++) {
            factor = factor * (1000L - weighted(s.coolerFuelSavingPermille(), s.coolerDiminishing(), k)) / 1000L;
        }
        return (int) Math.max(1L, factor);
    }

    /**
     * Whether the {@code index}-th of {@code count} Water Coolers cools on game tick {@code tick}. With taking turns,
     * half of them (rounded up) cool each tick, in rotation: one cooler every tick, two in turn, three two at a time.
     */
    public static boolean coolerOnTurn(int index, int count, long tick, Settings s) {
        if (!s.coolerTakeTurns() || count <= 1) return true;
        int working = (count + 1) / 2;
        return Math.floorMod(index + tick, count) < working;
    }

    /** Heat the k-th Water Cooler with water takes away per tick. */
    public static int coolerCooling(int k, Settings s) {
        return weighted(s.coolerCoolingMilli(), s.coolerDiminishing(), k);
    }

    /** Heat {@code count} Heat Exhausts vent per tick all the time. */
    public static int exhaustPassive(int count, Settings s) {
        return sum(count, s.exhaustPassiveCoolingMilli(), s.exhaustDiminishing());
    }

    /** Heat {@code count} Heat Exhaust fans vent per tick while running. */
    public static int exhaustActive(int count, Settings s) {
        return sum(count, s.exhaustActiveCoolingMilli(), s.exhaustDiminishing());
    }

    /** Whether the Heat Exhaust fans run at this heat. */
    public static boolean exhaustFanRuns(int heatMilli, Settings s) {
        return HeatModel.permille(heatMilli, s) >= s.exhaustActivePermille() && heatMilli > 0;
    }
}
