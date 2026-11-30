package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Steam: a gas made by the Boiler and used by the Steam Turbine. It has no bucket and no block, so it only ever lives
 * in tanks. It's in the {@code c:steam} tag, so other mods' pipes can move it and their steam works in the Turbine.
 */
public final class ModFluids {
    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, OverhaulGenerators.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, OverhaulGenerators.MOD_ID);

    /** Any mod's steam. */
    public static final TagKey<Fluid> STEAM_TAG = FluidTags.create(net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "steam"));

    public static final Supplier<FluidType> STEAM_TYPE = TYPES.register("steam", () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.overhaulgenerators.steam")
            .density(-1000)
            .viscosity(200)
            .temperature(373)
            .rarity(Rarity.COMMON)
            .canSwim(false)
            .canDrown(false)
            .canExtinguish(false)
            .canConvertToSource(false)
            .supportsBoating(false)
            .canHydrate(false)));

    public static final Supplier<BaseFlowingFluid.Source> STEAM = FLUIDS.register("steam", () -> new BaseFlowingFluid.Source(properties()));
    public static final Supplier<BaseFlowingFluid.Flowing> STEAM_FLOWING = FLUIDS.register("steam_flowing", () -> new BaseFlowingFluid.Flowing(properties()));

    /** No block and no bucket: steam can't be placed in the world. */
    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(STEAM_TYPE, STEAM, STEAM_FLOWING);
    }

    private ModFluids() {
    }
}
