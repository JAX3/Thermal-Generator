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
 * The Biomass Burner's window, drawn on the Biomass Burner mod's own GUI art ({@code textures/gui/biomass_burner.png}):
 * the biomass slot in the middle, the red FE bar on the right. A flame left of the slot shows what's left of the
 * current item, and the status and FE/t are written on the left. Hover them for the numbers.
 */
public class BiomassBurnerScreen extends AbstractContainerScreen<BiomassBurnerMenu> {
    public static final Identifier TEXTURE = OverhaulGenerators.id("textures/gui/biomass_burner.png");
    private static final Identifier FLAME = Identifier.withDefaultNamespace("container/furnace/lit_progress");
    private static final int TEX = 256;
    public static final int FLAME_X = 60, FLAME_Y = 40, FLAME_SIZE = 14;
    private static final int BAR_X = 156, BAR_Y = 11, BAR_W = 8, BAR_H = 64, FILL_U = 178, FILL_V = 3, FILL_H = 50;
    private static final int TEXT = 0xFF404040, DIM = 0xFF6E6E6E;

    public BiomassBurnerScreen(BiomassBurnerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 168);
        this.inventoryLabelY = BiomassBurnerMenu.INVENTORY_Y - 11;
    }

    /** Status colours that read on the light grey window. */
    private static int statusColor(RunStatus status) {
        return switch (status) {
            case RUNNING -> 0xFF2E7D32;
            case BUFFER_FULL -> 0xFF1E5AA8;
            default -> 0xFF8A3A2A;
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0, 0, imageWidth, imageHeight, TEX, TEX);

        float burn = menu.burnFraction();
        if (burn > 0) {
            int h = Math.max(1, Mth.ceil(burn * FLAME_SIZE));
            g.blitSprite(RenderPipelines.GUI_TEXTURED, FLAME, FLAME_SIZE, FLAME_SIZE, 0, FLAME_SIZE - h,
                    x + FLAME_X, y + FLAME_Y + FLAME_SIZE - h, FLAME_SIZE, h);
        }

        // FE bar: the art's red gradient, stretched to the bar's height and cut from the top as it empties.
        int energy = menu.energy();
        if (energy > 0) {
            int h = Math.max(1, (int) ((long) energy * BAR_H / menu.capacity()));
            int srcH = Math.max(1, Math.round(h * (float) FILL_H / BAR_H));
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + BAR_X, y + BAR_Y + BAR_H - h, FILL_U, FILL_V + FILL_H - srcH,
                    BAR_W, h, BAR_W, srcH, TEX, TEX);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        RunStatus status = menu.status();
        g.text(font, Component.translatable(status.key()), 8, 20, statusColor(status), false);
        int made = menu.value(BiomassBurnerBlockEntity.DATA_MADE);
        g.text(font, Component.translatable("gui.overhaulgenerators.fe_per_tick", Format.grouped(made)), 8, 30, made > 0 ? TEXT : DIM, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty() || hoveredSlot != null && hoveredSlot.hasItem()) return;
        List<Component> lines = new ArrayList<>();
        if (hoveredSlot != null && hoveredSlot.index == BiomassBurnerBlockEntity.SLOT_FUEL) {
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.slot"));
            lines.add(Component.translatable("gui.overhaulgenerators.biomass_burner.slot.desc").withStyle(ChatFormatting.GRAY));
        } else if (isHovering(FLAME_X, FLAME_Y, FLAME_SIZE, FLAME_SIZE, mouseX, mouseY)) {
            int left = menu.value(BiomassBurnerBlockEntity.DATA_BURN_LEFT);
            if (left <= 0) {
                lines.add(Component.translatable("gui.overhaulgenerators.burn.none"));
            } else {
                lines.add(Component.translatable("gui.overhaulgenerators.burn.left", Format.seconds(left)));
                if (menu.status() != RunStatus.RUNNING) {
                    lines.add(Component.translatable("gui.overhaulgenerators.burn.paused").withStyle(ChatFormatting.GRAY));
                }
            }
        } else if (isHovering(BAR_X - 1, BAR_Y - 1, BAR_W + 2, BAR_H + 2, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.overhaulgenerators.energy", Format.grouped(menu.energy()), Format.grouped(menu.capacity())));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.making",
                    Format.grouped(menu.value(BiomassBurnerBlockEntity.DATA_MADE))).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.overhaulgenerators.energy.output", Format.grouped(menu.value(BiomassBurnerBlockEntity.DATA_OUTPUT)),
                    Format.grouped(menu.value(BiomassBurnerBlockEntity.DATA_MAX_OUTPUT))).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(8, 19, 60, 20, mouseX, mouseY)) {
            RunStatus status = menu.status();
            lines.add(Component.translatable(status.key()).withColor(status.color));
            lines.add(Component.translatable(status == RunStatus.NO_FUEL ? "status.overhaulgenerators.biomass_burner.no_fuel.desc"
                    : status == RunStatus.RUNNING ? "status.overhaulgenerators.biomass_burner.running.desc" : status.key() + ".desc")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (!lines.isEmpty()) g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
    }
}
