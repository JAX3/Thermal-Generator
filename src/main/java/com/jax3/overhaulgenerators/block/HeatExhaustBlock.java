package com.jax3.overhaulgenerators.block;

import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.registry.ModSounds;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Heat Exhaust upgrade. On a Thermal Generator it vents heat all the time, and its fan ({@link #ACTIVE}, set by the
 * generator) vents more while the generator runs hot, paid for in FE. On a Biomass Burner it is a flue: its fan draws
 * air through the firebox while the burner burns, for more FE. Puffs smoke while its machine runs, more while the fan
 * runs.
 */
public class HeatExhaustBlock extends UpgradeBlock {
    public static final MapCodec<HeatExhaustBlock> CODEC = simpleCodec(HeatExhaustBlock::new);
    public static final BooleanProperty ACTIVE = BlockStateProperties.POWERED;

    public HeatExhaustBlock(Properties properties) {
        super(UpgradeType.HEAT_EXHAUST, properties);
        registerDefaultState(defaultBlockState().setValue(ACTIVE, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ACTIVE);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!TGConfig.settings().exhaustParticles()) return;
        BlockPos mount = mountPos(pos, state);
        BlockState generator = level.getBlockState(mount);
        boolean running;
        if (generator.getBlock() instanceof ThermalGeneratorBlock) running = generator.getValue(ThermalGeneratorBlock.STATUS) != GeneratorStatus.OFF;
        else if (generator.getBlock() instanceof BiomassBurnerBlock) running = generator.getValue(BiomassBurnerBlock.LIT);
        else return;
        boolean fan = state.getValue(ACTIVE);
        if (!fan && !running) return;
        Direction out = state.getValue(FACING);
        // The vent face is the slab's outer face, half a block out from the generator.
        double x = mount.getX() + 0.5 + out.getStepX() * 1.02, y = mount.getY() + 0.5 + out.getStepY() * 1.02, z = mount.getZ() + 0.5 + out.getStepZ() * 1.02;
        double spread = 0.35;
        double px = x + (out.getStepX() == 0 ? (random.nextDouble() * 2 - 1) * spread : 0);
        double py = y + (out.getStepY() == 0 ? (random.nextDouble() * 2 - 1) * spread : 0);
        double pz = z + (out.getStepZ() == 0 ? (random.nextDouble() * 2 - 1) * spread : 0);
        double speed = fan ? 0.12 : 0.03;
        level.addParticle(fan ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, px, py, pz,
                out.getStepX() * speed, out.getStepY() * speed + 0.01, out.getStepZ() * speed);
        if (fan && random.nextInt(30) == 0) {
            level.playLocalSound(x, y, z, ModSounds.EXHAUST_VENT.get(), SoundSource.BLOCKS, 0.4F, 0.8F + random.nextFloat() * 0.3F, false);
        }
    }
}
