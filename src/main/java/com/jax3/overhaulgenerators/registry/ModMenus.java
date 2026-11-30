package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.menu.BiomassBurnerMenu;
import com.jax3.overhaulgenerators.menu.ThermalGeneratorMenu;
import com.jax3.overhaulgenerators.menu.WaterCoolerMenu;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, OverhaulGenerators.MOD_ID);

    public static final Supplier<MenuType<ThermalGeneratorMenu>> THERMAL_GENERATOR =
            MENUS.register("thermal_generator", () -> IMenuTypeExtension.create(ThermalGeneratorMenu::new));
    public static final Supplier<MenuType<WaterCoolerMenu>> WATER_COOLER =
            MENUS.register("water_cooler", () -> IMenuTypeExtension.create(WaterCoolerMenu::new));

    public static final Supplier<MenuType<BiomassBurnerMenu>> BIOMASS_BURNER =
            MENUS.register("biomass_burner", () -> IMenuTypeExtension.create(BiomassBurnerMenu::new));

    private ModMenus() {
    }
}
