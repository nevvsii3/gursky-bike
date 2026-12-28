package dev.gursky.bike;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.item.BikeItems;\nimport dev.gursky.bike.network.BikeNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint for GURSKY_BIKE.
 *
 * <p>Keep game-independent rules and shared registrations out of client-only
 * packages so this entrypoint remains safe on dedicated servers.</p>
 */
public final class GurskyBike implements ModInitializer {
    public static final String MOD_ID = "gursky_bike";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("GURSKY_BIKE is initializing.");
        BikeEntityTypes.initialize();
        BikeItems.initialize();\n        BikeNetworking.initialize();
        // Feature modules will be registered here in later development stages.
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
