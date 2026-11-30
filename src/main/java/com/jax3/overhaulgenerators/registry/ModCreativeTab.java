package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTab {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, OverhaulGenerators.MOD_ID);

    public static final Supplier<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.overhaulgenerators"))
            .icon(() -> new ItemStack(ModItems.THERMAL_GENERATOR.get()))
            .displayItems((params, output) -> {
                output.accept(ModItems.THERMAL_GENERATOR.get());
                output.accept(ModItems.WATER_COOLER.get());
                output.accept(ModItems.SUPER_CHARGER.get());
                output.accept(ModItems.HEAT_EXHAUST.get());
                output.accept(ModItems.BIOMASS_BURNER.get());
                output.accept(ModItems.BOILER.get());
                output.accept(ModItems.STEAM_TURBINE.get());
                output.accept(ModItems.BIOMASS.get());
                output.accept(ModItems.BIOMASS_BLOCK.get());
            })
            .build());

    private ModCreativeTab() {
    }
}
