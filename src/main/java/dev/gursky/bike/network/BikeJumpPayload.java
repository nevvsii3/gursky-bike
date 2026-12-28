package dev.gursky.bike.network;

import dev.gursky.bike.GurskyBike;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** One-shot request to perform a bunny hop. */
public record BikeJumpPayload() implements CustomPacketPayload {
    public static final Type<BikeJumpPayload> TYPE = new Type<>(GurskyBike.id("bike_jump"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BikeJumpPayload> STREAM_CODEC =
            StreamCodec.unit(new BikeJumpPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
