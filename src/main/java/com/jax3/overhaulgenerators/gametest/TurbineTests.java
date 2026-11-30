package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.block.SteamTurbineBlock;
import com.jax3.overhaulgenerators.blockentity.BoilerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.SteamTurbineBlockEntity;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.config.BoilerSettings;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModFluids;
import com.jax3.overhaulgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static com.jax3.overhaulgenerators.gametest.GeneratorTests.GEN;

/** The Steam Turbine: two-block placement, rotor speed and FE, the condenser, and the whole stack. */
final class TurbineTests {
    private static final FluidResource STEAM = FluidResource.of(ModFluids.STEAM.get());

    private TurbineTests() {
    }

    /** Places both halves with the lower one at {@code lower}. */
    static SteamTurbineBlockEntity turbine(GameTestHelper helper, BlockPos lower) {
        BlockState state = ModBlocks.STEAM_TURBINE.get().defaultBlockState().setValue(SteamTurbineBlock.FACING, Direction.SOUTH);
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), state.setValue(SteamTurbineBlock.HALF, DoubleBlockHalf.UPPER));
        return helper.getBlockEntity(lower, SteamTurbineBlockEntity.class);
    }

    /** Breaking either half takes both, with one item; the upper half's capabilities are the lower half's. */
    static void twoHalvesActAsOne(GameTestHelper helper) {
        BlockPos lower = new BlockPos(2, 1, 2);
        SteamTurbineBlockEntity turbine = turbine(helper, lower);
        var level = helper.getLevel();
        helper.assertTrue(level.getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(lower.above()), Direction.NORTH) == turbine.steam(),
                "the upper half's fluid handler should be the lower half's tank");
        helper.assertTrue(level.getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(lower.above()), Direction.NORTH) == turbine.energy(),
                "the upper half's energy handler should be the lower half's buffer");
        level.destroyBlock(helper.absolutePos(lower.above()), true);
        helper.assertBlockNotPresent(ModBlocks.STEAM_TURBINE.get(), lower);
        helper.assertBlockNotPresent(ModBlocks.STEAM_TURBINE.get(), lower.above());
        int dropped = 0;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(lower)).inflate(3))) {
            if (item.getItem().is(ModItems.STEAM_TURBINE.get())) dropped += item.getItem().getCount();
        }
        helper.assertValueEqual(dropped, 1, "turbines dropped");
        helper.succeed();
    }

    /** The rotor speeds up and slows down at the configured rates, and FE is rated × speed exactly, also while slowing. */
    static void rotorSpeedSetsPower(GameTestHelper helper) {
        BoilerSettings b = TGConfig.boiler();
        SteamTurbineBlockEntity turbine = turbine(helper, new BlockPos(2, 1, 2));
        long energyMilli = 0;
        // Half flow: target 50%.
        int half = b.turbineMaxSteamPerTick() / 2;
        int expectedSpeed = 0;
        int target = (int) ((long) half * BoilerSettings.FULL_SPEED / b.turbineMaxSteamPerTick());
        for (int i = 0; i < 300; i++) {
            turbine.steam().fill(STEAM, half);
            turbine.serverTick();
            expectedSpeed = Math.min(target, expectedSpeed + b.turbineSpinUpPpm());
            energyMilli += (long) b.turbineRatedEnergy() * expectedSpeed / 1000L;
            helper.assertValueEqual(turbine.speedPpm(), expectedSpeed, "speed on tick " + i);
        }
        helper.assertValueEqual(turbine.madeMilli(), (long) b.turbineRatedEnergy() * expectedSpeed / 1000L, "milli-FE at speed");
        // No steam: it slows down, still making FE.
        for (int i = 0; i < 100; i++) {
            turbine.serverTick();
            expectedSpeed = Math.max(0, expectedSpeed - b.turbineSpinDownPpm());
            energyMilli += (long) b.turbineRatedEnergy() * expectedSpeed / 1000L;
            helper.assertValueEqual(turbine.speedPpm(), expectedSpeed, "speed while slowing, tick " + i);
        }
        helper.assertTrue(turbine.madeMilli() > 0, "still making FE while slowing down");
        helper.assertValueEqual((long) turbine.energy().getEnergy(), energyMilli / 1000L, "FE made in all");
        helper.succeed();
    }

    /** Only c:steam goes in. */
    static void acceptsOnlySteam(GameTestHelper helper) {
        SteamTurbineBlockEntity turbine = turbine(helper, new BlockPos(2, 1, 2));
        ResourceHandler<FluidResource> tank = helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(new BlockPos(2, 1, 2)), Direction.DOWN);
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertValueEqual(tank.insert(FluidResource.of(net.minecraft.world.level.material.Fluids.WATER), 100, tx), 0, "water taken");
            helper.assertValueEqual(tank.insert(STEAM, 100, tx), 100, "steam taken");
            tx.commit();
        }
        helper.assertValueEqual(turbine.steam().getAmount(), 100, "steam in the tank");
        helper.succeed();
    }

    /** The Boiler pushes steam up into a Turbine standing on it. */
    static void boilerFeedsTurbine(GameTestHelper helper) {
        BlockPos boilerPos = new BlockPos(2, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.BOILER.get().defaultBlockState());
        BoilerBlockEntity boiler = helper.getBlockEntity(boilerPos, BoilerBlockEntity.class);
        SteamTurbineBlockEntity turbine = turbine(helper, boilerPos.above());
        boiler.steam().fill(STEAM, 500);
        boiler.serverTick();
        helper.assertValueEqual(turbine.steam().getAmount(), 500, "steam in the turbine");
        helper.assertValueEqual(boiler.steam().getAmount(), 0, "steam left in the boiler");
        helper.succeed();
    }

    /** The condenser sends exactly steam ÷ expansion × return of water into the Boiler below; nothing when it's full. */
    static void condenserReturnsWater(GameTestHelper helper) {
        BoilerSettings b = TGConfig.boiler();
        BlockPos boilerPos = new BlockPos(2, 1, 2);
        helper.setBlock(boilerPos, ModBlocks.BOILER.get().defaultBlockState());
        BoilerBlockEntity boiler = helper.getBlockEntity(boilerPos, BoilerBlockEntity.class);
        SteamTurbineBlockEntity turbine = turbine(helper, boilerPos.above());
        int perTick = 7; // not a round number, so the fraction has to carry
        for (int i = 0; i < 100; i++) {
            turbine.steam().fill(STEAM, perTick);
            turbine.serverTick();
        }
        long milli = 100L * perTick * 1000L * b.condenserPermille() / 1000L / b.steamExpansion();
        helper.assertValueEqual(boiler.water().getAmount(), (int) (milli / 1000L), "water returned");
        boiler.water().setAmount(boiler.water().capacity());
        turbine.steam().fill(STEAM, 100);
        turbine.serverTick();
        helper.assertValueEqual(turbine.returnedMilli(), 0, "returned into a full boiler");
        helper.assertTrue(b.condenserPermille() <= 900, "the return is capped at 90%");
        helper.succeed();
    }

    /** Speed, FE, steam and the carried fractions come back the same after saving and loading. */
    static void turbineSurvivesSaveAndLoad(GameTestHelper helper) {
        SteamTurbineBlockEntity turbine = turbine(helper, new BlockPos(2, 1, 2));
        for (int i = 0; i < 37; i++) {
            turbine.steam().fill(STEAM, 13);
            turbine.serverTick();
        }
        turbine.steam().fill(STEAM, 250);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = turbine.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(turbine.getBlockPos(), turbine.getBlockState(), tag, registries);
        helper.assertTrue(loaded instanceof SteamTurbineBlockEntity, "didn't load");
        SteamTurbineBlockEntity copy = (SteamTurbineBlockEntity) loaded;
        helper.assertValueEqual(copy.speedPpm(), turbine.speedPpm(), "speed");
        helper.assertValueEqual(copy.energy().getEnergy(), turbine.energy().getEnergy(), "FE");
        helper.assertValueEqual(copy.steam().getAmount(), turbine.steam().getAmount(), "steam");
        helper.succeed();
    }

    /**
     * Balance: a Thermal Generator with one Boiler and a Turbine on it, default config, settles where the plan says:
     * about 40% heat (Warm), 6 mB/t of steam, the rotor at 15%, and with the condenser about 0.24 mB/t of fresh water.
     */
    static void stackSettlesAsPlanned(GameTestHelper helper) {
        Settings before = TGConfig.settings();
        TGConfig.override(before.with(x -> {
            x.pauseWhenFull = false;
            x.pushEnergy = false;
            return x;
        }));
        try {
            Settings s = TGConfig.settings();
            BoilerSettings b = TGConfig.boiler();
            helper.setBlock(GEN, ModBlocks.THERMAL_GENERATOR.get().defaultBlockState());
            ThermalGeneratorBlockEntity gen = helper.getBlockEntity(GEN, ThermalGeneratorBlockEntity.class);
            BoilerBlockEntity boiler = BoilerTests.boiler(helper, Direction.EAST, b.waterCapacity());
            SteamTurbineBlockEntity turbine = turbine(helper, GEN.east().above());
            for (int i = 0; i < 10_000; i++) {
                if (gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).isEmpty()) gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
                gen.serverTick();
                boiler.serverTick();
                turbine.serverTick();
                turbine.energy().set(0);
            }
            int permille = HeatModel.permille(gen.heatMilli(), s);
            helper.assertTrue(Math.abs(permille - b.boilPointPermille()) <= 5, "generator heat should settle at the boil point, was " + permille / 10.0 + "%");
            helper.assertValueEqual(gen.heatState(), HeatState.WARM, "heat state");
            int water0 = boiler.water().getAmount();
            long steam = 0;
            for (int i = 0; i < 1_000; i++) {
                if (gen.getItem(ThermalGeneratorBlockEntity.SLOT_FUEL).isEmpty()) gen.setItem(ThermalGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 64));
                gen.serverTick();
                boiler.serverTick();
                turbine.serverTick();
                turbine.energy().set(0);
                steam += boiler.steamMadeMilli();
            }
            helper.assertTrue(Math.abs(steam / 1000L - 6_000) <= 120, "steam made over 1,000 ticks should be about 6,000 mB, was " + steam / 1000L);
            helper.assertTrue(Math.abs(turbine.speedPpm() - 150_000) <= 10_000, "rotor speed should be about 15%, was " + turbine.speedPpm() / 10_000.0 + "%");
            int used = water0 - boiler.water().getAmount();
            helper.assertTrue(Math.abs(used - 240) <= 10, "fresh water used over 1,000 ticks should be about 240 mB, was " + used);
        } finally {
            TGConfig.override(before);
        }
        helper.succeed();
    }
}
