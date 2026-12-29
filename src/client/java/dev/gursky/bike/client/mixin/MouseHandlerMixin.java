package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents raw mouse movement from changing rider view while mounted on a bike. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Unique private static boolean gurskyBike$smokeMouseLockLogged;
    @Unique private static boolean gurskyBike$smokeThirdPersonLookLogged;
    @Unique private static boolean gurskyBike$smokeCameraOrbitLogged;

    public static boolean smokeCameraOrbitReady() {
        return gurskyBike$smokeCameraOrbitLogged;
    }

    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void gurskyBike$cancelFreeLook(double movementTime, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.player.getVehicle() instanceof BikeEntity)) {
            return;
        }
        if (client.options.getCameraType() == CameraType.FIRST_PERSON) {
            callback.cancel();
            if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$smokeMouseLockLogged) {
                gurskyBike$smokeMouseLockLogged = true;
                GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_FIRST_PERSON_MOUSE_LOCKED");
                client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (Boolean.getBoolean("gursky_bike.smokeTest")
                && gurskyBike$smokeMouseLockLogged && !gurskyBike$smokeCameraOrbitLogged) {
            // After the first-person lock assertion, accept one more genuine
            // third-person movement so the screenshot is a side view of the bike.
            gurskyBike$smokeCameraOrbitLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_THIRD_PERSON_CAMERA_ORBITED");
        } else if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$smokeThirdPersonLookLogged) {
            gurskyBike$smokeThirdPersonLookLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_THIRD_PERSON_LOOK_ALLOWED");
            // Headless X11 does not reliably deliver F5 key presses. Switch
            // modes only in smoke tests so the next real mouse event verifies
            // the first-person cancellation branch as well.
            client.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }
}
