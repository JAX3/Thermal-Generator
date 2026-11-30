package com.jax3.overhaulgenerators.config;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.logic.HeatState;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The Biomass Burner's numbers from the {@code biomassBurner} section of the server config, read once per load.
 *
 * @param energyPerTick         FE made per tick while burning, at 100% efficiency
 * @param energyCapacity        FE the buffer holds
 * @param maxOutputPerTick      most FE pushed or pulled per tick, all sides together
 * @param burnTimePermille      burn-time multiplier in thousandths
 * @param pauseWhenFull         stop burning while the buffer is full
 * @param pushEnergy            push FE into neighbours
 * @param exhaustEnergyPermille extra FE per tick from each Heat Exhaust (before diminishing returns), in permille
 * @param heatPerTickMilli      heat added per tick while burning, in milli-degrees
 * @param ambientCoolingMilli   heat lost every tick
 * @param dissipationAtMaxMilli heat lost per tick at the maximum temperature (in proportion below it)
 * @param thresholdsPermille    where each heat state starts
 * @param efficienciesPermille  the efficiency in each heat state
 * @param restartPermille       the restart temperature after a shutdown
 */
public record BurnerSettings(int energyPerTick, int energyCapacity, int maxOutputPerTick, int burnTimePermille,
                             boolean pauseWhenFull, boolean pushEnergy, int exhaustEnergyPermille,
                             int heatPerTickMilli, int ambientCoolingMilli, int dissipationAtMaxMilli,
                             int[] thresholdsPermille, int[] efficienciesPermille, int restartPermille) {
    public static final BurnerSettings DEFAULTS = build(false);

    public static BurnerSettings fromConfig() {
        return build(true);
    }

    private static BurnerSettings build(boolean loaded) {
        int[] thresholds = percents(TGConfig.BURNER_STATE_THRESHOLDS, loaded);
        if (!Settings.validThresholds(thresholds)) {
            OverhaulGenerators.LOGGER.warn("Biomass Burner config: stateThresholds must be {} rising whole numbers from 0; using the defaults", HeatState.COUNT);
            thresholds = percents(TGConfig.BURNER_STATE_THRESHOLDS, false);
        }
        int[] efficiencies = percents(TGConfig.BURNER_STATE_EFFICIENCIES, loaded);
        if (efficiencies.length != HeatState.COUNT) {
            OverhaulGenerators.LOGGER.warn("Biomass Burner config: stateEfficiencies must have {} values; using the defaults", HeatState.COUNT);
            efficiencies = percents(TGConfig.BURNER_STATE_EFFICIENCIES, false);
        }
        int restart = get(TGConfig.BURNER_RESTART_TEMPERATURE_PERCENT, loaded) * 10;
        int shutdown = thresholds[HeatState.COUNT - 1];
        if (restart >= shutdown) restart = Math.max(0, shutdown - 10);
        return new BurnerSettings(
                get(TGConfig.BURNER_ENERGY_PER_TICK, loaded), get(TGConfig.BURNER_ENERGY_CAPACITY, loaded),
                get(TGConfig.BURNER_MAX_OUTPUT_PER_TICK, loaded),
                (int) Math.max(1, Math.min(1_000_000L, Math.round(get(TGConfig.BURNER_BURN_TIME_MULTIPLIER, loaded) * 1000.0))),
                get(TGConfig.BURNER_PAUSE_WHEN_FULL, loaded), get(TGConfig.BURNER_PUSH_ENERGY, loaded),
                get(TGConfig.BURNER_EXHAUST_ENERGY_PERCENT, loaded) * 10,
                milli(get(TGConfig.BURNER_HEAT_PER_TICK, loaded)), milli(get(TGConfig.BURNER_AMBIENT_COOLING, loaded)),
                milli(get(TGConfig.BURNER_DISSIPATION_AT_MAX, loaded)), thresholds, efficiencies, restart);
    }

    private static <T> T get(ModConfigSpec.ConfigValue<T> value, boolean loaded) {
        return loaded ? value.get() : value.getDefault();
    }

    private static int milli(double value) {
        return (int) Math.max(0, Math.min(1_000_000_000L, Math.round(value * 1000.0)));
    }

    private static int[] percents(ModConfigSpec.ConfigValue<List<? extends Integer>> value, boolean loaded) {
        List<? extends Integer> list = get(value, loaded);
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = Math.max(0, Math.min(100, list.get(i))) * 10;
        return out;
    }

    /** How long an item with {@code dataTicks} in the data map burns here (0 = not a fuel). */
    public int burnTicks(int dataTicks) {
        if (dataTicks <= 0) return 0;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, (long) dataTicks * burnTimePermille / 1000L));
    }

    /** Total FE one item with {@code dataTicks} gives at full efficiency with no upgrades. */
    public long energyPerItem(int dataTicks) {
        return (long) burnTicks(dataTicks) * energyPerTick;
    }

    /**
     * The settings the burner's heat works with: {@code base} (the generator's settings, for the upgrades and
     * maxTemperature) with this burner's heat numbers, and no overheat damage or explosions.
     */
    public Settings heatSettings(Settings base) {
        return base.with(b -> {
            b.heatPerTickMilli = heatPerTickMilli;
            b.ambientCoolingMilli = ambientCoolingMilli;
            b.dissipationAtMaxMilli = dissipationAtMaxMilli;
            b.thresholdsPermille = thresholdsPermille;
            b.efficienciesPermille = efficienciesPermille;
            b.restartPermille = restartPermille;
            b.smoothEfficiency = false;
            b.overheatDamage = false;
            b.overheatExplosion = false;
            return b;
        });
    }

    /** A copy with the buffer and pause rule changed (GameTests). */
    public BurnerSettings withBuffer(int capacity, boolean pause) {
        return new BurnerSettings(energyPerTick, capacity, maxOutputPerTick, burnTimePermille, pause, pushEnergy, exhaustEnergyPermille,
                heatPerTickMilli, ambientCoolingMilli, dissipationAtMaxMilli, thresholdsPermille, efficienciesPermille, restartPermille);
    }

    /** A copy with a different heat per tick (GameTests). */
    public BurnerSettings withHeatPerTick(int milli) {
        return new BurnerSettings(energyPerTick, energyCapacity, maxOutputPerTick, burnTimePermille, pauseWhenFull, pushEnergy, exhaustEnergyPermille,
                milli, ambientCoolingMilli, dissipationAtMaxMilli, thresholdsPermille, efficienciesPermille, restartPermille);
    }
}
