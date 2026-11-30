package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.block.SteamTurbineBlock;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;

/** Energy and items (hoppers, pipes) on the Thermal Generator and the Biomass Burner; fluid (pipes, other mods' buckets) on the Water Cooler. */
public final class ModCapabilities {
    private ModCapabilities() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.THERMAL_GENERATOR.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.THERMAL_GENERATOR.get(),
                (be, side) -> new WorldlyContainerWrapper(be, side));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.BIOMASS_BURNER.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.BIOMASS_BURNER.get(),
                (be, side) -> new WorldlyContainerWrapper(be, side));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.WATER_COOLER.get(), (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.BOILER.get(), (be, side) -> be.fluidHandler(side));
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.BOILER.get(), (be, side) -> new WorldlyContainerWrapper(be, side));
        // The Steam Turbine: both halves lead to the lower half's tank and buffer.
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, be, side) ->
                level.getBlockEntity(SteamTurbineBlock.lowerPos(pos, state)) instanceof SteamTurbineBlockEntity t ? t.steam() : null,
                ModBlocks.STEAM_TURBINE.get());
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, be, side) ->
                level.getBlockEntity(SteamTurbineBlock.lowerPos(pos, state)) instanceof SteamTurbineBlockEntity t ? t.energy() : null,
                ModBlocks.STEAM_TURBINE.get());
    }
}
