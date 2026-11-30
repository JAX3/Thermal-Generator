package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.logic.HeatState;
import net.minecraft.core.BlockPos;

/**
 * A machine the half-slab upgrades attach to: the Thermal Generator (all three) and the Biomass Burner (Water Coolers
 * and Super Chargers; it has no heat for a Heat Exhaust to vent).
 */
public interface UpgradeHost {
    /** Whether this kind of upgrade works on this machine at all. */
    boolean accepts(UpgradeType type);

    /** An upgrade or other neighbour changed: recount. */
    void markUpgradesDirty();

    /** Whether the upgrade at {@code pos} is attached and within the limits. */
    boolean isActiveUpgrade(BlockPos pos);

    /** For the Water Cooler's window. */
    int heatMilli();

    HeatState heatState();

    RunStatus status();
}
