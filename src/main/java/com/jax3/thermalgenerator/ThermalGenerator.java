package com.jax3.thermalgenerator;

import com.jax3.thermalgenerator.blockentity.ModCapabilities;
import com.jax3.thermalgenerator.config.TGConfig;
import com.jax3.thermalgenerator.fuel.FuelOverrides;
import com.jax3.thermalgenerator.gametest.ThermalGameTests;
import com.jax3.thermalgenerator.network.ModNetwork;
import com.jax3.thermalgenerator.registry.ModBlockEntities;
import com.jax3.thermalgenerator.registry.ModBlocks;
import com.jax3.thermalgenerator.registry.ModCreativeTab;
import com.jax3.thermalgenerator.registry.ModDataComponents;
import com.jax3.thermalgenerator.registry.ModItems;
import com.jax3.thermalgenerator.registry.ModMenus;
import com.jax3.thermalgenerator.registry.ModSounds;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Thermal Generator: a furnace-fuel FE generator that heats up as it runs, with half-slab upgrades on its faces. */
@Mod(ThermalGenerator.MOD_ID)
public final class ThermalGenerator {
    public static final String MOD_ID = "thermalgenerator";
    public static final Logger LOGGER = LoggerFactory.getLogger("ThermalGenerator");

    public ThermalGenerator(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITY_TYPES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModCreativeTab.TABS.register(modBus);
        ThermalGameTests.FUNCTIONS.register(modBus);

        // SERVER config: one per world, synced to every client (the GUI and JEI show the server's numbers).
        container.registerConfig(ModConfig.Type.SERVER, TGConfig.SPEC, MOD_ID + "-server.toml");
        modBus.addListener(TGConfig::onLoad);
        modBus.addListener(TGConfig::onReload);

        modBus.addListener(ModCapabilities::register);
        modBus.addListener(ModNetwork::register);

        NeoForge.EVENT_BUS.addListener(FuelOverrides::onAddReloadListeners);
        NeoForge.EVENT_BUS.addListener(FuelOverrides::onDatapackSync);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
