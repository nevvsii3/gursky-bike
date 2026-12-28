package dev.gursky.bike.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.network.BikeControlPayload;
import dev.gursky.bike.network.BikeJumpPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/**
 * Client-side rider controls. The server remains authoritative over movement.
 */
public final class GurskyBikeClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(GurskyBike.MOD_ID, "riding")
    );

    private static KeyMapping throttle;
    private static KeyMapping reverse;
    private static KeyMapping steerLeft;
    private static KeyMapping steerRight;
    private static KeyMapping brake;
    private static KeyMapping bunnyHop;\n    private static KeyMapping manual;\n    private static KeyMapping wheelie;

    private static int sendCooldown;
    private static boolean wasRidingBike;

    @Override
    public void onInitializeClient() {
        throttle = register("key.gursky_bike.throttle", InputConstants.KEY_W);
        reverse = register("key.gursky_bike.reverse", InputConstants.KEY_S);
        steerLeft = register("key.gursky_bike.steer_left", InputConstants.KEY_A);
        steerRight = register("key.gursky_bike.steer_right", InputConstants.KEY_D);
        brake = register("key.gursky_bike.brake", InputConstants.KEY_LSHIFT);
        bunnyHop = register("key.gursky_bike.bunny_hop", InputConstants.KEY_SPACE);\n        manual = register("key.gursky_bike.manual", InputConstants.KEY_C);\n        wheelie = register("key.gursky_bike.wheelie", InputConstants.KEY_V);

        ClientTickEvents.END_CLIENT_TICK.register(GurskyBikeClient::tickControls);
        GurskyBike.LOGGER.info("GURSKY_BIKE rider key mappings registered.");
    }

    private static KeyMapping register(String translationKey, int defaultKey) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
                translationKey,
                InputConstants.Type.KEYBOARD,
                defaultKey,
                CATEGORY
        ));
    }

    private static void tickControls(Minecraft client) {
        if (client.player == null || client.level == null || client.getConnection() == null) {
            wasRidingBike = false;
            sendCooldown = 0;
            return;
        }

        boolean ridingBike = client.player.getVehicle() instanceof BikeEntity;
        if (!ridingBike) {
            while (bunnyHop.consumeClick()) {
                // Discard buffered presses made while not riding.
            }
            if (wasRidingBike) {
                ClientPlayNetworking.send(new BikeControlPayload(0.0F, 0.0F, false, false, false));
            }
            wasRidingBike = false;
            sendCooldown = 0;
            return;
        }

        wasRidingBike = true;
        while (bunnyHop.consumeClick()) {
            ClientPlayNetworking.send(new BikeJumpPayload());
        }
        if (sendCooldown-- > 0) {
            return;
        }
        sendCooldown = 1;

        float throttleAxis = (throttle.isDown() ? 1.0F : 0.0F)
                - (reverse.isDown() ? 1.0F : 0.0F);
        float steeringAxis = (steerRight.isDown() ? 1.0F : 0.0F)
                - (steerLeft.isDown() ? 1.0F : 0.0F);

        ClientPlayNetworking.send(new BikeControlPayload(
                throttleAxis,
                steeringAxis,
                brake.isDown(),
                manual.isDown(),
                wheelie.isDown()
        ));
    }
}
