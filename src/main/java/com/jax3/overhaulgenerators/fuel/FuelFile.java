package com.jax3.overhaulgenerators.fuel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A {@code data/<namespace>/thermal_generator_fuels/<name>.json} file: {@code {"values": [ ... ]}}, a list of
 * {@link FuelEntry}. Files are applied in id order, and a later entry for the same item or tag replaces an earlier one;
 * a datapack can replace a whole file by shipping one at the same path.
 */
public record FuelFile(List<FuelEntry> values) {
    public static final Codec<FuelFile> CODEC = RecordCodecBuilder.create(i -> i.group(
            FuelEntry.CODEC.listOf().fieldOf("values").forGetter(FuelFile::values)
    ).apply(i, FuelFile::new));
}
