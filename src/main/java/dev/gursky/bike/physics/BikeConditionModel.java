package dev.gursky.bike.physics;

/** Deterministic wear and repair calculations for bicycle condition. */
public final class BikeConditionModel {
    private static final float MAX_DAMAGE_PER_IMPACT = 100.0F;
    private static final float REPAIR_AMOUNT = 40.0F;

    private BikeConditionModel() {}

    public static float crashDamage(double verticalImpact, double horizontalSpeed) {
        if (!Double.isFinite(verticalImpact) || !Double.isFinite(horizontalSpeed)
                || verticalImpact < 0.0D || horizontalSpeed < 0.0D) return 0.0F;
        // Landing damage grows quadratically with impact speed: small drops are
        // survivable, while large drops rapidly consume the bike's condition.
        double landingExcess = Math.max(0.0D, verticalImpact - 0.45D);
        double landingDamage = landingExcess * landingExcess * 28.0D;
        double collisionDamage = Math.max(0.0D, horizontalSpeed - 0.20D) * 55.0D;
        double damage = landingDamage + collisionDamage;
        if (damage <= 0.0D) return 0.0F;
        return (float) Math.min(MAX_DAMAGE_PER_IMPACT, Math.max(1.0D, damage));
    }

    public static float clampCondition(float condition) {
        if (!Float.isFinite(condition)) return 0.0F;
        return Math.max(0.0F, Math.min(100.0F, condition));
    }

    public static float applyDamage(float condition, float damage) {
        if (!Float.isFinite(damage) || damage <= 0.0F) return clampCondition(condition);
        float current = clampCondition(condition);
        return current - Math.min(current, damage);
    }

    /** Applies one repair kit without exceeding pristine condition. */
    public static float repair(float condition) {
        return Math.min(100.0F, clampCondition(condition) + REPAIR_AMOUNT);
    }
}
