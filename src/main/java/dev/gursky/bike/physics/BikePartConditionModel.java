package dev.gursky.bike.physics;

/** Pure calculations for independently maintained bicycle components. */
public final class BikePartConditionModel {
    private static final float MINIMUM_HANDLING_FACTOR = 0.35F;

    private BikePartConditionModel() {}

    /** Clamps component condition to the supported 0..100 range. */
    public static float clamp(float condition) {
        if (!Float.isFinite(condition)) return 0.0F;
        return Math.max(0.0F, Math.min(100.0F, condition));
    }

    /** Applies a non-negative amount of wear without underflow. */
    public static float applyWear(float condition, float wear) {
        float current = clamp(condition);
        if (!Float.isFinite(wear) || wear <= 0.0F) return current;
        return Math.max(0.0F, current - wear);
    }

    /** Restores a component, capped at pristine condition. */
    public static float repair(float condition, float amount) {
        float current = clamp(condition);
        if (!Float.isFinite(amount) || amount <= 0.0F) return current;
        return Math.min(100.0F, current + amount);
    }

    /**
     * Converts component condition to a handling factor.
     * Even a badly worn component retains limited functionality; a future
     * replacement mechanic can restore it to 1.0.
     */
    public static float handlingFactor(float condition) {
        return MINIMUM_HANDLING_FACTOR + (1.0F - MINIMUM_HANDLING_FACTOR)
                * (clamp(condition) / 100.0F);
    }

    /** Calculates this component's share of an impact's total wear. */
    public static float crashWear(float totalDamage, BikePart part) {
        if (!Float.isFinite(totalDamage) || totalDamage <= 0.0F || part == null) return 0.0F;
        return totalDamage * part.crashWearShare();
    }
}
