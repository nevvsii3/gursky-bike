package dev.gursky.bike.physics;

/** Normalized rider controls supplied by the authoritative server input handler. */
public record BikeControlInput(float throttle, float steering, boolean braking,
                               boolean manual, boolean wheelie) {
    public static final BikeControlInput NEUTRAL =
            new BikeControlInput(0.0F, 0.0F, false, false, false);

    public BikeControlInput {
        if (!Float.isFinite(throttle) || !Float.isFinite(steering)) {
            throw new IllegalArgumentException("Bike control values must be finite");
        }
        throttle = clamp(throttle);
        steering = clamp(steering);
        if (manual && wheelie) {
            wheelie = false;
        }
    }

    private static float clamp(float value) {
        return Math.max(-1.0F, Math.min(1.0F, value));
    }
}
