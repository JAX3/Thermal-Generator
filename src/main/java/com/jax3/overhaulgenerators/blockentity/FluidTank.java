package com.jax3.overhaulgenerators.blockentity;

import java.util.function.Predicate;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;

/**
 * A one-fluid tank: it takes only fluids {@code valid} accepts. Machines use it through {@link #fill}/{@link #drain};
 * pipes and other mods through its resource-handler methods. Its capacity can follow the config ({@link #resize}).
 */
public class FluidTank extends FluidStacksResourceHandler {
    private final Predicate<FluidResource> valid;
    private final Runnable onChanged;

    public FluidTank(int capacity, Predicate<FluidResource> valid, Runnable onChanged) {
        super(1, capacity);
        this.valid = valid;
        this.onChanged = onChanged;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return valid.test(resource);
    }

    @Override
    protected void onContentsChanged(int index, FluidStack previousContents) {
        onChanged.run();
    }

    public int getAmount() {
        return getAmountAsInt(0);
    }

    public FluidResource fluid() {
        return getResource(0);
    }

    public int capacity() {
        return capacity;
    }

    public int room() {
        return Math.max(0, capacity - getAmount());
    }

    /** Adds up to {@code amount} mB of {@code fluid} (which must be valid, and the same as what's in it); returns how much fitted. */
    public int fill(FluidResource fluid, int amount) {
        if (fluid.isEmpty() || !valid.test(fluid)) return 0;
        if (getAmount() > 0 && !fluid().equals(fluid)) return 0;
        int added = Math.max(0, Math.min(amount, room()));
        if (added > 0) set(0, fluid, getAmount() + added);
        return added;
    }

    /** Takes up to {@code amount} mB; returns how much it took. */
    public int drain(int amount) {
        int taken = Math.max(0, Math.min(amount, getAmount()));
        if (taken > 0) setAmount(fluid(), getAmount() - taken);
        return taken;
    }

    /** Sets the contents directly (clamped to the capacity). */
    public void setAmount(FluidResource fluid, int amount) {
        int clamped = Math.max(0, Math.min(amount, capacity));
        set(0, clamped > 0 ? fluid : FluidResource.EMPTY, clamped);
    }

    /** Sets its capacity, losing any fluid over it. */
    public void resize(int newCapacity) {
        if (newCapacity == capacity) return;
        capacity = newCapacity;
        if (getAmount() > capacity) set(0, fluid(), capacity);
    }
}
