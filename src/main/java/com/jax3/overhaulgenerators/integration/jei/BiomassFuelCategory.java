package com.jax3.overhaulgenerators.integration.jei;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.logic.Format;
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
import net.minecraft.world.item.ItemStack;

/** "Biomass Burner Fuels": everything in the biomass_burner_fuels data map, with its burn time and FE, from the server's config. */
public class BiomassFuelCategory extends AbstractRecipeCategory<BiomassFuelCategory.Entry> {
    public static final IRecipeType<Entry> TYPE = IRecipeType.create(OverhaulGenerators.id("biomass_fuels"), Entry.class);
    public static final int WIDTH = 150, HEIGHT = 30;
    private static final int PANEL = 0xFF23291C, EDGE = 0xFF0E120A, ACCENT = 0xFF7DBE3C, ACCENT_DIM = 0xFF3E5E1E;
    private static final int TIME = 0xFFC8D0B0, ENERGY = 0xFFFF7A6A;

    /** One fuel: its burn time in ticks and the FE per tick and in all. */
    public record Entry(ItemStack stack, int burnTicks, int energyPerTick, long totalEnergy) {
    }

    private final IDrawableStatic slot;

    public BiomassFuelCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("jei.overhaulgenerators.biomass_fuels"), gui.createDrawableItemLike(ModItems.BIOMASS_BURNER.get()), WIDTH, HEIGHT);
        this.slot = gui.getSlotDrawable();
    }

    @Override
    public void draw(Entry recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
        g.fill(0, 0, WIDTH, HEIGHT, EDGE);
        g.fill(1, 1, WIDTH - 1, HEIGHT - 1, PANEL);
        g.fill(1, 1, WIDTH - 1, 2, ACCENT_DIM);
        g.fill(4, 1, 30, 2, ACCENT);
        slot.draw(g, 5, 6);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Entry recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 6, 7).add(recipe.stack());
        builder.addInvisibleIngredients(RecipeIngredientRole.CRAFTING_STATION).add(ModItems.BIOMASS_BURNER.get());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, Entry recipe, IFocusGroup focuses) {
        int x = 30, w = WIDTH - x - 4;
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.biomass_fuel.burn", Format.seconds(recipe.burnTicks()),
                        Format.grouped(recipe.energyPerTick()))), w, 10)
                .setPosition(x, 5).setColor(TIME);
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.biomass_fuel.energy", Format.grouped(recipe.totalEnergy()))), w, 10)
                .setPosition(x, 16).setColor(ENERGY);
    }
}
