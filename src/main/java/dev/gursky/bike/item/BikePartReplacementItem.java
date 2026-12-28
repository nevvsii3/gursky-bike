package dev.gursky.bike.item;

import dev.gursky.bike.physics.BikePart;
import net.minecraft.world.item.Item;

/** Single-use replacement component that restores one bike part to pristine condition. */
public final class BikePartReplacementItem extends Item {
    private final BikePart part;

    public BikePartReplacementItem(Properties properties, BikePart part) {
        super(properties);
        this.part = part;
    }

    public BikePart part() {
        return part;
    }
}
