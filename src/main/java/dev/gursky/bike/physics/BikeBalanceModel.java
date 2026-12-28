package dev.gursky.bike.physics;

/** Deterministic balance meter for sustained manuals and wheelies. */
public final class BikeBalanceModel {
    private static final float MIN_BALANCE = 0.0F;
    private static final float MAX_BALANCE = 1.0F;
    private static final float TRICK_DRAIN = 0.0045F;
    private static final float COUNTER_STEER_RECOVERY = 0.010F;
    private static final float IDLE_RECOVERY = 0.012F;

    private BikeBalanceModel() {
    }

    /**
     * Advances balance by one server tick. Steering is treated as counter-steer
     * input; higher speed slightly increases the drain while holding a trick.
     */
    public static float tick(float current, boolean holdingTrick,
                             float steering, double horizontalSpeed) {
        if (!Float.isFinite(current) || !Float.isFinite(steering)
                || !Double.isFinite(horizontalSpeed)) {
            return MIN_BALANCE;
        }

        float balance = clamp(current);
        if (!holdingTrick) {
            return clamp(balance + IDLE_RECOVERY);
        }

        float speedFactor = (float) Math.min(1.8D, 1.0D + Math.max(0.0D, horizontalSpeed) * 0.8D);
        float drain = TRICK_DRAIN * speedFactor;
        float recovery = Math.abs(clampAxis(steering)) * COUNTER_STEER_RECOVERY;
        return clamp(balance - drain + recovery);
    }

    public static boolean canHoldTrick(float balance) {
        return Float.isFinite(balance) && balance > 0.08F;
    }

    private static float clampAxis(float value) {
        return Math.max(-1.0F, Math.min(1.0F, value));
    }

    private static float clamp(float value) {
        return Math.max(MIN_BALANCE, Math.min(MAX_BALANCE, value));
    }
}
