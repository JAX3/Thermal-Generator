package com.jax3.overhaulgenerators.logic;

import com.jax3.overhaulgenerators.config.Settings;

/**
 * The generator's maths, with no game state so it can be unit tested. Everything is whole numbers in fixed point
 * (heat in milli-degrees, factors in permille, FE in milli-FE), so a tick gives the same result everywhere and
 * nothing is lost or gained to rounding: the fraction of an FE left over each tick is carried to the next one.
 *
 * <h2>Order of calculation, each tick</h2>
 * <ol>
 *     <li><b>Upgrades</b>: the attached upgrades are counted in face order (down, up, north, south, west, east), up to
 *     each kind's limit and the total limit ({@link UpgradeEffects}).</li>
 *     <li><b>Super Chargers</b> give three factors: energy, fuel use and heat, each
 *     {@code 1 + bonus × (w₀ + w₁ + …)} when additive or {@code (1 + bonus × w₀) × (1 + bonus × w₁) × …} when
 *     multiplicative, with {@code wₖ = diminishingReturnsᵏ}.</li>
 *     <li><b>Water Coolers</b> that have water give a fuel factor {@code (1 − saving × w₀) × (1 − saving × w₁) × …}.</li>
 *     <li><b>Fuel rate</b> = Super Charger fuel factor × Water Cooler fuel factor ({@link #fuelRate}).</li>
 *     <li><b>Efficiency</b> from the heat at the start of the tick ({@link #efficiency}).</li>
 *     <li><b>FE</b> = base FE/t × efficiency × Super Charger energy factor × the fuel's energy multiplier
 *     ({@link #energyMilli}), plus the carried fraction.</li>
 *     <li><b>Heat in</b> = heat per tick × Super Charger heat factor × the fuel's heat multiplier ({@link #heatGain}),
 *     only while burning.</li>
 *     <li><b>Heat out</b> = ambient cooling + dissipation (in proportion to heat) + Heat Exhaust passive cooling +
 *     Heat Exhaust fan cooling (when hot enough and paid for in FE) + Water Cooler cooling (water used) or dry fin
 *     cooling; each kind's extra upgrades weighted by its diminishing returns.</li>
 *     <li><b>Heat</b> is clamped to 0 … maximum; reaching the shutdown threshold shuts the generator down until it
 *     cools to the restart temperature ({@link #shutdown}).</li>
 *     <li><b>Output</b>: FE is pushed to neighbours, up to the output limit.</li>
 * </ol>
 */
public final class HeatModel {
    private HeatModel() {
    }

    /** Heat as permille of the maximum (0 … 1000). */
    public static int permille(int heatMilli, Settings s) {
        return (int) Math.min(1000L, Math.max(0L, (long) heatMilli * 1000L / s.maxHeatMilli()));
    }

    /** The index of the hottest state whose threshold the heat has reached. */
    public static int stateIndex(int permille, int[] thresholds) {
        for (int i = thresholds.length - 1; i > 0; i--) {
            if (permille >= thresholds[i]) return i;
        }
        return 0;
    }

    /** The heat state: shut down while the shutdown latch is set, else by threshold. */
    public static HeatState state(int heatMilli, boolean shutdown, Settings s) {
        if (shutdown) return HeatState.SHUTDOWN;
        return HeatState.byIndex(stateIndex(permille(heatMilli, s), s.thresholdsPermille()));
    }

    /**
     * Efficiency in permille. Stepped: the value of the current state. Smooth: slides linearly from the current
     * state's value to the next one's across the band. Always 0 while shut down.
     */
    public static int efficiency(int heatMilli, boolean shutdown, Settings s) {
        int[] thr = s.thresholdsPermille(), eff = s.efficienciesPermille();
        int last = thr.length - 1;
        if (shutdown) return eff[last];
        int p = permille(heatMilli, s);
        int i = stateIndex(p, thr);
        if (!s.smoothEfficiency() || i >= last) return eff[i];
        int span = thr[i + 1] - thr[i];
        return eff[i] + (int) ((long) (eff[i + 1] - eff[i]) * (p - thr[i]) / span);
    }

    /** Heat at which the generator shuts down, in milli-degrees. */
    public static int shutdownHeat(Settings s) {
        return (int) ((long) s.maxHeatMilli() * s.thresholdsPermille()[s.thresholdsPermille().length - 1] / 1000L);
    }

    /** Heat at which a shut-down generator starts again, in milli-degrees. */
    public static int restartHeat(Settings s) {
        return (int) ((long) s.maxHeatMilli() * s.restartPermille() / 1000L);
    }

    /** The shutdown latch after this tick's heat: set on reaching the shutdown heat, cleared on cooling to the restart heat. */
    public static boolean shutdown(boolean wasShutdown, int heatMilli, Settings s) {
        if (heatMilli >= shutdownHeat(s)) return true;
        if (wasShutdown) return heatMilli > restartHeat(s);
        return false;
    }

    /** Heat lost to dissipation this tick: {@code dissipationAtMax × heat / max}. */
    public static int dissipation(int heatMilli, Settings s) {
        return (int) ((long) s.dissipationAtMaxMilli() * Math.max(0, heatMilli) / s.maxHeatMilli());
    }

    /** FE made this tick, in milli-FE. */
    public static long energyMilli(Settings s, int efficiencyPermille, int chargerEnergyPermille, int fuelEnergyPermille) {
        long perTick = (long) s.baseEnergyPerTick() * efficiencyPermille;        // milli-FE at this efficiency
        perTick = perTick * chargerEnergyPermille / 1000L;
        return perTick * fuelEnergyPermille / 1000L;
    }

    /** Heat added this tick while burning, in milli-degrees. */
    public static int heatGain(Settings s, int chargerHeatPermille, int fuelHeatPermille) {
        long gain = (long) s.heatPerTickMilli() * chargerHeatPermille / 1000L;
        return (int) Math.min(Integer.MAX_VALUE, gain * fuelHeatPermille / 1000L);
    }

    /** Milli-ticks of burn time used per tick (1000 = one tick per tick), never below 1. */
    public static int fuelRate(int chargerFuelPermille, int coolerFuelPermille) {
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, (long) chargerFuelPermille * coolerFuelPermille / 1000L));
    }

    /** How long a fuel burns in the generator, in ticks: its burn time times the burn-time multiplier. */
    public static int burnTicks(int fuelBurnTicks, Settings s) {
        if (fuelBurnTicks <= 0) return 0;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE / 1000, (long) fuelBurnTicks * s.burnTimePermille() / 1000L));
    }

    /**
     * Total FE one fuel item gives with no upgrades at full efficiency: its burn ticks times the base FE/t times the
     * fuel's energy multiplier (JEI and tooltips).
     */
    public static long totalEnergy(int fuelBurnTicks, int fuelEnergyPermille, Settings s) {
        return (long) burnTicks(fuelBurnTicks, s) * energyMilli(s, 1000, 1000, fuelEnergyPermille) / 1000L;
    }

    /** Splits {@code carriedMilli + madeMilli} into whole FE and the fraction carried to the next tick. */
    public static long[] carry(long carriedMilli, long madeMilli) {
        long total = carriedMilli + madeMilli;
        return new long[]{total / 1000L, total % 1000L};
    }
}
