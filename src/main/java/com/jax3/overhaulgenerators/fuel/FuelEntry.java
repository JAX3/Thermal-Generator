package com.jax3.overhaulgenerators.fuel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * One fuel override from a {@code thermal_generator_fuels} JSON file: an item ({@code "item": "minecraft:coal"}) or an
 * item tag ({@code "tag": "minecraft:logs"}), and what changes for it in the Thermal Generator.
 *
 * @param item             the item's id (exactly one of item and tag)
 * @param tag              the item tag (exactly one of item and tag)
 * @param burnTime         its burn time in ticks, in place of its furnace burn time; this also makes items that
 *                         aren't furnace fuel burn in the generator
 * @param energyMultiplier FE per tick times this while it burns
 * @param heatMultiplier   heat per tick times this while it burns
 * @param disabled         if true, the generator won't burn it at all
 */
public record FuelEntry(Optional<Identifier> item, Optional<TagKey<Item>> tag, Optional<Integer> burnTime,
                        double energyMultiplier, double heatMultiplier, boolean disabled) {
    private static final Codec<FuelEntry> RAW = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.optionalFieldOf("item").forGetter(FuelEntry::item),
            TagKey.codec(Registries.ITEM).optionalFieldOf("tag").forGetter(FuelEntry::tag),
            Codec.intRange(1, Integer.MAX_VALUE / 1000).optionalFieldOf("burn_time").forGetter(FuelEntry::burnTime),
            Codec.doubleRange(0.0, 1000.0).optionalFieldOf("energy_multiplier", 1.0).forGetter(FuelEntry::energyMultiplier),
            Codec.doubleRange(0.0, 1000.0).optionalFieldOf("heat_multiplier", 1.0).forGetter(FuelEntry::heatMultiplier),
            Codec.BOOL.optionalFieldOf("disabled", false).forGetter(FuelEntry::disabled)
    ).apply(i, FuelEntry::new));

    public static final Codec<FuelEntry> CODEC = RAW.validate(e -> e.item.isPresent() == e.tag.isPresent()
            ? DataResult.error(() -> "A fuel entry needs exactly one of \"item\" or \"tag\"")
            : DataResult.success(e));

    /** The energy multiplier in permille. */
    public int energyPermille() {
        return (int) Math.round(energyMultiplier * 1000.0);
    }

    /** The heat multiplier in permille. */
    public int heatPermille() {
        return (int) Math.round(heatMultiplier * 1000.0);
    }

    /** What it names, for logs: {@code minecraft:coal} or {@code #minecraft:logs}. */
    public String describe() {
        return item.map(Identifier::toString).orElseGet(() -> "#" + tag.orElseThrow().location());
    }
}
