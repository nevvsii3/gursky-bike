package dev.gursky.bike.physics;

/**
 * Tunable handling parameters for a bike class.
 *
 * <p>Values are simulation parameters, not graphics settings. Keep profiles
 * deterministic so the server can validate the same motion rules.</p>
 */
public record BikeHandlingProfile(
        double gravity,
        double airDrag,
        double groundDrag,
        double maximumSpeed,
        double acceleration,
        double braking,
        double steeringRate,
        double airControl
) {
    public static final BikeHandlingProfile BMX = new BikeHandlingProfile(
            0.08D, 0.99D, 0.965D, 0.28D, 0.010D, 0.026D, 3.2D, 0.35D
    );

    public static final BikeHandlingProfile DIRT_JUMP = new BikeHandlingProfile(
            0.08D, 0.992D, 0.972D, 0.36D, 0.012D, 0.024D, 2.4D, 0.28D
    );

    public BikeHandlingProfile {
        if (gravity < 0.0D || airDrag < 0.0D || airDrag > 1.0D
                || groundDrag < 0.0D || groundDrag > 1.0D
                || maximumSpeed <= 0.0D || acceleration < 0.0D
                || braking < 0.0D || steeringRate < 0.0D
                || airControl < 0.0D || airControl > 1.0D) {
            throw new IllegalArgumentException("Invalid bike handling profile");
        }
    }
}
