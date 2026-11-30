package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.RunStatus;
import com.jax3.overhaulgenerators.logic.Format;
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
 * The Biomass Burner's window, in the Thermal Generator's style. Left: the Biomass slot under its hopper lip, and the
 * flame (what's left of the current item). Middle: the FE bar. Right: a readout of its status, FE/t, output, burn
 * time left and how full it is. Hover anything for the numbers. Art: {@code textures/gui/biomass_burner.png}
 * ({@code tools/generate_textures.py}).
 */
public class BiomassBurnerScreen extends AbstractContainerScreen<BiomassBurnerMenu> {
    public static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/biomass_burner.png");
    private static final int TEX = 256;
    public static final int FLAME_X = 28, FLAME_Y = 45, FLAME_SIZE = 14, FLAME_U = 176, FLAME_V = 0;
    private static final int ENERGY_X = 51, ENERGY_Y = 18, ENERGY_W = 14, ENERGY_H = 60, ENERGY_U = 176, ENERGY_V = 16;
    private static final int TEXT_X = 77;
    private static final int TEXT = 0xFFE8E2D6, TEXT_DIM = 0xFFA89F90, PANEL_TEXT = 0xFFD8F0D0, PANEL_DIM = 0xFF7F9C78,
            ENERGY_TEXT = 0xFFFF5A4A, BURN_TEXT = 0xFFFFB347;

    public BiomassBurnerScreen(BiomassBurnerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 180);
        this.inventoryLabelY = BiomassBurnerMenu.INVENTORY_Y - 11;
    }

    private long time() {
        return minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);

        // Flame: what's left of the current item, flickering while it burns.
        float burn = menu.burnFraction();
        if (burn > 0) {
            int h = Math.max(1, Mth.ceil(burn * FLAME_SIZE));
            int frame = menu.status() == RunStatus.RUNNING ? (int) (time() / 3 % 3) : 0;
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
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT_DIM, false);
        RunStatus status = menu.status();
        g.text(font, Component.translatable(status.key()), TEXT_X, 20, status.color, false);
        int made = menu.value(BiomassBurnerBlockEntity.DATA_MADE);
        g.text(font, Component.translatable("gui.overhaulgenerators.fe_per_tick", Format.grouped(made)), TEXT_X, 31, made > 0 ? ENERGY_TEXT : PANEL_DIM, false);
        int output = menu.value(BiomassBurnerBlockEntity.DATA_OUTPUT);
        g.text(font, Component.translatable("gui.overhaulgenerators.biomass_burner.out", Format.grouped(output)), TEXT_X, 42,
                output > 0 ? PANEL_TEXT : PANEL_DIM, false);
        int left = menu.value(BiomassBurnerBlockEntity.DATA_BURN_LEFT);
        g.text(font, left > 0 ? Component.translatable("gui.overhaulgenerators.biomass_burner.left", Format.seconds(left))
                : Component.translatable("gui.overhaulgenerators.burn.none"), TEXT_X, 53, left > 0 ? BURN_TEXT : PANEL_DIM, false);
        g.text(font, Component.translatable("gui.overhaulgenerators.biomass_burner.stored",
                Format.percent((int) ((long) menu.energy() * 1000 / menu.capacity()))), TEXT_X, 64, PANEL_TEXT, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = new ArrayList<>();
        if (hoveredSlot != null && hoveredSlot.index == BiomassBurnerBlockEntity.SLOT_FUEL) {
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.slot"));
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.slot.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(FLAME_X, FLAME_Y, FLAME_SIZE, FLAME_SIZE, mouseX, mouseY) || isHovering(TEXT_X, 52, 88, 10, mouseX, mouseY)) {
            int left = menu.value(BiomassBurnerBlockEntity.DATA_BURN_LEFT);
            if (left <= 0) {
                lines.add(Component.translatable("gui.overhaulgenerators.burn.none"));
            } else {
                lines.add(Component.translatable("gui.overhaulgenerators.burn.left", Format.seconds(left)).withColor(BURN_TEXT));
                if (menu.status() != RunStatus.RUNNING) {
                    lines.add(Component.translatable("gui.overhaulgenerators.burn.paused").withStyle(ChatFormatting.GRAY));
                }
            }
        } else if (isHovering(ENERGY_X - 1, ENERGY_Y - 1, ENERGY_W + 2, ENERGY_H + 2, mouseX, mouseY)
                || isHovering(TEXT_X, 30, 88, 10, mouseX, mouseY) || isHovering(TEXT_X, 41, 88, 10, mouseX, mouseY)
                || isHovering(TEXT_X, 63, 88, 10, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.energy", Format.grouped(menu.energy()), Format.grouped(menu.capacity())).withColor(ENERGY_TEXT));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.making", Format.grouped(menu.value(BiomassBurnerBlockEntity.DATA_MADE))));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.output", Format.grouped(menu.value(BiomassBurnerBlockEntity.DATA_OUTPUT)),
                    Format.grouped(menu.value(BiomassBurnerBlockEntity.DATA_MAX_OUTPUT))).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(TEXT_X, 19, 88, 10, mouseX, mouseY)) {
            RunStatus status = menu.status();
            lines.add(Component.translatable(status.key()).withColor(status.color));
            lines.add(Component.translatable(status == RunStatus.NO_FUEL ? "status.overhaulgenerators.biomass_burner.no_fuel.desc"
                    : status == RunStatus.RUNNING ? "status.overhaulgenerators.biomass_burner.running.desc" : status.key() + ".desc")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }
}
