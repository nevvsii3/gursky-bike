package dev.gursky.bike.physics;

import net.minecraft.world.phys.Vec3;

/**
 * Shared deterministic physics helpers used by bike entities.
 *
 * <p>This first slice applies environmental forces only. Rider input,
 * steering, braking and trick impulses will be layered on after the
 * server-authoritative input protocol is in place.</p>
 */
public final class BikePhysics {
    private static final double VERTICAL_DAMPING = 0.98D;

    private BikePhysics() {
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
