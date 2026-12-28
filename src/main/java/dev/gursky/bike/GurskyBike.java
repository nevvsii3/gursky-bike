package dev.gursky.bike;

import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.sound.BikeSounds;
import dev.gursky.bike.item.BikeItems;
import dev.gursky.bike.network.BikeNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint for GURSKY_BIKE.
 * Keep shared registrations safe for dedicated servers.
 */
public final class GurskyBike implements ModInitializer {
    public static final String MOD_ID = "gursky_bike";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("GURSKY_BIKE is initializing.");
        BikeEntityTypes.initialize();
        BikeSounds.initialize();
        BikeItems.initialize();
        BikeNetworking.initialize();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
