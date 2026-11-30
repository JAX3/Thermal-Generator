package com.jax3.overhaulgenerators.menu;

import java.util.function.IntUnaryOperator;
import net.minecraft.world.inventory.ContainerData;

/**
 * Syncs whole ints through a menu. Vanilla sends each data slot as a 16-bit short, so every value takes two slots
 * (low and high halves); {@link #read} puts them back together on the client.
 */
public final class Int32Data implements ContainerData {
    private final int count;
    private final IntUnaryOperator values;

    public Int32Data(int count, IntUnaryOperator values) {
        this.count = count;
        this.values = values;
    }

    @Override
    public int get(int index) {
        int value = values.applyAsInt(index / 2);
        return index % 2 == 0 ? value & 0xFFFF : value >>> 16;
    }

    @Override
    public void set(int index, int value) {
    }

    @Override
    public int getCount() {
        return count * 2;
    }

    /** Value {@code i} from synced data slots. */
    public static int read(ContainerData data, int i) {
        return (data.get(i * 2) & 0xFFFF) | (data.get(i * 2 + 1) << 16);
    }
}
