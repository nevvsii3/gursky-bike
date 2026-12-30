package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.client.BikeSmokeState;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.client.model.BikeAnimationState;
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

        // Use the same render partial tick and shortest-path yaw interpolation
        // as BikeEntityRenderer. Camera.alignWithEntity's argument can be zero
        // while the bike model is extracted at the live frame delta.
        float renderPartialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 bikeRenderPosition = bike.getPosition(renderPartialTick);
        float yawDelta = (bike.getYRot() - bike.yRotO) % 360.0F;
        if (yawDelta > 180.0F) yawDelta -= 360.0F;
        if (yawDelta < -180.0F) yawDelta += 360.0F;
        double bikeYaw = Math.toRadians(bike.yRotO + yawDelta * renderPartialTick);
        // PlayerRenderer orients the model from body yaw, which can differ
        // from vehicle yaw after steering. Put the diagnostic camera on the
        // actual rendered rider's front side, not blindly on bike-local +Z.
        double riderYaw = Math.toRadians(BikeAnimationState.smoothHeading(
                client.player.yBodyRotO, client.player.yBodyRot, renderPartialTick));
        double sideX = Math.cos(riderYaw);
        double sideZ = Math.sin(riderYaw);
        // A close front three-quarter angle keeps the frame triangle and both
        // wheels visible while exposing the rider's face and both bent arms.
        double forwardX = -Math.sin(riderYaw);
        double forwardZ = Math.cos(riderYaw);
        double sideOffset = 1.45D;
        double forwardOffset = 2.20D;
        double cameraX = bikeRenderPosition.x + sideX * sideOffset + forwardX * forwardOffset;
        double cameraY = bikeRenderPosition.y + 1.65D;
        double cameraZ = bikeRenderPosition.z + sideZ * sideOffset + forwardZ * forwardOffset;
        double targetX = bikeRenderPosition.x;
        double targetY = bikeRenderPosition.y + 1.25D;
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
                    "GURSKY_BIKE_SMOKE_SIDE_CAMERA_APPLIED bikeYaw={} riderYaw={} bodyYaw={} headYaw={} cameraYaw={} pitch={} camera={} forward={} target=({}, {}, {}) expectedHeadTop={} headToTarget={} ",
                    bikeYaw, client.player.getYRot(), client.player.yBodyRot, client.player.getYHeadRot(),
                    yaw, pitch, camera.position(), camera.forwardVector(),
                    targetX, targetY, targetZ, expectedHeadTop,
                    expectedHeadTop.distanceTo(new Vec3(targetX, targetY, targetZ)));
        }
    }
}
