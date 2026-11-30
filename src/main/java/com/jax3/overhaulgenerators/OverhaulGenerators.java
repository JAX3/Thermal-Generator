package com.jax3.overhaulgenerators;

import com.jax3.overhaulgenerators.biomass.BiomassFuel;
import com.jax3.overhaulgenerators.blockentity.ModCapabilities;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.fuel.FuelOverrides;
import com.jax3.overhaulgenerators.gametest.ThermalGameTests;
import com.jax3.overhaulgenerators.network.ModNetwork;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.jax3.overhaulgenerators.registry.ModBlocks;
import com.jax3.overhaulgenerators.registry.ModCreativeTab;
import com.jax3.overhaulgenerators.registry.ModDataComponents;
import com.jax3.overhaulgenerators.registry.ModFluids;
import com.jax3.overhaulgenerators.registry.ModItems;
import com.jax3.overhaulgenerators.registry.ModMenus;
import com.jax3.overhaulgenerators.registry.ModSounds;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Overhaul Generators: the Thermal Generator (with its half-slab upgrades) and the Biomass Burner. */
@Mod(OverhaulGenerators.MOD_ID)
public final class OverhaulGenerators {
    public static final String MOD_ID = "overhaulgenerators";
    public static final Logger LOGGER = LoggerFactory.getLogger("OverhaulGenerators");

    public OverhaulGenerators(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModCreativeTab.TABS.register(modBus);
        ModFluids.TYPES.register(modBus);
        ModFluids.FLUIDS.register(modBus);
        ThermalGameTests.FUNCTIONS.register(modBus);

        // SERVER config: one per world, synced to every client (the GUI and JEI show the server's numbers).
        container.registerConfig(ModConfig.Type.SERVER, TGConfig.SPEC, MOD_ID + "-server.toml");
        modBus.addListener(TGConfig::onLoad);
        modBus.addListener(TGConfig::onReload);

        modBus.addListener(ModCapabilities::register);
        modBus.addListener(ModNetwork::register);
        modBus.addListener(BiomassFuel::register);

        NeoForge.EVENT_BUS.addListener(FuelOverrides::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(FuelOverrides::onDatapackSync);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
