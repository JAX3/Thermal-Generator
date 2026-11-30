package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.config.Settings;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * A generator's FE buffer (the Thermal Generator's and the Biomass Burner's). Nothing can put FE in from outside (it only makes its own); cables may pull up to the
 * output limit per call. Capacity and output follow the config ({@link #refreshLimits}).
 */
public class GeneratorEnergy extends SimpleEnergyHandler {
    private final Runnable onChanged;

    public GeneratorEnergy(Settings settings, Runnable onChanged) {
        this(settings.energyCapacity(), settings.maxOutputPerTick(), onChanged);
    }

    public GeneratorEnergy(int capacity, int maxOutput, Runnable onChanged) {
        super(capacity, 0, maxOutput);
        this.onChanged = onChanged;
    }

    /** Takes capacity and output rate from the config again; FE over a lowered capacity is lost. */
    public void refreshLimits(Settings settings) {
        refreshLimits(settings.energyCapacity(), settings.maxOutputPerTick());
    }

    public void refreshLimits(int newCapacity, int newMaxOutput) {
        capacity = newCapacity;
        maxExtract = newMaxOutput;
        if (energy > capacity) set(capacity);
    }

    public int getEnergy() {
        return energy;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isFull() {
        return energy >= capacity;
    }

    /** Adds up to {@code amount} FE made by the generator; returns how much fitted. */
    public int add(int amount) {
        int added = Math.max(0, Math.min(amount, capacity - energy));
        if (added > 0) set(energy + added);
        return added;
    }

    /** Uses {@code amount} FE if it has that much; false (using none) if not. */
    public boolean use(int amount) {
        if (amount <= 0) return true;
        if (amount > energy) return false;
        set(energy - amount);
        return true;
    }

    @Override
    protected void onEnergyChanged(int previousAmount) {
        onChanged.run();
    }
}
