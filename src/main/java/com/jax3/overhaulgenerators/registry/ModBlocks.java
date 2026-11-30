package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.BiomassBurnerBlock;
import com.jax3.overhaulgenerators.block.BoilerBlock;
import com.jax3.overhaulgenerators.block.SteamTurbineBlock;
import com.jax3.overhaulgenerators.block.HeatExhaustBlock;
import com.jax3.overhaulgenerators.block.SuperChargerBlock;
import com.jax3.overhaulgenerators.block.ThermalGeneratorBlock;
import com.jax3.overhaulgenerators.block.WaterCoolerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(OverhaulGenerators.MOD_ID);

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

    // From the Biomass Burner mod.

    /** The Biomass Burner: the same machine tier as the Thermal Generator. */
    public static final DeferredBlock<BiomassBurnerBlock> BIOMASS_BURNER = BLOCKS.registerBlock("biomass_burner",
            BiomassBurnerBlock::new,
            p -> p.mapColor(MapColor.COLOR_GREEN)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(BiomassBurnerBlock.LIT) ? 11 : 0));

    /** Block of Biomass: as in the Biomass Burner mod, soft (0.5) and mossy, and needs an iron shovel to drop. */
    public static final DeferredBlock<Block> BIOMASS_BLOCK = BLOCKS.registerSimpleBlock("biomass_block",
            p -> p.mapColor(MapColor.COLOR_GREEN)
                    .strength(0.5F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.MOSS));

    /** The Boiler: a copper tank, the same machine tier. */
    public static final DeferredBlock<BoilerBlock> BOILER = BLOCKS.registerBlock("boiler",
            BoilerBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER)
                    .noOcclusion());

    /** The Steam Turbine: two blocks tall, heavy (like an anvil's resistance), not a full cube. */
    public static final DeferredBlock<SteamTurbineBlock> STEAM_TURBINE = BLOCKS.registerBlock("steam_turbine",
            SteamTurbineBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(4.0F, 8.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .noOcclusion());

    private ModBlocks() {
    }
}
