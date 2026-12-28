package dev.gursky.bike.network;

import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.physics.BikeControlInput;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Server-authoritative validation for incoming rider controls. */
public final class BikeNetworking {
    private BikeNetworking() {
    }

    public static void initialize() {
        PayloadTypeRegistry.serverboundPlay().register(
                BikeControlPayload.TYPE,
                BikeControlPayload.STREAM_CODEC
        );

        PayloadTypeRegistry.serverboundPlay().register(
                BikeJumpPayload.TYPE,
                BikeJumpPayload.STREAM_CODEC
        );

        PayloadTypeRegistry.serverboundPlay().register(
                BikeSpinPayload.TYPE,
                BikeSpinPayload.STREAM_CODEC
        );

        ServerPlayNetworking.registerGlobalReceiver(BikeSpinPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (player.getVehicle() instanceof BikeEntity bike
                    && bike.getPassengers().size() == 1
                    && bike.getPassengers().contains(player)) {
                bike.tryStartSpin(payload.degrees(), payload.direction());
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(BikeJumpPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (player.getVehicle() instanceof BikeEntity bike
                    && bike.getPassengers().size() == 1
                    && bike.getPassengers().contains(player)) {
                bike.tryBunnyHop();
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(BikeControlPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();

            // Never trust a client-selected entity id: only accept the bike the player currently rides.
            if (!(player.getVehicle() instanceof BikeEntity bike)
                    || bike.getPassengers().size() != 1
                    || !bike.getPassengers().contains(player)) {
                return;
            }

            if (!Float.isFinite(payload.throttle()) || !Float.isFinite(payload.steering())) {
                bike.updateControlInput(BikeControlInput.NEUTRAL);
                return;
            }

            bike.updateControlInput(new BikeControlInput(
                    payload.throttle(),
                    payload.steering(),
                    payload.braking(),
                    payload.manual(),
                    payload.wheelie()
            ));
        });
    }
}
