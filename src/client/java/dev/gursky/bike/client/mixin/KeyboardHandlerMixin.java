package dev.gursky.bike.client.mixin;

import dev.gursky.bike.client.GurskyBikeClient;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Routes a real jump-key press to the server-authoritative bicycle hop. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void gurskyBike$handleBikeJump(long window, int action,
                                           KeyEvent event, CallbackInfo callback) {
        GurskyBikeClient.handleJumpKey(event.key(), action);
    }
}
