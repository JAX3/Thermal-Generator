package com.jax3.overhaulgenerators.blockentity;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * Pushes a generator's FE into the neighbours that take it, up to a limit per tick for all faces together, starting
 * from a different face each tick so no neighbour is always served first. Neighbour lookups are cached.
 */
public final class EnergyPush {
    private final Map<Direction, BlockCapabilityCache<EnergyHandler, @Nullable Direction>> targets = new EnumMap<>(Direction.class);
    private int start;

    /** Sends up to {@code limit} FE from {@code energy}, skipping faces whose neighbour {@code skip} matches; returns FE sent. */
    public int push(ServerLevel level, BlockPos pos, GeneratorEnergy energy, int limit, Predicate<BlockPos> skip) {
        int budget = Math.min(limit, energy.getEnergy());
        if (budget <= 0) return 0;
        Direction[] faces = Direction.values();
        int sent = 0;
        for (int i = 0; i < faces.length && sent < budget; i++) {
            Direction face = faces[(start + i) % faces.length];
            if (skip.test(pos.relative(face))) continue;
            EnergyHandler target = targets.computeIfAbsent(face, f ->
                    BlockCapabilityCache.create(Capabilities.Energy.BLOCK, level, pos.relative(f), f.getOpposite())).getCapability();
            if (target == null) continue;
            try (Transaction tx = Transaction.openRoot()) {
                int accepted = target.insert(budget - sent, tx);
                if (accepted > 0) {
                    tx.commit();
                    sent += accepted;
                }
            }
        }
        start = (start + 1) % faces.length;
        if (sent > 0) energy.use(sent);
        return sent;
    }

    public void clear() {
        targets.clear();
    }
}
