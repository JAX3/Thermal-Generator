package com.jax3.overhaulgenerators.registry;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mod's sound events; which sound files they play is in {@code assets/overhaulgenerators/sounds.json}. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, OverhaulGenerators.MOD_ID);

    public static final Supplier<SoundEvent> GENERATOR_RUNNING = register("block.thermal_generator.running");
    public static final Supplier<SoundEvent> GENERATOR_SHUTDOWN = register("block.thermal_generator.shutdown");
    public static final Supplier<SoundEvent> GENERATOR_RESTART = register("block.thermal_generator.restart");
    public static final Supplier<SoundEvent> GENERATOR_WARNING = register("block.thermal_generator.warning");
    public static final Supplier<SoundEvent> COOLER_HISS = register("block.water_cooler.hiss");
    public static final Supplier<SoundEvent> EXHAUST_VENT = register("block.heat_exhaust.vent");

    private ModSounds() {
    }

    private static Supplier<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(OverhaulGenerators.id(name)));
    }
}
