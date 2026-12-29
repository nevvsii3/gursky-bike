package dev.gursky.bike.network;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.physics.BikeControlInput;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Server-authoritative validation for incoming rider controls. */
public final class BikeNetworking {
    private static long lastSmokeControlReceiverLogTick = Long.MIN_VALUE;

    private BikeNetworking() {
    }

    /** Sends the authoritative score/balance snapshot only to the bike's rider. */
    public static void sendStatus(BikeEntity bike) {
        if (bike.getPassengers().size() != 1
                || !(bike.getPassengers().get(0) instanceof ServerPlayer rider)) {
            return;
        }
        ServerPlayNetworking.send(rider, new BikeStatusPayload(
                bike.getTotalTrickScore(),
                bike.getLastTrickScore(),
                bike.getTrickComboCount(),
                (float) bike.getTrickComboMultiplier(),
                bike.getTrickBalance(),
                bike.getCondition(),
                bike.getAveragePartCondition()
        ));
    }

    public static void initialize() {
        PayloadTypeRegistry.serverboundPlay().register(
                BikeControlPayload.TYPE,
                BikeControlPayload.STREAM_CODEC
        );

        PayloadTypeRegistry.clientboundPlay().register(
                BikeStatusPayload.TYPE,
                BikeStatusPayload.STREAM_CODEC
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
                boolean accepted = bike.tryBunnyHop();
                if (Boolean.getBoolean("gursky_bike.smokeTest")) {
                    GurskyBike.LOGGER.info(
                            "GURSKY_BIKE_SMOKE_JUMP_PACKET_RESULT accepted={} grounded={} velocityY={}",
                            accepted, bike.onGround(), bike.getDeltaMovement().y);
                }
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(BikeControlPayload.TYPE, (payload, context) -> {
            // Fabric invokes payload receivers on the networking thread. All
            // entity ownership checks and simulation state writes must happen
            // on the logical server thread to make controls visible to BikeEntity.tick().
            context.server().execute(() -> {
                ServerPlayer player = context.player();
                boolean smoke = Boolean.getBoolean("gursky_bike.smokeTest");
                long gameTime = player.level().getGameTime();
                boolean logSmokePacket = smoke
                        && (lastSmokeControlReceiverLogTick == Long.MIN_VALUE
                        || gameTime - lastSmokeControlReceiverLogTick >= 5L);
                if (logSmokePacket) {
                    lastSmokeControlReceiverLogTick = gameTime;
                    GurskyBike.LOGGER.info(
                            "GURSKY_BIKE_SMOKE_CONTROL_RECEIVER_ENTER throttle={} steering={} vehicle={} passengers={}",
                            payload.throttle(), payload.steering(),
                            player.getVehicle() == null ? "none" : player.getVehicle().getType(),
                            player.getVehicle() == null ? 0 : player.getVehicle().getPassengers().size());
                }

                // Never trust a client-selected entity id: only accept the bike the player currently rides.
                if (!(player.getVehicle() instanceof BikeEntity bike)
                        || bike.getPassengers().size() != 1
                        || !bike.getPassengers().contains(player)) {
                    if (logSmokePacket) {
                        GurskyBike.LOGGER.warn("GURSKY_BIKE_SMOKE_CONTROL_REJECTED riderVehicle={} passengers={}",
                                player.getVehicle(), player.getVehicle() == null ? 0 : player.getVehicle().getPassengers().size());
                    }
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
        });
    }
}
