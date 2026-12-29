package dev.gursky.bike.item;

import dev.gursky.bike.physics.BikePart;
import net.minecraft.world.item.Item;

/** Single-use repair kit bound to one replaceable bicycle component. */
public final class BikePartRepairKitItem extends Item {
    private final BikePart part;

    public BikePartRepairKitItem(Properties properties, BikePart part) {
        super(properties);
        this.part = part;
    }

    public BikePart part() {
        return part;
    }
}
