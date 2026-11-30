package com.jax3.overhaulgenerators.block;

import com.jax3.overhaulgenerators.blockentity.WaterCoolerBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Water Cooler upgrade: a water tank (buckets, or pipes through its fluid capability) that cools the generator and
 * makes each fuel item last longer while it has water. Right-click with a bucket to fill or empty it, with an empty
 * hand to open its window. Keeps its water when broken.
 */
public class WaterCoolerBlock extends UpgradeBlock implements EntityBlock {
    public static final MapCodec<WaterCoolerBlock> CODEC = simpleCodec(WaterCoolerBlock::new);

    public WaterCoolerBlock(Properties properties) {
        super(UpgradeType.WATER_COOLER, properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterCoolerBlockEntity(pos, state);
    }

    /** It makes its own water slowly, attached or not. */
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != com.jax3.overhaulgenerators.registry.ModBlockEntities.WATER_COOLER.get()) return null;
        return (l, pos, s, be) -> ((WaterCoolerBlockEntity) be).serverTick();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WaterCoolerBlockEntity cooler)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (stack.is(Items.WATER_BUCKET)) {
            if (!cooler.tank().hasRoomForBucket()) return InteractionResult.FAIL;
            if (!level.isClientSide()) {
                cooler.tank().fill(1000);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.is(Items.BUCKET)) {
            if (cooler.tank().getAmount() < 1000) return InteractionResult.FAIL;
            if (!level.isClientSide()) {
                cooler.tank().drain(1000);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
                level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof WaterCoolerBlockEntity cooler) {
            serverPlayer.openMenu(cooler, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
