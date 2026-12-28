package dev.gursky.bike.client.model;

/**
 * Smooth client-side presentation state for a bicycle.
 *
 * This class deliberately contains no Minecraft renderer or world mutations:
 * it converts already-simulated motion and rider intent into angles that an
 * entity renderer can consume. It must never be used as authoritative physics.
 */
public record BikeAnimationState(
        float frontWheelRotation,
        float rearWheelRotation,
        float crankRotation,
        float steeringAngle,
        float leanAngle,
        float pitchAngle
) {
    private static final float BMX_WHEEL_RADIUS = 0.34F;
    private static final float PEDAL_TO_WHEEL_RATIO = 1.72F;
    private static final float MAX_STEERING_ANGLE = 0.55F;
    private static final float MAX_LEAN_ANGLE = 0.32F;
    private static final float MANUAL_PITCH = 0.16F;
    private static final float WHEELIE_PITCH = 0.30F;

    public static final BikeAnimationState REST = new BikeAnimationState(
            0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F
    );

    /**
     * Advances visual angles by one client tick.
     *
     * @param horizontalSpeed horizontal displacement per tick, in blocks
     * @param steeringInput normalized steering axis in [-1, 1]
     */
    public static BikeAnimationState advance(
            BikeAnimationState previous,
            double horizontalSpeed,
            float steeringInput,
            boolean manual,
            boolean wheelie,
            boolean pedaling,
            boolean grounded
    ) {
        BikeAnimationState current = previous == null ? REST : previous;
        float speed = finiteClamp((float) horizontalSpeed, 0.0F, 2.0F);
        float steering = finiteClamp(steeringInput, -1.0F, 1.0F);

        float wheelStep = speed / BMX_WHEEL_RADIUS;
        float frontWheel = wrapAngle(current.frontWheelRotation + wheelStep);
        float rearWheel = wrapAngle(current.rearWheelRotation + wheelStep);
        float crank = pedaling
                ? wrapAngle(current.crankRotation + wheelStep * PEDAL_TO_WHEEL_RATIO)
                : current.crankRotation;

        float steeringTarget = steering * MAX_STEERING_ANGLE;
        float nextSteering = approach(current.steeringAngle, steeringTarget, 0.28F);

        float speedFactor = clamp(speed / 0.42F, 0.0F, 1.0F);
        float leanTarget = grounded ? -steering * MAX_LEAN_ANGLE * speedFactor : 0.0F;
        float nextLean = approach(current.leanAngle, leanTarget, 0.16F);

        float pitchTarget = wheelie ? WHEELIE_PITCH : (manual ? MANUAL_PITCH : 0.0F);
        float nextPitch = approach(current.pitchAngle, pitchTarget, 0.20F);

        return new BikeAnimationState(frontWheel, rearWheel, crank,
                nextSteering, nextLean, nextPitch);
    }

    private static float approach(float current, float target, float factor) {
        return current + (target - current) * factor;
    }

    private static float wrapAngle(float angle) {
        float wrapped = angle % ((float) (Math.PI * 2.0));
        return wrapped < 0.0F ? wrapped + (float) (Math.PI * 2.0) : wrapped;
    }

    private static float finiteClamp(float value, float min, float max) {
        return Float.isFinite(value) ? clamp(value, min, max) : 0.0F;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
