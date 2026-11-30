package com.jax3.overhaulgenerators.integration.jei;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.config.BoilerSettings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.registry.ModFluids;
import com.jax3.overhaulgenerators.registry.ModItems;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** "Steam Turbine": steam in, FE out, with the server's numbers (FE per bucket at full speed, rated FE/t, spin-up time). */
public class TurbineCategory extends AbstractRecipeCategory<TurbineCategory.Entry> {
    public static final IRecipeType<Entry> TYPE = IRecipeType.create(OverhaulGenerators.id("steam_turbine"), Entry.class);
    public static final int WIDTH = 150, HEIGHT = 40;
    private static final int PANEL = 0xFF22262C, EDGE = 0xFF0E1012, ACCENT = 0xFFDDE1E6, ACCENT_DIM = 0xFF6E7680;

    /** One page: the turbine's numbers. */
    public record Entry(BoilerSettings settings) {
    }

    private final IDrawableStatic slot;

    public TurbineCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("jei.overhaulgenerators.turbine"), gui.createDrawableItemLike(ModItems.STEAM_TURBINE.get()), WIDTH, HEIGHT);
        this.slot = gui.getSlotDrawable();
    }

    @Override
    public void draw(Entry recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
        g.fill(0, 0, WIDTH, HEIGHT, EDGE);
        g.fill(1, 1, WIDTH - 1, HEIGHT - 1, PANEL);
        g.fill(1, 1, WIDTH - 1, 2, ACCENT_DIM);
        g.fill(4, 1, 30, 2, ACCENT);
        slot.draw(g, 5, 11);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Entry recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 6, 12).addFluidStack(ModFluids.STEAM.get(), recipe.settings().turbineMaxSteamPerTick());
        builder.addInvisibleIngredients(RecipeIngredientRole.CRAFTING_STATION).add(ModItems.STEAM_TURBINE.get());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Entry recipe, IFocusGroup focuses) {
        BoilerSettings b = recipe.settings();
        int x = 30, w = WIDTH - x - 4;
        long perBucket = (long) b.turbineRatedEnergy() * 1000L / Math.max(1, b.turbineMaxSteamPerTick());
        long spinTicks = (BoilerSettings.FULL_SPEED + b.turbineSpinUpPpm() - 1L) / b.turbineSpinUpPpm();
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.turbine.rate", Format.grouped(b.turbineMaxSteamPerTick()),
                Format.grouped(b.turbineRatedEnergy()))), w, 10).setPosition(x, 5).setColor(0xFFFF7A6A);
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.turbine.per_bucket", Format.grouped(perBucket))), w, 10)
                .setPosition(x, 16).setColor(0xFFE8E2D6);
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.turbine.spin", Format.seconds(spinTicks))), w, 10)
                .setPosition(x, 27).setColor(0xFFC8C0B0);
    }
}
