package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.logic.HeatState;
import net.minecraft.core.BlockPos;

/**
 * A machine the half-slab upgrades attach to: the Thermal Generator and the Biomass Burner. Each says what each kind
 * of upgrade does on it.
 */
public interface UpgradeHost {
    /** Whether this kind of upgrade works on this machine at all. */
    boolean accepts(UpgradeType type);

    /** An upgrade or other neighbour changed: recount. */
    void markUpgradesDirty();

    /** Whether the upgrade at {@code pos} is attached and within the limits. */
    boolean isActiveUpgrade(BlockPos pos);

    /** Whether the Boiler at {@code pos} is mounted on it and within the limit. */
    boolean isActiveBoiler(BlockPos pos);

    /** Its working Boilers, in face order. */
    java.util.List<BlockPos> activeBoilers();

    /** Its FE buffer (Boilers pay for their feed pumps from it). */
    GeneratorEnergy energy();

    /** The heat settings it runs with (the Boiler's boil point is a share of their maximum temperature). */
    com.jax3.overhaulgenerators.config.Settings heatSettings();

    /** For the Water Cooler's and Boiler's windows. */
    int heatMilli();

    HeatState heatState();

    RunStatus status();
}
