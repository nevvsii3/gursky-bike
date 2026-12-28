package dev.gursky.bike.physics;

/**
 * Normalized rider controls supplied by the authoritative server input handler.
 *
 * @param throttle forward/backward input in the range [-1, 1]
 * @param steering left/right input in the range [-1, 1]
 * @param braking whether the rider is holding the brake
 */
public record BikeControlInput(float throttle, float steering, boolean braking) {
    public static final BikeControlInput NEUTRAL = new BikeControlInput(0.0F, 0.0F, false);

    public BikeControlInput {
        if (!Float.isFinite(throttle) || !Float.isFinite(steering)) {
            throw new IllegalArgumentException("Bike control values must be finite");
        }
        throttle = clamp(throttle);
        steering = clamp(steering);
    }

    private static float clamp(float value) {
        return Math.max(-1.0F, Math.min(1.0F, value));
    }
}
