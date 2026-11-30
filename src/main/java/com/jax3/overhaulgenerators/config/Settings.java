package com.jax3.overhaulgenerators.config;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.logic.HeatState;
import java.util.Arrays;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * An immutable, validated snapshot of {@link TGConfig}, in the fixed-point units the generator works in so that every
 * tick is computed with whole numbers (no rounding drift, the same result on every machine):
 * <ul>
 *     <li>heat in milli-degrees (1 degree = 1000);</li>
 *     <li>percentages and multipliers in permille (100% = 1000);</li>
 *     <li>fuel burn time in milli-ticks.</li>
 * </ul>
 */
public record Settings(
        // Generator
        int baseEnergyPerTick, int energyCapacity, int maxOutputPerTick, int burnTimePermille,
        boolean pauseWhenFull, boolean pushEnergy,
        // Heat
        int maxTemperature, int heatPerTickMilli, int ambientCoolingMilli, int dissipationAtMaxMilli,
        int[] thresholdsPermille, int[] efficienciesPermille, boolean smoothEfficiency, int restartPermille,
        // Overheating
        boolean overheatDamage, int overheatDamagePermille, float overheatDamageAmount, int overheatDamageInterval,
        boolean overheatExplosion, int overheatExplosionDelay, float overheatExplosionPower, boolean overheatExplosionBreaksBlocks,
        // Upgrade limits
        int maxUpgrades, int maxWaterCoolers, int maxSuperChargers, int maxHeatExhausts,
        // Water Cooler
        int coolerCapacity, int coolerWaterPerTick, int coolerCoolingMilli, int coolerFuelSavingPermille, double coolerDiminishing,
        boolean coolerPassive, int coolerPassiveCoolingMilli,
        // Super Charger
        int chargerEnergyPermille, int chargerFuelPermille, int chargerHeatPermille, StackingMode chargerStacking, double chargerDiminishing,
        // Heat Exhaust
        int exhaustPassiveCoolingMilli, int exhaustActiveCoolingMilli, int exhaustActivePermille, int exhaustActiveEnergy,
        double exhaustDiminishing, boolean exhaustParticles,
        // Water Cooler water
        int coolerRegenMilli, boolean coolerTakeTurns) {

    /** The maximum temperature in milli-degrees. */
    public int maxHeatMilli() {
        return maxTemperature * 1000;
    }

    /** The settings from the loaded config file. */
    public static Settings fromConfig() {
        return build(true);
    }

    /** The settings from the config's defaults (before a config loads, and in unit tests). */
    public static Settings defaults() {
        return build(false);
    }

    private static Settings build(boolean loaded) {
        Reader r = new Reader(loaded);
        int[] thresholds = r.percents(TGConfig.STATE_THRESHOLDS);
        int[] efficiencies = r.percents(TGConfig.STATE_EFFICIENCIES);
        if (!validThresholds(thresholds)) {
            OverhaulGenerators.LOGGER.warn("Thermal Generator config: stateThresholds {} must be {} rising whole numbers from 0 to at most 100; using the defaults",
                    r.raw(TGConfig.STATE_THRESHOLDS), HeatState.COUNT);
            thresholds = r.defaultPercents(TGConfig.STATE_THRESHOLDS);
        }
        if (efficiencies.length != HeatState.COUNT) {
            OverhaulGenerators.LOGGER.warn("Thermal Generator config: stateEfficiencies {} must have {} values; using the defaults",
                    r.raw(TGConfig.STATE_EFFICIENCIES), HeatState.COUNT);
            efficiencies = r.defaultPercents(TGConfig.STATE_EFFICIENCIES);
        }
        int restart = r.i(TGConfig.RESTART_TEMPERATURE_PERCENT) * 10;
        int shutdown = thresholds[HeatState.COUNT - 1];
        if (restart >= shutdown) {
            OverhaulGenerators.LOGGER.warn("Thermal Generator config: restartTemperaturePercent {} must be below the shutdown threshold {}; using {}",
                    restart / 10, shutdown / 10, (shutdown - 10) / 10);
            restart = Math.max(0, shutdown - 10);
        }
        return new Settings(
                r.i(TGConfig.BASE_ENERGY_PER_TICK), r.i(TGConfig.ENERGY_CAPACITY), r.i(TGConfig.MAX_OUTPUT_PER_TICK),
                milli(r.d(TGConfig.BURN_TIME_MULTIPLIER)), r.b(TGConfig.PAUSE_WHEN_FULL), r.b(TGConfig.PUSH_ENERGY),
                r.i(TGConfig.MAX_TEMPERATURE), milli(r.d(TGConfig.HEAT_PER_TICK)), milli(r.d(TGConfig.AMBIENT_COOLING)),
                milli(r.d(TGConfig.DISSIPATION_AT_MAX)), thresholds, efficiencies, r.b(TGConfig.SMOOTH_EFFICIENCY), restart,
                r.b(TGConfig.OVERHEAT_DAMAGE), r.i(TGConfig.OVERHEAT_DAMAGE_PERCENT) * 10, (float) r.d(TGConfig.OVERHEAT_DAMAGE_AMOUNT),
                r.i(TGConfig.OVERHEAT_DAMAGE_INTERVAL), r.b(TGConfig.OVERHEAT_EXPLOSION), r.i(TGConfig.OVERHEAT_EXPLOSION_DELAY),
                (float) r.d(TGConfig.OVERHEAT_EXPLOSION_POWER), r.b(TGConfig.OVERHEAT_EXPLOSION_BREAKS_BLOCKS),
                r.i(TGConfig.MAX_UPGRADES), r.i(TGConfig.MAX_WATER_COOLERS), r.i(TGConfig.MAX_SUPER_CHARGERS), r.i(TGConfig.MAX_HEAT_EXHAUSTS),
                r.i(TGConfig.COOLER_CAPACITY), r.i(TGConfig.COOLER_WATER_PER_TICK), milli(r.d(TGConfig.COOLER_COOLING)),
                r.i(TGConfig.COOLER_FUEL_SAVING_PERCENT) * 10, r.d(TGConfig.COOLER_DIMINISHING),
                r.b(TGConfig.COOLER_PASSIVE), milli(r.d(TGConfig.COOLER_PASSIVE_COOLING)),
                r.i(TGConfig.CHARGER_ENERGY_PERCENT) * 10, r.i(TGConfig.CHARGER_FUEL_PERCENT) * 10, r.i(TGConfig.CHARGER_HEAT_PERCENT) * 10,
                r.e(TGConfig.CHARGER_STACKING), r.d(TGConfig.CHARGER_DIMINISHING),
                milli(r.d(TGConfig.EXHAUST_PASSIVE_COOLING)), milli(r.d(TGConfig.EXHAUST_ACTIVE_COOLING)),
                r.i(TGConfig.EXHAUST_ACTIVE_PERCENT) * 10, r.i(TGConfig.EXHAUST_ACTIVE_ENERGY), r.d(TGConfig.EXHAUST_DIMINISHING),
                r.b(TGConfig.EXHAUST_PARTICLES),
                milli(r.d(TGConfig.COOLER_REGEN_PER_TICK)), r.b(TGConfig.COOLER_TAKE_TURNS));
    }

    /** Six thresholds, the first 0, each above the one before, none over 100%. */
    static boolean validThresholds(int[] permille) {
        if (permille.length != HeatState.COUNT || permille[0] != 0) return false;
        for (int i = 1; i < permille.length; i++) {
            if (permille[i] <= permille[i - 1] || permille[i] > 1000) return false;
        }
        return true;
    }

    /** A config number in thousandths, clamped so it fits the fixed-point maths. */
    private static int milli(double value) {
        return (int) Math.max(0, Math.min(1_000_000_000L, Math.round(value * 1000.0)));
    }

    /** A copy with a few values changed (GameTests and unit tests). */
    public Settings with(java.util.function.UnaryOperator<Builder> edit) {
        return edit.apply(new Builder(this)).build();
    }

    @Override
    public String toString() {
        return "Settings[base=" + baseEnergyPerTick + " FE/t, capacity=" + energyCapacity + ", output=" + maxOutputPerTick
                + ", maxTemperature=" + maxTemperature + ", thresholds=" + Arrays.toString(thresholdsPermille)
                + ", efficiencies=" + Arrays.toString(efficienciesPermille) + ", stacking=" + chargerStacking + "]";
    }

    /** Reads a config value, or its default. */
    private record Reader(boolean loaded) {
        <T> T v(ModConfigSpec.ConfigValue<T> value) {
            return loaded ? value.get() : value.getDefault();
        }

        int i(ModConfigSpec.IntValue value) {
            return v(value);
        }

        double d(ModConfigSpec.DoubleValue value) {
            return v(value);
        }

        boolean b(ModConfigSpec.BooleanValue value) {
            return v(value);
        }

        <E extends Enum<E>> E e(ModConfigSpec.EnumValue<E> value) {
            return v(value);
        }

        Object raw(ModConfigSpec.ConfigValue<List<? extends Integer>> value) {
            return v(value);
        }

        int[] percents(ModConfigSpec.ConfigValue<List<? extends Integer>> value) {
            return v(value).stream().mapToInt(p -> p * 10).toArray();
        }

        int[] defaultPercents(ModConfigSpec.ConfigValue<List<? extends Integer>> value) {
            return value.getDefault().stream().mapToInt(p -> p * 10).toArray();
        }
    }

    /** A mutable copy of some settings (tests only change a few, so the rest stay as configured). */
    public static final class Builder {
        private final Settings s;
        public int baseEnergyPerTick, energyCapacity, maxOutputPerTick, maxTemperature, heatPerTickMilli, ambientCoolingMilli,
                dissipationAtMaxMilli, restartPermille, coolerWaterPerTick, coolerCoolingMilli, coolerPassiveCoolingMilli,
                exhaustPassiveCoolingMilli, exhaustActiveCoolingMilli, exhaustActivePermille, exhaustActiveEnergy, maxUpgrades,
                maxSuperChargers, overheatExplosionDelay;
        public boolean pauseWhenFull, pushEnergy, smoothEfficiency, coolerPassive, overheatDamage, overheatExplosion;
        public StackingMode chargerStacking;
        public double chargerDiminishing, coolerDiminishing, exhaustDiminishing;
        public int[] thresholdsPermille, efficienciesPermille;
        public int coolerRegenMilli;
        public boolean coolerTakeTurns;

        private Builder(Settings s) {
            this.s = s;
            thresholdsPermille = s.thresholdsPermille;
            coolerRegenMilli = s.coolerRegenMilli;
            coolerTakeTurns = s.coolerTakeTurns;
            efficienciesPermille = s.efficienciesPermille;
            baseEnergyPerTick = s.baseEnergyPerTick;
            energyCapacity = s.energyCapacity;
            maxOutputPerTick = s.maxOutputPerTick;
            maxTemperature = s.maxTemperature;
            heatPerTickMilli = s.heatPerTickMilli;
            ambientCoolingMilli = s.ambientCoolingMilli;
            dissipationAtMaxMilli = s.dissipationAtMaxMilli;
            restartPermille = s.restartPermille;
            coolerWaterPerTick = s.coolerWaterPerTick;
            coolerCoolingMilli = s.coolerCoolingMilli;
            coolerPassiveCoolingMilli = s.coolerPassiveCoolingMilli;
            exhaustPassiveCoolingMilli = s.exhaustPassiveCoolingMilli;
            exhaustActiveCoolingMilli = s.exhaustActiveCoolingMilli;
            exhaustActivePermille = s.exhaustActivePermille;
            exhaustActiveEnergy = s.exhaustActiveEnergy;
            maxUpgrades = s.maxUpgrades;
            maxSuperChargers = s.maxSuperChargers;
            overheatExplosionDelay = s.overheatExplosionDelay;
            pauseWhenFull = s.pauseWhenFull;
            pushEnergy = s.pushEnergy;
            smoothEfficiency = s.smoothEfficiency;
            coolerPassive = s.coolerPassive;
            overheatDamage = s.overheatDamage;
            overheatExplosion = s.overheatExplosion;
            chargerStacking = s.chargerStacking;
            chargerDiminishing = s.chargerDiminishing;
            coolerDiminishing = s.coolerDiminishing;
            exhaustDiminishing = s.exhaustDiminishing;
        }

        public Settings build() {
            return new Settings(baseEnergyPerTick, energyCapacity, maxOutputPerTick, s.burnTimePermille, pauseWhenFull, pushEnergy,
                    maxTemperature, heatPerTickMilli, ambientCoolingMilli, dissipationAtMaxMilli, thresholdsPermille,
                    efficienciesPermille, smoothEfficiency, restartPermille, overheatDamage, s.overheatDamagePermille,
                    s.overheatDamageAmount, s.overheatDamageInterval, overheatExplosion, overheatExplosionDelay,
                    s.overheatExplosionPower, s.overheatExplosionBreaksBlocks, maxUpgrades, s.maxWaterCoolers, maxSuperChargers,
                    s.maxHeatExhausts, s.coolerCapacity, coolerWaterPerTick, coolerCoolingMilli, s.coolerFuelSavingPermille,
                    coolerDiminishing, coolerPassive, coolerPassiveCoolingMilli, s.chargerEnergyPermille, s.chargerFuelPermille,
                    s.chargerHeatPermille, chargerStacking, chargerDiminishing, exhaustPassiveCoolingMilli, exhaustActiveCoolingMilli,
                    exhaustActivePermille, exhaustActiveEnergy, exhaustDiminishing, s.exhaustParticles,
                    coolerRegenMilli, coolerTakeTurns);
        }
    }
}
