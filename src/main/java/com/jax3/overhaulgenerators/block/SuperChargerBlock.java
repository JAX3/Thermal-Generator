package com.jax3.overhaulgenerators.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;

/** Super Charger upgrade: more FE per tick, at the cost of faster fuel use and more heat. */
public class SuperChargerBlock extends UpgradeBlock {
    public static final MapCodec<SuperChargerBlock> CODEC = simpleCodec(SuperChargerBlock::new);

    public SuperChargerBlock(Properties properties) {
        super(UpgradeType.SUPER_CHARGER, properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }
}
