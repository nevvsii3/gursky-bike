package dev.gursky.bike.client.model;

import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.entity.BikeEntityTypes;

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
    private static final float BMX_WHEEL_RADIUS = 0.255F;
    private static final float PEDAL_TO_WHEEL_RATIO = 1.72F;
    private static final float MAX_STEERING_ANGLE = 0.48F;
    private static final float MAX_LEAN_ANGLE = 0.32F;
    private static final float MANUAL_PITCH = 0.16F;
    private static final float WHEELIE_PITCH = 0.30F;
    private static final float TWO_PI = (float) (Math.PI * 2.0);

    public static final BikeAnimationState REST = new BikeAnimationState(
            0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F
    );

    /**
     * Camera yaw that follows the front wheel. Minecraft yaw increases toward
     * -X from a +Z heading, while a positive model steering angle points the
     * handlebar toward +X, so the smoothed steering angle is subtracted.
     */
    public static float cameraYaw(float chassisYawDegrees, float steeringAngleRadians) {
        if (!Float.isFinite(chassisYawDegrees) || !Float.isFinite(steeringAngleRadians)) {
            return Float.isFinite(chassisYawDegrees) ? chassisYawDegrees : 0.0F;
        }
        return chassisYawDegrees - (float) Math.toDegrees(steeringAngleRadians);
    }

    /** Smooths a heading along the shortest angular path, including the 0/360 seam. */
    public static float smoothHeading(float current, float target, float factor) {
        if (!Float.isFinite(current) || !Float.isFinite(target)) {
            return Float.isFinite(current) ? current : 0.0F;
        }
        float alpha = finiteClamp(factor, 0.0F, 1.0F);
        float difference = (target - current) % 360.0F;
        if (difference > 180.0F) difference -= 360.0F;
        if (difference < -180.0F) difference += 360.0F;
        return current + difference * alpha;
    }

    /**
     * Reconstructs presentation angles for a bike whose rider input is not
     * available to this client (for example, another player's bike).
     */
    public static BikeAnimationState fromRemoteBike(BikeEntity bike, float partialTick) {
        if (bike == null) {
            return REST;
        }
        float alpha = finiteClamp(partialTick, 0.0F, 1.0F);
        float wheelRadius = bike.getType() == BikeEntityTypes.DIRT_JUMP ? 0.330F : BMX_WHEEL_RADIUS;

        double yawRadians = Math.toRadians(bike.getYRot());
        double forwardX = -Math.sin(yawRadians);
        double forwardZ = Math.cos(yawRadians);
        double signedSpeed = bike.getDeltaMovement().x * forwardX
                + bike.getDeltaMovement().z * forwardZ;
        float spin = (float) ((bike.tickCount + alpha) * signedSpeed / wheelRadius);

        float yawDelta = bike.getYRot() - bike.yRotO;
        yawDelta %= 360.0F;
        if (yawDelta > 180.0F) yawDelta -= 360.0F;
        if (yawDelta < -180.0F) yawDelta += 360.0F;

        double horizontalSpeed = Math.sqrt(
                bike.getDeltaMovement().x * bike.getDeltaMovement().x
                        + bike.getDeltaMovement().z * bike.getDeltaMovement().z);
        var handling = bike.getHandlingProfile();
        double steeringSpeedFactor = Math.min(1.0D, horizontalSpeed / 0.24D);
        double steeringAuthority = bike.onGround() ? 1.0D : handling.airControl();
        double turnRate = handling.steeringRate()
                * (0.22D + 0.78D * steeringSpeedFactor) * steeringAuthority;

        float remoteSteering = 0.0F;
        if (turnRate > 1.0E-4D && Math.abs(yawDelta) <= turnRate * 1.75D) {
            remoteSteering = clamp((float) (-yawDelta / turnRate * 0.55D), -0.55F, 0.55F);
        }
        float speedFactor = clamp((float) (Math.abs(signedSpeed) / 0.42D), 0.0F, 1.0F);
        float remoteLean = bike.onGround()
                ? -remoteSteering * (MAX_LEAN_ANGLE / 0.55F) * speedFactor
                : 0.0F;
        float interpolatedPitch = bike.xRotO + (bike.getXRot() - bike.xRotO) * alpha;
        float remotePitch = (float) Math.toRadians(interpolatedPitch);

        return new BikeAnimationState(
                spin, spin, spin * PEDAL_TO_WHEEL_RATIO,
                remoteSteering, remoteLean, remotePitch
        );
    }

    /**
     * Keep the rendered fork and rider lean tied to the authoritative chassis
     * yaw change. Local key intent can arrive one client tick before the server
     * applies it; using that intent directly makes the fork, frame and passenger
     * anchor disagree during turns. Wheel and crank phases remain client-driven.
     */
    public static BikeAnimationState alignSteeringToVehicle(
            BikeAnimationState local, BikeEntity bike, float partialTick) {
        BikeAnimationState wheelState = local == null ? REST : local;
        BikeAnimationState vehicleState = fromRemoteBike(bike, partialTick);
        return new BikeAnimationState(
                wheelState.frontWheelRotation(),
                wheelState.rearWheelRotation(),
                wheelState.crankRotation(),
                vehicleState.steeringAngle(),
                vehicleState.leanAngle(),
                vehicleState.pitchAngle()
        );
    }

    /**
     * Interpolates presentation values between the previous and current client
     * tick. Rotational channels use the shortest angular path across wraparound.
     */
    public static BikeAnimationState interpolate(
            BikeAnimationState previous,
            BikeAnimationState current,
            float partialTick
    ) {
        BikeAnimationState from = previous == null ? REST : previous;
        BikeAnimationState to = current == null ? REST : current;
        float alpha = finiteClamp(partialTick, 0.0F, 1.0F);

        return new BikeAnimationState(
                interpolateAngle(from.frontWheelRotation, to.frontWheelRotation, alpha),
                interpolateAngle(from.rearWheelRotation, to.rearWheelRotation, alpha),
                interpolateAngle(from.crankRotation, to.crankRotation, alpha),
                lerp(from.steeringAngle, to.steeringAngle, alpha),
                lerp(from.leanAngle, to.leanAngle, alpha),
                lerp(from.pitchAngle, to.pitchAngle, alpha)
        );
    }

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
        return advance(previous, horizontalSpeed, steeringInput, manual, wheelie,
                pedaling, grounded, BMX_WHEEL_RADIUS);
    }

    /**
     * Advances visual angles using the actual wheel radius of the selected bike.
     * This keeps wheel rotation visually synchronized between BMX and Dirt Jump.
     */
    public static BikeAnimationState advance(
            BikeAnimationState previous,
            double horizontalSpeed,
            float steeringInput,
            boolean manual,
            boolean wheelie,
            boolean pedaling,
            boolean grounded,
            float wheelRadius
    ) {
        BikeAnimationState current = previous == null ? REST : previous;
        float speed = finiteClamp((float) horizontalSpeed, -2.0F, 2.0F);
        float steering = finiteClamp(steeringInput, -1.0F, 1.0F);
        float safeWheelRadius = Float.isFinite(wheelRadius)
                ? clamp(wheelRadius, 0.20F, 0.60F) : BMX_WHEEL_RADIUS;

        float wheelStep = speed / safeWheelRadius;
        float frontWheel = wrapAngle(current.frontWheelRotation + wheelStep);
        float rearWheel = wrapAngle(current.rearWheelRotation + wheelStep);
        float crank = pedaling
                ? wrapAngle(current.crankRotation + wheelStep * PEDAL_TO_WHEEL_RATIO)
                : current.crankRotation;

        // The model faces +Z. While reversing, the same handlebar input
        // produces the opposite yaw response, so the fork must visually turn
        // the opposite way as well. At a standstill retain forward orientation.
        float travelSteering = speed < -0.02F ? -steering : steering;
        float steeringTarget = travelSteering * MAX_STEERING_ANGLE;
        float nextSteering = approach(current.steeringAngle, steeringTarget, 0.16F);

        float speedFactor = clamp(Math.abs(speed) / 0.42F, 0.0F, 1.0F);
        // Lean into the turn only while the tires are on the ground. Reverse
        // travel mirrors the steering axis above, so the rider and frame lean
        // into the actual direction of the turn instead of leaning outward.
        float leanTarget = grounded ? -travelSteering * MAX_LEAN_ANGLE * speedFactor : 0.0F;
        float nextLean = approach(current.leanAngle, leanTarget, 0.16F);

        // Positive X rotation tips the +Z front wheel downward; lift the nose
        // for manuals and wheelies by rotating the frame around negative X.
        float pitchTarget = wheelie ? -WHEELIE_PITCH : (manual ? -MANUAL_PITCH : 0.0F);
        float nextPitch = approach(current.pitchAngle, pitchTarget, 0.20F);

        return new BikeAnimationState(frontWheel, rearWheel, crank,
                nextSteering, nextLean, nextPitch);
    }

    private static float interpolateAngle(float from, float to, float alpha) {
        float difference = (to - from) % TWO_PI;
        if (difference > Math.PI) {
            difference -= TWO_PI;
        } else if (difference < -Math.PI) {
            difference += TWO_PI;
        }
        return wrapAngle(from + difference * alpha);
    }

    private static float lerp(float from, float to, float alpha) {
        return from + (to - from) * alpha;
    }

    private static float approach(float current, float target, float factor) {
        return current + (target - current) * factor;
    }

    private static float wrapAngle(float angle) {
        float wrapped = angle % TWO_PI;
        return wrapped < 0.0F ? wrapped + TWO_PI : wrapped;
    }

    private static float finiteClamp(float value, float min, float max) {
        return Float.isFinite(value) ? clamp(value, min, max) : 0.0F;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
