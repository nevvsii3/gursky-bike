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

    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void gurskyBike$cancelFreeLook(double movementTime, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null
                && client.options.getCameraType() == CameraType.FIRST_PERSON
                && client.player.getVehicle() instanceof BikeEntity) {
            callback.cancel();
            if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$smokeMouseLockLogged) {
                gurskyBike$smokeMouseLockLogged = true;
                GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_MOUSE_LOOK_BLOCKED");
            }
        }
    }
}
