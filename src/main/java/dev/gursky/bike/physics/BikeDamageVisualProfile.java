package dev.gursky.bike.physics;

/**
 * Renderer-facing damage channels for one replaceable bicycle component.
 * Values are normalized to 0..1 and remain independent of any model format.
 */
public record BikeDamageVisualProfile(
        float deformation,
        float wheelWobble,
        float surfaceWear,
        float grime
) {
    public static final BikeDamageVisualProfile PRISTINE =
            new BikeDamageVisualProfile(0.0F, 0.0F, 0.0F, 0.0F);

    public BikeDamageVisualProfile {
        deformation = normalize(deformation);
        wheelWobble = normalize(wheelWobble);
        surfaceWear = normalize(surfaceWear);
        grime = normalize(grime);
    }

    /**
     * Builds smooth visual intensities from component condition.
     * The renderer can use these channels for dents, wheel offsets, scratches,
     * and accumulated dirt without owning gameplay condition calculations.
     */
    public static BikeDamageVisualProfile fromCondition(BikePart part, float condition) {
        if (part == null) return PRISTINE;

        float damage = 1.0F - BikePartConditionModel.clamp(condition) / 100.0F;
        return switch (part) {
            case FRAME -> new BikeDamageVisualProfile(
                    damage * 0.70F, 0.0F, damage, damage * 0.15F);
            case FORK -> new BikeDamageVisualProfile(
                    damage * 0.85F, damage * 0.20F, damage * 0.80F, damage * 0.10F);
            case WHEELS -> new BikeDamageVisualProfile(
                    0.0F, damage * 0.95F, damage * 0.65F, damage * 0.25F);
            case BRAKES -> new BikeDamageVisualProfile(
                    0.0F, 0.0F, damage * 0.90F, damage * 0.35F);
            case DRIVETRAIN -> new BikeDamageVisualProfile(
                    0.0F, 0.0F, damage * 0.35F, damage);
        };
    }

    private static float normalize(float value) {
        if (!Float.isFinite(value)) return 0.0F;
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
