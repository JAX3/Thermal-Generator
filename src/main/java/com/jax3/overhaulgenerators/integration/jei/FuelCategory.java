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
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * "Thermal Generator Fuels": every item the generator burns, with its burn time, FE per tick, FE per item and heat
 * per tick, for a generator with no upgrades at full efficiency. Built from the client's copy of the server's
 * config and fuel overrides, so it shows what the server's generators do.
 */
public class FuelCategory extends AbstractRecipeCategory<FuelDisplay> {
    public static final IRecipeType<FuelDisplay> TYPE = IRecipeType.create(OverhaulGenerators.id("fuels"), FuelDisplay.class);
    public static final int WIDTH = 150, HEIGHT = 50;
    private static final int PANEL = 0xFF2A2420, EDGE = 0xFF120E0C, ACCENT = 0xFFE0702A, ACCENT_DIM = 0xFF7A3A18;
    private static final int TEXT = 0xFFE8E2D6, ENERGY = 0xFFFF7A6A, HEAT = 0xFFFFB347, TIME = 0xFFC8C0B0;

    private final IDrawableStatic slot;

    public FuelCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("jei.overhaulgenerators.fuels"), gui.createDrawableItemLike(ModItems.THERMAL_GENERATOR.get()), WIDTH, HEIGHT);
        this.slot = gui.getSlotDrawable();
    }

    @Override
    public void draw(FuelDisplay recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, GuiGraphicsExtractor g, double mouseX, double mouseY) {
        g.fill(0, 0, WIDTH, HEIGHT, EDGE);
        g.fill(1, 1, WIDTH - 1, HEIGHT - 1, PANEL);
        g.fill(1, 1, WIDTH - 1, 2, ACCENT_DIM);
        g.fill(4, 1, 30, 2, ACCENT);
        slot.draw(g, 5, 16);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, FuelDisplay recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 6, 17).add(recipe.stack())
                .addRichTooltipCallback((view, tooltip) -> {
                    if (recipe.lookup().overridden()) tooltip.add(Component.translatable("jei.overhaulgenerators.fuels.overridden").withStyle(ChatFormatting.GOLD));
                });
        builder.addInvisibleIngredients(RecipeIngredientRole.CRAFTING_STATION).add(ModItems.THERMAL_GENERATOR.get());
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, FuelDisplay recipe, IFocusGroup focuses) {
        int x = 30, w = WIDTH - x - 4;
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.fuels.burn", Format.seconds(recipe.lookup().burnTicks()))), w, 10)
                .setPosition(x, 5).setColor(TIME)
                .setTooltip(Component.translatable("jei.overhaulgenerators.fuels.burn.desc", Format.grouped(recipe.lookup().burnTicks())));
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.fuels.rate", Format.milli(recipe.fePerTickMilli()))), w, 10)
                .setPosition(x, 16).setColor(ENERGY)
                .setTooltip(Component.translatable("jei.overhaulgenerators.fuels.rate.desc"));
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.fuels.total", Format.grouped(recipe.totalEnergy()))), w, 10)
                .setPosition(x, 27).setColor(TEXT)
                .setTooltip(Component.translatable("jei.overhaulgenerators.fuels.total.desc"));
        builder.addText(List.of(Component.translatable("jei.overhaulgenerators.fuels.heat", Format.milli(recipe.heatMilli()),
                        Format.factor(recipe.lookup().heatPermille()))), w, 10).setPosition(x, 38).setColor(HEAT)
                .setTooltip(Component.translatable("jei.overhaulgenerators.fuels.heat.desc"));
    }
}
