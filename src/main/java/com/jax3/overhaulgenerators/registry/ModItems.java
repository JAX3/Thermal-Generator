package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.TooltipBlockItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(OverhaulGenerators.MOD_ID);

    public static final DeferredItem<TooltipBlockItem> THERMAL_GENERATOR =
            ITEMS.registerItem("thermal_generator", p -> new TooltipBlockItem(ModBlocks.THERMAL_GENERATOR.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TooltipBlockItem> WATER_COOLER =
            ITEMS.registerItem("water_cooler", p -> new TooltipBlockItem(ModBlocks.WATER_COOLER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TooltipBlockItem> SUPER_CHARGER =
            ITEMS.registerItem("super_charger", p -> new TooltipBlockItem(ModBlocks.SUPER_CHARGER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TooltipBlockItem> HEAT_EXHAUST =
            ITEMS.registerItem("heat_exhaust", p -> new TooltipBlockItem(ModBlocks.HEAT_EXHAUST.get(), p), p -> p.useBlockDescriptionPrefix());

    // From the Biomass Burner mod.
    public static final DeferredItem<TooltipBlockItem> BIOMASS_BURNER =
            ITEMS.registerItem("biomass_burner", p -> new TooltipBlockItem(ModBlocks.BIOMASS_BURNER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<Item> BIOMASS = ITEMS.registerSimpleItem("biomass");
    public static final DeferredItem<BlockItem> BIOMASS_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.BIOMASS_BLOCK);

    public static final DeferredItem<TooltipBlockItem> BOILER =
            ITEMS.registerItem("boiler", p -> new TooltipBlockItem(ModBlocks.BOILER.get(), p), p -> p.useBlockDescriptionPrefix());

    public static final DeferredItem<TooltipBlockItem> STEAM_TURBINE =
            ITEMS.registerItem("steam_turbine", p -> new TooltipBlockItem(ModBlocks.STEAM_TURBINE.get(), p), p -> p.useBlockDescriptionPrefix());

    private ModItems() {
    }
}
