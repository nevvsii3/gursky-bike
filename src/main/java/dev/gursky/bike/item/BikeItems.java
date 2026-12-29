package dev.gursky.bike.item;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartTier;

/**
 * Player-facing items used to spawn the two bike variants.
 */
public final class BikeItems {
    public static final Item BMX_SPAWN = register("bmx", BikeEntityTypes.BMX);
    public static final Item DIRT_JUMP_SPAWN = register("dirt_jump", BikeEntityTypes.DIRT_JUMP);
    // Keep the short IDs supported for older /give commands and existing worlds.
    public static final Item BMX_SPAWN_LEGACY = registerAlias("bmx", BikeEntityTypes.BMX);
    public static final Item DIRT_JUMP_SPAWN_LEGACY = registerAlias("dirt_jump", BikeEntityTypes.DIRT_JUMP);
    public static final Item REPAIR_KIT = registerSimple("repair_kit");
    public static final Item FRAME_REPAIR_KIT = registerRepairKit("frame_repair_kit", BikePart.FRAME);
    public static final Item FORK_REPAIR_KIT = registerRepairKit("fork_repair_kit", BikePart.FORK);
    public static final Item WHEELS_REPAIR_KIT = registerRepairKit("wheels_repair_kit", BikePart.WHEELS);
    public static final Item BRAKES_REPAIR_KIT = registerRepairKit("brakes_repair_kit", BikePart.BRAKES);
    public static final Item DRIVETRAIN_REPAIR_KIT = registerRepairKit("drivetrain_repair_kit", BikePart.DRIVETRAIN);

    public static final Item FRAME_REPLACEMENT = registerReplacement("frame_replacement", BikePart.FRAME);
    public static final Item FORK_REPLACEMENT = registerReplacement("fork_replacement", BikePart.FORK);
    public static final Item WHEELS_REPLACEMENT = registerReplacement("wheels_replacement", BikePart.WHEELS);
    public static final Item BRAKES_REPLACEMENT = registerReplacement("brakes_replacement", BikePart.BRAKES);
    public static final Item DRIVETRAIN_REPLACEMENT = registerReplacement("drivetrain_replacement", BikePart.DRIVETRAIN);

    public static final Item FRAME_SPORT_UPGRADE = registerUpgrade("frame_sport_upgrade", BikePart.FRAME, BikePartTier.SPORT);
    public static final Item FRAME_PRO_UPGRADE = registerUpgrade("frame_pro_upgrade", BikePart.FRAME, BikePartTier.PRO);
    public static final Item FORK_SPORT_UPGRADE = registerUpgrade("fork_sport_upgrade", BikePart.FORK, BikePartTier.SPORT);
    public static final Item FORK_PRO_UPGRADE = registerUpgrade("fork_pro_upgrade", BikePart.FORK, BikePartTier.PRO);
    public static final Item WHEELS_SPORT_UPGRADE = registerUpgrade("wheels_sport_upgrade", BikePart.WHEELS, BikePartTier.SPORT);
    public static final Item WHEELS_PRO_UPGRADE = registerUpgrade("wheels_pro_upgrade", BikePart.WHEELS, BikePartTier.PRO);
    public static final Item BRAKES_SPORT_UPGRADE = registerUpgrade("brakes_sport_upgrade", BikePart.BRAKES, BikePartTier.SPORT);
    public static final Item BRAKES_PRO_UPGRADE = registerUpgrade("brakes_pro_upgrade", BikePart.BRAKES, BikePartTier.PRO);
    public static final Item DRIVETRAIN_SPORT_UPGRADE = registerUpgrade("drivetrain_sport_upgrade", BikePart.DRIVETRAIN, BikePartTier.SPORT);
    public static final Item DRIVETRAIN_PRO_UPGRADE = registerUpgrade("drivetrain_pro_upgrade", BikePart.DRIVETRAIN, BikePartTier.PRO);

    private BikeItems() {
    }

    private static Item register(
            String path,
            net.minecraft.world.entity.EntityType<dev.gursky.bike.entity.BikeEntity> entityType
    ) {
        return registerSpawnItem(path + "_bike", entityType);
    }

    private static Item registerAlias(
            String path,
            net.minecraft.world.entity.EntityType<dev.gursky.bike.entity.BikeEntity> entityType
    ) {
        return registerSpawnItem(path, entityType);
    }

    private static Item registerSpawnItem(
            String id,
            net.minecraft.world.entity.EntityType<dev.gursky.bike.entity.BikeEntity> entityType
    ) {
        var key = ResourceKey.create(Registries.ITEM, GurskyBike.id(id));
        Item item = new BikeSpawnItem(new Item.Properties().setId(key).stacksTo(1), entityType);
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    private static Item registerRepairKit(String path, BikePart part) {
        var key = ResourceKey.create(Registries.ITEM, GurskyBike.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new BikePartRepairKitItem(new Item.Properties().setId(key).stacksTo(16), part));
    }

    private static Item registerReplacement(String path, BikePart part) {
        var key = ResourceKey.create(Registries.ITEM, GurskyBike.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new BikePartReplacementItem(new Item.Properties().setId(key).stacksTo(16), part));
    }

    private static Item registerUpgrade(String path, BikePart part, BikePartTier tier) {
        var key = ResourceKey.create(Registries.ITEM, GurskyBike.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new BikeUpgradeItem(new Item.Properties().setId(key).stacksTo(16), part, tier));
    }

    private static Item registerSimple(String path) {
        var key = ResourceKey.create(Registries.ITEM, GurskyBike.id(path));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new Item(new Item.Properties().setId(key).stacksTo(16)));
    }

    /** Returns the component serviced by a typed repair kit, or null for other items. */
    public static BikePart repairPartFor(Item item) {
        return item instanceof BikePartRepairKitItem kit ? kit.part() : null;
    }

    /** Returns the component restored by a typed replacement part, or null for other items. */
    public static BikePart replacementPartFor(Item item) {
        return item instanceof BikePartReplacementItem replacement ? replacement.part() : null;
    }

    public static void initialize() {
        ResourceKey<CreativeModeTab> bikesTabKey =
                ResourceKey.create(Registries.CREATIVE_MODE_TAB, GurskyBike.id("main"));
        CreativeModeTab bikesTab = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.gursky_bike.bikes"))
                .icon(() -> new ItemStack(BMX_SPAWN))
                .displayItems((parameters, output) -> {
                    output.accept(BMX_SPAWN);
                    output.accept(DIRT_JUMP_SPAWN);
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, bikesTabKey, bikesTab);

        ResourceKey<CreativeModeTab> workshopTabKey =
                ResourceKey.create(Registries.CREATIVE_MODE_TAB, GurskyBike.id("workshop"));
        CreativeModeTab workshopTab = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 1)
                .title(Component.translatable("itemGroup.gursky_bike.workshop"))
                .icon(() -> new ItemStack(REPAIR_KIT))
                .displayItems((parameters, output) -> {
                    output.accept(REPAIR_KIT);
                    output.accept(FRAME_REPAIR_KIT);
                    output.accept(FORK_REPAIR_KIT);
                    output.accept(WHEELS_REPAIR_KIT);
                    output.accept(BRAKES_REPAIR_KIT);
                    output.accept(DRIVETRAIN_REPAIR_KIT);
                    output.accept(FRAME_REPLACEMENT);
                    output.accept(FORK_REPLACEMENT);
                    output.accept(WHEELS_REPLACEMENT);
                    output.accept(BRAKES_REPLACEMENT);
                    output.accept(DRIVETRAIN_REPLACEMENT);
                    output.accept(FRAME_SPORT_UPGRADE);
                    output.accept(FRAME_PRO_UPGRADE);
                    output.accept(FORK_SPORT_UPGRADE);
                    output.accept(FORK_PRO_UPGRADE);
                    output.accept(WHEELS_SPORT_UPGRADE);
                    output.accept(WHEELS_PRO_UPGRADE);
                    output.accept(BRAKES_SPORT_UPGRADE);
                    output.accept(BRAKES_PRO_UPGRADE);
                    output.accept(DRIVETRAIN_SPORT_UPGRADE);
                    output.accept(DRIVETRAIN_PRO_UPGRADE);
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, workshopTabKey, workshopTab);

        GurskyBike.LOGGER.info("Registered GURSKY_BIKE bikes, workshop items, and legacy spawn aliases.");
    }
}
