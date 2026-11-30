package com.jax3.overhaulgenerators.blockentity;

import com.jax3.overhaulgenerators.block.UpgradeBlock;
import com.jax3.overhaulgenerators.block.UpgradeType;
import com.jax3.overhaulgenerators.config.Settings;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The upgrades attached to one generator: on its six faces, mounted against it. They're taken in face order (down,
 * up, north, south, west, east); an upgrade over its kind's limit or the total limit is attached but does nothing.
 */
public final class UpgradeSet {
    public static final UpgradeSet EMPTY = new UpgradeSet(new EnumMap<>(UpgradeType.class), new EnumMap<>(UpgradeType.class), Set.of(), List.of(), 0);

    private final Map<UpgradeType, List<BlockPos>> active;
    private final Map<UpgradeType, Integer> attached;
    private final Set<BlockPos> activePositions;
    private final List<BlockPos> boilers;
    private final int boilersAttached;

    private UpgradeSet(Map<UpgradeType, List<BlockPos>> active, Map<UpgradeType, Integer> attached, Set<BlockPos> activePositions,
                       List<BlockPos> boilers, int boilersAttached) {
        this.active = active;
        this.attached = attached;
        this.activePositions = activePositions;
        this.boilers = boilers;
        this.boilersAttached = boilersAttached;
    }

    /** Looks at the generator's six faces for upgrades only (no Boilers). */
    public static UpgradeSet scan(BlockGetter level, BlockPos generator, Settings s, Predicate<UpgradeType> accepts) {
        return scan(level, generator, s, accepts, 0);
    }

    /**
     * Looks at the generator's six faces: upgrades of the kinds it {@code accepts}, and Boilers mounted by their back
     * (up to {@code maxBoilers}, not counted against the upgrade limits).
     */
    public static UpgradeSet scan(BlockGetter level, BlockPos generator, Settings s, Predicate<UpgradeType> accepts, int maxBoilers) {
        List<BlockPos> boilers = new ArrayList<>();
        int boilersAttached = 0;
        Map<UpgradeType, List<BlockPos>> active = new EnumMap<>(UpgradeType.class);
        Map<UpgradeType, Integer> attached = new EnumMap<>(UpgradeType.class);
        Set<BlockPos> positions = new HashSet<>();
        for (UpgradeType type : UpgradeType.values()) active.put(type, new ArrayList<>());
        int total = 0;
        for (Direction face : Direction.values()) {
            BlockPos pos = generator.relative(face);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof com.jax3.overhaulgenerators.block.BoilerBlock && state.getValue(com.jax3.overhaulgenerators.block.BoilerBlock.FACING) == face) {
                boilersAttached++;
                if (boilers.size() < maxBoilers) boilers.add(pos.immutable());
                continue;
            }
            if (!(state.getBlock() instanceof UpgradeBlock upgrade) || state.getValue(UpgradeBlock.FACING) != face) continue;
            UpgradeType type = upgrade.type();
            if (!accepts.test(type)) continue;
            attached.merge(type, 1, Integer::sum);
            List<BlockPos> list = active.get(type);
            if (total < s.maxUpgrades() && list.size() < limit(type, s)) {
                list.add(pos.immutable());
                positions.add(pos.immutable());
                total++;
            }
        }
        return new UpgradeSet(active, attached, Set.copyOf(positions), List.copyOf(boilers), boilersAttached);
    }

    public static int limit(UpgradeType type, Settings s) {
        return switch (type) {
            case WATER_COOLER -> s.maxWaterCoolers();
            case SUPER_CHARGER -> s.maxSuperChargers();
            case HEAT_EXHAUST -> s.maxHeatExhausts();
        };
    }

    /** The working upgrades of a kind, in face order. */
    public List<BlockPos> active(UpgradeType type) {
        return active.getOrDefault(type, List.of());
    }

    public int activeCount(UpgradeType type) {
        return active(type).size();
    }

    /** Upgrades of a kind attached, working or not. */
    public int attachedCount(UpgradeType type) {
        return attached.getOrDefault(type, 0);
    }

    public boolean isActive(BlockPos pos) {
        return activePositions.contains(pos);
    }

    /** The working Boilers, in face order. */
    public List<BlockPos> boilers() {
        return boilers;
    }

    public int boilersAttached() {
        return boilersAttached;
    }

    public boolean isActiveBoiler(BlockPos pos) {
        return boilers.contains(pos);
    }
}
