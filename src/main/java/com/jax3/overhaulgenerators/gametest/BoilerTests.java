package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.block.BoilerBlock;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.BoilerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.config.BoilerSettings;
import com.jax3.overhaulgenerators.config.BurnerSettings;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.logic.UpgradeEffects;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModFluids;
import com.jax3.overhaulgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import static com.jax3.overhaulgenerators.gametest.GeneratorTests.GEN;
import static com.jax3.overhaulgenerators.gametest.GeneratorTests.generator;
import static com.jax3.overhaulgenerators.gametest.GeneratorTests.tick;

/** The Boiler on a Thermal Generator or Biomass Burner, and the burner's heat. */
final class BoilerTests {
    private BoilerTests() {
    }

    /** Puts a Boiler with its back against the generator's {@code face}, holding {@code water} mB. */
    static BoilerBlockEntity boiler(GameTestHelper helper, Direction face, int water) {
        BlockPos pos = GEN.relative(face);
        helper.setBlock(pos, ModBlocks.BOILER.get().defaultBlockState().setValue(BoilerBlock.FACING, face));
        BoilerBlockEntity boiler = helper.getBlockEntity(pos, BoilerBlockEntity.class);
        boiler.water().setAmount(water);
        // Boilers pay for their feed pumps from the generator's buffer: give it plenty.
        if (helper.getLevel().getBlockEntity(helper.absolutePos(GEN)) instanceof com.jax3.overhaulgenerators.blockentity.UpgradeHost host) {
            host.energy().set(host.energy().getCapacity());
        }
        return boiler;
    }

    /** The heat a generator still has after its own cooling (no upgrades but Boilers). */
    static int afterOwnCooling(int heat, Settings s) {
        return heat - s.ambientCoolingMilli() - HeatModel.dissipation(heat, s);
    }

    /** At or below the boil point it takes nothing; above, exactly min(its limit, what's over the boil point). */
    static void takesOnlyExtraHeat(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        BoilerSettings b = TGConfig.boiler();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 4_000);
        int boilPoint = b.boilPointMilli(s);
        // After its own cooling it lands just under the boil point: nothing to take.
        gen.setHeatMilli(boilPoint);
        tick(gen, 1);
        helper.assertValueEqual(boiler.takenMilli(), 0, "heat taken at the boil point");
        helper.assertValueEqual(boiler.status(), BoilerBlockEntity.Status.BELOW_BOIL_POINT, "status");
        // Well over it: its limit.
        int hot = boilPoint + 100_000;
        gen.setHeatMilli(hot);
        tick(gen, 1);
        int expected = Math.min(b.maxHeatPerTickMilli(), afterOwnCooling(hot, s) - boilPoint);
        helper.assertValueEqual(boiler.takenMilli(), expected, "heat taken well over the boil point");
        helper.assertValueEqual(gen.heatMilli(), afterOwnCooling(hot, s) - expected, "generator heat");
        // A little over it: only the excess.
        int justOver = boilPoint + 1_100;
        gen.setHeatMilli(justOver);
        tick(gen, 1);
        int small = afterOwnCooling(justOver, s) - boilPoint;
        helper.assertTrue(small > 0 && small < b.maxHeatPerTickMilli(), "test setup: the excess should be under the limit, was " + small);
        helper.assertValueEqual(boiler.takenMilli(), small, "heat taken just over the boil point");
        helper.assertValueEqual(gen.heatMilli(), boilPoint, "it never cools the generator below the boil point");
        helper.succeed();
    }

    /** Steam made and water used follow steamPerHeat and steamExpansion exactly, fractions carried. */
    static void steamAndWaterAreExact(GameTestHelper helper) {
        BoilerSettings b = TGConfig.boiler();
        generator(helper);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 1_000);
        int take = 137; // milli-heat, deliberately not a round number
        for (int i = 0; i < 100; i++) helper.assertValueEqual(boiler.boil(1_000_000, take, b), take, "taken");
        long steamMilli = 100L * take * b.steamPerHeat();
        helper.assertValueEqual(boiler.steam().getAmount(), (int) (steamMilli / 1000), "steam (whole mB)");
        helper.assertValueEqual(boiler.water().getAmount(), 1_000 - (int) (steamMilli / (1000L * b.steamExpansion())), "water left");
        helper.succeed();
    }

    /** A full steam tank stops boiling; with the safety valve it keeps boiling and vents. */
    static void fullSteamStopsUnlessValve(GameTestHelper helper) {
        BoilerSettings before = TGConfig.boiler();
        try {
            generator(helper);
            BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 4_000);
            boiler.steam().setAmount(FluidResource.of(ModFluids.STEAM.get()), boiler.steam().capacity());
            helper.assertValueEqual(boiler.boil(100_000, 300, before), 0, "taken with a full steam tank");
            helper.assertValueEqual(boiler.status(), BoilerBlockEntity.Status.STEAM_FULL, "status");
            TGConfig.overrideBoiler(before.withSafetyValve(true));
            helper.assertValueEqual(boiler.boil(100_000, 300, TGConfig.boiler()), 300, "taken with the safety valve");
            helper.assertValueEqual(boiler.steam().getAmount(), boiler.steam().capacity(), "steam stays at capacity");
            helper.assertTrue(boiler.water().getAmount() < 4_000 || 300 * before.steamPerHeat() < 1000 * before.steamExpansion(), "water used");
        } finally {
            TGConfig.overrideBoiler(before);
        }
        helper.succeed();
    }

    /** No water: no boiling, no cooling. */
    static void noWaterNoBoiling(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 0);
        int hot = s.maxHeatMilli() * 8 / 10;
        gen.setHeatMilli(hot);
        tick(gen, 1);
        helper.assertValueEqual(boiler.takenMilli(), 0, "heat taken without water");
        helper.assertValueEqual(boiler.status(), BoilerBlockEntity.Status.NO_WATER, "status");
        helper.assertValueEqual(gen.heatMilli(), afterOwnCooling(hot, s), "generator heat");
        helper.succeed();
    }

    /** Boilers come last: with a Water Cooler too, the Boiler only gets what is left after the cooler. */
    static void boilersComeLast(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        BoilerSettings b = TGConfig.boiler();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos coolerPos = UpgradeTests.attach(helper, ModBlocks.WATER_COOLER.get(), Direction.UP);
        helper.getBlockEntity(coolerPos, WaterCoolerBlockEntity.class).tank().fill(4_000);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 4_000);
        int heat = b.boilPointMilli(s) + 700; // a cooler's 0.4 then leaves the boiler a little
        gen.setHeatMilli(heat);
        tick(gen, 1);
        int afterCooler = afterOwnCooling(heat, s) - UpgradeEffects.coolerCooling(0, s);
        int expected = Math.max(0, Math.min(b.maxHeatPerTickMilli(), afterCooler - b.boilPointMilli(s)));
        helper.assertValueEqual(boiler.takenMilli(), expected, "heat the boiler got after the cooler");
        helper.succeed();
    }

    /** At most maxBoilers work, only ones whose back is against the generator, and they don't use up upgrade slots. */
    static void boilerLimitsAndMounting(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        BoilerSettings b = TGConfig.boiler();
        boiler(helper, Direction.EAST, 1_000);
        boiler(helper, Direction.WEST, 1_000);
        boiler(helper, Direction.NORTH, 1_000);
        // Facing sideways: its back isn't against the generator.
        helper.setBlock(GEN.relative(Direction.SOUTH), ModBlocks.BOILER.get().defaultBlockState().setValue(BoilerBlock.FACING, Direction.EAST));
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().boilersAttached(), 3, "boilers mounted by their back");
        helper.assertValueEqual(gen.upgrades().boilers().size(), Math.min(3, b.maxBoilers()), "boilers working");
        helper.assertTrue(!gen.isActiveBoiler(helper.absolutePos(GEN.relative(Direction.SOUTH))), "the sideways boiler shouldn't count");
        // Upgrades still fit: Boilers don't count towards maxUpgrades.
        UpgradeTests.attach(helper, ModBlocks.SUPER_CHARGER.get(), Direction.UP);
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().activeCount(com.jax3.overhaulgenerators.block.UpgradeType.SUPER_CHARGER), 1, "chargers");
        helper.succeed();
    }

    /** A water bucket in its slot fills it and comes back out empty. */
    static void bucketFillsBoiler(GameTestHelper helper) {
        generator(helper);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 0);
        boiler.setItem(BoilerBlockEntity.SLOT_IN, new ItemStack(Items.WATER_BUCKET));
        boiler.serverTick();
        helper.assertValueEqual(boiler.water().getAmount(), 1_000, "water");
        helper.assertTrue(boiler.getItem(BoilerBlockEntity.SLOT_OUT).is(Items.BUCKET), "the empty bucket should be in the out slot");
        helper.assertTrue(boiler.getItem(BoilerBlockEntity.SLOT_IN).isEmpty(), "in slot empty");
        helper.succeed();
    }

    /** With no FE in the generator's buffer a Boiler doesn't boil; with it, it pays energyPerTick a tick it boils. */
    static void boilerNeedsPower(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        BoilerSettings b = TGConfig.boiler();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 4_000);
        int hot = b.boilPointMilli(s) + 100_000;
        gen.energy().set(0);
        gen.setHeatMilli(hot);
        tick(gen, 1);
        helper.assertValueEqual(boiler.status(), b.energyPerTick() > 0 ? BoilerBlockEntity.Status.NO_POWER : BoilerBlockEntity.Status.BOILING, "status with no FE");
        helper.assertValueEqual(boiler.takenMilli(), b.energyPerTick() > 0 ? 0 : boiler.takenMilli(), "heat taken with no FE");
        gen.energy().set(1_000);
        gen.setHeatMilli(hot);
        tick(gen, 1);
        helper.assertValueEqual(boiler.status(), BoilerBlockEntity.Status.BOILING, "status with FE");
        helper.assertValueEqual(gen.energy().getEnergy(), 1_000 - b.energyPerTick(), "FE after one tick of boiling");
        helper.succeed();
    }

    /** A Water Cooler with a full tank sends the water it makes to its generator's Boiler. */
    static void coolerFeedsBoiler(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        generator(helper);
        BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 1_000);
        BlockPos coolerPos = UpgradeTests.attach(helper, ModBlocks.WATER_COOLER.get(), Direction.UP);
        WaterCoolerBlockEntity cooler = helper.getBlockEntity(coolerPos, WaterCoolerBlockEntity.class);
        cooler.tank().setAmount(cooler.tank().capacity());
        for (int i = 0; i < 400; i++) cooler.serverTick();
        int made = (int) (400L * s.coolerRegenMilli() / 1000);
        helper.assertValueEqual(cooler.tank().getAmount(), cooler.tank().capacity(), "the cooler stays full");
        helper.assertValueEqual(boiler.water().getAmount(), 1_000 + made, "water the boiler got");
        helper.succeed();
    }

    // --- Biomass Burner heat -----------------------------------------------------------------------------------------

    static BiomassBurnerBlockEntity burner(GameTestHelper helper) {
        helper.setBlock(GEN, ModBlocks.BIOMASS_BURNER.get().defaultBlockState());
        return helper.getBlockEntity(GEN, BiomassBurnerBlockEntity.class);
    }

    /** Burning, it heats to about 50% and keeps full efficiency; a Boiler holds it near the boil point and makes steam. */
    static void burnerHeatsAndDrivesBoiler(GameTestHelper helper) {
        BurnerSettings before = TGConfig.burner();
        TGConfig.overrideBurner(before.withBuffer(1_000_000_000, false));
        try {
            Settings h = TGConfig.burnerHeat();
            BiomassBurnerBlockEntity burner = burner(helper);
            burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS_BLOCK.get(), 64));
            for (int i = 0; i < 6_000; i++) burner.serverTick();
            int permille = HeatModel.permille(burner.heatMilli(), h);
            helper.assertTrue(permille >= 470 && permille < 500, "settled heat should be just under 50%, was " + permille / 10.0 + "%");
            helper.assertValueEqual(burner.heatState(), HeatState.WARM, "heat state");
            helper.assertValueEqual(burner.efficiency(), 1000, "efficiency in Warm");
            BoilerBlockEntity boiler = boiler(helper, Direction.EAST, 16_000);
            for (int i = 0; i < 6_000; i++) {
                burner.serverTick();
                boiler.serverTick();
                boiler.steam().drain(boiler.steam().getAmount()); // as a Turbine would
            }
            int boilPoint = TGConfig.boiler().boilPointMilli(h);
            helper.assertTrue(Math.abs(burner.heatMilli() - boilPoint) <= 2_000, "with a boiler it should settle near the boil point, was "
                    + burner.heatMilli() / 1000.0 + " (boil point " + boilPoint / 1000.0 + ")");
            helper.assertTrue(boiler.steamMadeMilli() > 0, "the boiler should be making steam");
        } finally {
            TGConfig.overrideBurner(before);
        }
        helper.succeed();
    }

    /** On the burner, a Water Cooler with water and a Heat Exhaust cool it by their usual amounts. */
    static void coolersAndExhaustsCoolBurner(GameTestHelper helper) {
        Settings h = TGConfig.burnerHeat();
        BiomassBurnerBlockEntity burner = burner(helper);
        BlockPos coolerPos = UpgradeTests.attach(helper, ModBlocks.WATER_COOLER.get(), Direction.UP);
        helper.getBlockEntity(coolerPos, WaterCoolerBlockEntity.class).tank().fill(4_000);
        UpgradeTests.attach(helper, ModBlocks.HEAT_EXHAUST.get(), Direction.WEST);
        int heat = h.maxHeatMilli() * 3 / 10;
        burner.setHeatMilli(heat);
        burner.serverTick(); // not burning
        int expected = heat - h.ambientCoolingMilli() - HeatModel.dissipation(heat, h) - UpgradeEffects.exhaustPassive(1, h)
                - UpgradeEffects.coolerCooling(0, h);
        helper.assertValueEqual(burner.heatMilli(), expected, "heat after one idle tick");
        helper.succeed();
    }
}
