package com.jax3.overhaulgenerators.config;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import java.util.List;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Every gameplay number of the mod, in {@code overhaulgenerators-server.toml} (one per world, synced to clients). The
 * values are read into an immutable {@link Settings} snapshot when the file loads or changes; the game only ever reads
 * the snapshot, so a half-edited file can't leave the generator in a mixed state.
 */
public final class TGConfig {
    public static final ModConfigSpec SPEC;

    // Generator
    public static final ModConfigSpec.IntValue BASE_ENERGY_PER_TICK;
    public static final ModConfigSpec.IntValue ENERGY_CAPACITY;
    public static final ModConfigSpec.IntValue MAX_OUTPUT_PER_TICK;
    public static final ModConfigSpec.DoubleValue BURN_TIME_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue PAUSE_WHEN_FULL;
    public static final ModConfigSpec.BooleanValue PUSH_ENERGY;

    // Heat
    public static final ModConfigSpec.IntValue MAX_TEMPERATURE;
    public static final ModConfigSpec.DoubleValue HEAT_PER_TICK;
    public static final ModConfigSpec.DoubleValue AMBIENT_COOLING;
    public static final ModConfigSpec.DoubleValue DISSIPATION_AT_MAX;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> STATE_THRESHOLDS;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> STATE_EFFICIENCIES;
    public static final ModConfigSpec.BooleanValue SMOOTH_EFFICIENCY;
    public static final ModConfigSpec.IntValue RESTART_TEMPERATURE_PERCENT;

    // Overheating
    public static final ModConfigSpec.BooleanValue OVERHEAT_DAMAGE;
    public static final ModConfigSpec.IntValue OVERHEAT_DAMAGE_PERCENT;
    public static final ModConfigSpec.DoubleValue OVERHEAT_DAMAGE_AMOUNT;
    public static final ModConfigSpec.IntValue OVERHEAT_DAMAGE_INTERVAL;
    public static final ModConfigSpec.BooleanValue OVERHEAT_EXPLOSION;
    public static final ModConfigSpec.IntValue OVERHEAT_EXPLOSION_DELAY;
    public static final ModConfigSpec.DoubleValue OVERHEAT_EXPLOSION_POWER;
    public static final ModConfigSpec.BooleanValue OVERHEAT_EXPLOSION_BREAKS_BLOCKS;

    // Upgrades
    public static final ModConfigSpec.IntValue MAX_UPGRADES;
    public static final ModConfigSpec.IntValue MAX_WATER_COOLERS;
    public static final ModConfigSpec.IntValue MAX_SUPER_CHARGERS;
    public static final ModConfigSpec.IntValue MAX_HEAT_EXHAUSTS;

    // Water Cooler
    public static final ModConfigSpec.IntValue COOLER_CAPACITY;
    public static final ModConfigSpec.IntValue COOLER_WATER_PER_TICK;
    public static final ModConfigSpec.DoubleValue COOLER_COOLING;
    public static final ModConfigSpec.IntValue COOLER_FUEL_SAVING_PERCENT;
    public static final ModConfigSpec.DoubleValue COOLER_DIMINISHING;
    public static final ModConfigSpec.BooleanValue COOLER_PASSIVE;
    public static final ModConfigSpec.DoubleValue COOLER_PASSIVE_COOLING;
    public static final ModConfigSpec.DoubleValue COOLER_REGEN_PER_TICK;
    public static final ModConfigSpec.BooleanValue COOLER_TAKE_TURNS;

    // Super Charger
    public static final ModConfigSpec.IntValue CHARGER_ENERGY_PERCENT;
    public static final ModConfigSpec.IntValue CHARGER_FUEL_PERCENT;
    public static final ModConfigSpec.IntValue CHARGER_HEAT_PERCENT;
    public static final ModConfigSpec.EnumValue<StackingMode> CHARGER_STACKING;
    public static final ModConfigSpec.DoubleValue CHARGER_DIMINISHING;

    // Heat Exhaust
    public static final ModConfigSpec.DoubleValue EXHAUST_PASSIVE_COOLING;
    public static final ModConfigSpec.DoubleValue EXHAUST_ACTIVE_COOLING;
    public static final ModConfigSpec.IntValue EXHAUST_ACTIVE_PERCENT;
    public static final ModConfigSpec.IntValue EXHAUST_ACTIVE_ENERGY;
    public static final ModConfigSpec.DoubleValue EXHAUST_DIMINISHING;
    public static final ModConfigSpec.BooleanValue EXHAUST_PARTICLES;

    // Biomass Burner
    public static final ModConfigSpec.IntValue BURNER_ENERGY_PER_TICK;
    public static final ModConfigSpec.IntValue BURNER_ENERGY_CAPACITY;
    public static final ModConfigSpec.IntValue BURNER_MAX_OUTPUT_PER_TICK;
    public static final ModConfigSpec.DoubleValue BURNER_BURN_TIME_MULTIPLIER;
    public static final ModConfigSpec.BooleanValue BURNER_PAUSE_WHEN_FULL;
    public static final ModConfigSpec.BooleanValue BURNER_PUSH_ENERGY;
    public static final ModConfigSpec.IntValue BURNER_EXHAUST_ENERGY_PERCENT;
    public static final ModConfigSpec.DoubleValue BURNER_HEAT_PER_TICK;
    public static final ModConfigSpec.DoubleValue BURNER_AMBIENT_COOLING;
    public static final ModConfigSpec.DoubleValue BURNER_DISSIPATION_AT_MAX;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> BURNER_STATE_THRESHOLDS;
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> BURNER_STATE_EFFICIENCIES;
    public static final ModConfigSpec.IntValue BURNER_RESTART_TEMPERATURE_PERCENT;

    // Boiler
    public static final ModConfigSpec.IntValue BOILER_MAX_PER_GENERATOR;
    public static final ModConfigSpec.IntValue BOILER_BOIL_POINT_PERCENT;
    public static final ModConfigSpec.DoubleValue BOILER_MAX_HEAT_PER_TICK;
    public static final ModConfigSpec.IntValue BOILER_STEAM_PER_HEAT;
    public static final ModConfigSpec.IntValue BOILER_STEAM_EXPANSION;
    public static final ModConfigSpec.IntValue BOILER_WATER_CAPACITY;
    public static final ModConfigSpec.IntValue BOILER_STEAM_CAPACITY;
    public static final ModConfigSpec.DoubleValue BOILER_DIMINISHING;
    public static final ModConfigSpec.BooleanValue BOILER_SAFETY_VALVE;
    public static final ModConfigSpec.IntValue BOILER_ENERGY_PER_TICK;

    // Steam Turbine
    public static final ModConfigSpec.IntValue TURBINE_MAX_STEAM_PER_TICK;
    public static final ModConfigSpec.IntValue TURBINE_RATED_ENERGY;
    public static final ModConfigSpec.DoubleValue TURBINE_SPIN_UP;
    public static final ModConfigSpec.DoubleValue TURBINE_SPIN_DOWN;
    public static final ModConfigSpec.IntValue TURBINE_STEAM_CAPACITY;
    public static final ModConfigSpec.IntValue TURBINE_ENERGY_CAPACITY;
    public static final ModConfigSpec.IntValue TURBINE_MAX_OUTPUT;
    public static final ModConfigSpec.IntValue TURBINE_CONDENSER_PERCENT;
    public static final ModConfigSpec.BooleanValue TURBINE_PAUSE_WHEN_FULL;

    private static volatile Settings current;
    private static volatile BoilerSettings currentBoiler;
    private static volatile BurnerSettings currentBurner;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("The Thermal Generator itself.").push("generator");
        BASE_ENERGY_PER_TICK = b.comment("FE made per tick while burning, at 100% efficiency and with no upgrades.")
                .defineInRange("baseEnergyPerTick", 80, 1, 1_000_000);
        ENERGY_CAPACITY = b.comment("FE the generator's buffer holds.")
                .defineInRange("energyCapacity", 100_000, 1, 1_000_000_000);
        MAX_OUTPUT_PER_TICK = b.comment("Most FE per tick the generator pushes into (or lets be pulled by) its neighbours, all sides together.")
                .defineInRange("maxOutputPerTick", 1_000, 0, 1_000_000_000);
        BURN_TIME_MULTIPLIER = b.comment("A fuel burns for its furnace burn time times this (coal: 1600 ticks x this).")
                .defineInRange("burnTimeMultiplier", 1.0, 0.01, 100.0);
        PAUSE_WHEN_FULL = b.comment("Stop burning fuel while the buffer is full, so no fuel is wasted. If false it keeps burning and the FE is lost.")
                .define("pauseWhenFull", true);
        PUSH_ENERGY = b.comment("Push FE into neighbouring blocks that accept it. If false, cables must pull it out.")
                .define("pushEnergy", true);
        b.pop();

        b.comment("Heat. Heat rises while it burns and falls all the time; the hotter it is, the less FE each tick of fuel gives.").push("heat");
        MAX_TEMPERATURE = b.comment("The temperature at which it shuts down.")
                .defineInRange("maxTemperature", 1_000, 10, 1_000_000);
        HEAT_PER_TICK = b.comment("Heat added per tick while burning, before Super Chargers and fuel heat multipliers.")
                .defineInRange("heatPerTick", 1.2, 0.0, 1_000_000.0);
        AMBIENT_COOLING = b.comment("Heat lost to the air every tick, burning or not.")
                .defineInRange("ambientCooling", 0.5, 0.0, 1_000_000.0);
        DISSIPATION_AT_MAX = b.comment("Extra heat lost per tick, in proportion to how hot it is: this much at the maximum temperature, half at half.")
                .defineInRange("dissipationAtMax", 1.0, 0.0, 1_000_000.0);
        STATE_THRESHOLDS = b.comment("Where each heat state starts, in percent of maxTemperature: Optimal, Warm, Hot, Overheating, Critical, Thermal shutdown.",
                        "Six whole numbers, rising, the first 0. Reaching the last one shuts the generator down.")
                .defineList("stateThresholds", List.of(0, 25, 50, 75, 90, 100), () -> 0, TGConfig::isPercent);
        STATE_EFFICIENCIES = b.comment("The efficiency in each heat state, in percent (the FE each tick of fuel gives). Six numbers, in the same order.")
                .defineList("stateEfficiencies", List.of(100, 85, 65, 40, 20, 0), () -> 0, TGConfig::isPercent);
        SMOOTH_EFFICIENCY = b.comment("If true, efficiency slides smoothly from one state's value to the next instead of stepping at each threshold.")
                .define("smoothEfficiency", false);
        RESTART_TEMPERATURE_PERCENT = b.comment("After a thermal shutdown, the generator starts again once it has cooled to this percent of maxTemperature.")
                .defineInRange("restartTemperaturePercent", 40, 0, 99);
        b.pop();

        b.comment("What happens when it runs too hot. Both are off by default.").push("overheating");
        OVERHEAT_DAMAGE = b.comment("Burn living things touching the generator while it is at or above overheatDamagePercent.")
                .define("damageEnabled", false);
        OVERHEAT_DAMAGE_PERCENT = b.comment("The temperature, in percent of maxTemperature, from which it burns.")
                .defineInRange("damagePercent", 90, 0, 100);
        OVERHEAT_DAMAGE_AMOUNT = b.comment("Damage dealt each time (2 = one heart).")
                .defineInRange("damageAmount", 2.0, 0.0, 1_000.0);
        OVERHEAT_DAMAGE_INTERVAL = b.comment("Ticks between burns.")
                .defineInRange("damageInterval", 20, 1, 72_000);
        OVERHEAT_EXPLOSION = b.comment("Explode if it stays at its maximum temperature for explosionDelay ticks.")
                .define("explosionEnabled", false);
        OVERHEAT_EXPLOSION_DELAY = b.comment("Ticks at maximum temperature before it explodes.")
                .defineInRange("explosionDelay", 100, 1, 72_000);
        OVERHEAT_EXPLOSION_POWER = b.comment("Explosion strength (TNT is 4).")
                .defineInRange("explosionPower", 3.0, 0.0, 20.0);
        OVERHEAT_EXPLOSION_BREAKS_BLOCKS = b.comment("If false, the explosion hurts entities but breaks no blocks.")
                .define("explosionBreaksBlocks", true);
        b.pop();

        b.comment("Upgrades: half-slabs placed against the generator's faces. Upgrades over a limit stay in place but do nothing.").push("upgrades");
        MAX_UPGRADES = b.comment("Most upgrades of any kind that work on one generator.")
                .defineInRange("maxUpgrades", 6, 0, 6);
        MAX_WATER_COOLERS = b.comment("Most Water Coolers that work on one generator.")
                .defineInRange("maxWaterCoolers", 6, 0, 6);
        MAX_SUPER_CHARGERS = b.comment("Most Super Chargers that work on one generator.")
                .defineInRange("maxSuperChargers", 3, 0, 6);
        MAX_HEAT_EXHAUSTS = b.comment("Most Heat Exhausts that work on one generator.")
                .defineInRange("maxHeatExhausts", 6, 0, 6);

        b.comment("Water Cooler: uses water to take heat away and stretch each fuel item.").push("waterCooler");
        COOLER_CAPACITY = b.comment("Water it holds, in mB.")
                .defineInRange("tankCapacity", 8_000, 1_000, 1_000_000);
        COOLER_WATER_PER_TICK = b.comment("Water used per tick while it is cooling (only while the generator has heat to take away).")
                .defineInRange("waterPerTick", 1, 1, 10_000);
        COOLER_COOLING = b.comment("Heat it takes away per tick while it has water.")
                .defineInRange("coolingPerTick", 0.4, 0.0, 1_000_000.0);
        COOLER_FUEL_SAVING_PERCENT = b.comment("While it has water, fuel burns this much slower, in percent (more FE from each item).")
                .defineInRange("fuelSavingPercent", 10, 0, 90);
        COOLER_DIMINISHING = b.comment("Each extra Water Cooler works this much as well as the one before (1 = no loss, 0.5 = half).")
                .defineInRange("diminishingReturns", 0.85, 0.0, 1.0);
        COOLER_PASSIVE = b.comment("If true, a Water Cooler with no water still takes a little heat away through its fins.")
                .define("passiveCoolingEnabled", true);
        COOLER_PASSIVE_COOLING = b.comment("Heat a dry Water Cooler takes away per tick, if passiveCoolingEnabled.")
                .defineInRange("passiveCoolingPerTick", 0.1, 0.0, 1_000_000.0);
        COOLER_REGEN_PER_TICK = b.comment("Water each Water Cooler makes by itself per tick, in mB (it condenses it from the air). 0 = none.",
                        "It fills its own tank first; once that is full, the water goes to its generator's Boilers.",
                        "The default is less than waterPerTick, so one cooler working every tick slowly runs dry; two taking turns keep up and have water to spare.")
                .defineInRange("waterMadePerTick", 0.75, 0.0, 10_000.0);
        COOLER_TAKE_TURNS = b.comment("If true, a generator's Water Coolers take turns: each tick half of them (rounded up) cool, in rotation.",
                        "With the default waterMadePerTick, two coolers then keep up with their own water use.")
                .define("takeTurns", true);
        b.pop();

        b.comment("Super Charger: more FE per tick, but fuel burns faster and heat rises faster.").push("superCharger");
        CHARGER_ENERGY_PERCENT = b.comment("Extra FE per tick, in percent.")
                .defineInRange("energyBonusPercent", 75, 0, 10_000);
        CHARGER_FUEL_PERCENT = b.comment("Extra fuel use, in percent (fuel burns this much faster).")
                .defineInRange("fuelBonusPercent", 50, 0, 10_000);
        CHARGER_HEAT_PERCENT = b.comment("Extra heat per tick, in percent.")
                .defineInRange("heatBonusPercent", 60, 0, 10_000);
        CHARGER_STACKING = b.comment("How several Super Chargers combine: ADDITIVE (bonuses add up) or MULTIPLICATIVE (bonuses multiply).")
                .defineEnum("stackingMode", StackingMode.ADDITIVE);
        CHARGER_DIMINISHING = b.comment("Each extra Super Charger works this much as well as the one before (1 = no loss).")
                .defineInRange("diminishingReturns", 0.8, 0.0, 1.0);
        b.pop();

        b.comment("Heat Exhaust: vents heat into the air all the time, and harder (using FE) when the generator runs hot.").push("heatExhaust");
        EXHAUST_PASSIVE_COOLING = b.comment("Heat it vents per tick, all the time.")
                .defineInRange("passiveCoolingPerTick", 0.2, 0.0, 1_000_000.0);
        EXHAUST_ACTIVE_COOLING = b.comment("Extra heat its fan vents per tick while the generator is at or above activePercent.")
                .defineInRange("activeCoolingPerTick", 0.4, 0.0, 1_000_000.0);
        EXHAUST_ACTIVE_PERCENT = b.comment("The temperature, in percent of maxTemperature, from which the fan runs.")
                .defineInRange("activePercent", 50, 0, 100);
        EXHAUST_ACTIVE_ENERGY = b.comment("FE per tick the fan takes from the generator's buffer while running (it doesn't run without it). 0 = free.")
                .defineInRange("activeEnergyPerTick", 20, 0, 1_000_000);
        EXHAUST_DIMINISHING = b.comment("Each extra Heat Exhaust works this much as well as the one before (1 = no loss).")
                .defineInRange("diminishingReturns", 0.75, 0.0, 1.0);
        EXHAUST_PARTICLES = b.comment("Show smoke from Heat Exhausts and a hot generator.")
                .define("particles", true);
        b.pop();
        b.pop();

        b.comment("The Biomass Burner: burns Biomass (and anything in the overhaulgenerators:biomass_burner_fuels data map) into FE.",
                "It heats up more gently than the Thermal Generator (see [biomassBurner.heat]). Upgrades use the [upgrades] numbers;",
                "Heat Exhausts also add the flue bonus below.",
                "How long each item burns is set in the data map.").push("biomassBurner");
        BURNER_ENERGY_PER_TICK = b.comment("FE made per tick while burning.")
                .defineInRange("energyPerTick", 40, 1, 1_000_000);
        BURNER_ENERGY_CAPACITY = b.comment("FE the burner's buffer holds.")
                .defineInRange("energyCapacity", 50_000, 1, 1_000_000_000);
        BURNER_MAX_OUTPUT_PER_TICK = b.comment("Most FE per tick it pushes into (or lets be pulled by) its neighbours, all sides together.")
                .defineInRange("maxOutputPerTick", 500, 0, 1_000_000_000);
        BURNER_BURN_TIME_MULTIPLIER = b.comment("Each item burns for its data-map burn time times this.")
                .defineInRange("burnTimeMultiplier", 1.0, 0.01, 100.0);
        BURNER_PAUSE_WHEN_FULL = b.comment("Stop burning while the buffer is full, so no biomass is wasted.")
                .define("pauseWhenFull", true);
        BURNER_PUSH_ENERGY = b.comment("Push FE into neighbouring blocks that accept it. If false, cables must pull it out.")
                .define("pushEnergy", true);
        BURNER_EXHAUST_ENERGY_PERCENT = b.comment("Extra FE per tick from each Heat Exhaust on the burner, in percent: it works as a flue, drawing air through",
                        "the firebox. Biomass doesn't burn any faster. Several use the Heat Exhaust's diminishingReturns; the limits are in [upgrades].")
                .defineInRange("heatExhaustEnergyBonusPercent", 10, 0, 1_000);
        b.comment("The Biomass Burner's heat. It works like the Thermal Generator's ([heat], same maxTemperature) but gentler,",
                "so a Boiler can use it. Upgrades act on it as on the generator. It never burns things or explodes.").push("heat");
        BURNER_HEAT_PER_TICK = b.comment("Heat added per tick while burning, before Super Chargers.")
                .defineInRange("heatPerTick", 1.0, 0.0, 1_000_000.0);
        BURNER_AMBIENT_COOLING = b.comment("Heat lost to the air every tick, burning or not.")
                .defineInRange("ambientCooling", 0.5, 0.0, 1_000_000.0);
        BURNER_DISSIPATION_AT_MAX = b.comment("Extra heat lost per tick in proportion to how hot it is: this much at the maximum temperature.")
                .defineInRange("dissipationAtMax", 1.0, 0.0, 1_000_000.0);
        BURNER_STATE_THRESHOLDS = b.comment("Where each heat state starts, in percent of maxTemperature (six rising whole numbers from 0).")
                .defineList("stateThresholds", List.of(0, 25, 50, 75, 90, 100), () -> 0, TGConfig::isPercent);
        BURNER_STATE_EFFICIENCIES = b.comment("The efficiency in each heat state, in percent. Gentler than the generator's: no loss until Hot.")
                .defineList("stateEfficiencies", List.of(100, 100, 90, 75, 50, 0), () -> 0, TGConfig::isPercent);
        BURNER_RESTART_TEMPERATURE_PERCENT = b.comment("After a shutdown it starts again once cooled to this percent of maxTemperature.")
                .defineInRange("restartTemperaturePercent", 40, 0, 99);
        b.pop();
        b.pop();

        b.comment("The Boiler: a block whose back is against a Thermal Generator or Biomass Burner. It takes the heat above its boil point",
                "(after all other cooling) and boils water into steam, sent up out of its top.").push("boiler");
        BOILER_MAX_PER_GENERATOR = b.comment("Most Boilers that work on one generator. They don't count towards [upgrades] maxUpgrades.")
                .defineInRange("maxBoilers", 2, 0, 6);
        BOILER_BOIL_POINT_PERCENT = b.comment("It never cools the generator below this, in percent of the generator's maximum temperature.")
                .defineInRange("boilPointPercent", 40, 0, 100);
        BOILER_MAX_HEAT_PER_TICK = b.comment("Most heat one Boiler takes per tick.")
                .defineInRange("maxHeatPerTick", 0.3, 0.0, 1_000_000.0);
        BOILER_STEAM_PER_HEAT = b.comment("mB of steam made from each 1 heat taken.")
                .defineInRange("steamPerHeat", 20, 1, 100_000);
        BOILER_STEAM_EXPANSION = b.comment("mB of steam made from each mB of water.")
                .defineInRange("steamExpansion", 10, 1, 10_000);
        BOILER_WATER_CAPACITY = b.comment("Water it holds, in mB.")
                .defineInRange("waterCapacity", 16_000, 1_000, 1_000_000);
        BOILER_STEAM_CAPACITY = b.comment("Steam it holds, in mB.")
                .defineInRange("steamCapacity", 8_000, 100, 1_000_000);
        BOILER_DIMINISHING = b.comment("Each extra Boiler on a generator takes this much as much heat as the one before (1 = no loss).")
                .defineInRange("diminishingReturns", 0.85, 0.0, 1.0);
        BOILER_SAFETY_VALVE = b.comment("If true, a Boiler whose steam tank is full keeps boiling and vents the steam; if false it stops taking heat.")
                .define("safetyValve", false);
        BOILER_ENERGY_PER_TICK = b.comment("FE per tick a Boiler takes from its generator's buffer while it boils (its feed pump). Without it, it doesn't boil. 0 = free.")
                .defineInRange("energyPerTick", 5, 0, 1_000_000);
        b.pop();

        b.comment("The Steam Turbine: two blocks tall, standing on a Boiler (or fed steam by pipe). Steam sets how fast its rotor wants to",
                "spin; how fast it actually spins sets the FE.").push("steamTurbine");
        TURBINE_MAX_STEAM_PER_TICK = b.comment("Most steam it uses per tick, in mB. Using this much spins it to full speed.")
                .defineInRange("maxSteamPerTick", 40, 1, 1_000_000);
        TURBINE_RATED_ENERGY = b.comment("FE per tick at full rotor speed.")
                .defineInRange("ratedEnergyPerTick", 100, 1, 1_000_000);
        TURBINE_SPIN_UP = b.comment("How fast the rotor speeds up, in percent of full speed per tick.")
                .defineInRange("spinUpPercentPerTick", 0.5, 0.01, 100.0);
        TURBINE_SPIN_DOWN = b.comment("How fast the rotor slows down, in percent of full speed per tick.")
                .defineInRange("spinDownPercentPerTick", 0.25, 0.01, 100.0);
        TURBINE_STEAM_CAPACITY = b.comment("Steam it holds, in mB.")
                .defineInRange("steamCapacity", 8_000, 100, 1_000_000);
        TURBINE_ENERGY_CAPACITY = b.comment("FE its buffer holds.")
                .defineInRange("energyCapacity", 40_000, 1, 1_000_000_000);
        TURBINE_MAX_OUTPUT = b.comment("Most FE per tick it pushes into (or lets be pulled by) neighbours.")
                .defineInRange("maxOutputPerTick", 400, 0, 1_000_000_000);
        TURBINE_CONDENSER_PERCENT = b.comment("Share of the water in the steam it uses that its condenser sends back down into the block below (the Boiler).")
                .defineInRange("condenserReturnPercent", 60, 0, 90);
        TURBINE_PAUSE_WHEN_FULL = b.comment("Stop taking steam while the FE buffer is full (the rotor slows down). If false it keeps running and the FE is lost.")
                .define("pauseWhenFull", true);
        b.pop();

        SPEC = b.build();
    }

    private TGConfig() {
    }

    private static boolean isPercent(Object o) {
        return o instanceof Integer i && i >= 0 && i <= 100;
    }

    /** The current settings: the loaded config, or the defaults before any config has loaded. */
    public static Settings settings() {
        Settings s = current;
        if (s == null) {
            s = Settings.defaults();
            current = s;
        }
        return s;
    }

    /** The Boiler's and Steam Turbine's settings: the loaded config, or the defaults before any config has loaded. */
    public static BoilerSettings boiler() {
        BoilerSettings s = currentBoiler;
        if (s == null) {
            s = BoilerSettings.DEFAULTS;
            currentBoiler = s;
        }
        return s;
    }

    /** Uses {@code settings} for Boilers and Turbines until the config next loads (GameTests). */
    public static void overrideBoiler(BoilerSettings settings) {
        currentBoiler = settings;
    }

    /** The Biomass Burner's settings: the loaded config, or the defaults before any config has loaded. */
    public static BurnerSettings burner() {
        BurnerSettings s = currentBurner;
        if (s == null) {
            s = BurnerSettings.DEFAULTS;
            currentBurner = s;
        }
        return s;
    }

    private static volatile Settings burnerHeat;
    private static volatile Settings burnerHeatFrom;
    private static volatile BurnerSettings burnerHeatFromBurner;

    /**
     * The settings the Biomass Burner's heat works with: the generator's settings (upgrades, maxTemperature) with the
     * burner's own heat numbers, and no overheat damage or explosions.
     */
    public static Settings burnerHeat() {
        Settings base = settings();
        BurnerSettings b = burner();
        Settings cached = burnerHeat;
        if (cached != null && burnerHeatFrom == base && burnerHeatFromBurner == b) return cached;
        Settings made = b.heatSettings(base);
        burnerHeat = made;
        burnerHeatFrom = base;
        burnerHeatFromBurner = b;
        return made;
    }

    /** Uses {@code settings} for the Biomass Burner until the config next loads (GameTests). */
    public static void overrideBurner(BurnerSettings settings) {
        currentBurner = settings;
    }

    /** Uses {@code settings} until the config next loads (GameTests). */
    public static void override(Settings settings) {
        current = settings;
    }

    public static void onLoad(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SPEC) refresh();
    }

    public static void onReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) refresh();
    }

    private static void refresh() {
        current = Settings.fromConfig();
        currentBurner = BurnerSettings.fromConfig();
        currentBoiler = BoilerSettings.fromConfig();
        OverhaulGenerators.LOGGER.debug("Thermal Generator settings loaded: {}", current);
        OverhaulGenerators.LOGGER.debug("Biomass Burner settings loaded: {}", currentBurner);
    }
}
