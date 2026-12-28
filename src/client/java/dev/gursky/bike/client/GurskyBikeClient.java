package dev.gursky.bike.client;

import dev.gursky.bike.GurskyBike;
import net.fabricmc.api.ClientModInitializer;

/**
 * Client-only entrypoint for rendering, input, HUD and camera features.
 */
public final class GurskyBikeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        GurskyBike.LOGGER.info("GURSKY_BIKE client systems are initializing.");
        // Client modules will be wired here as their implementations land.
    }
}
