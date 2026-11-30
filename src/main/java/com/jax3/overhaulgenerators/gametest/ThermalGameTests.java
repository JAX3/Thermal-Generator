package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the GameTest functions. Each one has a test instance in
 * {@code data/overhaulgenerators/test_instance/<name>.json} (structure, environment, time limit). Run them all with
 * {@code ./gradlew runGameTestServer}, or in game with {@code /test runall}. They're left out of the released jar.
 */
public final class ThermalGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, OverhaulGenerators.MOD_ID);

    static {
        FUNCTIONS.register("burns_coal_into_exact_energy", () -> GeneratorTests::burnsCoalIntoExactEnergy);
        FUNCTIONS.register("runs_on_its_own_ticker", () -> GeneratorTests::runsOnItsOwnTicker);
        FUNCTIONS.register("lava_bucket_leaves_bucket_in_output", () -> GeneratorTests::lavaBucketLeavesBucketInOutput);
        FUNCTIONS.register("output_full_blocks_next_fuel", () -> GeneratorTests::outputFullBlocksNextFuel);
        FUNCTIONS.register("pauses_fuel_when_buffer_full", () -> GeneratorTests::pausesFuelWhenBufferFull);
        FUNCTIONS.register("shuts_down_and_restarts", () -> GeneratorTests::shutsDownAndRestarts);
        FUNCTIONS.register("hot_generator_is_less_efficient", () -> GeneratorTests::hotGeneratorIsLessEfficient);
        FUNCTIONS.register("cools_when_idle", () -> GeneratorTests::coolsWhenIdle);
        FUNCTIONS.register("hopper_side_accepts_only_fuel", () -> GeneratorTests::hopperSideAcceptsOnlyFuel);
        FUNCTIONS.register("fuel_override_applies", () -> GeneratorTests::fuelOverrideApplies);
        FUNCTIONS.register("state_survives_save_and_load", () -> GeneratorTests::stateSurvivesSaveAndLoad);
        FUNCTIONS.register("super_charger_boosts_energy", () -> UpgradeTests::superChargerBoostsEnergy);
        FUNCTIONS.register("upgrade_limits_apply", () -> UpgradeTests::upgradeLimitsApply);
        FUNCTIONS.register("upgrade_facing_away_does_not_attach", () -> UpgradeTests::upgradeFacingAwayDoesNotAttach);
        FUNCTIONS.register("removing_upgrade_updates_at_once", () -> UpgradeTests::removingUpgradeUpdatesAtOnce);
        FUNCTIONS.register("water_cooler_uses_water_and_cools", () -> UpgradeTests::waterCoolerUsesWaterAndCools);
        FUNCTIONS.register("water_cooler_saves_fuel", () -> UpgradeTests::waterCoolerSavesFuel);
        FUNCTIONS.register("heat_exhaust_fan_uses_energy", () -> UpgradeTests::heatExhaustFanUsesEnergy);
        FUNCTIONS.register("water_cooler_takes_water_by_pipe", () -> UpgradeTests::waterCoolerTakesWaterByPipe);
        FUNCTIONS.register("biomass_burns_into_exact_energy", () -> BiomassTests::burnsBiomassIntoExactEnergy);
        FUNCTIONS.register("biomass_block_burns_nine_times_as_long", () -> BiomassTests::biomassBlockBurnsNineTimesAsLong);
        FUNCTIONS.register("biomass_burner_accepts_only_biomass", () -> BiomassTests::acceptsOnlyBiomass);
        FUNCTIONS.register("biomass_burner_pauses_when_full", () -> BiomassTests::pausesWhenFull);
        FUNCTIONS.register("biomass_burner_runs_on_its_own_ticker", () -> BiomassTests::runsOnItsOwnTicker);
        FUNCTIONS.register("biomass_burner_survives_save_and_load", () -> BiomassTests::stateSurvivesSaveAndLoad);
        FUNCTIONS.register("boiler_takes_only_extra_heat", () -> BoilerTests::takesOnlyExtraHeat);
        FUNCTIONS.register("boiler_steam_and_water_are_exact", () -> BoilerTests::steamAndWaterAreExact);
        FUNCTIONS.register("boiler_full_steam_stops_unless_valve", () -> BoilerTests::fullSteamStopsUnlessValve);
        FUNCTIONS.register("boiler_no_water_no_boiling", () -> BoilerTests::noWaterNoBoiling);
        FUNCTIONS.register("boilers_come_last", () -> BoilerTests::boilersComeLast);
        FUNCTIONS.register("boiler_limits_and_mounting", () -> BoilerTests::boilerLimitsAndMounting);
        FUNCTIONS.register("bucket_fills_boiler", () -> BoilerTests::bucketFillsBoiler);
        FUNCTIONS.register("burner_heats_and_drives_boiler", () -> BoilerTests::burnerHeatsAndDrivesBoiler);
        FUNCTIONS.register("coolers_and_exhausts_cool_burner", () -> BoilerTests::coolersAndExhaustsCoolBurner);
        FUNCTIONS.register("turbine_halves_act_as_one", () -> TurbineTests::twoHalvesActAsOne);
        FUNCTIONS.register("turbine_rotor_speed_sets_power", () -> TurbineTests::rotorSpeedSetsPower);
        FUNCTIONS.register("turbine_accepts_only_steam", () -> TurbineTests::acceptsOnlySteam);
        FUNCTIONS.register("boiler_feeds_turbine", () -> TurbineTests::boilerFeedsTurbine);
        FUNCTIONS.register("condenser_returns_water", () -> TurbineTests::condenserReturnsWater);
        FUNCTIONS.register("turbine_survives_save_and_load", () -> TurbineTests::turbineSurvivesSaveAndLoad);
        FUNCTIONS.register("stack_settles_as_planned", () -> TurbineTests::stackSettlesAsPlanned);
        FUNCTIONS.register("water_cooler_makes_its_own_water", () -> UpgradeTests::waterCoolerMakesItsOwnWater);
        FUNCTIONS.register("two_water_coolers_keep_up", () -> UpgradeTests::twoWaterCoolersKeepUp);
        FUNCTIONS.register("boiler_needs_power", () -> BoilerTests::boilerNeedsPower);
        FUNCTIONS.register("cooler_feeds_boiler", () -> BoilerTests::coolerFeedsBoiler);
        FUNCTIONS.register("biomass_recipes_load", () -> BiomassTests::recipesLoad);
        FUNCTIONS.register("super_charger_boosts_burner", () -> BiomassTests::superChargerBoostsBurner);
        FUNCTIONS.register("water_cooler_saves_biomass", () -> BiomassTests::waterCoolerSavesBiomass);
        FUNCTIONS.register("heat_exhaust_draws_the_burner", () -> BiomassTests::heatExhaustDrawsTheBurner);
        FUNCTIONS.register("removing_upgrade_from_burner_updates_at_once", () -> BiomassTests::removingUpgradeFromBurnerUpdatesAtOnce);
    }

    private ThermalGameTests() {
    }
}
