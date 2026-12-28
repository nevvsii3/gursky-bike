package dev.gursky.bike.network;

import dev.gursky.bike.GurskyBike;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** One-shot request for an airborne 180- or 360-degree bike rotation. */
public record BikeSpinPayload(int degrees, int direction) implements CustomPacketPayload {
    public static final Type<BikeSpinPayload> TYPE = new Type<>(GurskyBike.id("bike_spin"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BikeSpinPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, BikeSpinPayload::degrees,
                    ByteBufCodecs.INT, BikeSpinPayload::direction,
                    BikeSpinPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
