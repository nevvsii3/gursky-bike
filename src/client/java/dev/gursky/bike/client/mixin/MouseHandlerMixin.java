package dev.gursky.bike.client.mixin;

import dev.gursky.bike.entity.BikeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents raw mouse movement from changing rider view while mounted on a bike. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void gurskyBike$cancelFreeLook(double movementTime, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && client.player.getVehicle() instanceof BikeEntity) {
            callback.cancel();
        }
    }
}
