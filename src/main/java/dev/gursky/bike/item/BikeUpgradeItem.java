package dev.gursky.bike.item;

import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartTier;
import net.minecraft.world.item.Item;

/** A single-use component grade upgrade installed by interacting with a bike. */
public final class BikeUpgradeItem extends Item {
    private final BikePart part;
    private final BikePartTier tier;

    public BikeUpgradeItem(Properties properties, BikePart part, BikePartTier tier) {
        super(properties);
        this.part = part;
        this.tier = tier;
    }

    public BikePart part() {
        return part;
    }

    public BikePartTier tier() {
        return tier;
    }
}
