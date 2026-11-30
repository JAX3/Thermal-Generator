package com.jax3.overhaulgenerators.integration.jei;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.biomass.BiomassFuel;
import com.jax3.overhaulgenerators.client.BiomassBurnerScreen;
import com.jax3.overhaulgenerators.client.ThermalGeneratorScreen;
import com.jax3.overhaulgenerators.config.BurnerSettings;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.fuel.FuelLookup;
import com.jax3.overhaulgenerators.fuel.FuelOverrides;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.registry.ModItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** JEI integration. Only JEI loads this class (via {@link JeiPlugin}), so the mod runs without JEI. */
@JeiPlugin
public class ThermalGeneratorJeiPlugin implements IModPlugin {
    private static final Identifier UID = OverhaulGenerators.id("jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new FuelCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new BiomassFuelCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new TurbineCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(FuelCategory.TYPE, fuels());
        registration.addRecipes(BiomassFuelCategory.TYPE, biomassFuels());
        var b = TGConfig.boiler();
        registration.addRecipes(TurbineCategory.TYPE, List.of(new TurbineCategory.Entry(b)));
        registration.addItemStackInfo(new ItemStack(ModItems.BOILER.get()), Component.translatable("jei.overhaulgenerators.info.boiler",
                b.maxBoilers(), Format.percent(b.boilPointPermille()), Format.milli(b.maxHeatPerTickMilli()), Format.grouped(b.steamPerHeat()),
                Format.grouped(b.energyPerTick())));
        registration.addItemStackInfo(new ItemStack(ModItems.STEAM_TURBINE.get()), Component.translatable("jei.overhaulgenerators.info.steam_turbine",
                Format.grouped(b.turbineRatedEnergy()), Format.grouped(b.turbineMaxSteamPerTick()), Format.percent(b.condenserPermille())));
        registration.addItemStackInfo(new ItemStack(ModItems.BIOMASS_BURNER.get()), Component.translatable("jei.overhaulgenerators.info.biomass_burner"));
        registration.addItemStackInfo(new ItemStack(ModItems.BIOMASS.get()), Component.translatable("jei.overhaulgenerators.info.biomass"));
        Settings s = TGConfig.settings();
        registration.addItemStackInfo(new ItemStack(ModItems.THERMAL_GENERATOR.get()),
                Component.translatable("jei.overhaulgenerators.info.thermal_generator", Format.grouped(s.baseEnergyPerTick()),
                        Format.grouped(s.maxTemperature()), Format.percent(s.restartPermille())));
        registration.addItemStackInfo(new ItemStack(ModItems.WATER_COOLER.get()),
                Component.translatable("jei.overhaulgenerators.info.water_cooler", Format.grouped(s.coolerCapacity()), Format.milli(s.coolerCoolingMilli()),
                        Format.grouped(s.coolerWaterPerTick()), Format.percent(s.coolerFuelSavingPermille()), s.maxWaterCoolers()));
        registration.addItemStackInfo(new ItemStack(ModItems.SUPER_CHARGER.get()),
                Component.translatable("jei.overhaulgenerators.info.super_charger", Format.percent(s.chargerEnergyPermille()),
                        Format.percent(s.chargerFuelPermille()), Format.percent(s.chargerHeatPermille()),
                        Component.translatable("jei.overhaulgenerators.stacking." + s.chargerStacking().name().toLowerCase(java.util.Locale.ROOT)),
                        s.maxSuperChargers()));
        registration.addItemStackInfo(new ItemStack(ModItems.HEAT_EXHAUST.get()),
                Component.translatable("jei.overhaulgenerators.info.heat_exhaust", Format.milli(s.exhaustPassiveCoolingMilli()),
                        Format.milli(s.exhaustActiveCoolingMilli()), Format.percent(s.exhaustActivePermille()),
                        Format.grouped(s.exhaustActiveEnergy()), s.maxHeatExhausts(), Format.percent(TGConfig.burner().exhaustEnergyPermille())));
    }

    /** Every furnace fuel and every item a fuel override names, as the server's generators burn them, most FE first. */
    private static List<FuelDisplay> fuels() {
        Level level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        Settings s = TGConfig.settings();
        FuelOverrides overrides = FuelOverrides.client();
        Set<Item> items = new LinkedHashSet<>(level.fuelValues().fuelItems());
        items.addAll(overrides.items());
        List<FuelDisplay> list = new ArrayList<>();
        for (Item item : items) {
            ItemStack stack = new ItemStack(item);
            FuelLookup lookup = FuelLookup.of(stack, level.fuelValues(), overrides, s);
            if (lookup.isFuel()) list.add(FuelDisplay.of(stack, lookup, s));
        }
        list.sort(Comparator.comparingLong(FuelDisplay::totalEnergy).reversed()
                .thenComparing(d -> BuiltInRegistries.ITEM.getKey(d.stack().getItem()).toString()));
        return list;
    }

    /** Everything in the biomass_burner_fuels data map, as the server's burners burn it, most FE first. */
    private static List<BiomassFuelCategory.Entry> biomassFuels() {
        BurnerSettings s = TGConfig.burner();
        List<BiomassFuelCategory.Entry> list = new ArrayList<>();
        BuiltInRegistries.ITEM.getDataMap(BiomassFuel.TYPE).forEach((key, fuel) -> {
            int ticks = s.burnTicks(fuel.burnTime());
            BuiltInRegistries.ITEM.getOptional(key).ifPresent(item ->
                    list.add(new BiomassFuelCategory.Entry(new ItemStack(item), ticks, s.energyPerTick(), s.energyPerItem(fuel.burnTime()))));
        });
        list.sort(Comparator.comparingLong(BiomassFuelCategory.Entry::totalEnergy).reversed()
                .thenComparing(e -> BuiltInRegistries.ITEM.getKey(e.stack().getItem()).toString()));
        return list;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(FuelCategory.TYPE, ModItems.THERMAL_GENERATOR.get());
        registration.addCraftingStation(BiomassFuelCategory.TYPE, ModItems.BIOMASS_BURNER.get());
        registration.addCraftingStation(TurbineCategory.TYPE, ModItems.STEAM_TURBINE.get(), ModItems.BOILER.get());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(ThermalGeneratorScreen.class, ThermalGeneratorScreen.FLAME_X, ThermalGeneratorScreen.FLAME_Y,
                ThermalGeneratorScreen.FLAME_SIZE, ThermalGeneratorScreen.FLAME_SIZE, FuelCategory.TYPE);
        registration.addRecipeClickArea(BiomassBurnerScreen.class, BiomassBurnerScreen.FLAME_X, BiomassBurnerScreen.FLAME_Y,
                BiomassBurnerScreen.FLAME_SIZE, BiomassBurnerScreen.FLAME_SIZE, BiomassFuelCategory.TYPE);
    }
}
