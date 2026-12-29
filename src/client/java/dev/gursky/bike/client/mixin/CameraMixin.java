package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.client.BikeSmokeState;
import dev.gursky.bike.entity.BikeEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives CI a deterministic side-on camera after the real third-person mouse
 * movement has been accepted. This is smoke-test-only; normal camera movement
 * remains entirely controlled by Minecraft.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Unique
    private boolean gurskyBike$sideCameraLogged;

    @Inject(method = "alignWithEntity(F)V", at = @At("TAIL"))
    private void gurskyBike$setSmokeSideCamera(float partialTick, CallbackInfo callback) {
        if (!Boolean.getBoolean("gursky_bike.smokeTest")
                || !BikeSmokeState.cameraOrbitReady) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.player == null
                || !(client.player.getVehicle() instanceof BikeEntity bike)
                || client.options.getCameraType() == CameraType.FIRST_PERSON) {
            return;
        }

        double bikeYaw = Math.toRadians(bike.getYRot());
        // BikeEntity uses forward=(-sin(yaw), cos(yaw)) and right=(cos(yaw), sin(yaw)).
        // Place the smoke camera on that perpendicular/right axis so yaw=0
        // produces a true side profile instead of looking down the frame.
        double sideX = Math.cos(bikeYaw);
        double sideZ = Math.sin(bikeYaw);
        // Move closer and slightly toward the front so the bike fills more of the
        // diagnostic frame and the rider's hand-to-grip connection is readable.
        double forwardX = -Math.sin(bikeYaw);
        double forwardZ = Math.cos(bikeYaw);
        // Keep enough clearance from the rider and frame: the previous close
        // camera clipped through the bicycle and hid the rider behind large
        // foreground polygons in the framebuffer.
        double cameraX = bike.getX() + sideX * 2.45D + forwardX * 0.72D;
        double cameraY = bike.getY() + 1.35D;
        double cameraZ = bike.getZ() + sideZ * 2.45D + forwardZ * 0.42D;
        double targetX = bike.getX();
        double targetY = bike.getY() + 0.76D;
        double targetZ = bike.getZ();

        double dx = targetX - cameraX;
        double dy = targetY - cameraY;
        double dz = targetZ - cameraZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

        setPosition(cameraX, cameraY, cameraZ);
        setRotation(yaw, pitch);
        ((Camera) (Object) this).killFrustum();

        if (!gurskyBike$sideCameraLogged) {
            gurskyBike$sideCameraLogged = true;
            GurskyBike.LOGGER.info(
                    "GURSKY_BIKE_SMOKE_SIDE_CAMERA_APPLIED yaw={} pitch={} camera=({}, {}, {}) target=({}, {}, {})",
                    yaw, pitch, cameraX, cameraY, cameraZ, targetX, targetY, targetZ);
        }
    }
}
