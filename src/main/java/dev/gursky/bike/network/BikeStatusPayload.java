package dev.gursky.bike.network;

import dev.gursky.bike.GurskyBike;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server-to-client snapshot of the rider's current bike score and balance. */
public record BikeStatusPayload(int totalScore, int lastScore, int comboCount,
                                float comboMultiplier, float balance, float bikeCondition, float partsCondition) implements CustomPacketPayload {
    public static final Type<BikeStatusPayload> TYPE = new Type<>(GurskyBike.id("bike_status"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BikeStatusPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.INT, BikeStatusPayload::totalScore,
                    ByteBufCodecs.INT, BikeStatusPayload::lastScore,
                    ByteBufCodecs.INT, BikeStatusPayload::comboCount,
                    ByteBufCodecs.FLOAT, BikeStatusPayload::comboMultiplier,
                    ByteBufCodecs.FLOAT, BikeStatusPayload::balance,
                    ByteBufCodecs.FLOAT, BikeStatusPayload::bikeCondition,
                    ByteBufCodecs.FLOAT, BikeStatusPayload::partsCondition,
                    BikeStatusPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
