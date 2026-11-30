package com.jax3.overhaulgenerators.block;

import com.jax3.overhaulgenerators.blockentity.UpgradeHost;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A generator upgrade: a half-slab that sits flat against the face of the block it was placed on. {@link #FACING} is
 * the way its working side faces, away from that block, so it is attached to a machine when the block behind it
 * ({@code pos.relative(FACING.getOpposite())}) is a Thermal Generator or Biomass Burner ({@link UpgradeHost}) that
 * takes this kind of upgrade. The generator counts its upgrades by looking at its six
 * faces only (no area scan), and recounts at once whenever one is placed, broken or replaced.
 */
public abstract class UpgradeBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.UP, Block.box(0, 0, 0, 16, 8, 16));
        SHAPES.put(Direction.DOWN, Block.box(0, 8, 0, 16, 16, 16));
        SHAPES.put(Direction.NORTH, Block.box(0, 0, 8, 16, 16, 16));
        SHAPES.put(Direction.SOUTH, Block.box(0, 0, 0, 16, 16, 8));
        SHAPES.put(Direction.WEST, Block.box(8, 0, 0, 16, 16, 16));
        SHAPES.put(Direction.EAST, Block.box(0, 0, 0, 8, 16, 16));
    }

    private final UpgradeType type;

    protected UpgradeBlock(UpgradeType type, Properties properties) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP));
    }

    public UpgradeType type() {
        return type;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    /** The position of the block this upgrade is mounted on. */
    public static BlockPos mountPos(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING).getOpposite());
    }

    /** The machine this upgrade is mounted on, if it takes this kind of upgrade; else null. */
    public static @Nullable UpgradeHost generator(BlockGetter level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof UpgradeBlock upgrade)) return null;
        return level.getBlockEntity(mountPos(pos, state)) instanceof UpgradeHost host && host.accepts(upgrade.type()) ? host : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        UpgradeHost generator = generator(level, pos, state);
        if (generator != null) generator.markUpgradesDirty();
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (level.getBlockEntity(mountPos(pos, state)) instanceof UpgradeHost generator) generator.markUpgradesDirty();
    }

    /** Right-click: says whether it's attached and working. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) player.sendOverlayMessage(attachmentMessage(level, pos, state));
        return InteractionResult.SUCCESS;
    }

    /** "Attached and working", "attached but over the limit" or "not attached". */
    public static Component attachmentMessage(Level level, BlockPos pos, BlockState state) {
        UpgradeHost generator = generator(level, pos, state);
        if (generator == null) {
            if (level.getBlockEntity(mountPos(pos, state)) instanceof UpgradeHost) {
                return Component.translatable("message.overhaulgenerators.upgrade.not_here." + ((UpgradeBlock) state.getBlock()).type().name().toLowerCase(java.util.Locale.ROOT))
                        .withStyle(ChatFormatting.GOLD);
            }
            return Component.translatable("message.overhaulgenerators.upgrade.not_attached").withStyle(ChatFormatting.GRAY);
        }
        return generator.isActiveUpgrade(pos)
                ? Component.translatable("message.overhaulgenerators.upgrade.active").withStyle(ChatFormatting.GREEN)
                : Component.translatable("message.overhaulgenerators.upgrade.over_limit").withStyle(ChatFormatting.GOLD);
    }
}
