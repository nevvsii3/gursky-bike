package dev.gursky.bike.physics;

import java.util.EnumMap;
import java.util.Map;

/**
 * Installed component grades and their deterministic contribution to handling.
 * The model is independent from Minecraft so it can be tested and reused by
 * workshop menus, persistence, and server-side validation.
 */
public final class BikeBuildModel {
    private final Map<BikePart, BikePartTier> installed = new EnumMap<>(BikePart.class);

    public BikeBuildModel() {
        for (BikePart part : BikePart.values()) installed.put(part, BikePartTier.STOCK);
    }

    public BikePartTier tier(BikePart part) {
        return part == null ? BikePartTier.STOCK : installed.getOrDefault(part, BikePartTier.STOCK);
    }

    public void install(BikePart part, BikePartTier tier) {
        if (part == null || tier == null) return;
        installed.put(part, tier);
    }

    /** Speed multiplier contributed by wheels and drivetrain upgrades. */
    public double speedFactor() {
        return performance(BikePart.WHEELS) * performance(BikePart.DRIVETRAIN);
    }

    public double accelerationFactor() {
        return performance(BikePart.DRIVETRAIN);
    }

    public double brakingFactor() {
        return performance(BikePart.BRAKES);
    }

    public double steeringFactor() {
        return performance(BikePart.WHEELS) * performance(BikePart.FRAME);
    }

    public double airControlFactor() {
        return performance(BikePart.FORK) * performance(BikePart.FRAME);
    }

    private double performance(BikePart part) {
        return tier(part).performance();
    }

    /** Durability multiplier for a component; higher grades wear more slowly. */
    public double durabilityFactor(BikePart part) {
        return tier(part).durability();
    }
}