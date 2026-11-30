package com.jax3.overhaulgenerators.block;

import com.jax3.overhaulgenerators.blockentity.BiomassBurnerBlockEntity;
import com.jax3.overhaulgenerators.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * The Biomass Burner (from the Biomass Burner mod): burns Biomass into FE. Its firebox front faces the player who
 * placed it, and burns while it runs. A comparator reads how full its FE buffer is.
 */
public class BiomassBurnerBlock extends BaseEntityBlock {
    public static final MapCodec<BiomassBurnerBlock> CODEC = simpleCodec(BiomassBurnerBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Overheating, Critical or shut down: the front shows a hot rim and a blinking lamp. */
    public static final BooleanProperty OVERHEATED = BooleanProperty.create("overheated");

    public BiomassBurnerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(OVERHEATED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, OVERHEATED);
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
        return new BiomassBurnerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, ModBlockEntities.BIOMASS_BURNER.get(), (l, pos, s, be) -> be.serverTick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof BiomassBurnerBlockEntity burner) {
            serverPlayer.openMenu(burner, pos);
        }
        return InteractionResult.SUCCESS;
    }

    /** A block next to it changed: an upgrade may have been added or removed. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, orientation, movedByPiston);
        if (level.getBlockEntity(pos) instanceof BiomassBurnerBlockEntity burner) burner.markUpgradesDirty();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof BiomassBurnerBlockEntity burner ? burner.comparatorSignal() : 0;
    }

    /** Smoke and flames at the front, and a soft crackle, while it burns. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
        if (random.nextDouble() < 0.1) {
            level.playLocalSound(x, y, z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.8F, 0.8F, false);
        }
        Direction front = state.getValue(FACING);
        double side = random.nextDouble() * 0.5 - 0.25;
        double fx = x + front.getStepX() * 0.52 + (front.getAxis() == Direction.Axis.Z ? side : 0);
        double fz = z + front.getStepZ() * 0.52 + (front.getAxis() == Direction.Axis.X ? side : 0);
        double fy = y + 0.2 + random.nextDouble() * 0.25;
        level.addParticle(ParticleTypes.SMOKE, fx, fy, fz, 0, 0, 0);
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.FLAME, fx, fy, fz, 0, 0, 0);
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, x, y + 1.05, z, 0, 0.03, 0);
    }
}
