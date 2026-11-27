package com.jax3.thermalgenerator.integration.jei;

import com.jax3.thermalgenerator.ThermalGenerator;
import com.jax3.thermalgenerator.client.ThermalGeneratorScreen;
import com.jax3.thermalgenerator.config.Settings;
import com.jax3.thermalgenerator.config.TGConfig;
import com.jax3.thermalgenerator.fuel.FuelLookup;
import com.jax3.thermalgenerator.fuel.FuelOverrides;
import com.jax3.thermalgenerator.logic.Format;
import com.jax3.thermalgenerator.registry.ModItems;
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
    private static final Identifier UID = ThermalGenerator.id("jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new FuelCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(FuelCategory.TYPE, fuels());
        Settings s = TGConfig.settings();
        registration.addItemStackInfo(new ItemStack(ModItems.THERMAL_GENERATOR.get()),
                Component.translatable("jei.thermalgenerator.info.thermal_generator", Format.grouped(s.baseEnergyPerTick()),
                        Format.grouped(s.maxTemperature()), Format.percent(s.restartPermille())));
        registration.addItemStackInfo(new ItemStack(ModItems.WATER_COOLER.get()),
                Component.translatable("jei.thermalgenerator.info.water_cooler", Format.grouped(s.coolerCapacity()), Format.milli(s.coolerCoolingMilli()),
                        Format.grouped(s.coolerWaterPerTick()), Format.percent(s.coolerFuelSavingPermille()), s.maxWaterCoolers()));
        registration.addItemStackInfo(new ItemStack(ModItems.SUPER_CHARGER.get()),
                Component.translatable("jei.thermalgenerator.info.super_charger", Format.percent(s.chargerEnergyPermille()),
                        Format.percent(s.chargerFuelPermille()), Format.percent(s.chargerHeatPermille()),
                        Component.translatable("jei.thermalgenerator.stacking." + s.chargerStacking().name().toLowerCase(java.util.Locale.ROOT)),
                        s.maxSuperChargers()));
        registration.addItemStackInfo(new ItemStack(ModItems.HEAT_EXHAUST.get()),
                Component.translatable("jei.thermalgenerator.info.heat_exhaust", Format.milli(s.exhaustPassiveCoolingMilli()),
                        Format.milli(s.exhaustActiveCoolingMilli()), Format.percent(s.exhaustActivePermille()),
                        Format.grouped(s.exhaustActiveEnergy()), s.maxHeatExhausts()));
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

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(FuelCategory.TYPE, ModItems.THERMAL_GENERATOR.get());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(ThermalGeneratorScreen.class, ThermalGeneratorScreen.FLAME_X, ThermalGeneratorScreen.FLAME_Y,
                ThermalGeneratorScreen.FLAME_SIZE, ThermalGeneratorScreen.FLAME_SIZE, FuelCategory.TYPE);
    }
}
