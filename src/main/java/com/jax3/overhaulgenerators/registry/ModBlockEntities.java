package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, OverhaulGenerators.MOD_ID);

    public static final Supplier<BlockEntityType<ThermalGeneratorBlockEntity>> THERMAL_GENERATOR = BLOCK_ENTITY_TYPES.register(
            "thermal_generator", () -> new BlockEntityType<>(ThermalGeneratorBlockEntity::new, ModBlocks.THERMAL_GENERATOR.get()));
    public static final Supplier<BlockEntityType<WaterCoolerBlockEntity>> WATER_COOLER = BLOCK_ENTITY_TYPES.register(
            "water_cooler", () -> new BlockEntityType<>(WaterCoolerBlockEntity::new, ModBlocks.WATER_COOLER.get()));

    public static final Supplier<BlockEntityType<BiomassBurnerBlockEntity>> BIOMASS_BURNER = BLOCK_ENTITY_TYPES.register(
            "biomass_burner", () -> new BlockEntityType<>(BiomassBurnerBlockEntity::new, ModBlocks.BIOMASS_BURNER.get()));

    private ModBlockEntities() {
    }
}
