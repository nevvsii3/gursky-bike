package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.client.BikeSmokeState;
import dev.gursky.bike.client.render.BikeEntityRenderer;
import dev.gursky.bike.entity.BikeEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures a real post-render framebuffer in CI. X11 root capture is black on
 * some headless Vulkan drivers, so this asks Minecraft's own screenshot path
 * to read the finished render target after both bikes and the mounted rider
 * have actually been submitted.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Unique
    private boolean gurskyBike$smokeScreenshotCaptured;
    @Unique
    private boolean gurskyBike$smokeRenderHookLogged;

    @Inject(method = "render", at = @At("TAIL"))
    private void gurskyBike$captureRenderedBikeScene(CallbackInfo callback) {
        if (!Boolean.getBoolean("gursky_bike.smokeTest") || gurskyBike$smokeScreenshotCaptured) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (!gurskyBike$smokeRenderHookLogged) {
            gurskyBike$smokeRenderHookLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_GAME_RENDERER_TAIL_ACTIVE");
        }
        // Capture the first completed side-orbited third-person frame containing the mounted
        // rider and both bike variants. The separate mouse assertions still
        // verify first-person lock and free third-person look.
        if (client.level == null
                || client.gui.screen() != null
                || client.gui.overlay() != null
                || client.player == null
                || client.player.tickCount < 300
                || !(client.player.getVehicle() instanceof BikeEntity bike)
                // The smoke sequence deliberately tests bunny-hop before capture.
                // Wait for the bike to land so the reference screenshot shows the
                // normal seated riding pose, not an airborne/folded trick frame.
                || !bike.onGround()
                || Math.abs(bike.getDeltaMovement().y) > 0.06D
                || client.options.getCameraType() == CameraType.FIRST_PERSON
                || !BikeSmokeState.cameraOrbitReady
                || !BikeEntityRenderer.smokeVisualReady()) {
            return;
        }

        // Hide the HUD/chat through the 26.4 API rather than relying on a
        // synthetic F1 event being delivered by the headless window manager.
        if (!client.gui.hud.isHidden()) {
            client.gui.hud.toggle();
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_HUD_HIDDEN");
            return;
        }

        // Do not accept the bright "Loading terrain" overlay as a valid scene.
        // Wait until the loading screen is gone and the rider has had time to
        // receive several ticks in the live world before capturing the frame.
        gurskyBike$smokeScreenshotCaptured = true;
        GurskyBike.LOGGER.info(
                "GURSKY_BIKE_SMOKE_WORLD_SCENE_READY tickCount={}", client.player.tickCount);
        GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_SCREENSHOT_GAME_DIR {}",
                client.gameDirectory.getAbsolutePath());
        Screenshot.grab(client, false);
        GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_FRAMEBUFFER_CAPTURE_REQUESTED");
    }
}
