package com.jax3.overhaulgenerators.integration.jei;

import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.fuel.FuelLookup;
import com.jax3.overhaulgenerators.logic.HeatModel;
import net.minecraft.world.item.ItemStack;

/**
 * One entry of the Thermal Generator Fuels page: a fuel and what it does in a generator with no upgrades, at full
 * efficiency.
 *
 * @param fePerTickMilli FE per tick while it burns, in milli-FE
 * @param totalEnergy    FE from one item
 * @param heatMilli      heat per tick while it burns, in milli-degrees
 */
public record FuelDisplay(ItemStack stack, FuelLookup lookup, long fePerTickMilli, long totalEnergy, int heatMilli) {
    public static FuelDisplay of(ItemStack stack, FuelLookup lookup, Settings s) {
        long perTick = HeatModel.energyMilli(s, 1000, 1000, lookup.energyPermille());
        long total = (long) lookup.burnTicks() * perTick / 1000L;
        return new FuelDisplay(stack, lookup, perTick, total, HeatModel.heatGain(s, 1000, lookup.heatPermille()));
    }
}
