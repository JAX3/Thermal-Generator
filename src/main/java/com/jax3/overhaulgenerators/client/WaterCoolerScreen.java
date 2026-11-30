package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.menu.WaterCoolerMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Water Cooler's window: its tank on the left, and a readout of its water, cooling, water use, fuel saving and
 * the generator it's on. Art: {@code textures/gui/water_cooler.png} ({@code tools/generate_textures.py}).
 */
public class WaterCoolerScreen extends AbstractContainerScreen<WaterCoolerMenu> {
    private static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/water_cooler.png");
    private static final int TEX = 256;
    private static final int TANK_X = 10, TANK_Y = 18, TANK_W = 24, TANK_H = 80, WATER_U = 176, WATER_V = 0, SHIMMER_V = 82;
    private static final int TEXT_X = 46, LAMP_X = 157, LAMP_Y = 20, LAMP_U = 176, LAMP_V = 92, LAMP_SIZE = 8;
    private static final int TEXT = 0xFFE8E2D6, PANEL_TEXT = 0xFFD8F0D0, PANEL_DIM = 0xFF7F9C78, WATER_TEXT = 0xFF5DA9FF;

    public WaterCoolerScreen(WaterCoolerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 108);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);
        long time = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
        int water = menu.water();
        int h = water > 0 ? Math.max(1, Mth.ceil(water / (float) menu.capacity() * TANK_H)) : 0;
        if (h > 0) {
            int off = TANK_H - h;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + TANK_X, y + TANK_Y + off, WATER_U, WATER_V + off, TANK_W, h, TEX, TEX);
            if (h >= 2) {
                int frame = (int) (time / 4 % 4);
                g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + TANK_X, y + TANK_Y + off, WATER_U, SHIMMER_V + frame * 2, TANK_W, 2, TEX, TEX);
            }
        }
        if (menu.coolingNow()) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + LAMP_X, y + LAMP_Y, LAMP_U, LAMP_V, LAMP_SIZE, LAMP_SIZE, TEX, TEX);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.cooler.water", Format.grouped(menu.water()), Format.grouped(menu.capacity())),
                TEXT_X, 21, WATER_TEXT, false);
        int cooling = menu.value(WaterCoolerBlockEntity.DATA_COOLING);
        g.text(font, cooling > 0
                        ? Component.translatable("gui.overhaulgenerators.cooler.cooling", Format.milli(cooling))
                        : Component.translatable("gui.overhaulgenerators.cooler.cooling_idle"),
                TEXT_X, 32, cooling > 0 ? PANEL_TEXT : PANEL_DIM, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.cooler.use", Format.grouped(menu.value(WaterCoolerBlockEntity.DATA_WATER_PER_TICK))),
                TEXT_X, 43, PANEL_TEXT, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.cooler.saving", Format.percent(menu.value(WaterCoolerBlockEntity.DATA_FUEL_SAVING))),
                TEXT_X, 54, PANEL_TEXT, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.cooler.generator"), TEXT_X, 69, PANEL_DIM, false);
        switch (menu.link()) {
            case WaterCoolerBlockEntity.LINK_ACTIVE -> {
                HeatState state = menu.generatorState();
                int percent = Math.round(100F * menu.value(WaterCoolerBlockEntity.DATA_GEN_HEAT) / Math.max(1, menu.value(WaterCoolerBlockEntity.DATA_GEN_MAX_HEAT)));
                g.text(font, Component.translatable(state.key()).append(" " + percent + "%"), TEXT_X, 80, state.color, false);
                g.text(font, Component.translatable(menu.generatorStatus().key()), TEXT_X, 91, menu.generatorStatus().color, false);
            }
            case WaterCoolerBlockEntity.LINK_OVER_LIMIT -> g.text(font, Component.translatable("gui.overhaulgenerators.cooler.over_limit"), TEXT_X, 80, 0xFFF2B33D, false);
            default -> g.text(font, Component.translatable("gui.overhaulgenerators.cooler.not_attached"), TEXT_X, 80, PANEL_DIM, false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        List<Component> lines = new ArrayList<>();
        if (isHovering(TANK_X - 1, TANK_Y - 1, TANK_W + 2, TANK_H + 2, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.water", Format.grouped(menu.water()), Format.grouped(menu.capacity())).withColor(WATER_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.water.desc").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.makes", Format.milli(menu.value(WaterCoolerBlockEntity.DATA_REGEN)))
                    .withColor(WATER_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.turns").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(TEXT_X, 31, 120, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.cooling.desc", Format.milli(menu.value(WaterCoolerBlockEntity.DATA_NOMINAL_COOLING)))
                    .withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 53, 120, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.saving.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(LAMP_X, LAMP_Y, LAMP_SIZE, LAMP_SIZE, mouseX, mouseY)) {
            lines.add(Component.translatable(menu.coolingNow() ? "gui.overhaulgenerators.cooler.lamp_on" : "gui.overhaulgenerators.cooler.lamp_off"));
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }
}
