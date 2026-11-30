package com.jax3.overhaulgenerators.block;

import com.jax3.overhaulgenerators.blockentity.ThermalGeneratorBlockEntity;
import com.jax3.overhaulgenerators.config.TGConfig;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.jax3.overhaulgenerators.registry.ModSounds;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * The Thermal Generator: burns furnace fuel into FE and heats up as it does. Its front faces the player who placed it;
 * upgrades go on any face. A comparator reads how full its FE buffer is.
 */
public class ThermalGeneratorBlock extends BaseEntityBlock {
    public static final MapCodec<ThermalGeneratorBlock> CODEC = simpleCodec(ThermalGeneratorBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<GeneratorStatus> STATUS = EnumProperty.create("status", GeneratorStatus.class);

    public ThermalGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATUS, GeneratorStatus.OFF));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STATUS);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThermalGeneratorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, ModBlockEntities.THERMAL_GENERATOR.get(), (l, pos, s, be) -> be.serverTick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof ThermalGeneratorBlockEntity generator) {
            serverPlayer.openMenu(generator, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** A block next to it changed: an upgrade may have been added or removed. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
        if (level.getBlockEntity(pos) instanceof ThermalGeneratorBlockEntity generator) generator.markUpgradesDirty();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof ThermalGeneratorBlockEntity generator ? generator.comparatorSignal() : 0;
    }

    /** Flames and crackle at the front while burning; smoke and lava pops from the top while overheated. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        GeneratorStatus status = state.getValue(STATUS);
        if (status == GeneratorStatus.OFF) return;
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.1) {
            level.playLocalSound(x, y, z, ModSounds.GENERATOR_RUNNING.get(), SoundSource.BLOCKS, 1.0F, 1.0F, false);
        }
        Direction front = state.getValue(FACING);
        double side = random.nextDouble() * 0.5 - 0.25;
        double fx = x + front.getStepX() * 0.52 + (front.getAxis() == Direction.Axis.Z ? side : 0);
        double fz = z + front.getStepZ() * 0.52 + (front.getAxis() == Direction.Axis.X ? side : 0);
        double fy = y + 0.2 + random.nextDouble() * 0.25;
        level.addParticle(ParticleTypes.SMOKE, fx, fy, fz, 0, 0, 0);
        level.addParticle(ParticleTypes.FLAME, fx, fy, fz, 0, 0, 0);
        if (status == GeneratorStatus.OVERHEATED && TGConfig.settings().exhaustParticles()) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, x + random.nextDouble() * 0.6 - 0.3, y + 1.05, z + random.nextDouble() * 0.6 - 0.3, 0, 0.05, 0);
            if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.LAVA, x, y + 1.0, z, 0, 0, 0);
            if (random.nextInt(40) == 0) {
                level.playLocalSound(x, y, z, ModSounds.GENERATOR_WARNING.get(), SoundSource.BLOCKS, 0.6F, 0.9F + random.nextFloat() * 0.2F, false);
            }
        }
    }
}
