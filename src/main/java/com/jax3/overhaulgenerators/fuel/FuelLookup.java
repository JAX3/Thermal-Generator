package com.jax3.overhaulgenerators.fuel;

import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.logic.HeatModel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.FuelValues;

/**
 * What a stack does in the generator. Its burn time is its furnace burn time (vanilla fuels, the NeoForge
 * {@code furnace_fuels} data map and any mod's own {@code getBurnTime}, so modded fuels work), unless a fuel override
 * changes it.
 *
 * @param burnTicks    how long one item burns in the generator, after the burn-time multiplier (0 = not a fuel)
 * @param energyPermille the fuel's energy multiplier
 * @param heatPermille   the fuel's heat multiplier
 * @param overridden   whether a fuel override applies
 */
public record FuelLookup(int burnTicks, int energyPermille, int heatPermille, boolean overridden) {
    public static final FuelLookup NONE = new FuelLookup(0, 1000, 1000, false);

    public boolean isFuel() {
        return burnTicks > 0;
    }

    public static FuelLookup of(ItemStack stack, Level level, Settings settings) {
        return of(stack, level.fuelValues(), FuelOverrides.of(level), settings);
    }

    public static FuelLookup of(ItemStack stack, FuelValues fuelValues, FuelOverrides overrides, Settings settings) {
        if (stack.isEmpty()) return NONE;
        FuelEntry entry = overrides.find(stack);
        if (entry != null && entry.disabled()) return NONE;
        int furnace = entry != null && entry.burnTime().isPresent()
                ? entry.burnTime().get()
                : stack.getBurnTime(RecipeType.SMELTING, fuelValues);
        int ticks = HeatModel.burnTicks(furnace, settings);
        if (ticks <= 0) return NONE;
        return entry == null
                ? new FuelLookup(ticks, 1000, 1000, false)
                : new FuelLookup(ticks, entry.energyPermille(), entry.heatPermille(), true);
    }
}
