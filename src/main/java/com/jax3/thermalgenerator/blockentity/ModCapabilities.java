package com.jax3.thermalgenerator.blockentity;

import com.jax3.thermalgenerator.registry.ModBlockEntities;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

/** Energy and items (hoppers, pipes) on the generator; fluid (pipes, other mods' buckets) on the Water Cooler. */
public final class ModCapabilities {
    private ModCapabilities() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.THERMAL_GENERATOR.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.THERMAL_GENERATOR.get(),
                (be, side) -> new WorldlyContainerWrapper(be, side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.WATER_COOLER.get(), (be, side) -> be.tank());
    }
}
