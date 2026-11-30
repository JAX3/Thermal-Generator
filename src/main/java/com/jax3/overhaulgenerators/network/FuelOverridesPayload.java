package com.jax3.overhaulgenerators.network;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.fuel.FuelEntry;
import com.jax3.overhaulgenerators.fuel.FuelOverrides;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server to client: the server's fuel overrides, sent on join and after {@code /reload}. */
public record FuelOverridesPayload(List<FuelEntry> entries) implements CustomPacketPayload {
    public static final Type<FuelOverridesPayload> TYPE = new Type<>(OverhaulGenerators.id("fuel_overrides"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FuelOverridesPayload> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(FuelEntry.CODEC.listOf()).map(FuelOverridesPayload::new, FuelOverridesPayload::entries);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FuelOverridesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> FuelOverrides.client().set(payload.entries()));
    }
}
