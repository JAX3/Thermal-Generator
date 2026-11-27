package com.jax3.thermalgenerator.registry;

import com.jax3.thermalgenerator.ThermalGenerator;
import com.jax3.thermalgenerator.block.TooltipBlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ThermalGenerator.MOD_ID);

    public static final DeferredItem<TooltipBlockItem> THERMAL_GENERATOR =
            ITEMS.registerItem("thermal_generator", p -> new TooltipBlockItem(ModBlocks.THERMAL_GENERATOR.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TooltipBlockItem> WATER_COOLER =
            ITEMS.registerItem("water_cooler", p -> new TooltipBlockItem(ModBlocks.WATER_COOLER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TooltipBlockItem> SUPER_CHARGER =
            ITEMS.registerItem("super_charger", p -> new TooltipBlockItem(ModBlocks.SUPER_CHARGER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<TooltipBlockItem> HEAT_EXHAUST =
            ITEMS.registerItem("heat_exhaust", p -> new TooltipBlockItem(ModBlocks.HEAT_EXHAUST.get(), p), p -> p.useBlockDescriptionPrefix());

    private ModItems() {
    }
}
