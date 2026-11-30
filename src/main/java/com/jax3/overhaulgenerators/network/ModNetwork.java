package com.jax3.overhaulgenerators.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(FuelOverridesPayload.TYPE, FuelOverridesPayload.STREAM_CODEC, FuelOverridesPayload::handle);
    }
}
