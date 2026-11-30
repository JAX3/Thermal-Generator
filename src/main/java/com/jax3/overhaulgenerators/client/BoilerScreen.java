package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.blockentity.BoilerBlockEntity;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.menu.BoilerMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * The Boiler's window: the water-bucket slot over the empty-bucket slot, the water and steam gauges, and a readout of
 * what it's doing, the heat it takes, the steam it makes and the water the Turbine sends back, over a bar of its
 * generator's heat with a mark at the boil point.
 */
public class BoilerScreen extends AbstractContainerScreen<BoilerMenu> {
    private static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/boiler.png");
    private static final int TEX = 256;
    private static final int WATER_X = 51, STEAM_X = 71, GAUGE_Y = 18, GAUGE_H = 60, WATER_W = 14, STEAM_W = 10;
    private static final int TEXT_X = 91, BAR_X = 91, BAR_Y = 70, BAR_W = 74, BAR_H = 4;
    private static final int TEXT = 0xFFE8E2D6, TEXT_DIM = 0xFFA89F90, PANEL_TEXT = 0xFFD8F0D0, PANEL_DIM = 0xFF7F9C78,
            HEAT_TEXT = 0xFFFFB347, STEAM_TEXT = 0xFFDDE1E6, WATER_TEXT = 0xFF5DA9FF;

    public BoilerScreen(BoilerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 180);
        this.inventoryLabelY = BoilerMenu.INVENTORY_Y - 11;
    }

    private int v(int i) {
        return menu.value(i);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);
        fill(g, x + WATER_X, WATER_W, v(BoilerBlockEntity.DATA_WATER), v(BoilerBlockEntity.DATA_WATER_CAPACITY), 176);
        fill(g, x + STEAM_X, STEAM_W, v(BoilerBlockEntity.DATA_STEAM), v(BoilerBlockEntity.DATA_STEAM_CAPACITY), 192);
        // The generator's heat, with the boil point marked.
        int max = Math.max(1, v(BoilerBlockEntity.DATA_GEN_MAX_HEAT));
        float heat = Math.min(1F, v(BoilerBlockEntity.DATA_GEN_HEAT) / (float) max);
        g.fill(x + BAR_X, y + BAR_Y, x + BAR_X + BAR_W, y + BAR_Y + BAR_H, 0xFF141210);
        int w = Math.round(heat * BAR_W);
        if (w > 0) g.fill(x + BAR_X, y + BAR_Y, x + BAR_X + w, y + BAR_Y + BAR_H, ThermalGeneratorScreen.heatColor(heat));
        int boil = Math.round(v(BoilerBlockEntity.DATA_BOIL_POINT) / (float) max * BAR_W);
        g.fill(x + BAR_X + boil, y + BAR_Y - 1, x + BAR_X + boil + 1, y + BAR_Y + BAR_H + 1, STEAM_TEXT);
    }

    private void fill(GuiGraphicsExtractor g, int gx, int w, int amount, int capacity, int u) {
        if (amount <= 0) return;
        int h = Math.max(1, (int) ((long) amount * GAUGE_H / Math.max(1, capacity)));
        int off = GAUGE_H - h;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, gx, topPos + GAUGE_Y + off, u, 16 + off, w, h, TEX, TEX);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT_DIM, false);
        BoilerBlockEntity.Status status = menu.status();
        g.text(font, Component.translatable(status.key()), TEXT_X, 20, status.color, false);
        int taken = v(BoilerBlockEntity.DATA_TAKEN), steam = v(BoilerBlockEntity.DATA_STEAM_MADE), back = v(BoilerBlockEntity.DATA_RETURNED);
        g.text(font, Component.translatable("gui.overhaulgenerators.boiler.taking", Format.milli(taken)), TEXT_X, 30, taken > 0 ? HEAT_TEXT : PANEL_DIM, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.boiler.making", Format.milli(steam)), TEXT_X, 40, steam > 0 ? STEAM_TEXT : PANEL_DIM, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.boiler.returned", Format.milli(back)), TEXT_X, 50, back > 0 ? WATER_TEXT : PANEL_DIM, false);
        if (status != BoilerBlockEntity.Status.NOT_ATTACHED) {
            HeatState state = menu.generatorState();
            g.text(font, Component.translatable(state.key()), TEXT_X, 59, state.color, false);
        } else {
            g.text(font, Component.translatable("gui.overhaulgenerators.boiler.no_generator"), TEXT_X, 59, PANEL_DIM, false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = new ArrayList<>();
        var b = TGConfig.boiler();
        if (hoveredSlot != null && hoveredSlot.index == 0) {
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.slot_in"));
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.slot_in.desc").withStyle(ChatFormatting.GRAY));
        } else if (hoveredSlot != null && hoveredSlot.index == 1) {
            lines.add(Component.translatable("gui.overhaulgenerators.slot.output"));
        } else if (isHovering(WATER_X - 1, GAUGE_Y - 1, WATER_W + 2, GAUGE_H + 2, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.cooler.water", Format.grouped(v(BoilerBlockEntity.DATA_WATER)),
                    Format.grouped(v(BoilerBlockEntity.DATA_WATER_CAPACITY))).withColor(WATER_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.water.desc", b.steamExpansion(), b.energyPerTick()).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(STEAM_X - 1, GAUGE_Y - 1, STEAM_W + 2, GAUGE_H + 2, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.steam", Format.grouped(v(BoilerBlockEntity.DATA_STEAM)),
                    Format.grouped(v(BoilerBlockEntity.DATA_STEAM_CAPACITY))).withColor(STEAM_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.steam.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 19, 76, 10, mouseX, mouseY)) {
            BoilerBlockEntity.Status status = menu.status();
            lines.add(Component.translatable(status.key()).withColor(status.color));
            lines.add(Component.translatable(status.key() + ".desc", Format.percent(b.boilPointPermille())).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 29, 76, 20, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.rates", Format.milli(b.maxHeatPerTickMilli()), b.steamPerHeat(),
                    b.steamExpansion()).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 49, 76, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.returned.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(BAR_X - 1, 57, BAR_W + 2, 20, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.heat", Format.milli(v(BoilerBlockEntity.DATA_GEN_HEAT) / 1000 * 1000L),
                    Format.milli(v(BoilerBlockEntity.DATA_GEN_MAX_HEAT))).withColor(HEAT_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.boil_point", Format.milli(v(BoilerBlockEntity.DATA_BOIL_POINT)))
                    .withColor(STEAM_TEXT));
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }
}
