package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.menu.ThermalGeneratorMenu;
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
 * The Thermal Generator's window. Left: fuel slot, flame (what's left of the current item) and container slot.
 * Middle: the FE bar and the temperature gauge, its colour going from green to red, with a mark at each heat state.
 * Right: a readout of its status, heat state, efficiency, FE/t, fuel rate and upgrades, with the overheat lamp.
 * Hover anything for the numbers. Art: {@code textures/gui/thermal_generator.png} ({@code tools/generate_textures.py}).
 */
public class ThermalGeneratorScreen extends AbstractContainerScreen<ThermalGeneratorMenu> {
    public static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/thermal_generator.png");
    private static final int TEX = 256;
    public static final int FLAME_X = 28, FLAME_Y = 40, FLAME_SIZE = 14, FLAME_U = 176, FLAME_V = 0;
    private static final int ENERGY_X = 51, ENERGY_Y = 18, ENERGY_W = 14, ENERGY_H = 60, ENERGY_U = 176, ENERGY_V = 16;
    private static final int HEAT_X = 71, HEAT_Y = 18, HEAT_W = 10, HEAT_H = 60, GLASS_U = 192, GLASS_V = 16;
    private static final int PANEL_X = 88, PANEL_Y = 17, PANEL_W = 80, PANEL_H = 62, TEXT_X = 91;
    private static final int WARN_X = 157, WARN_Y = 19, WARN_U = 176, WARN_V = 78, WARN_SIZE = 9;
    private static final int ICON_Y = 69, ICON_U = 176, ICON_V = 90, ICON_SIZE = 8, ICON_STEP = 19, BOILER_ICON = 3;
    private static final int TEXT = 0xFFE8E2D6, TEXT_DIM = 0xFFA89F90, PANEL_TEXT = 0xFFD8F0D0, PANEL_DIM = 0xFF7F9C78,
            ENERGY_TEXT = 0xFFFF5A4A, HEAT_TEXT = 0xFFFFB347, WATER_TEXT = 0xFF5DA9FF, MARK = 0xC0201810;

    public ThermalGeneratorScreen(ThermalGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 180);
        this.inventoryLabelY = ThermalGeneratorMenu.INVENTORY_Y - 11;
    }

    private long time() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);
        long time = time();

        // Flame: what's left of the fuel item, flickering between three frames while it burns.
        float burn = menu.burnFraction();
        if (burn > 0) {
            int h = Math.max(1, Mth.ceil(burn * FLAME_SIZE));
            int frame = menu.status() == RunStatus.RUNNING ? (int) (time / 3 % 3) : 0;
            int off = FLAME_SIZE - h;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + FLAME_X, y + FLAME_Y + off, FLAME_U + frame * FLAME_SIZE, FLAME_V + off,
                    FLAME_SIZE, h, TEX, TEX);
        }

        // FE bar.
        int energy = menu.energy();
        if (energy > 0) {
            int h = Math.max(1, (int) ((long) energy * ENERGY_H / menu.capacity()));
            int off = ENERGY_H - h;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ENERGY_X, y + ENERGY_Y + off, ENERGY_U, ENERGY_V + off, ENERGY_W, h, TEX, TEX);
        }

        // Temperature gauge: coloured by how hot, a mark at each heat state's threshold, glass over the top.
        float heat = Math.min(1F, menu.heatMilli() / (float) menu.maxHeatMilli());
        int hh = menu.heatMilli() > 0 ? Math.max(1, Math.round(heat * HEAT_H)) : 0;
        if (hh > 0) {
            int top = y + HEAT_Y + HEAT_H - hh;
            g.fill(x + HEAT_X, top, x + HEAT_X + HEAT_W, y + HEAT_Y + HEAT_H, heatColor(heat));
            g.fill(x + HEAT_X, top, x + HEAT_X + HEAT_W, top + 1, lighten(heatColor(heat)));
        }
        int[] thresholds = TGConfig.settings().thresholdsPermille();
        for (int i = 1; i < thresholds.length; i++) {
            int my = y + HEAT_Y + HEAT_H - Math.round(thresholds[i] / 1000F * HEAT_H);
            if (my <= y + HEAT_Y) my = y + HEAT_Y;
            g.fill(x + HEAT_X, my, x + HEAT_X + 3, my + 1, MARK);
            g.fill(x + HEAT_X + HEAT_W - 3, my, x + HEAT_X + HEAT_W, my + 1, MARK);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + HEAT_X, y + HEAT_Y, GLASS_U, GLASS_V, HEAT_W, HEAT_H, TEX, TEX);

        // Overheat lamp: steady while Overheating, blinking while Critical or shut down.
        HeatState state = menu.heatState();
        boolean lit = state.isOverheated() && (state == HeatState.OVERHEATING || time / 8 % 2 == 0);
        if (lit) g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + WARN_X, y + WARN_Y, WARN_U, WARN_V, WARN_SIZE, WARN_SIZE, TEX, TEX);

        // Upgrade icons, dimmed when none work.
        for (UpgradeType type : UpgradeType.values()) {
            int i = type.ordinal();
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + TEXT_X + i * ICON_STEP, y + ICON_Y, ICON_U + i * ICON_SIZE, ICON_V, ICON_SIZE, ICON_SIZE, TEX, TEX);
            if (activeCount(type) == 0) {
                g.fill(x + TEXT_X + i * ICON_STEP, y + ICON_Y, x + TEXT_X + i * ICON_STEP + ICON_SIZE, y + ICON_Y + ICON_SIZE, 0xA0101810);
            }
        }
        int bx = x + TEXT_X + BOILER_ICON * ICON_STEP;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, bx, y + ICON_Y, ICON_U + BOILER_ICON * ICON_SIZE, ICON_V, ICON_SIZE, ICON_SIZE, TEX, TEX);
        if (menu.value(ThermalGeneratorBlockEntity.DATA_BOILERS) == 0) g.fill(bx, y + ICON_Y, bx + ICON_SIZE, y + ICON_Y + ICON_SIZE, 0xA0101810);
    }

    /** Green when cool, through yellow and orange, to red at the maximum. */
    static int heatColor(float f) {
        int[][] stops = {{0x3F, 0xC8, 0x5A}, {0xD8, 0xD0, 0x3A}, {0xF2, 0x8A, 0x22}, {0xE0, 0x2A, 0x1C}};
        float[] at = {0F, 0.5F, 0.75F, 1F};
        for (int i = 1; i < at.length; i++) {
            if (f <= at[i]) {
                float t = (f - at[i - 1]) / (at[i] - at[i - 1]);
                int r = Math.round(Mth.lerp(t, stops[i - 1][0], stops[i][0]));
                int gg = Math.round(Mth.lerp(t, stops[i - 1][1], stops[i][1]));
                int b = Math.round(Mth.lerp(t, stops[i - 1][2], stops[i][2]));
                return 0xFF000000 | r << 16 | gg << 8 | b;
            }
        }
        return 0xFFE02A1C;
    }

    private static int lighten(int argb) {
        int r = Math.min(255, ((argb >> 16) & 0xFF) + 60), gg = Math.min(255, ((argb >> 8) & 0xFF) + 60), b = Math.min(255, (argb & 0xFF) + 60);
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    private int activeCount(UpgradeType type) {
        return menu.value(switch (type) {
            case WATER_COOLER -> ThermalGeneratorBlockEntity.DATA_COOLERS;
            case SUPER_CHARGER -> ThermalGeneratorBlockEntity.DATA_CHARGERS;
            case HEAT_EXHAUST -> ThermalGeneratorBlockEntity.DATA_EXHAUSTS;
        });
    }

    private int attachedCount(UpgradeType type) {
        return menu.value(switch (type) {
            case WATER_COOLER -> ThermalGeneratorBlockEntity.DATA_COOLERS_ATTACHED;
            case SUPER_CHARGER -> ThermalGeneratorBlockEntity.DATA_CHARGERS_ATTACHED;
            case HEAT_EXHAUST -> ThermalGeneratorBlockEntity.DATA_EXHAUSTS_ATTACHED;
        });
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT_DIM, false);
        RunStatus status = menu.status();
        HeatState state = menu.heatState();
        g.text(font, Component.translatable(status.key()), TEXT_X, 20, status.color, false);
        g.text(font, Component.translatable(state.key()), TEXT_X, 30, state.color, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.efficiency", Format.percent(menu.value(ThermalGeneratorBlockEntity.DATA_EFFICIENCY))),
                TEXT_X, 40, PANEL_TEXT, false);
        long made = menu.value(ThermalGeneratorBlockEntity.DATA_MADE);
        g.text(font, Component.translatable("gui.overhaulgenerators.fe_per_tick", Format.milli(made)), TEXT_X, 50, made > 0 ? ENERGY_TEXT : PANEL_DIM, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.fuel_rate", Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_FUEL_RATE))),
                TEXT_X, 60, PANEL_TEXT, false);
        for (UpgradeType type : UpgradeType.values()) {
            int active = activeCount(type), attached = attachedCount(type);
            String count = active == attached ? String.valueOf(active) : active + "/" + attached;
            g.text(font, count, TEXT_X + type.ordinal() * ICON_STEP + ICON_SIZE + 2, ICON_Y, active > 0 ? PANEL_TEXT : PANEL_DIM, false);
        }
        int boilers = menu.value(ThermalGeneratorBlockEntity.DATA_BOILERS);
        g.text(font, String.valueOf(boilers), TEXT_X + BOILER_ICON * ICON_STEP + ICON_SIZE + 2, ICON_Y, boilers > 0 ? PANEL_TEXT : PANEL_DIM, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = new ArrayList<>();
        Settings s = TGConfig.settings();
        if (hoveredSlot != null && hoveredSlot.index == ThermalGeneratorBlockEntity.SLOT_FUEL) {
            lines.add(Component.translatable("gui.overhaulgenerators.slot.fuel"));
            lines.add(Component.translatable("gui.overhaulgenerators.slot.fuel.desc").withStyle(ChatFormatting.GRAY));
        } else if (hoveredSlot != null && hoveredSlot.index == ThermalGeneratorBlockEntity.SLOT_OUTPUT) {
            lines.add(Component.translatable("gui.overhaulgenerators.slot.output"));
            lines.add(Component.translatable("gui.overhaulgenerators.slot.output.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(FLAME_X, FLAME_Y, FLAME_SIZE, FLAME_SIZE, mouseX, mouseY)) {
            flameTooltip(lines);
        } else if (isHovering(ENERGY_X - 1, ENERGY_Y - 1, ENERGY_W + 2, ENERGY_H + 2, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.energy", Format.grouped(menu.energy()), Format.grouped(menu.capacity())).withColor(ENERGY_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.making", Format.milli(menu.value(ThermalGeneratorBlockEntity.DATA_MADE))));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.output", Format.grouped(menu.value(ThermalGeneratorBlockEntity.DATA_OUTPUT)),
                    Format.grouped(s.maxOutputPerTick())).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(HEAT_X - 1, HEAT_Y - 1, HEAT_W + 2, HEAT_H + 2, mouseX, mouseY)) {
            heatTooltip(lines);
        } else if (isHovering(WARN_X, WARN_Y, WARN_SIZE, WARN_SIZE, mouseX, mouseY) || isHovering(TEXT_X, 20, 64, 18, mouseX, mouseY)) {
            statusTooltip(lines);
        } else if (isHovering(TEXT_X, 39, 76, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.efficiency", Format.percent(menu.value(ThermalGeneratorBlockEntity.DATA_EFFICIENCY))));
            lines.add(Component.translatable("gui.overhaulgenerators.efficiency.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 49, 76, 10, mouseX, mouseY)) {
            energyFormula(lines, s);
        } else if (isHovering(TEXT_X, 59, 76, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.fuel_rate", Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_FUEL_RATE))));
            lines.add(Component.translatable("gui.overhaulgenerators.fuel_rate.parts",
                    Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_CHARGER_FUEL)),
                    Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_COOLER_FUEL))).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.overhaulgenerators.fuel_rate.desc").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            for (UpgradeType type : UpgradeType.values()) {
                if (isHovering(TEXT_X + type.ordinal() * ICON_STEP - 1, ICON_Y - 1, ICON_STEP - 2, ICON_SIZE + 2, mouseX, mouseY)) upgradeTooltip(lines, type, s);
            }
            if (isHovering(TEXT_X + BOILER_ICON * ICON_STEP - 1, ICON_Y - 1, ICON_STEP - 2, ICON_SIZE + 2, mouseX, mouseY)) {
                boilerTooltip(lines, menu.value(ThermalGeneratorBlockEntity.DATA_BOILERS), menu.value(ThermalGeneratorBlockEntity.DATA_BOILED));
            }
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private void flameTooltip(List<Component> lines) {
        int left = menu.value(ThermalGeneratorBlockEntity.DATA_BURN_LEFT);
        if (left <= 0) {
            lines.add(Component.translatable("gui.overhaulgenerators.burn.none"));
            return;
        }
        int rate = Math.max(1, menu.value(ThermalGeneratorBlockEntity.DATA_FUEL_RATE));
        lines.add(Component.translatable("gui.overhaulgenerators.burn.left", Format.seconds((long) left / rate)).withColor(HEAT_TEXT));
        int fe = menu.value(ThermalGeneratorBlockEntity.DATA_FUEL_ENERGY), fh = menu.value(ThermalGeneratorBlockEntity.DATA_FUEL_HEAT);
        if (fe != 1000 || fh != 1000) {
            lines.add(Component.translatable("gui.overhaulgenerators.burn.fuel", Format.factor(fe), Format.factor(fh)).withStyle(ChatFormatting.GRAY));
        }
        if (menu.status() != RunStatus.RUNNING) {
            lines.add(Component.translatable("gui.overhaulgenerators.burn.paused").withStyle(ChatFormatting.GRAY));
        }
    }

    private void heatTooltip(List<Component> lines) {
        HeatState state = menu.heatState();
        lines.add(Component.translatable("gui.overhaulgenerators.heat", Format.milli(menu.heatMilli() / 1000 * 1000L),
                Format.milli(menu.maxHeatMilli())).withColor(HEAT_TEXT));
        lines.add(Component.translatable(state.key()).withColor(state.color));
        lines.add(Component.translatable("gui.overhaulgenerators.heat.flow", Format.milli(menu.value(ThermalGeneratorBlockEntity.DATA_HEAT_GAIN)),
                Format.milli(menu.value(ThermalGeneratorBlockEntity.DATA_COOLING))).withStyle(ChatFormatting.GRAY));
        if (state == HeatState.SHUTDOWN) {
            lines.add(Component.translatable("gui.overhaulgenerators.heat.restart", Format.milli(menu.value(ThermalGeneratorBlockEntity.DATA_RESTART_HEAT)))
                    .withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.translatable("gui.overhaulgenerators.heat.shutdown", Format.milli(menu.value(ThermalGeneratorBlockEntity.DATA_SHUTDOWN_HEAT)))
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private void statusTooltip(List<Component> lines) {
        RunStatus status = menu.status();
        HeatState state = menu.heatState();
        lines.add(Component.translatable(status.key()).withColor(status.color));
        lines.add(Component.translatable(status.key() + ".desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(state.key()).withColor(state.color));
        lines.add(Component.translatable(state.key() + ".desc").withStyle(ChatFormatting.GRAY));
    }

    private void energyFormula(List<Component> lines, Settings s) {
        lines.add(Component.translatable("gui.overhaulgenerators.fe_per_tick", Format.milli(menu.value(ThermalGeneratorBlockEntity.DATA_MADE))).withColor(ENERGY_TEXT));
        lines.add(Component.translatable("gui.overhaulgenerators.fe_per_tick.formula", Format.grouped(s.baseEnergyPerTick()),
                Format.percent(menu.value(ThermalGeneratorBlockEntity.DATA_EFFICIENCY)),
                Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_CHARGER_ENERGY)),
                Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_FUEL_ENERGY))).withStyle(ChatFormatting.GRAY));
    }

    /** The Boilers on a generator: how many, and the heat they took this tick. */
    static void boilerTooltip(List<Component> lines, int boilers, int boiledMilli) {
        var b = TGConfig.boiler();
        lines.add(Component.translatable("gui.overhaulgenerators.boilers"));
        lines.add(Component.translatable("gui.overhaulgenerators.boilers.count", boilers, b.maxBoilers()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.overhaulgenerators.boilers.taking", Format.milli(boiledMilli),
                Format.percent(b.boilPointPermille())).withColor(0xFFDDE1E6));
        lines.add(Component.translatable("gui.overhaulgenerators.boilers.desc").withStyle(ChatFormatting.DARK_GRAY));
    }

    private void upgradeTooltip(List<Component> lines, UpgradeType type, Settings s) {
        int active = activeCount(type), attached = attachedCount(type);
        lines.add(Component.translatable(type.key()));
        lines.add(Component.translatable("gui.overhaulgenerators.upgrade.count", attached, active,
                com.jax3.overhaulgenerators.blockentity.UpgradeSet.limit(type, s)).withStyle(ChatFormatting.GRAY));
        if (attached > active) {
            lines.add(Component.translatable("gui.overhaulgenerators.upgrade.over_limit", s.maxUpgrades()).withStyle(ChatFormatting.GOLD));
        }
        switch (type) {
            case SUPER_CHARGER -> lines.add(Component.translatable("gui.overhaulgenerators.upgrade.super_charger.effect",
                    Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_CHARGER_ENERGY)),
                    Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_CHARGER_FUEL)),
                    Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_CHARGER_HEAT))).withColor(ENERGY_TEXT));
            case WATER_COOLER -> lines.add(Component.translatable("gui.overhaulgenerators.upgrade.water_cooler.effect",
                    menu.value(ThermalGeneratorBlockEntity.DATA_WATERED), active,
                    Format.factor(menu.value(ThermalGeneratorBlockEntity.DATA_COOLER_FUEL))).withColor(WATER_TEXT));
            case HEAT_EXHAUST -> lines.add(Component.translatable(menu.value(ThermalGeneratorBlockEntity.DATA_FAN) != 0
                    ? "gui.overhaulgenerators.upgrade.heat_exhaust.fan_on" : "gui.overhaulgenerators.upgrade.heat_exhaust.fan_off",
                    Format.percent(s.exhaustActivePermille()), Format.grouped((long) s.exhaustActiveEnergy() * active)).withColor(HEAT_TEXT));
        }
        lines.add(Component.translatable(type.key() + ".desc").withStyle(ChatFormatting.DARK_GRAY));
    }
}
