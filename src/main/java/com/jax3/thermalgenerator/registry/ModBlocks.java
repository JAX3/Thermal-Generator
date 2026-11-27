package com.jax3.thermalgenerator.registry;

import com.jax3.thermalgenerator.ThermalGenerator;
import com.jax3.thermalgenerator.block.HeatExhaustBlock;
import com.jax3.thermalgenerator.block.SuperChargerBlock;
import com.jax3.thermalgenerator.block.ThermalGeneratorBlock;
import com.jax3.thermalgenerator.block.WaterCoolerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ThermalGenerator.MOD_ID);

    /** Iron-tier machine: a stone pickaxe or better, hardness 3.5 and blast resistance 6 (like a furnace). */
    public static final DeferredBlock<ThermalGeneratorBlock> THERMAL_GENERATOR = BLOCKS.registerBlock("thermal_generator",
            ThermalGeneratorBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ThermalGeneratorBlock.STATUS).lightLevel()));

    public static final DeferredBlock<WaterCoolerBlock> WATER_COOLER = BLOCKS.registerBlock("water_cooler",
            WaterCoolerBlock::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER));

    public static final DeferredBlock<SuperChargerBlock> SUPER_CHARGER = BLOCKS.registerBlock("super_charger",
            SuperChargerBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 4));

    public static final DeferredBlock<HeatExhaustBlock> HEAT_EXHAUST = BLOCKS.registerBlock("heat_exhaust",
            HeatExhaustBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL));

    private ModBlocks() {
    }
}
