package com.jax3.overhaulgenerators.gametest;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.biomass.BiomassFuel;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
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
        helper.assertValueEqual(burner.burnLeft(), ticks - 10, "burn left");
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
        helper.assertValueEqual(burner.burnTotal(), TGConfig.burner().burnTicks(block), "burn total");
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
            int left = burner.burnLeft();
            tick(burner, 10);
            helper.assertValueEqual(burner.status(), RunStatus.BUFFER_FULL, "status");
            helper.assertValueEqual(burner.burnLeft(), left, "burn left while full");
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
        helper.assertValueEqual(copy.burnLeft(), burner.burnLeft(), "burn left");
        helper.assertValueEqual(copy.burnTotal(), burner.burnTotal(), "burn total");
        helper.assertValueEqual(copy.getItem(BiomassBurnerBlockEntity.SLOT_FUEL).getCount(), 2, "Biomass left");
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
