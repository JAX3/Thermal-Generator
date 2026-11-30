package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.fuel.FuelLookup;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The generator on its own: burning, energy, heat, shutdown, automation and saving. */
final class GeneratorTests {
    static final BlockPos GEN = new BlockPos(3, 1, 3);

    private GeneratorTests() {
    }

    /** Places a generator and returns it. */
    static ThermalGeneratorBlockEntity generator(GameTestHelper helper) {
        helper.setBlock(GEN, ModBlocks.THERMAL_GENERATOR.get().defaultBlockState());
        return helper.getBlockEntity(GEN, ThermalGeneratorBlockEntity.class);
    }

    static void tick(ThermalGeneratorBlockEntity generator, int times) {
        for (int i = 0; i < times; i++) generator.serverTick();
    }

    /** 100 ticks of coal at Optimal heat with no upgrades: exactly base FE/t × 100, the fraction carried. */
    static void burnsCoalIntoExactEnergy(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        tick(gen, 100);
        helper.assertTrue(gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).isEmpty(), "the coal should have been taken");
        helper.assertValueEqual(gen.status(), RunStatus.RUNNING, "status");
        // Work out what the model says it should have made, tick by tick, and compare.
        long expectedMilli = 0;
        int heat = 0;
        for (int i = 0; i < 100; i++) {
            int eff = HeatModel.efficiency(heat, false, s);
            expectedMilli += HeatModel.energyMilli(s, eff, 1000, 1000);
            heat += HeatModel.heatGain(s, 1000, 1000);
            heat = Math.max(0, heat - s.ambientCoolingMilli() - HeatModel.dissipation(heat, s));
        }
        helper.assertValueEqual(gen.energy().getEnergy(), (int) (expectedMilli / 1000), "FE after 100 ticks");
        helper.assertValueEqual(gen.heatMilli(), heat, "heat after 100 ticks");
        helper.succeed();
    }

    /** Placed in the world with fuel, its own ticker makes FE. */
    static void runsOnItsOwnTicker(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        helper.succeedWhen(() -> {
            helper.assertTrue(gen.energy().getEnergy() > 0, "no FE yet");
            helper.assertTrue(helper.getBlockState(GEN).getValue(com.jax3.overhaulgenerators.block.ThermalGeneratorBlock.STATUS)
                    != com.jax3.overhaulgenerators.block.GeneratorStatus.OFF, "the block should look lit");
        });
    }

    /** A lava bucket burns, and its empty bucket goes to the container slot, not back in the fuel slot. */
    static void lavaBucketLeavesBucketInOutput(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.LAVA_BUCKET));
        tick(gen, 1);
        helper.assertTrue(gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).isEmpty(), "fuel slot should be empty");
        helper.assertTrue(gen.getItem(ThermalGeneratorBlockEntity.SLOT_OUTPUT).is(Items.BUCKET), "the empty bucket should be in the container slot");
        helper.assertValueEqual(gen.status(), RunStatus.RUNNING, "status");
        helper.succeed();
    }

    /** With a full container slot, a lava bucket waits rather than losing its bucket. */
    static void outputFullBlocksNextFuel(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_OUTPUT, new ItemStack(Items.BUCKET, 16));
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.LAVA_BUCKET));
        tick(gen, 1);
        helper.assertValueEqual(gen.status(), RunStatus.OUTPUT_BLOCKED, "status");
        helper.assertTrue(gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).is(Items.LAVA_BUCKET), "the lava should still be there");
        helper.succeed();
    }

    /** A full buffer pauses it: the fuel isn't touched and no heat is added. */
    static void pausesFuelWhenBufferFull(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.energy().set(gen.energy().getCapacity());
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 2));
        tick(gen, 20);
        if (TGConfig.settings().pauseWhenFull()) {
            helper.assertValueEqual(gen.status(), RunStatus.BUFFER_FULL, "status");
            helper.assertValueEqual(gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).getCount(), 2, "coal left");
            helper.assertValueEqual(gen.heatMilli(), 0, "heat");
        }
        helper.succeed();
    }

    /** At the maximum it shuts down and makes nothing; cooled to the restart temperature it runs again. */
    static void shutsDownAndRestarts(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 4));
        gen.setHeatMilli(s.maxHeatMilli());
        tick(gen, 1);
        helper.assertTrue(gen.isShutdown(), "should be shut down");
        helper.assertValueEqual(gen.heatState(), HeatState.SHUTDOWN, "heat state");
        helper.assertValueEqual(gen.energy().getEnergy(), 0, "FE while shut down");
        helper.assertValueEqual(gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).getCount(), 4, "no fuel used while shut down");
        // It cools on its own; it must stay down (making nothing) until it reaches the restart temperature.
        int ticks = 0;
        while (gen.isShutdown() && ticks++ < 100_000) {
            helper.assertValueEqual(gen.energy().getEnergy(), 0, "FE while shut down");
            gen.serverTick();
        }
        helper.assertTrue(!gen.isShutdown(), "should have restarted");
        helper.assertTrue(gen.heatMilli() <= HeatModel.restartHeat(s), "restarted above the restart heat: " + gen.heatMilli());
        gen.serverTick();
        helper.assertValueEqual(gen.status(), RunStatus.RUNNING, "status after restart");
        helper.succeed();
    }

    /** Hot means less FE per tick: the efficiency follows the heat state. */
    static void hotGeneratorIsLessEfficient(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        // Just inside the third state (Hot).
        int hot = (int) ((long) s.maxHeatMilli() * s.thresholdsPermille()[2] / 1000) + 1000;
        gen.setHeatMilli(hot);
        tick(gen, 1);
        helper.assertValueEqual(gen.efficiency(), HeatModel.efficiency(hot, false, s), "efficiency");
        helper.assertTrue(gen.efficiency() < 1000, "hot should be under 100%");
        helper.assertValueEqual(gen.madeMilli(), HeatModel.energyMilli(s, gen.efficiency(), 1000, 1000), "FE this tick");
        helper.succeed();
    }

    /** With no fuel it cools by ambient cooling plus dissipation. */
    static void coolsWhenIdle(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        ThermalGeneratorBlockEntity gen = generator(helper);
        int start = s.maxHeatMilli() / 2;
        gen.setHeatMilli(start);
        tick(gen, 1);
        int expected = Math.max(0, start - s.ambientCoolingMilli() - HeatModel.dissipation(start, s));
        helper.assertValueEqual(gen.heatMilli(), expected, "heat after one idle tick");
        helper.assertValueEqual(gen.status(), RunStatus.NO_FUEL, "status");
        helper.succeed();
    }

    /** Hoppers and pipes (the item capability) can put fuel in, not other items, and take only from the container slot. */
    static void hopperSideAcceptsOnlyFuel(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        ResourceHandler<ItemResource> items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(GEN), Direction.UP);
        helper.assertTrue(items != null, "no item capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertValueEqual(items.insert(ItemResource.of(Items.DIRT), 1, tx), 0, "dirt inserted");
            helper.assertValueEqual(items.insert(ItemResource.of(Items.COAL), 5, tx), 5, "coal inserted");
            tx.commit();
        }
        helper.assertValueEqual(gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).getCount(), 5, "coal in the fuel slot");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertValueEqual(items.extract(ItemResource.of(Items.COAL), 5, tx), 0, "fuel taken out by a hopper");
        }
        helper.succeed();
    }

    /** The default datapack's override makes Blaze Rods give more FE and heat, and a modded/other override reads back. */
    static void fuelOverrideApplies(GameTestHelper helper) {
        Settings s = TGConfig.settings();
        FuelLookup rod = FuelLookup.of(new ItemStack(Items.BLAZE_ROD), helper.getLevel(), s);
        helper.assertTrue(rod.isFuel() && rod.overridden(), "blaze rod should be an overridden fuel");
        helper.assertValueEqual(rod.energyPermille(), 1250, "blaze rod energy multiplier");
        helper.assertValueEqual(rod.heatPermille(), 1500, "blaze rod heat multiplier");
        FuelLookup coal = FuelLookup.of(new ItemStack(Items.COAL), helper.getLevel(), s);
        helper.assertTrue(coal.isFuel() && !coal.overridden(), "coal is plain fuel");
        helper.assertValueEqual(coal.burnTicks(), HeatModel.burnTicks(1600, s), "coal burn ticks");
        FuelLookup log = FuelLookup.of(new ItemStack(Items.OAK_LOG), helper.getLevel(), s);
        helper.assertValueEqual(log.heatPermille(), 800, "logs (tag override) heat");
        helper.assertTrue(!FuelLookup.of(new ItemStack(Items.DIRT), helper.getLevel(), s).isFuel(), "dirt isn't fuel");
        helper.succeed();
    }

    /** Heat, FE, the burning item and the slots come back the same after saving and loading. */
    static void stateSurvivesSaveAndLoad(GameTestHelper helper) {
        ThermalGeneratorBlockEntity gen = generator(helper);
        gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 3));
        tick(gen, 37);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = gen.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(gen.getBlockPos(), gen.getBlockState(), tag, registries);
        helper.assertTrue(loaded instanceof ThermalGeneratorBlockEntity, "didn't load");
        ThermalGeneratorBlockEntity copy = (ThermalGeneratorBlockEntity) loaded;
        helper.assertValueEqual(copy.energy().getEnergy(), gen.energy().getEnergy(), "FE");
        helper.assertValueEqual(copy.heatMilli(), gen.heatMilli(), "heat");
        helper.assertValueEqual(copy.burnLeftMilli(), gen.burnLeftMilli(), "burn left");
        helper.assertValueEqual(copy.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).getCount(), 2, "coal left");
        helper.succeed();
    }
}
