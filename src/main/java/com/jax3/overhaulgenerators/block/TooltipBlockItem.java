package com.jax3.overhaulgenerators.block;

import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.logic.Format;
import com.jax3.overhaulgenerators.registry.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** The mod's block items: a line on what the block does, with the server's numbers, and how to use it. */
public class TooltipBlockItem extends BlockItem {
    public TooltipBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    @SuppressWarnings("deprecation") // still the way an item adds its own tooltip lines in 26.1
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        Settings s = TGConfig.settings();
        String key = "tooltip.overhaulgenerators." + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(getBlock()).getPath();
        switch (getBlock()) {
            case ThermalGeneratorBlock ignored -> {
                tooltip.accept(Component.translatable(key, Format.grouped(s.baseEnergyPerTick())).withStyle(ChatFormatting.GRAY));
                tooltip.accept(Component.translatable(key + ".buffer", Format.grouped(s.energyCapacity()), Format.grouped(s.maxOutputPerTick()))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            case WaterCoolerBlock ignored -> {
                tooltip.accept(Component.translatable(key, Format.milli(s.coolerCoolingMilli()), s.coolerFuelSavingPermille() / 10)
                        .withStyle(ChatFormatting.GRAY));
                int water = stack.getOrDefault(ModDataComponents.STORED_WATER.get(), 0);
                if (water > 0) {
                    tooltip.accept(Component.translatable("tooltip.overhaulgenerators.stored_water", Format.grouped(water), Format.grouped(s.coolerCapacity()))
                            .withColor(0x5DA9FF));
                }
            }
            case SuperChargerBlock ignored -> tooltip.accept(Component.translatable(key, s.chargerEnergyPermille() / 10,
                    s.chargerFuelPermille() / 10, s.chargerHeatPermille() / 10).withStyle(ChatFormatting.GRAY));
            case HeatExhaustBlock ignored -> tooltip.accept(Component.translatable(key, Format.milli(s.exhaustPassiveCoolingMilli()),
                    Format.milli(s.exhaustActiveCoolingMilli()), s.exhaustActivePermille() / 10).withStyle(ChatFormatting.GRAY));
            case BiomassBurnerBlock ignored -> {
                var b = TGConfig.burner();
                tooltip.accept(Component.translatable(key, Format.grouped(b.energyPerTick())).withStyle(ChatFormatting.GRAY));
                tooltip.accept(Component.translatable(key + ".buffer", Format.grouped(b.energyCapacity()), Format.grouped(b.maxOutputPerTick()))
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            case BoilerBlock ignored -> {
                var b = TGConfig.boiler();
                tooltip.accept(Component.translatable(key, Format.percent(b.boilPointPermille())).withStyle(ChatFormatting.GRAY));
                int water = stack.getOrDefault(ModDataComponents.STORED_WATER.get(), 0);
                if (water > 0) {
                    tooltip.accept(Component.translatable("tooltip.overhaulgenerators.stored_water", Format.grouped(water), Format.grouped(b.waterCapacity()))
                            .withColor(0x5DA9FF));
                }
                tooltip.accept(Component.translatable(key + ".place").withStyle(ChatFormatting.DARK_GRAY));
            }
            case SteamTurbineBlock ignored -> {
                var b = TGConfig.boiler();
                tooltip.accept(Component.translatable(key, Format.grouped(b.turbineRatedEnergy()), Format.grouped(b.turbineMaxSteamPerTick()))
                        .withStyle(ChatFormatting.GRAY));
                tooltip.accept(Component.translatable(key + ".place").withStyle(ChatFormatting.DARK_GRAY));
            }
            default -> {
            }
        }
        if (getBlock() instanceof UpgradeBlock) {
            tooltip.accept(Component.translatable("tooltip.overhaulgenerators.upgrade.place").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
