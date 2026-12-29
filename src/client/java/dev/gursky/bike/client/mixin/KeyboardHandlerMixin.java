package dev.gursky.bike.client.mixin;

import dev.gursky.bike.client.GurskyBikeClient;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Routes a real jump-key press to the server-authoritative bicycle hop. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void gurskyBike$handleBikeJump(long window, int key, int scanCode,
                                           int action, int modifiers, CallbackInfo callback) {
        GurskyBikeClient.handleJumpKey(key, action);
    }
}
