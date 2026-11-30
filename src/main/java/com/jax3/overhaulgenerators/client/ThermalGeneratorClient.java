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
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.THERMAL_GENERATOR.get(), ThermalGeneratorScreen::new);
        event.register(ModMenus.WATER_COOLER.get(), WaterCoolerScreen::new);
        event.register(ModMenus.BIOMASS_BURNER.get(), BiomassBurnerScreen::new);
    }
}
