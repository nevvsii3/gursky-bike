package dev.gursky.bike.client.model;

import net.minecraft.world.phys.Vec3;

/**
 * Two-segment inverse kinematics for the rider's arms and legs.
 * Coordinates are in player-model pixels, with +Y pointing down and -Z pointing forward (vanilla player-model space).
 */
public final class BikeRiderIK {
    private static final double EPSILON = 1.0E-6D;

    private BikeRiderIK() {
    }

    /** Converts bike-local depth to vanilla player-model depth. */
    public static Vec3 toPlayerModelCoordinates(double x, double y, double bikeForwardDepth) {
        // Bike +Z points forward; vanilla player-model -Z points forward.
        return new Vec3(x, y, -bikeForwardDepth);
    }

    /** Forward chest lean in vanilla player-model space (forward is -Z); positive X rotation moves the upper torso toward -Z. */
    public static float forwardRiderLean(boolean dirtJump) {
        // BMX bars are high and close, so its race/street posture is a
        // moderate forward hinge. A 0.80 rad lean folded the elbows almost
        // shut and drove the head into the bar line in third-person. Dirt Jump
        // uses a more upright, longer-travel posture.
        return dirtJump ? 0.32F : 0.48F;
    }

    /** Knees bend toward the handlebar/front wheel, never behind the cranks. */
    public static Vec3 forwardKneeBendHint(double lateral) {
        return new Vec3(lateral, 0.0D, -1.0D);
    }

    /**
     * Transforms an independently rendered player part as though it were
     * attached to the torso rotating around the pelvis at (0, 12, 0).
     *
     * ModelPart applies X, then Y, then Z rotations. Its torso position is
     * already compensated by (pivot - R*pivot); adding that compensated
     * torso origin again to a separately transformed head/limb double-applies
     * the translation. Return the actual transformed skeleton point instead:
     * pivot + R(point - pivot).
     */
    public static Vec3 rotateAroundPelvis(Vec3 skeletonPoint,
                                          float xRotation, float yRotation, float zRotation) {
        if (skeletonPoint == null
                || !Double.isFinite(xRotation)
                || !Double.isFinite(yRotation)
                || !Double.isFinite(zRotation)) {
            throw new IllegalArgumentException("Invalid pelvis transform input");
        }

        double x = skeletonPoint.x;
        double y = skeletonPoint.y - 12.0D;
        double z = skeletonPoint.z;

        double cosX = Math.cos(xRotation), sinX = Math.sin(xRotation);
        double rotatedY = y * cosX - z * sinX;
        double rotatedZ = y * sinX + z * cosX;

        double cosY = Math.cos(yRotation), sinY = Math.sin(yRotation);
        double rotatedX = x * cosY + rotatedZ * sinY;
        double finalZ = -x * sinY + rotatedZ * cosY;

        double cosZ = Math.cos(zRotation), sinZ = Math.sin(zRotation);
        double finalX = rotatedX * cosZ - rotatedY * sinZ;
        double finalY = rotatedX * sinZ + rotatedY * cosZ;

        return new Vec3(finalX, 12.0D + finalY, finalZ);
    }


    public static Solution solve(Vec3 origin, Vec3 target, double upperLength,
                                 double lowerLength, Vec3 bendHint) {
        if (origin == null || target == null || bendHint == null
                || !Double.isFinite(upperLength) || !Double.isFinite(lowerLength)
                || upperLength <= 0.0D || lowerLength <= 0.0D) {
            throw new IllegalArgumentException("Invalid rider IK input");
        }

        Vec3 delta = target.subtract(origin);
        double actualDistance = delta.length();
        Vec3 direction = actualDistance > EPSILON
                ? delta.scale(1.0D / actualDistance)
                : new Vec3(0.0D, 1.0D, 0.0D);

        double minimumReach = Math.abs(upperLength - lowerLength) + 1.0E-4D;
        double maximumReach = upperLength + lowerLength - 1.0E-4D;
        double distance = Math.max(minimumReach, Math.min(maximumReach, actualDistance));
        Vec3 reachableTarget = origin.add(direction.scale(distance));

        Vec3 bend = bendHint.subtract(direction.scale(bendHint.dot(direction)));
        if (bend.lengthSqr() <= EPSILON * EPSILON) {
            Vec3 fallback = Math.abs(direction.y) < 0.9D
                    ? new Vec3(0.0D, 1.0D, 0.0D)
                    : new Vec3(1.0D, 0.0D, 0.0D);
            bend = fallback.subtract(direction.scale(fallback.dot(direction)));
        }
        bend = bend.normalize();

        double along = (upperLength * upperLength - lowerLength * lowerLength
                + distance * distance) / (2.0D * distance);
        double height = Math.sqrt(Math.max(0.0D, upperLength * upperLength - along * along));
        Vec3 joint = origin.add(direction.scale(along)).add(bend.scale(height));

        Vec3 upperDirection = joint.subtract(origin).normalize();
        Vec3 lowerDirection = reachableTarget.subtract(joint).normalize();
        return new Solution(joint, reachableTarget, upperDirection, lowerDirection,
                upperLength, lowerLength);
    }

    /** Rotation taking a model segment's local +Y axis onto the supplied direction. */
    public static Angles angles(Vec3 direction) {
        if (direction == null || direction.lengthSqr() <= EPSILON * EPSILON) {
            return new Angles(0.0F, 0.0F);
        }
        Vec3 normalized = direction.normalize();
        double horizontal = Math.sqrt(normalized.x * normalized.x + normalized.z * normalized.z);
        float pitch = (float) Math.atan2(horizontal, normalized.y);
        float yaw = (float) Math.atan2(normalized.x, normalized.z);
        return new Angles(pitch, yaw);
    }

    public record Solution(Vec3 joint, Vec3 reachableTarget,
                           Vec3 upperDirection, Vec3 lowerDirection,
                           double upperLength, double lowerLength) {
    }

    public record Angles(float pitch, float yaw) {
    }
}
