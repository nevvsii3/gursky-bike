package dev.gursky.bike.physics;

import net.minecraft.world.phys.Vec3;

/**
 * Shared deterministic physics helpers used by bike entities.
 *
 * <p>All values are simulation parameters. The server owns the authoritative
 * input state and runs the same helpers when validating rider movement.</p>
 */
public final class BikePhysics {
    private static final double VERTICAL_DAMPING = 0.98D;
    private static final double GROUND_LATERAL_GRIP = 0.16D;
    private static final double AIR_LATERAL_GRIP = 0.985D;

    private BikePhysics() {
    }

    /**
     * Applies normalized rider input to the bike's single rigid-body velocity.
     * Minecraft yaw zero points toward positive Z.
     */
    public static Vec3 applyRiderInput(
            Vec3 velocity,
            float yawDegrees,
            BikeControlInput input,
            boolean onGround,
            BikeHandlingProfile profile
    ) {
        double yaw = Math.toRadians(yawDegrees);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);

        Vec3 adjusted = velocity.add(
                forwardX * input.throttle() * profile.acceleration(),
                0.0D,
                forwardZ * input.throttle() * profile.acceleration()
        );

        double horizontalSpeed = Math.sqrt(adjusted.x * adjusted.x + adjusted.z * adjusted.z);
        if (input.braking() && horizontalSpeed > 0.0D) {
            double nextSpeed = Math.max(0.0D, horizontalSpeed - profile.braking());
            double scale = nextSpeed / horizontalSpeed;
            adjusted = new Vec3(adjusted.x * scale, adjusted.y, adjusted.z * scale);
        }

        // A bike must not retain sideways velocity like a frictionless sled.
        // Resolve velocity into the bike's forward/lateral axes and damp the
        // lateral component much harder on the ground while preserving roll.
        double forwardVelocity = adjusted.x * forwardX + adjusted.z * forwardZ;
        double lateralVelocity = adjusted.x * forwardZ - adjusted.z * forwardX;

        // Reverse riding is deliberately much slower than forward riding.
        // A BMX cannot realistically sustain the same speed backwards.
        // Both bikes share a strict 5 km/h reverse cap (0.06944 blocks/tick).
        double reverseLimit = Math.min(profile.maximumSpeed() * 0.20D, 0.06944D);
        forwardVelocity = Math.max(-reverseLimit, Math.min(profile.maximumSpeed(), forwardVelocity));

        double lateralGrip = onGround ? GROUND_LATERAL_GRIP : AIR_LATERAL_GRIP;
        Vec3 gripped = new Vec3(
                forwardX * forwardVelocity + forwardZ * lateralVelocity * lateralGrip,
                adjusted.y,
                forwardZ * forwardVelocity - forwardX * lateralVelocity * lateralGrip
        );

        return clampHorizontalSpeed(gripped, profile.maximumSpeed());
    }

    /**
     * Computes the server-authoritative steering yaw from the bike's actual
     * direction of travel. The same left/right input must reverse its yaw
     * response while the bike is moving backward.
     */
    public static float applySteeringYaw(
            float yawDegrees,
            Vec3 velocity,
            BikeControlInput input,
            boolean onGround,
            BikeHandlingProfile profile
    ) {
        double horizontalSpeedSquared = velocity.x * velocity.x + velocity.z * velocity.z;
        if (horizontalSpeedSquared <= 0.000225D || input.steering() == 0.0F) {
            return yawDegrees;
        }

        double yawRadians = Math.toRadians(yawDegrees);
        double forwardSpeed = velocity.x * -Math.sin(yawRadians)
                + velocity.z * Math.cos(yawRadians);
        double travelDirection = Math.abs(forwardSpeed) > 0.03D
                ? Math.signum(forwardSpeed)
                : Math.signum(input.throttle());
        if (travelDirection == 0.0D) {
            return yawDegrees;
        }

        double steeringAuthority = onGround ? 1.0D : profile.airControl();
        double speedFactor = Math.min(1.0D, Math.sqrt(horizontalSpeedSquared) / 0.24D);
        double turnRate = profile.steeringRate() * (0.22D + 0.78D * speedFactor);
        // Minecraft yaw decreases toward +X when facing +Z: positive steering
        // is the rider's left. Reverse travel naturally flips the response.
        return yawDegrees - (float) (input.steering()
                * turnRate * steeringAuthority * travelDirection);
    }

    public static Vec3 applyEnvironmentalForces(
            Vec3 velocity,
            boolean onGround,
            BikeHandlingProfile profile
    ) {
        Vec3 adjusted = velocity;

        if (!onGround) {
            adjusted = adjusted.add(0.0D, -profile.gravity(), 0.0D);
        } else if (adjusted.y < 0.0D) {
            adjusted = new Vec3(adjusted.x, 0.0D, adjusted.z);
        }

        double horizontalDrag = onGround ? profile.groundDrag() : profile.airDrag();
        return new Vec3(
                adjusted.x * horizontalDrag,
                adjusted.y * VERTICAL_DAMPING,
                adjusted.z * horizontalDrag
        );
    }

    /**
     * Removes only the velocity component that was actually clipped by a
     * collision. Preserving the unblocked axis lets the bike slide along walls
     * instead of losing all forward motion on a glancing impact.
     */
    public static Vec3 resolveCollisionVelocity(
            Vec3 postMoveVelocity,
            Vec3 attemptedVelocity,
            Vec3 actualDisplacement,
            boolean horizontalCollision,
            boolean verticalCollision
    ) {
        final double epsilon = 1.0E-4D;
        double x = postMoveVelocity.x;
        double y = postMoveVelocity.y;
        double z = postMoveVelocity.z;

        if (horizontalCollision) {
            if (Math.abs(actualDisplacement.x) + epsilon < Math.abs(attemptedVelocity.x)) {
                x = 0.0D;
            }
            if (Math.abs(actualDisplacement.z) + epsilon < Math.abs(attemptedVelocity.z)) {
                z = 0.0D;
            }
        }
        if (verticalCollision
                && Math.abs(actualDisplacement.y) + epsilon < Math.abs(attemptedVelocity.y)) {
            y = 0.0D;
        }
        return new Vec3(x, y, z);
    }

    public static Vec3 clampHorizontalSpeed(Vec3 velocity, double maximumSpeed) {
        double horizontalSpeedSquared = velocity.x * velocity.x + velocity.z * velocity.z;
        double maximumSpeedSquared = maximumSpeed * maximumSpeed;

        if (horizontalSpeedSquared <= maximumSpeedSquared) {
            return velocity;
        }

        double scale = maximumSpeed / Math.sqrt(horizontalSpeedSquared);
        return new Vec3(velocity.x * scale, velocity.y, velocity.z * scale);
    }
}
