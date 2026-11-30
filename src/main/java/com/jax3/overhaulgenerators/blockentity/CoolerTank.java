package com.jax3.overhaulgenerators.blockentity;

import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * A water-only tank: the Water Cooler's, and the Boiler's water. Pipes and buckets can fill and empty it; machines use
 * it through {@link #fill(int)} and {@link #drain}. Its capacity follows the config ({@link #resize}).
 */
public class CoolerTank extends FluidTank {
    public static final FluidResource WATER = FluidResource.of(Fluids.WATER);

    public CoolerTank(int capacity, Runnable onChanged) {
        super(capacity, WATER::equals, onChanged);
    }

    public boolean hasRoomForBucket() {
        return room() >= 1000;
    }

    /** Adds up to {@code amount} mB of water, as much as fits. */
    public void fill(int amount) {
        fill(WATER, amount);
    }

    /** Sets the amount of water directly (clamped to the capacity). */
    public void setAmount(int amount) {
        setAmount(WATER, amount);
    }
}
