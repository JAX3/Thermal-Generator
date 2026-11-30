package com.jax3.overhaulgenerators.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The Biomass Burner's numbers from the {@code biomassBurner} section of the server config, read once per load.
 *
 * @param energyPerTick      FE made per tick while burning
 * @param energyCapacity     FE the buffer holds
 * @param maxOutputPerTick   most FE pushed or pulled per tick, all sides together
 * @param burnTimePermille   burn-time multiplier in thousandths
 * @param pauseWhenFull      stop burning while the buffer is full
 * @param pushEnergy         push FE into neighbours
 * @param exhaustEnergyPermille extra FE per tick from each Heat Exhaust (before diminishing returns), in permille
 */
public record BurnerSettings(int energyPerTick, int energyCapacity, int maxOutputPerTick, int burnTimePermille,
                             boolean pauseWhenFull, boolean pushEnergy, int exhaustEnergyPermille) {
    public static final BurnerSettings DEFAULTS = build(false);

    public static BurnerSettings fromConfig() {
        return build(true);
    }

    private static BurnerSettings build(boolean loaded) {
        return new BurnerSettings(
                get(TGConfig.BURNER_ENERGY_PER_TICK, loaded), get(TGConfig.BURNER_ENERGY_CAPACITY, loaded),
                get(TGConfig.BURNER_MAX_OUTPUT_PER_TICK, loaded),
                (int) Math.max(1, Math.min(1_000_000L, Math.round(get(TGConfig.BURNER_BURN_TIME_MULTIPLIER, loaded) * 1000.0))),
                get(TGConfig.BURNER_PAUSE_WHEN_FULL, loaded), get(TGConfig.BURNER_PUSH_ENERGY, loaded),
                get(TGConfig.BURNER_EXHAUST_ENERGY_PERCENT, loaded) * 10);
    }

    private static <T> T get(ModConfigSpec.ConfigValue<T> value, boolean loaded) {
        return loaded ? value.get() : value.getDefault();
    }

    /** How long an item with {@code dataTicks} in the data map burns here (0 = not a fuel). */
    public int burnTicks(int dataTicks) {
        if (dataTicks <= 0) return 0;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, (long) dataTicks * burnTimePermille / 1000L));
    }

    /** Total FE one item with {@code dataTicks} gives. */
    public long energyPerItem(int dataTicks) {
        return (long) burnTicks(dataTicks) * energyPerTick;
    }

    /** A copy with the buffer and pause rule changed (GameTests). */
    public BurnerSettings withBuffer(int capacity, boolean pause) {
        return new BurnerSettings(energyPerTick, capacity, maxOutputPerTick, burnTimePermille, pause, pushEnergy, exhaustEnergyPermille);
    }
}
