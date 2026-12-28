package dev.gursky.bike.entity;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import dev.gursky.bike.GurskyBike;

/**
 * Registered entity types owned by GURSKY_BIKE.
 */
public final class BikeEntityTypes {
    public static final ResourceKey<EntityType<?>> BMX_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, GurskyBike.id("bmx"));

    public static final EntityType<BikeEntity> BMX = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            BMX_KEY,
            EntityType.Builder.<BikeEntity>of(BikeEntity::new, MobCategory.MISC)
                    .sized(0.95F, 0.75F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(BMX_KEY)
    );

    private BikeEntityTypes() {
    }

    public static void initialize() {
        GurskyBike.LOGGER.info("Registered GURSKY_BIKE entity types.");
    }
}
