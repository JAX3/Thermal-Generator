package com.jax3.overhaulgenerators.biomass;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jspecify.annotations.Nullable;

/**
 * What the Biomass Burner burns: the {@code overhaulgenerators:biomass_burner_fuels} item data map
 * ({@code data/<namespace>/data_maps/item/biomass_burner_fuels.json}). Each entry gives the item's burn time in ticks.
 * The mod ships Biomass and the Block of Biomass; datapacks can add, change or remove entries. Synced to clients so
 * the window and JEI agree with the server.
 */
public record BiomassFuel(int burnTime) {
    public static final Codec<BiomassFuel> CODEC = RecordCodecBuilder.create(i -> i.group(
            ExtraCodecs.POSITIVE_INT.fieldOf("burn_time").forGetter(BiomassFuel::burnTime)).apply(i, BiomassFuel::new));

    public static final DataMapType<Item, BiomassFuel> TYPE = DataMapType.builder(
            OverhaulGenerators.id("biomass_burner_fuels"), Registries.ITEM, CODEC).synced(CODEC, false).build();

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(TYPE);
    }

    /** The stack's burn time in the data map, or 0 if it isn't a Biomass Burner fuel. */
    public static int burnTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        @Nullable BiomassFuel fuel = stack.typeHolder().getData(TYPE);
        return fuel == null ? 0 : fuel.burnTime();
    }
}
