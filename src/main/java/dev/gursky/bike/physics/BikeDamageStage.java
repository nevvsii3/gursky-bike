package dev.gursky.bike.physics;

/** Discrete condition bands for future damage visuals and service feedback. */
public enum BikeDamageStage {
    PRISTINE(85.0F),
    WORN(60.0F),
    DAMAGED(30.0F),
    CRITICAL(0.0F);

    private final float minimumCondition;

    BikeDamageStage(float minimumCondition) {
        this.minimumCondition = minimumCondition;
    }

    /** Returns the damage stage for a condition value in the 0..100 range. */
    public static BikeDamageStage fromCondition(float condition) {
        float value = BikeConditionModel.clampCondition(condition);
        if (value >= PRISTINE.minimumCondition) return PRISTINE;
        if (value >= WORN.minimumCondition) return WORN;
        if (value >= DAMAGED.minimumCondition) return DAMAGED;
        return CRITICAL;
    }

    /** Lowest condition value belonging to this stage, inclusive. */
    public float minimumCondition() {
        return minimumCondition;
    }

    /** Stable lowercase identifier suitable for data, UI, and resource keys. */
    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
