package com.jax3.overhaulgenerators.gametest.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.integration.jei.BiomassFuelCategory;
import com.jax3.overhaulgenerators.integration.jei.FuelCategory;
import com.jax3.overhaulgenerators.registry.ModItems;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Dev only (left out of the jar): gives the screenshot harness the JEI runtime to open pages with. */
@JeiPlugin
public class HarnessJeiPlugin implements IModPlugin {
    private static @Nullable IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return OverhaulGenerators.id("harness");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    static void showFuels() {
        if (runtime != null) runtime.getRecipesGui().showTypes(List.of(FuelCategory.TYPE));
        else OverhaulGenerators.LOGGER.error("Harness: no JEI runtime");
    }

    static void showBiomassFuels() {
        if (runtime != null) runtime.getRecipesGui().showTypes(List.of(BiomassFuelCategory.TYPE));
    }

    static void showInfo() {
        showInfo(ModItems.SUPER_CHARGER.get());
    }

    static void showInfo(net.minecraft.world.item.Item item) {
        if (runtime == null) return;
        IFocus<ItemStack> focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(item));
        runtime.getRecipesGui().show(focus);
    }

    static void showTurbine() {
        if (runtime != null) runtime.getRecipesGui().showTypes(List.of(com.jax3.overhaulgenerators.integration.jei.TurbineCategory.TYPE));
    }
}
