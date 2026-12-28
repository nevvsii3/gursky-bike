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
import dev.gursky.bike.physics.BikePart;

/**
 * Player-facing items used to spawn the two bike variants.
 */
public final class BikeItems {
    public static final Item BMX_SPAWN = register("bmx", BikeEntityTypes.BMX);
    public static final Item DIRT_JUMP_SPAWN = register("dirt_jump", BikeEntityTypes.DIRT_JUMP);
    public static final Item REPAIR_KIT = registerSimple("repair_kit");
    public static final Item FRAME_REPAIR_KIT = registerSimple("frame_repair_kit");
    public static final Item FORK_REPAIR_KIT = registerSimple("fork_repair_kit");
    public static final Item WHEELS_REPAIR_KIT = registerSimple("wheels_repair_kit");
    public static final Item BRAKES_REPAIR_KIT = registerSimple("brakes_repair_kit");
    public static final Item DRIVETRAIN_REPAIR_KIT = registerSimple("drivetrain_repair_kit");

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

    private static Item registerSimple(String path) {
        var key = ResourceKey.create(Registries.ITEM, GurskyBike.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new Item(new Item.Properties().setId(key).stacksTo(16)));
    }

    /** Returns the component serviced by an item, or null for non-component tools. */
    public static BikePart repairPartFor(Item item) {
        if (item == FRAME_REPAIR_KIT) return BikePart.FRAME;
        if (item == FORK_REPAIR_KIT) return BikePart.FORK;
        if (item == WHEELS_REPAIR_KIT) return BikePart.WHEELS;
        if (item == BRAKES_REPAIR_KIT) return BikePart.BRAKES;
        if (item == DRIVETRAIN_REPAIR_KIT) return BikePart.DRIVETRAIN;
        return null;
    }

    public static void initialize() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
            output.accept(new ItemStack(BMX_SPAWN), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(DIRT_JUMP_SPAWN), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(REPAIR_KIT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(FRAME_REPAIR_KIT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(FORK_REPAIR_KIT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(WHEELS_REPAIR_KIT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(BRAKES_REPAIR_KIT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            output.accept(new ItemStack(DRIVETRAIN_REPAIR_KIT), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
        });
        GurskyBike.LOGGER.info("Registered BMX and Dirt Jump spawn items.");
    }
}
