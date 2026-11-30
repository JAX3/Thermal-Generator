package com.jax3.overhaulgenerators.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The Boiler's and Steam Turbine's numbers ({@code [boiler]} and {@code [steamTurbine]}), read once per load, in the
 * mod's fixed-point units: heat in milli-degrees, shares in permille, rotor speed in millionths of full speed (ppm).
 */
public record BoilerSettings(
        // Boiler
        int maxBoilers, int boilPointPermille, int maxHeatPerTickMilli, int steamPerHeat, int steamExpansion,
        int waterCapacity, int steamCapacity, double diminishing, boolean safetyValve,
        // Steam Turbine
        int turbineMaxSteamPerTick, int turbineRatedEnergy, int turbineSpinUpPpm, int turbineSpinDownPpm,
        int turbineSteamCapacity, int turbineEnergyCapacity, int turbineMaxOutput, int condenserPermille, boolean turbinePauseWhenFull,
        int energyPerTick) {
    public static final BoilerSettings DEFAULTS = build(false);

    public static BoilerSettings fromConfig() {
        return build(true);
    }

    private static BoilerSettings build(boolean loaded) {
        return new BoilerSettings(
                get(TGConfig.BOILER_MAX_PER_GENERATOR, loaded), get(TGConfig.BOILER_BOIL_POINT_PERCENT, loaded) * 10,
                milli(get(TGConfig.BOILER_MAX_HEAT_PER_TICK, loaded)), get(TGConfig.BOILER_STEAM_PER_HEAT, loaded),
                get(TGConfig.BOILER_STEAM_EXPANSION, loaded), get(TGConfig.BOILER_WATER_CAPACITY, loaded),
                get(TGConfig.BOILER_STEAM_CAPACITY, loaded), get(TGConfig.BOILER_DIMINISHING, loaded), get(TGConfig.BOILER_SAFETY_VALVE, loaded),
                get(TGConfig.TURBINE_MAX_STEAM_PER_TICK, loaded), get(TGConfig.TURBINE_RATED_ENERGY, loaded),
                Math.max(1, (int) Math.round(get(TGConfig.TURBINE_SPIN_UP, loaded) * 10_000)),
                Math.max(1, (int) Math.round(get(TGConfig.TURBINE_SPIN_DOWN, loaded) * 10_000)),
                get(TGConfig.TURBINE_STEAM_CAPACITY, loaded), get(TGConfig.TURBINE_ENERGY_CAPACITY, loaded),
                get(TGConfig.TURBINE_MAX_OUTPUT, loaded), Math.min(900, get(TGConfig.TURBINE_CONDENSER_PERCENT, loaded) * 10),
                get(TGConfig.TURBINE_PAUSE_WHEN_FULL, loaded), get(TGConfig.BOILER_ENERGY_PER_TICK, loaded));
    }

    private static <T> T get(ModConfigSpec.ConfigValue<T> value, boolean loaded) {
        return loaded ? value.get() : value.getDefault();
    }

    private static int milli(double value) {
        return (int) Math.max(0, Math.min(1_000_000_000L, Math.round(value * 1000.0)));
    }

    /** The boil point in milli-degrees for a generator running with {@code heat}. */
    public int boilPointMilli(Settings heat) {
        return (int) ((long) heat.maxHeatMilli() * boilPointPermille / 1000L);
    }

    /** A copy with the safety valve set (GameTests). */
    public BoilerSettings withSafetyValve(boolean on) {
        return new BoilerSettings(maxBoilers, boilPointPermille, maxHeatPerTickMilli, steamPerHeat, steamExpansion, waterCapacity, steamCapacity,
                diminishing, on, turbineMaxSteamPerTick, turbineRatedEnergy, turbineSpinUpPpm, turbineSpinDownPpm,
                turbineSteamCapacity, turbineEnergyCapacity, turbineMaxOutput, condenserPermille, turbinePauseWhenFull, energyPerTick);
    }

    /** Full rotor speed, in ppm. */
    public static final int FULL_SPEED = 1_000_000;

    /** A copy with the Turbine's pause-when-full rule set (the test world). */
    public BoilerSettings withTurbinePause(boolean pause) {
        return new BoilerSettings(maxBoilers, boilPointPermille, maxHeatPerTickMilli, steamPerHeat, steamExpansion, waterCapacity, steamCapacity,
                diminishing, safetyValve, turbineMaxSteamPerTick, turbineRatedEnergy, turbineSpinUpPpm, turbineSpinDownPpm,
                turbineSteamCapacity, turbineEnergyCapacity, turbineMaxOutput, condenserPermille, pause, energyPerTick);
    }

    /** A copy with the steam tank's size set (GameTests). */
    public BoilerSettings withSteamCapacity(int capacity) {
        return new BoilerSettings(maxBoilers, boilPointPermille, maxHeatPerTickMilli, steamPerHeat, steamExpansion, waterCapacity, capacity,
                diminishing, safetyValve, turbineMaxSteamPerTick, turbineRatedEnergy, turbineSpinUpPpm, turbineSpinDownPpm,
                turbineSteamCapacity, turbineEnergyCapacity, turbineMaxOutput, condenserPermille, turbinePauseWhenFull, energyPerTick);
    }
}
