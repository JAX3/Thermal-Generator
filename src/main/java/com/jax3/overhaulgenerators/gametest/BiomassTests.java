package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.biomass.BiomassFuel;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
import com.jax3.overhaulgenerators.block.HeatExhaustBlock;
import com.jax3.overhaulgenerators.block.UpgradeBlock;
import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.logic.HeatModel;
import com.jax3.overhaulgenerators.logic.UpgradeEffects;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.config.BurnerSettings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The Biomass Burner and its items, brought over from the Biomass Burner mod. */
final class BiomassTests {
    static final BlockPos BURNER = new BlockPos(3, 1, 3);

    private BiomassTests() {
    }

    static BiomassBurnerBlockEntity burner(GameTestHelper helper) {
        helper.setBlock(BURNER, ModBlocks.BIOMASS_BURNER.get().defaultBlockState());
        return helper.getBlockEntity(BURNER, BiomassBurnerBlockEntity.class);
    }

    static void tick(BiomassBurnerBlockEntity burner, int times) {
        for (int i = 0; i < times; i++) burner.serverTick();
    }

    /** One Biomass: the configured FE every tick, for its data-map burn time. */
    static void burnsBiomassIntoExactEnergy(GameTestHelper helper) {
        BurnerSettings s = TGConfig.burner();
        BiomassBurnerBlockEntity burner = burner(helper);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get(), 2));
        int ticks = s.burnTicks(BiomassFuel.burnTime(new ItemStack(ModItems.BIOMASS.get())));
        helper.assertTrue(ticks > 0, "Biomass should be a Biomass Burner fuel");
        tick(burner, 10);
        helper.assertValueEqual(burner.status(), RunStatus.RUNNING, "status");
        helper.assertValueEqual(burner.getItem(BiomassBurnerBlockEntity.SLOT_FUEL).getCount(), 1, "Biomass left");
        helper.assertValueEqual(burner.energy().getEnergy(), 10 * s.energyPerTick(), "FE after 10 ticks");
        helper.assertValueEqual(burner.burnLeftMilli(), (ticks - 10) * 1000, "burn left (milli-ticks)");
        tick(burner, ticks - 10);
        helper.assertValueEqual((long) burner.energy().getEnergy(), s.energyPerItem(BiomassFuel.burnTime(new ItemStack(ModItems.BIOMASS.get()))),
                "FE from one Biomass");
        helper.succeed();
    }

    /** A Block of Biomass burns nine times as long as one Biomass (the nine it is made of). */
    static void biomassBlockBurnsNineTimesAsLong(GameTestHelper helper) {
        int one = BiomassFuel.burnTime(new ItemStack(ModItems.BIOMASS.get()));
        int block = BiomassFuel.burnTime(new ItemStack(ModItems.BIOMASS_BLOCK.get()));
        helper.assertValueEqual(block, one * 9, "Block of Biomass burn time");
        BiomassBurnerBlockEntity burner = burner(helper);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS_BLOCK.get()));
        tick(burner, 1);
        helper.assertValueEqual(burner.burnTotalMilli(), TGConfig.burner().burnTicks(block) * 1000, "burn total (milli-ticks)");
        helper.succeed();
    }

    /** Only Biomass goes in: not coal (a furnace fuel) or dirt, by hand or by hopper, and nothing comes out by hopper. */
    static void acceptsOnlyBiomass(GameTestHelper helper) {
        BiomassBurnerBlockEntity burner = burner(helper);
        helper.assertTrue(!burner.canPlaceItem(0, new ItemStack(Items.COAL)), "coal accepted");
        ResourceHandler<ItemResource> items = helper.getLevel().getCapability(Capabilities.Item.BLOCK, helper.absolutePos(BURNER), Direction.UP);
        helper.assertTrue(items != null, "no item capability");
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertValueEqual(items.insert(ItemResource.of(Items.COAL), 1, tx), 0, "coal inserted");
            helper.assertValueEqual(items.insert(ItemResource.of(Items.DIRT), 1, tx), 0, "dirt inserted");
            helper.assertValueEqual(items.insert(ItemResource.of(ModItems.BIOMASS.get()), 5, tx), 5, "Biomass inserted");
            tx.commit();
        }
        try (Transaction tx = Transaction.openRoot()) {
            helper.assertValueEqual(items.extract(ItemResource.of(ModItems.BIOMASS.get()), 5, tx), 0, "Biomass taken out");
        }
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL));
        tick(burner, 1);
        helper.assertValueEqual(burner.status(), RunStatus.NO_FUEL, "status with coal");
        helper.assertValueEqual(burner.energy().getEnergy(), 0, "FE from coal");
        helper.succeed();
    }

    /** A full buffer pauses it without using Biomass. */
    static void pausesWhenFull(GameTestHelper helper) {
        BurnerSettings before = TGConfig.burner();
        TGConfig.overrideBurner(before.withBuffer(before.energyPerTick() * 3, true));
        try {
            BiomassBurnerBlockEntity burner = burner(helper);
            burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get(), 2));
            tick(burner, 3);
            helper.assertTrue(burner.energy().isFull(), "should be full");
            int left = burner.burnLeftMilli();
            tick(burner, 10);
            helper.assertValueEqual(burner.status(), RunStatus.BUFFER_FULL, "status");
            helper.assertValueEqual(burner.burnLeftMilli(), left, "burn left while full");
            helper.assertValueEqual(burner.getItem(BiomassBurnerBlockEntity.SLOT_FUEL).getCount(), 1, "Biomass left");
        } finally {
            TGConfig.overrideBurner(before);
        }
        helper.succeed();
    }

    /** Placed with Biomass, its own ticker runs it and the front lights up; the comparator reads its FE. */
    static void runsOnItsOwnTicker(GameTestHelper helper) {
        BiomassBurnerBlockEntity burner = burner(helper);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(burner.energy().getEnergy() > 0, "no FE yet");
            helper.assertTrue(helper.getBlockState(BURNER).getValue(BiomassBurnerBlock.LIT), "should be lit");
            helper.assertTrue(burner.comparatorSignal() > 0, "comparator should read some FE");
        });
    }

    /** FE, the burning item and the slot come back the same after saving and loading. */
    static void stateSurvivesSaveAndLoad(GameTestHelper helper) {
        BiomassBurnerBlockEntity burner = burner(helper);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get(), 3));
        tick(burner, 23);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = burner.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(burner.getBlockPos(), burner.getBlockState(), tag, registries);
        helper.assertTrue(loaded instanceof BiomassBurnerBlockEntity, "didn't load");
        BiomassBurnerBlockEntity copy = (BiomassBurnerBlockEntity) loaded;
        helper.assertValueEqual(copy.energy().getEnergy(), burner.energy().getEnergy(), "FE");
        helper.assertValueEqual(copy.burnLeftMilli(), burner.burnLeftMilli(), "burn left");
        helper.assertValueEqual(copy.burnTotalMilli(), burner.burnTotalMilli(), "burn total");
        helper.assertValueEqual(copy.getItem(BiomassBurnerBlockEntity.SLOT_FUEL).getCount(), 2, "Biomass left");
        helper.succeed();
    }

    /** Puts an upgrade on the burner's {@code face}, mounted against it. */
    static BlockPos attach(GameTestHelper helper, Block block, Direction face) {
        BlockPos pos = BURNER.relative(face);
        helper.setBlock(pos, block.defaultBlockState().setValue(UpgradeBlock.FACING, face));
        return pos;
    }

    /** A Super Charger on the burner: FE/t times the charger's energy factor, Biomass burning at its fuel factor. */
    static void superChargerBoostsBurner(GameTestHelper helper) {
        Settings us = TGConfig.settings();
        BiomassBurnerBlockEntity burner = burner(helper);
        attach(helper, ModBlocks.SUPER_CHARGER.get(), Direction.UP);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get()));
        tick(burner, 1);
        helper.assertValueEqual(burner.upgrades().activeCount(UpgradeType.SUPER_CHARGER), 1, "chargers");
        int energy = UpgradeEffects.chargerEnergy(1, us), fuel = UpgradeEffects.chargerFuel(1, us);
        helper.assertValueEqual(burner.madeMilli(), (long) TGConfig.burner().energyPerTick() * energy, "milli-FE this tick");
        helper.assertValueEqual(burner.fuelRate(), HeatModel.fuelRate(fuel, 1000), "fuel rate");
        int total = TGConfig.burner().burnTicks(BiomassFuel.burnTime(new ItemStack(ModItems.BIOMASS.get()))) * 1000;
        helper.assertValueEqual(burner.burnLeftMilli(), total - burner.fuelRate(), "burn left after one tick");
        tick(burner, 9);
        helper.assertValueEqual((long) burner.energy().getEnergy(), 10L * TGConfig.burner().energyPerTick() * energy / 1000, "FE after 10 ticks");
        helper.succeed();
    }

    /** A Water Cooler with water makes Biomass last longer, and uses water only while the burner burns. */
    static void waterCoolerSavesBiomass(GameTestHelper helper) {
        Settings us = TGConfig.settings();
        BiomassBurnerBlockEntity burner = burner(helper);
        BlockPos coolerPos = attach(helper, ModBlocks.WATER_COOLER.get(), Direction.NORTH);
        WaterCoolerBlockEntity cooler = helper.getBlockEntity(coolerPos, WaterCoolerBlockEntity.class);
        cooler.tank().fill(1_000);
        tick(burner, 5);
        helper.assertValueEqual(cooler.tank().getAmount(), 1_000, "water used while idle");
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get()));
        tick(burner, 10);
        helper.assertValueEqual(burner.fuelRate(), UpgradeEffects.coolerFuel(1, us), "fuel rate");
        helper.assertTrue(burner.fuelRate() < 1000 || us.coolerFuelSavingPermille() == 0, "Biomass should burn slower");
        helper.assertValueEqual(cooler.tank().getAmount(), 1_000 - 10 * us.coolerWaterPerTick(), "water after 10 ticks burning");
        helper.assertTrue(cooler.isCooling(), "the cooler should show it is in use");
        helper.succeed();
    }

    /** A Heat Exhaust on the burner is a flue: more FE per tick, no faster burning, and its fan spins while it burns. */
    static void heatExhaustDrawsTheBurner(GameTestHelper helper) {
        BurnerSettings s = TGConfig.burner();
        Settings us = TGConfig.settings();
        BiomassBurnerBlockEntity burner = burner(helper);
        BlockPos exhaust = attach(helper, ModBlocks.HEAT_EXHAUST.get(), Direction.UP);
        tick(burner, 1);
        helper.assertValueEqual(burner.upgrades().activeCount(UpgradeType.HEAT_EXHAUST), 1, "exhausts");
        helper.assertTrue(!helper.getBlockState(exhaust).getValue(HeatExhaustBlock.ACTIVE), "fan should be idle while not burning");
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get()));
        tick(burner, 1);
        int factor = BiomassBurnerBlockEntity.exhaustFactor(1, s, us);
        helper.assertValueEqual(factor, 1000 + s.exhaustEnergyPermille(), "one exhaust's FE factor");
        helper.assertValueEqual(burner.madeMilli(), (long) s.energyPerTick() * factor, "milli-FE this tick");
        helper.assertValueEqual(burner.fuelRate(), 1000, "fuel rate (no faster burning)");
        helper.assertTrue(helper.getBlockState(exhaust).getValue(HeatExhaustBlock.ACTIVE), "fan should spin while burning");
        // A second one counts with the exhaust's diminishing returns.
        attach(helper, ModBlocks.HEAT_EXHAUST.get(), Direction.WEST);
        tick(burner, 1);
        helper.assertValueEqual(burner.madeMilli(), (long) s.energyPerTick() * BiomassBurnerBlockEntity.exhaustFactor(2, s, us), "milli-FE with two");
        helper.succeed();
    }

    /** Breaking a Super Charger off the burner takes its effect away at once. */
    static void removingUpgradeFromBurnerUpdatesAtOnce(GameTestHelper helper) {
        BiomassBurnerBlockEntity burner = burner(helper);
        BlockPos charger = attach(helper, ModBlocks.SUPER_CHARGER.get(), Direction.EAST);
        burner.setItem(BiomassBurnerBlockEntity.SLOT_FUEL, new ItemStack(ModItems.BIOMASS.get()));
        tick(burner, 1);
        helper.assertTrue(burner.madeMilli() > TGConfig.burner().energyPerTick() * 1000L, "charger should boost");
        helper.setBlock(charger, net.minecraft.world.level.block.Blocks.AIR);
        tick(burner, 1);
        helper.assertValueEqual(burner.upgrades().activeCount(UpgradeType.SUPER_CHARGER), 0, "chargers after removal");
        helper.assertValueEqual(burner.madeMilli(), TGConfig.burner().energyPerTick() * 1000L, "FE this tick after removal");
        helper.succeed();
    }

    /** The recipes load: wheat seeds smoke into Biomass, and the block, Biomass and burner recipes exist. */
    static void recipesLoad(GameTestHelper helper) {
        var recipes = helper.getLevel().recipeAccess();
        var smoked = recipes.getRecipeFor(RecipeType.SMOKING, new SingleRecipeInput(new ItemStack(Items.WHEAT_SEEDS)), helper.getLevel());
        helper.assertTrue(smoked.isPresent(), "no smoking recipe for wheat seeds");
        helper.assertValueEqual(smoked.get().id(), key("biomass_from_smoking_seeds"), "smoking recipe");
        for (String name : new String[]{"biomass", "biomass_block", "biomass_burner"}) {
            helper.assertTrue(recipes.byKey(key(name)).isPresent(), "missing recipe " + name);
        }
        helper.succeed();
    }

    private static ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> key(String name) {
        return ResourceKey.create(Registries.RECIPE, OverhaulGenerators.id(name));
    }
}
