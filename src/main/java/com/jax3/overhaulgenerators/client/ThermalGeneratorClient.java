package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client-only entry point: the windows and the in-game config screen. Never loaded on a dedicated server. */
@Mod(value = OverhaulGenerators.MOD_ID, dist = Dist.CLIENT)
public final class ThermalGeneratorClient {
    public ThermalGeneratorClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modBus.addListener(ThermalGeneratorClient::registerScreens);
        modBus.addListener(ThermalGeneratorClient::registerFluidModels);
        modBus.addListener(SteamTurbineRenderer::registerModel);
        modBus.addListener(ThermalGeneratorClient::registerRenderers);
    }

    /** Steam's look in tanks, JEI and windows (it's never placed in the world). */
    private static void registerFluidModels(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        event.register(new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                new net.minecraft.client.resources.model.sprite.Material(OverhaulGenerators.id("block/steam_still")),
                new net.minecraft.client.resources.model.sprite.Material(OverhaulGenerators.id("block/steam_flow")),
                null, (net.neoforged.neoforge.client.fluid.FluidTintSource) state -> 0xFFFFFFFF),
                com.jax3.overhaulgenerators.registry.ModFluids.STEAM, com.jax3.overhaulgenerators.registry.ModFluids.STEAM_FLOWING);
    }

    private static void registerRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.jax3.overhaulgenerators.registry.ModBlockEntities.STEAM_TURBINE.get(), context -> new SteamTurbineRenderer());
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.THERMAL_GENERATOR.get(), ThermalGeneratorScreen::new);
        event.register(ModMenus.WATER_COOLER.get(), WaterCoolerScreen::new);
        event.register(ModMenus.BIOMASS_BURNER.get(), BiomassBurnerScreen::new);
        event.register(ModMenus.BOILER.get(), BoilerScreen::new);
        event.register(ModMenus.STEAM_TURBINE.get(), SteamTurbineScreen::new);
    }
}
