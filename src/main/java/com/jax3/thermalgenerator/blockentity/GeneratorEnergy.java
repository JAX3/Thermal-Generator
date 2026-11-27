package com.jax3.thermalgenerator.blockentity;

import com.jax3.thermalgenerator.config.Settings;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/**
 * The generator's FE buffer. Nothing can put FE in from outside (it only makes its own); cables may pull up to the
 * output limit per call. Capacity and output follow the config ({@link #refreshLimits}).
 */
public class GeneratorEnergy extends SimpleEnergyHandler {
    private final Runnable onChanged;

    public GeneratorEnergy(Settings settings, Runnable onChanged) {
        super(settings.energyCapacity(), 0, settings.maxOutputPerTick());
        this.onChanged = onChanged;
    }

    /** Takes capacity and output rate from the config again; FE over a lowered capacity is lost. */
    public void refreshLimits(Settings settings) {
        capacity = settings.energyCapacity();
        maxExtract = settings.maxOutputPerTick();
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
