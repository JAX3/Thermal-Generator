package com.jax3.overhaulgenerators.blockentity;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.minecraft.world.level.material.Fluids;

/**
 * A Water Cooler's tank: water only. Pipes and buckets can fill and empty it; the generator uses it through
 * {@link #drain}. Its capacity follows the config ({@link #resize}).
 */
public class CoolerTank extends FluidStacksResourceHandler {
    public static final FluidResource WATER = FluidResource.of(Fluids.WATER);
    private final Runnable onChanged;

    public CoolerTank(int capacity, Runnable onChanged) {
        super(1, capacity);
        this.onChanged = onChanged;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return resource.equals(WATER);
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        onChanged.run();
    }

    public int getAmount() {
        return getAmountAsInt(0);
    }

    public int capacity() {
        return capacity;
    }

    public boolean hasRoomForBucket() {
        return capacity - getAmount() >= 1000;
    }

    /** Adds up to {@code amount} mB, as much as fits. */
    public void fill(int amount) {
        int added = Math.max(0, Math.min(amount, capacity - getAmount()));
        if (added > 0) set(0, WATER, getAmount() + added);
    }

    /** Sets the amount directly (clamped to the capacity). */
    public void setAmount(int amount) {
        int clamped = Math.max(0, Math.min(amount, capacity));
        set(0, clamped > 0 ? WATER : FluidResource.EMPTY, clamped);
    }

    /** Uses {@code amount} mB, or all it has if that's less. */
    public void drain(int amount) {
        setAmount(getAmount() - amount);
    }

    /** Sets its capacity, losing any water over it. */
    public void resize(int newCapacity) {
        if (newCapacity == capacity) return;
        capacity = newCapacity;
        if (getAmount() > capacity) set(0, WATER, capacity);
    }
}
