package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.blockentity.UpgradeSet;
import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.logic.HeatState;
import com.jax3.overhaulgenerators.menu.BiomassBurnerMenu;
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
 * The Biomass Burner's window, laid out like the Thermal Generator's. Left: the Biomass slot under its hopper lip and
 * the flame (what's left of the current item). Middle: the FE bar and the temperature gauge, with a mark at each heat
 * state and the Boiler's boil point. Right: status, heat state, FE/t, output and burn time left, the overheat lamp,
 * and the upgrade row (Water Coolers, Super Chargers, Heat Exhausts, Boilers). Hover anything for the numbers.
 */
public class BiomassBurnerScreen extends AbstractContainerScreen<BiomassBurnerMenu> {
    public static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/biomass_burner.png");
    private static final int TEX = 256;
    public static final int FLAME_X = 28, FLAME_Y = 45, FLAME_SIZE = 14, FLAME_U = 176, FLAME_V = 0;
    private static final int ENERGY_X = 51, ENERGY_Y = 18, ENERGY_W = 14, ENERGY_H = 60, ENERGY_U = 176, ENERGY_V = 16;
    private static final int HEAT_X = 71, HEAT_Y = 18, HEAT_W = 10, HEAT_H = 60, GLASS_U = 192, GLASS_V = 16;
    private static final int TEXT_X = 91, WARN_X = 157, WARN_Y = 19, WARN_U = 176, WARN_V = 78, WARN_SIZE = 9;
    private static final int ICON_Y = 69, ICON_U = 176, ICON_V = 90, ICON_SIZE = 8, ICON_STEP = 19, BOILER_ICON = 3;
    private static final UpgradeType[] UPGRADES = {UpgradeType.WATER_COOLER, UpgradeType.SUPER_CHARGER, UpgradeType.HEAT_EXHAUST};
    private static final int TEXT = 0xFFE8E2D6, TEXT_DIM = 0xFFA89F90, PANEL_TEXT = 0xFFD8F0D0, PANEL_DIM = 0xFF7F9C78,
            ENERGY_TEXT = 0xFFFF5A4A, BURN_TEXT = 0xFFFFB347, MARK = 0xC0201810, BOIL_MARK = 0xFFDDE1E6;

    public BiomassBurnerScreen(BiomassBurnerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 180);
        this.inventoryLabelY = BiomassBurnerMenu.INVENTORY_Y - 11;
    }

    private long time() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    private int v(int index) {
        return menu.value(index);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);
        long time = time();

        float burn = menu.burnFraction();
        if (burn > 0) {
            int h = Math.max(1, Mth.ceil(burn * FLAME_SIZE));
            int frame = menu.status() == RunStatus.RUNNING ? (int) (time / 3 % 3) : 0;
            int off = FLAME_SIZE - h;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + FLAME_X, y + FLAME_Y + off, FLAME_U + frame * FLAME_SIZE, FLAME_V + off,
                    FLAME_SIZE, h, TEX, TEX);
        }

        int energy = menu.energy();
        if (energy > 0) {
            int h = Math.max(1, (int) ((long) energy * ENERGY_H / menu.capacity()));
            int off = ENERGY_H - h;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ENERGY_X, y + ENERGY_Y + off, ENERGY_U, ENERGY_V + off, ENERGY_W, h, TEX, TEX);
        }

        // Temperature gauge, a mark at each heat state, and the boil point (where Boilers start taking heat).
        int heatMilli = v(BiomassBurnerBlockEntity.DATA_HEAT), maxHeat = Math.max(1, v(BiomassBurnerBlockEntity.DATA_MAX_HEAT));
        float heat = Math.min(1F, heatMilli / (float) maxHeat);
        int hh = heatMilli > 0 ? Math.max(1, Math.round(heat * HEAT_H)) : 0;
        if (hh > 0) {
            int top = y + HEAT_Y + HEAT_H - hh;
            int c = ThermalGeneratorScreen.heatColor(heat);
            g.fill(x + HEAT_X, top, x + HEAT_X + HEAT_W, y + HEAT_Y + HEAT_H, c);
        }
        int[] thresholds = TGConfig.burnerHeat().thresholdsPermille();
        for (int i = 1; i < thresholds.length; i++) {
            int my = Math.max(y + HEAT_Y, y + HEAT_Y + HEAT_H - Math.round(thresholds[i] / 1000F * HEAT_H));
            g.fill(x + HEAT_X, my, x + HEAT_X + 3, my + 1, MARK);
            g.fill(x + HEAT_X + HEAT_W - 3, my, x + HEAT_X + HEAT_W, my + 1, MARK);
        }
        if (v(BiomassBurnerBlockEntity.DATA_BOILERS) > 0) {
            int by = y + HEAT_Y + HEAT_H - Math.round(TGConfig.boiler().boilPointPermille() / 1000F * HEAT_H);
            g.fill(x + HEAT_X - 1, by, x + HEAT_X + HEAT_W + 1, by + 1, BOIL_MARK);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + HEAT_X, y + HEAT_Y, GLASS_U, GLASS_V, HEAT_W, HEAT_H, TEX, TEX);

        HeatState state = HeatState.byIndex(v(BiomassBurnerBlockEntity.DATA_HEAT_STATE));
        boolean lit = state.isOverheated() && (state == HeatState.OVERHEATING || time / 8 % 2 == 0);
        if (lit) g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + WARN_X, y + WARN_Y, WARN_U, WARN_V, WARN_SIZE, WARN_SIZE, TEX, TEX);

        for (int i = 0; i <= BOILER_ICON; i++) {
            int ix = x + TEXT_X + i * ICON_STEP;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, ix, y + ICON_Y, ICON_U + i * ICON_SIZE, ICON_V, ICON_SIZE, ICON_SIZE, TEX, TEX);
            int active = i == BOILER_ICON ? v(BiomassBurnerBlockEntity.DATA_BOILERS) : activeCount(UPGRADES[i]);
            if (active == 0) g.fill(ix, y + ICON_Y, ix + ICON_SIZE, y + ICON_Y + ICON_SIZE, 0xA0101810);
        }
    }

    private int activeCount(UpgradeType type) {
        return v(switch (type) {
            case WATER_COOLER -> BiomassBurnerBlockEntity.DATA_COOLERS;
            case SUPER_CHARGER -> BiomassBurnerBlockEntity.DATA_CHARGERS;
            case HEAT_EXHAUST -> BiomassBurnerBlockEntity.DATA_EXHAUSTS;
        });
    }

    private int attachedCount(UpgradeType type) {
        return v(switch (type) {
            case WATER_COOLER -> BiomassBurnerBlockEntity.DATA_COOLERS_ATTACHED;
            case SUPER_CHARGER -> BiomassBurnerBlockEntity.DATA_CHARGERS_ATTACHED;
            case HEAT_EXHAUST -> BiomassBurnerBlockEntity.DATA_EXHAUSTS_ATTACHED;
        });
    }

    /** Ticks left of the current item at the current fuel rate. */
    private long ticksLeft() {
        return (long) v(BiomassBurnerBlockEntity.DATA_BURN_LEFT) / Math.max(1, v(BiomassBurnerBlockEntity.DATA_FUEL_RATE));
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT_DIM, false);
        RunStatus status = menu.status();
        HeatState state = HeatState.byIndex(v(BiomassBurnerBlockEntity.DATA_HEAT_STATE));
        g.text(font, Component.translatable(status.key()), TEXT_X, 20, status.color, false);
        g.text(font, Component.translatable(state.key()), TEXT_X, 30, state.color, false);
        int made = v(BiomassBurnerBlockEntity.DATA_MADE);
        g.text(font, Component.translatable("gui.overhaulgenerators.fe_per_tick", Format.milli(made)), TEXT_X, 40, made > 0 ? ENERGY_TEXT : PANEL_DIM, false);
        int output = v(BiomassBurnerBlockEntity.DATA_OUTPUT);
        g.text(font, Component.translatable("gui.overhaulgenerators.biomass_burner.out", Format.grouped(output)), TEXT_X, 50,
                output > 0 ? PANEL_TEXT : PANEL_DIM, false);
        boolean burning = v(BiomassBurnerBlockEntity.DATA_BURN_LEFT) > 0;
        g.text(font, burning ? Component.translatable("gui.overhaulgenerators.biomass_burner.left", Format.seconds(ticksLeft()))
                : Component.translatable("gui.overhaulgenerators.burn.none"), TEXT_X, 60, burning ? BURN_TEXT : PANEL_DIM, false);
        for (int i = 0; i < UPGRADES.length; i++) {
            int active = activeCount(UPGRADES[i]), attached = attachedCount(UPGRADES[i]);
            String count = active == attached ? String.valueOf(active) : active + "/" + attached;
            g.text(font, count, TEXT_X + i * ICON_STEP + ICON_SIZE + 2, ICON_Y, active > 0 ? PANEL_TEXT : PANEL_DIM, false);
        }
        int boilers = v(BiomassBurnerBlockEntity.DATA_BOILERS);
        g.text(font, String.valueOf(boilers), TEXT_X + BOILER_ICON * ICON_STEP + ICON_SIZE + 2, ICON_Y, boilers > 0 ? PANEL_TEXT : PANEL_DIM, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = new ArrayList<>();
        Settings h = TGConfig.burnerHeat();
        if (hoveredSlot != null && hoveredSlot.index == BiomassBurnerBlockEntity.SLOT_FUEL) {
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.slot"));
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.slot.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(FLAME_X, FLAME_Y, FLAME_SIZE, FLAME_SIZE, mouseX, mouseY) || isHovering(TEXT_X, 59, 64, 10, mouseX, mouseY)) {
            if (v(BiomassBurnerBlockEntity.DATA_BURN_LEFT) <= 0) {
                lines.add(Component.translatable("gui.overhaulgenerators.burn.none"));
            } else {
                lines.add(Component.translatable("gui.overhaulgenerators.burn.left", Format.seconds(ticksLeft())).withColor(BURN_TEXT));
                lines.add(Component.translatable("gui.overhaulgenerators.fuel_rate", Format.factor(v(BiomassBurnerBlockEntity.DATA_FUEL_RATE))));
                lines.add(Component.translatable("gui.overhaulgenerators.fuel_rate.parts", Format.factor(v(BiomassBurnerBlockEntity.DATA_CHARGER_FUEL)),
                        Format.factor(v(BiomassBurnerBlockEntity.DATA_COOLER_FUEL))).withStyle(ChatFormatting.GRAY));
                if (menu.status() != RunStatus.RUNNING) {
                    lines.add(Component.translatable("gui.overhaulgenerators.burn.paused").withStyle(ChatFormatting.GRAY));
                }
            }
        } else if (isHovering(ENERGY_X - 1, ENERGY_Y - 1, ENERGY_W + 2, ENERGY_H + 2, mouseX, mouseY)
                || isHovering(TEXT_X, 39, 64, 10, mouseX, mouseY) || isHovering(TEXT_X, 49, 64, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.energy", Format.grouped(menu.energy()), Format.grouped(menu.capacity())).withColor(ENERGY_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.making", Format.milli(v(BiomassBurnerBlockEntity.DATA_MADE))));
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.formula", Format.grouped(TGConfig.burner().energyPerTick()),
                    Format.percent(v(BiomassBurnerBlockEntity.DATA_EFFICIENCY)), Format.factor(v(BiomassBurnerBlockEntity.DATA_CHARGER_ENERGY)),
                    Format.factor(v(BiomassBurnerBlockEntity.DATA_EXHAUST_ENERGY))).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.output", Format.grouped(v(BiomassBurnerBlockEntity.DATA_OUTPUT)),
                    Format.grouped(v(BiomassBurnerBlockEntity.DATA_MAX_OUTPUT))).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(HEAT_X - 1, HEAT_Y - 1, HEAT_W + 2, HEAT_H + 2, mouseX, mouseY) || isHovering(TEXT_X, 29, 64, 10, mouseX, mouseY)) {
            HeatState state = HeatState.byIndex(v(BiomassBurnerBlockEntity.DATA_HEAT_STATE));
            lines.add(Component.translatable("gui.overhaulgenerators.heat", Format.milli(v(BiomassBurnerBlockEntity.DATA_HEAT) / 1000 * 1000L),
                    Format.milli(v(BiomassBurnerBlockEntity.DATA_MAX_HEAT))).withColor(BURN_TEXT));
            lines.add(Component.translatable(state.key()).withColor(state.color));
            lines.add(Component.translatable("gui.overhaulgenerators.efficiency", Format.percent(v(BiomassBurnerBlockEntity.DATA_EFFICIENCY))));
            lines.add(Component.translatable("gui.overhaulgenerators.heat.flow", Format.milli(v(BiomassBurnerBlockEntity.DATA_HEAT_GAIN)),
                    Format.milli(v(BiomassBurnerBlockEntity.DATA_COOLING))).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(state == HeatState.SHUTDOWN ? "gui.overhaulgenerators.heat.restart" : "gui.overhaulgenerators.heat.shutdown",
                    Format.milli(v(state == HeatState.SHUTDOWN ? BiomassBurnerBlockEntity.DATA_RESTART_HEAT : BiomassBurnerBlockEntity.DATA_SHUTDOWN_HEAT)))
                    .withStyle(state == HeatState.SHUTDOWN ? ChatFormatting.RED : ChatFormatting.DARK_GRAY));
        } else if (isHovering(TEXT_X, 19, 64, 10, mouseX, mouseY) || isHovering(WARN_X, WARN_Y, WARN_SIZE, WARN_SIZE, mouseX, mouseY)) {
            RunStatus status = menu.status();
            lines.add(Component.translatable(status.key()).withColor(status.color));
            lines.add(Component.translatable(status == RunStatus.NO_FUEL ? "status.overhaulgenerators.biomass_burner.no_fuel.desc"
                    : status == RunStatus.RUNNING ? "status.overhaulgenerators.biomass_burner.running.desc" : status.key() + ".desc")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            for (int i = 0; i < UPGRADES.length; i++) {
                if (isHovering(TEXT_X + i * ICON_STEP - 1, ICON_Y - 1, ICON_STEP - 2, ICON_SIZE + 2, mouseX, mouseY)) upgradeTooltip(lines, UPGRADES[i], h);
            }
            if (isHovering(TEXT_X + BOILER_ICON * ICON_STEP - 1, ICON_Y - 1, ICON_STEP - 2, ICON_SIZE + 2, mouseX, mouseY)) {
                ThermalGeneratorScreen.boilerTooltip(lines, v(BiomassBurnerBlockEntity.DATA_BOILERS), v(BiomassBurnerBlockEntity.DATA_BOILED));
            }
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }

    private void upgradeTooltip(List<Component> lines, UpgradeType type, Settings s) {
        int active = activeCount(type), attached = attachedCount(type);
        lines.add(Component.translatable(type.key()));
        lines.add(Component.translatable("gui.overhaulgenerators.upgrade.count", attached, active, UpgradeSet.limit(type, s)).withStyle(ChatFormatting.GRAY));
        if (attached > active) {
            lines.add(Component.translatable("gui.overhaulgenerators.upgrade.over_limit", s.maxUpgrades()).withStyle(ChatFormatting.GOLD));
        }
        switch (type) {
            case SUPER_CHARGER -> lines.add(Component.translatable("gui.overhaulgenerators.upgrade.super_charger.effect",
                    Format.factor(v(BiomassBurnerBlockEntity.DATA_CHARGER_ENERGY)), Format.factor(v(BiomassBurnerBlockEntity.DATA_CHARGER_FUEL)),
                    Format.factor(v(BiomassBurnerBlockEntity.DATA_CHARGER_HEAT))).withColor(ENERGY_TEXT));
            case WATER_COOLER -> lines.add(Component.translatable("gui.overhaulgenerators.upgrade.water_cooler.effect",
                    v(BiomassBurnerBlockEntity.DATA_WATERED), active, Format.factor(v(BiomassBurnerBlockEntity.DATA_COOLER_FUEL))).withColor(0xFF5DA9FF));
            case HEAT_EXHAUST -> lines.add(Component.translatable(menu.status() == RunStatus.RUNNING && active > 0
                    ? "gui.overhaulgenerators.biomass_burner.exhaust_on" : "gui.overhaulgenerators.biomass_burner.exhaust_off",
                    Format.factor(v(BiomassBurnerBlockEntity.DATA_EXHAUST_ENERGY))).withColor(BURN_TEXT));
        }
        lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner." + switch (type) {
            case SUPER_CHARGER -> "charger";
            case WATER_COOLER -> "cooler";
            case HEAT_EXHAUST -> "exhaust";
        } + ".desc").withStyle(ChatFormatting.DARK_GRAY));
    }
}
