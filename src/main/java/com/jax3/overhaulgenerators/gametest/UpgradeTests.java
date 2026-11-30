package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.block.HeatExhaustBlock;
import com.jax3.overhaulgenerators.block.UpgradeBlock;
import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.logic.UpgradeEffects;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static com.jax3.overhaulgenerators.gametest.GeneratorTests.GEN;
import static com.jax3.overhaulgenerators.gametest.GeneratorTests.generator;
import static com.jax3.overhaulgenerators.gametest.GeneratorTests.tick;

/** The half-slab upgrades: attachment, limits and what each does. */
final class UpgradeTests {
    private UpgradeTests() {
    }

    /** Puts an upgrade on the generator's {@code face}, mounted against it. */
    static BlockPos attach(GameTestHelper helper, Block block, Direction face) {
        BlockPos pos = GEN.relative(face);
        helper.setBlock(pos, block.defaultBlockState().setValue(UpgradeBlock.FACING, face));
        return pos;
    }

    /** One Super Charger: FE per tick times the charger factor, exactly. */
    static void superChargerBoostsEnergy(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        attach(helper, ModBlocks.SUPER_CHARGER.get(), Direction.UP);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().activeCount(UpgradeType.SUPER_CHARGER), 1, "chargers");
        int factor = UpgradeEffects.chargerEnergy(1, s);
        helper.assertValueEqual(gen.madeMilli(), HeatModel.energyMilli(s, 1000, factor, 1000), "FE this tick");
        helper.assertValueEqual(gen.fuelRate(), HeatModel.fuelRate(UpgradeEffects.chargerFuel(1, s), 1000), "fuel rate");
        helper.succeed();
    }

    /** More Super Chargers than the limit: the extra ones are attached but don't work. */
    static void upgradeLimitsApply(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        for (Direction face : new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            attach(helper, ModBlocks.SUPER_CHARGER.get(), face);
        }
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().attachedCount(UpgradeType.SUPER_CHARGER), 5, "attached");
        helper.assertValueEqual(gen.upgrades().activeCount(UpgradeType.SUPER_CHARGER), Math.min(5, Math.min(s.maxSuperChargers(), s.maxUpgrades())), "working");
        helper.succeed();
    }

    /** An upgrade next to the generator but not mounted on it (facing sideways) isn't attached. */
    static void upgradeFacingAwayDoesNotAttach(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos pos = GEN.relative(Direction.NORTH);
        helper.setBlock(pos, ModBlocks.SUPER_CHARGER.get().defaultBlockState().setValue(UpgradeBlock.FACING, Direction.UP));
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().attachedCount(UpgradeType.SUPER_CHARGER), 0, "attached");
        helper.succeed();
    }

    /** Breaking an upgrade takes its effect away on the next tick. */
    static void removingUpgradeUpdatesAtOnce(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos charger = attach(helper, ModBlocks.SUPER_CHARGER.get(), Direction.EAST);
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().activeCount(UpgradeType.SUPER_CHARGER), 1, "before");
        helper.destroyBlock(charger);
        tick(gen, 1);
        helper.assertValueEqual(gen.upgrades().activeCount(UpgradeType.SUPER_CHARGER), 0, "after");
        helper.succeed();
    }

    /** A Water Cooler with water uses it while there's heat, and takes more heat away than without. */
    static void waterCoolerUsesWaterAndCools(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos pos = attach(helper, ModBlocks.WATER_COOLER.get(), Direction.UP);
        WaterCoolerBlockEntity cooler = helper.getBlockEntity(pos, WaterCoolerBlockEntity.class);
        cooler.tank().fill(1000);
        int start = s.maxHeatMilli() / 2;
        gen.setHeatMilli(start);
        tick(gen, 10);
        helper.assertValueEqual(cooler.tank().getAmount(), 1000 - 10 * s.coolerWaterPerTick(), "water left");
        helper.assertTrue(cooler.isCooling(), "should be cooling");
        // Without the cooler, the same ten ticks.
        int heat = start;
        for (int i = 0; i < 10; i++) heat = Math.max(0, heat - s.ambientCoolingMilli() - HeatModel.dissipation(heat, s));
        helper.assertTrue(gen.heatMilli() < heat, "cooler should cool: " + gen.heatMilli() + " vs " + heat);
        helper.succeed();
    }

    /** With water, a Water Cooler makes the fuel burn slower. */
    static void waterCoolerSavesFuel(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos pos = attach(helper, ModBlocks.WATER_COOLER.get(), Direction.UP);
        helper.getBlockEntity(pos, WaterCoolerBlockEntity.class).tank().fill(1000);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        tick(gen, 1);
        helper.assertValueEqual(gen.fuelRate(), HeatModel.fuelRate(1000, UpgradeEffects.coolerFuel(1, s)), "fuel rate");
        helper.assertTrue(s.coolerFuelSavingPermille() == 0 || gen.fuelRate() < 1000, "fuel should burn slower");
        helper.succeed();
    }

    /** Above its threshold, the Heat Exhaust's fan runs, paid for from the buffer, and the block shows it. */
    static void heatExhaustFanUsesEnergy(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos pos = attach(helper, ModBlocks.HEAT_EXHAUST.get(), Direction.WEST);
        gen.energy().set(1000);
        int hot = (int) ((long) s.maxHeatMilli() * Math.min(990, s.exhaustActivePermille() + 50) / 1000);
        gen.setHeatMilli(hot);
        tick(gen, 1);
        helper.assertValueEqual(gen.energy().getEnergy(), 1000 - s.exhaustActiveEnergy(), "FE after the fan ran");
        BlockState exhaust = helper.getBlockState(pos);
        helper.assertTrue(exhaust.getValue(HeatExhaustBlock.ACTIVE), "the fan should show as running");
        int expected = hot - s.ambientCoolingMilli() - HeatModel.dissipation(hot, s)
                - UpgradeEffects.exhaustPassive(1, s) - UpgradeEffects.exhaustActive(1, s);
        helper.assertValueEqual(gen.heatMilli(), Math.max(0, expected), "heat after the fan ran");
        helper.succeed();
    }

    /** Pipes fill a Water Cooler with water through its fluid capability, and can't fill it with lava. */
    static void waterCoolerTakesWaterByPipe(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.WATER_COOLER.get().defaultBlockState());
        ResourceHandler<FluidResource> fluid = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(pos), Direction.NORTH);
        helper.assertTrue(fluid != null, "no fluid capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertValueEqual(fluid.insert(FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA), 1000, tx), 0, "lava taken");
            helper.assertValueEqual(fluid.insert(FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 2500, tx), 2500, "water taken");
            tx.commit();
        }
        helper.assertValueEqual(helper.getBlockEntity(pos, WaterCoolerBlockEntity.class).tank().getAmount(), 2500, "water in the tank");
        helper.succeed();
    }

    /** A Water Cooler makes its own water: waterMadePerTick, fractions carried, up to its capacity. */
    static void waterCoolerMakesItsOwnWater(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, ModBlocks.WATER_COOLER.get().defaultBlockState());
        WaterCoolerBlockEntity cooler = helper.getBlockEntity(pos, WaterCoolerBlockEntity.class);
        for (int i = 0; i < 100; i++) cooler.serverTick();
        helper.assertValueEqual(cooler.tank().getAmount(), (int) (100L * s.coolerRegenMilli() / 1000), "water made in 100 ticks");
        cooler.tank().setAmount(cooler.tank().capacity());
        cooler.serverTick();
        helper.assertValueEqual(cooler.tank().getAmount(), cooler.tank().capacity(), "never over capacity");
        helper.succeed();
    }

    /** Taking turns: one cooler working every tick slowly runs dry; two keep up with their own water use. */
    static void twoWaterCoolersKeepUp(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        BlockPos a = attach(helper, ModBlocks.WATER_COOLER.get(), Direction.UP);
        WaterCoolerBlockEntity first = helper.getBlockEntity(a, WaterCoolerBlockEntity.class);
        first.tank().setAmount(4_000);
        int hot = s.maxHeatMilli() * 6 / 10;
        // One cooler: it cools every tick, using waterPerTick and making waterMadePerTick.
        for (int i = 0; i < 1_000; i++) {
            gen.setHeatMilli(hot);
            gen.serverTick();
            first.serverTick();
        }
        long oneNet = 1_000L * s.coolerRegenMilli() / 1000 - 1_000L * s.coolerWaterPerTick();
        helper.assertValueEqual(first.tank().getAmount(), (int) (4_000 + oneNet), "one cooler's water after 1,000 ticks");
        helper.assertTrue(oneNet < 0, "one cooler should run dry slowly");
        // Two coolers: they take turns, so each uses half of what it would, and keeps up.
        BlockPos b = attach(helper, ModBlocks.WATER_COOLER.get(), Direction.NORTH);
        WaterCoolerBlockEntity second = helper.getBlockEntity(b, WaterCoolerBlockEntity.class);
        first.tank().setAmount(4_000);
        second.tank().setAmount(4_000);
        for (int i = 0; i < 1_000; i++) {
            gen.setHeatMilli(hot);
            gen.serverTick();
            first.serverTick();
            second.serverTick();
        }
        // Each cools every other tick: it uses 500 × waterPerTick and makes 1,000 × waterMadePerTick.
        int expected = 4_000 + (int) (1_000L * s.coolerRegenMilli() / 1000) - 500 * s.coolerWaterPerTick();
        helper.assertTrue(expected >= 4_000, "with the default numbers two coolers should keep up");
        helper.assertTrue(Math.abs(first.tank().getAmount() - expected) <= 1, "first cooler: expected " + expected + ", has " + first.tank().getAmount());
        helper.assertTrue(Math.abs(second.tank().getAmount() - expected) <= 1, "second cooler: expected " + expected + ", has " + second.tank().getAmount());
        helper.succeed();
    }
}
