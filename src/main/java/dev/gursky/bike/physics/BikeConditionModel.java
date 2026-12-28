package dev.gursky.bike.physics;

/** Deterministic wear calculation for hard bicycle impacts. */
public final class BikeConditionModel {
    private static final float MAX_DAMAGE_PER_IMPACT = 35.0F;

    private BikeConditionModel() {
    }

    /**
     * Returns condition points lost from an impact. Inputs are absolute impact
     * velocity and horizontal speed in blocks per tick.
     */
    public static float crashDamage(double verticalImpact, double horizontalSpeed) {
        if (!Double.isFinite(verticalImpact) || !Double.isFinite(horizontalSpeed)
                || verticalImpact < 0.0D || horizontalSpeed < 0.0D) {
            return 0.0F;
        }

        double landingDamage = Math.max(0.0D, verticalImpact - 0.45D) * 38.0D;
        double collisionDamage = Math.max(0.0D, horizontalSpeed - 0.20D) * 85.0D;
        double damage = landingDamage + collisionDamage;
        if (damage <= 0.0D) {
            return 0.0F;
        }
        return (float) Math.min(MAX_DAMAGE_PER_IMPACT, Math.max(1.0D, damage));
    }

    /** Clamps condition to the supported 0..100 range. */
    public static float clampCondition(float condition) {
        if (!Float.isFinite(condition)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(100.0F, condition));
    }

    /** Applies damage to the current condition value. */
    public static float applyDamage(float condition, float damage) {
        if (!Float.isFinite(damage) || damage <= 0.0F) {
            return clampCondition(condition);
        }
        return clampCondition(condition) - Math.min(clampCondition(condition), damage);
    }
}
