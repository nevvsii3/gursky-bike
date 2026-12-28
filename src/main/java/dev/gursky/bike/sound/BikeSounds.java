package dev.gursky.bike.sound;

import dev.gursky.bike.GurskyBike;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Registered sound cues used by the client-side bicycle audio layer. */
public final class BikeSounds {
    public static final SoundEvent CHAIN = register("chain");
    public static final SoundEvent FREEHUB = register("freehub");
    public static final SoundEvent TIRE_ROLL = register("tire_roll");

    private BikeSounds() {}

    private static SoundEvent register(String path) {
        var id = GurskyBike.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id,
                SoundEvent.createVariableRangeEvent(id));
    }

    public static void initialize() {
        GurskyBike.LOGGER.info("Registered bicycle drivetrain and rolling sounds.");
    }
}
