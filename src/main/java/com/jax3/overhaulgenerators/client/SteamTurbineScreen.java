package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.blockentity.SteamTurbineBlockEntity;
import com.jax3.overhaulgenerators.config.BoilerSettings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.menu.SteamTurbineMenu;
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
 * The Steam Turbine's window: the steam gauge, a rotor-speed dial (the needle is the rotor's speed, the tick on the
 * rim is the speed the steam is pushing it towards), the FE bar, and a readout. No slots, so no inventory.
 */
public class SteamTurbineScreen extends AbstractContainerScreen<SteamTurbineMenu> {
    private static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/steam_turbine.png");
    private static final int TEX = 256;
    private static final int STEAM_X = 11, ENERGY_X = 103, GAUGE_Y = 18, GAUGE_H = 70;
    private static final float DIAL_X = 62.5F, DIAL_Y = 52.5F;
    private static final int DIAL_R = 30, TEXT_X = 129;
    private static final int TEXT = 0xFFE8E2D6, PANEL_TEXT = 0xFFD8F0D0, PANEL_DIM = 0xFF7F9C78, ENERGY_TEXT = 0xFFFF5A4A,
            STEAM_TEXT = 0xFFDDE1E6, WATER_TEXT = 0xFF5DA9FF, NEEDLE = 0xFF201812, TARGET = 0xFF2E7DD0;

    public SteamTurbineScreen(SteamTurbineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 216, 100);
    }

    private int v(int i) {
        return menu.value(i);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);
        bar(g, x + STEAM_X, 10, v(SteamTurbineBlockEntity.DATA_STEAM), v(SteamTurbineBlockEntity.DATA_STEAM_CAPACITY), 0);
        bar(g, x + ENERGY_X, 14, v(SteamTurbineBlockEntity.DATA_ENERGY), v(SteamTurbineBlockEntity.DATA_CAPACITY), 16);
        // The target speed: a short blue tick on the rim; the rotor speed: the needle.
        drawRay(g, x, y, fraction(SteamTurbineBlockEntity.DATA_TARGET), DIAL_R - 6, DIAL_R - 1, TARGET);
        drawRay(g, x, y, fraction(SteamTurbineBlockEntity.DATA_SPEED), 0, DIAL_R - 4, NEEDLE);
        g.fill(x + (int) DIAL_X - 1, y + (int) DIAL_Y - 1, x + (int) DIAL_X + 2, y + (int) DIAL_Y + 2, 0xFF3A3228);
    }

    private float fraction(int index) {
        return Math.min(1F, v(index) / (float) BoilerSettings.FULL_SPEED);
    }

    /** A line from the dial's centre at {@code from} to {@code to} pixels out, at the angle for {@code f} (0 … 1). */
    private void drawRay(GuiGraphicsExtractor g, int x, int y, float f, int from, int to, int color) {
        float a = (float) Math.toRadians(-135 + f * 270);
        for (float t = from; t <= to; t += 0.5F) {
            int px = x + Mth.floor(DIAL_X + Mth.sin(a) * t), py = y + Mth.floor(DIAL_Y - Mth.cos(a) * t);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    private void bar(GuiGraphicsExtractor g, int gx, int w, int amount, int capacity, int u) {
        if (amount <= 0) return;
        int h = Math.max(1, (int) ((long) amount * GAUGE_H / Math.max(1, capacity)));
        int off = GAUGE_H - h;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, gx, topPos + GAUGE_Y + off, u, 110 + off, w, h, TEX, TEX);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        SteamTurbineBlockEntity.Status status = menu.status();
        g.text(font, Component.translatable(status.key()), TEXT_X, 20, status.color, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.turbine.speed", Format.percent(v(SteamTurbineBlockEntity.DATA_SPEED) / 1000)),
                TEXT_X, 31, PANEL_TEXT, false);
        int made = v(SteamTurbineBlockEntity.DATA_MADE);
        g.text(font, Component.translatable("gui.overhaulgenerators.fe_per_tick", Format.milli(made)), TEXT_X, 42, made > 0 ? ENERGY_TEXT : PANEL_DIM, false);
        int used = v(SteamTurbineBlockEntity.DATA_STEAM_USED);
        g.text(font, Component.translatable("gui.overhaulgenerators.turbine.steam_use", Format.grouped(used)), TEXT_X, 53, used > 0 ? STEAM_TEXT : PANEL_DIM, false);
        int back = v(SteamTurbineBlockEntity.DATA_RETURNED);
        g.text(font, Component.translatable("gui.overhaulgenerators.turbine.condensate", Format.milli(back)), TEXT_X, 64, back > 0 ? WATER_TEXT : PANEL_DIM, false);
        int out = v(SteamTurbineBlockEntity.DATA_OUTPUT);
        g.text(font, Component.translatable("gui.overhaulgenerators.biomass_burner.out", Format.grouped(out)), TEXT_X, 75, out > 0 ? PANEL_TEXT : PANEL_DIM, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        List<Component> lines = new ArrayList<>();
        BoilerSettings b = TGConfig.boiler();
        if (isHovering(STEAM_X - 1, GAUGE_Y - 1, 12, GAUGE_H + 2, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.boiler.steam", Format.grouped(v(SteamTurbineBlockEntity.DATA_STEAM)),
                    Format.grouped(v(SteamTurbineBlockEntity.DATA_STEAM_CAPACITY))).withColor(STEAM_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.turbine.steam.desc", Format.grouped(v(SteamTurbineBlockEntity.DATA_MAX_STEAM)))
                    .withStyle(ChatFormatting.GRAY));
        } else if (isHovering(ENERGY_X - 1, GAUGE_Y - 1, 16, GAUGE_H + 2, mouseX, mouseY) || isHovering(TEXT_X, 41, 78, 10, mouseX, mouseY)
                || isHovering(TEXT_X, 74, 78, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.energy", Format.grouped(v(SteamTurbineBlockEntity.DATA_ENERGY)),
                    Format.grouped(v(SteamTurbineBlockEntity.DATA_CAPACITY))).withColor(ENERGY_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.turbine.formula", Format.grouped(v(SteamTurbineBlockEntity.DATA_RATED)),
                    Format.percent(v(SteamTurbineBlockEntity.DATA_SPEED) / 1000)).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.output", Format.grouped(v(SteamTurbineBlockEntity.DATA_OUTPUT)),
                    Format.grouped(v(SteamTurbineBlockEntity.DATA_MAX_OUTPUT))).withStyle(ChatFormatting.GRAY));
        } else if (isHovering((int) DIAL_X - DIAL_R - 3, (int) DIAL_Y - DIAL_R - 3, DIAL_R * 2 + 6, DIAL_R * 2 + 6, mouseX, mouseY)
                || isHovering(TEXT_X, 30, 78, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.turbine.speed", Format.percent(v(SteamTurbineBlockEntity.DATA_SPEED) / 1000)));
            lines.add(Component.translatable("gui.overhaulgenerators.turbine.target", Format.percent(v(SteamTurbineBlockEntity.DATA_TARGET) / 1000))
                    .withColor(TARGET));
            lines.add(Component.translatable("gui.overhaulgenerators.turbine.spin", Format.percent(b.turbineSpinUpPpm() / 1000),
                    Format.percent(b.turbineSpinDownPpm() / 1000)).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 19, 78, 10, mouseX, mouseY)) {
            SteamTurbineBlockEntity.Status status = menu.status();
            lines.add(Component.translatable(status.key()).withColor(status.color));
            lines.add(Component.translatable(status.key() + ".desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 52, 78, 22, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.turbine.condensate.desc", Format.percent(b.condenserPermille()))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }
}
