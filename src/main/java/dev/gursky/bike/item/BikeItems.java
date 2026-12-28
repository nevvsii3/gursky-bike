package dev.gursky.bike.item;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntityTypes;

/**
 * Player-facing items used to spawn the two bike variants.
 */
public final class BikeItems {
    public static final Item BMX_SPAWN = register("bmx", BikeEntityTypes.BMX);
    public static final Item DIRT_JUMP_SPAWN = register("dirt_jump", BikeEntityTypes.DIRT_JUMP);

    private BikeItems() {
    }

    private static Item register(
            String path,
            net.minecraft.world.entity.EntityType<dev.gursky.bike.entity.BikeEntity> entityType
    ) {
        var id = GurskyBike.id(path + "_bike");
        var key = ResourceKey.create(Registries.ITEM, id);
        Item item = new BikeSpawnItem(new Item.Properties().setId(key).stacksTo(1), entityType);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
            output.accept(new ItemStack(BMX_SPAWN), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(DIRT_JUMP_SPAWN), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        });
        GurskyBike.LOGGER.info("Registered BMX and Dirt Jump spawn items.");
    }
}
