package com.jax3.thermalgenerator.registry;

import com.jax3.thermalgenerator.ThermalGenerator;
import com.jax3.thermalgenerator.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.thermalgenerator.blockentity.WaterCoolerBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ThermalGenerator.MOD_ID);

    public static final Supplier<BlockEntityType<ThermalGeneratorBlockEntity>> THERMAL_GENERATOR = BLOCK_ENTITY_TYPES.register(
            "thermal_generator", () -> new BlockEntityType<>(ThermalGeneratorBlockEntity::new, ModBlocks.THERMAL_GENERATOR.get()));
    public static final Supplier<BlockEntityType<WaterCoolerBlockEntity>> WATER_COOLER = BLOCK_ENTITY_TYPES.register(
            "water_cooler", () -> new BlockEntityType<>(WaterCoolerBlockEntity::new, ModBlocks.WATER_COOLER.get()));

    private ModBlockEntities() {
    }
}
