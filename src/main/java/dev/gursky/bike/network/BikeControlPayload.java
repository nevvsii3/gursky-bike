package dev.gursky.bike.network;

import dev.gursky.bike.GurskyBike;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client-to-server snapshot of normalized rider controls. */
public record BikeControlPayload(float throttle, float steering, boolean braking,
                                 boolean manual, boolean wheelie) implements CustomPacketPayload {
    public static final Type<BikeControlPayload> TYPE = new Type<>(GurskyBike.id("bike_control"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BikeControlPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.FLOAT, BikeControlPayload::throttle,
                    ByteBufCodecs.FLOAT, BikeControlPayload::steering,
                    ByteBufCodecs.BOOL, BikeControlPayload::braking,
                    ByteBufCodecs.BOOL, BikeControlPayload::manual,
                    ByteBufCodecs.BOOL, BikeControlPayload::wheelie,
                    BikeControlPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
