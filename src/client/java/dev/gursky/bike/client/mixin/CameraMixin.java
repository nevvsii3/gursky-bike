package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.client.BikeSmokeState;
import dev.gursky.bike.entity.BikeEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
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
        // Use exactly the same render partial tick as PlayerModelMixin and
        // EntityRenderer. Camera.alignWithEntity's argument can be zero while
        // the extracted model is rendered at the live frame delta; using that
        // stale value kept the camera about one tick behind the rider and bike.
        float renderPartialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 bikeRenderPosition = bike.getPosition(renderPartialTick);
        // BikeEntity uses forward=(-sin(yaw), cos(yaw)) and right=(cos(yaw), sin(yaw)).
        // Place the smoke camera on that perpendicular/right axis so yaw=0
        // produces a true side profile instead of looking down the frame.
        double sideX = Math.cos(bikeYaw);
        double sideZ = Math.sin(bikeYaw);
        // Keep a front three-quarter view: it exposes the rider's torso,
        // both arm bends, saddle and crank area in one frame.
        double forwardX = -Math.sin(bikeYaw);
        double forwardZ = Math.cos(bikeYaw);
        double cameraX = bikeRenderPosition.x + sideX * 2.00D + forwardX * 1.40D;
        double cameraY = bikeRenderPosition.y + 1.65D;
        double cameraZ = bikeRenderPosition.z + sideZ * 2.00D + forwardZ * 1.40D;
        double targetX = bikeRenderPosition.x;
        double targetY = bikeRenderPosition.y + 1.05D;
        double targetZ = bikeRenderPosition.z;

        double dx = targetX - cameraX;
        double dy = targetY - cameraY;
        double dz = targetZ - cameraZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

        setPosition(cameraX, cameraY, cameraZ);
        setRotation(yaw, pitch);
        Camera camera = (Camera) (Object) this;
        camera.killFrustum();

        if (!gurskyBike$sideCameraLogged) {
            gurskyBike$sideCameraLogged = true;
            Vec3 expectedHeadTop = client.player.getPosition(renderPartialTick).add(0.0D, 1.88D, 0.0D);
            GurskyBike.LOGGER.info(
                    "GURSKY_BIKE_SMOKE_SIDE_CAMERA_APPLIED yaw={} pitch={} camera={} forward={} target=({}, {}, {}) expectedHeadTop={} headToTarget={} ",
                    yaw, pitch, camera.position(), camera.forwardVector(),
                    targetX, targetY, targetZ, expectedHeadTop,
                    expectedHeadTop.distanceTo(new Vec3(targetX, targetY, targetZ)));
        }
    }
}
