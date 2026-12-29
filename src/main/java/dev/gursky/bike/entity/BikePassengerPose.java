package dev.gursky.bike.entity;

import net.minecraft.world.phys.Vec3;

/**
 * Pure transform for placing a vanilla passenger's feet so their pelvis tracks
 * the bicycle saddle. Kept separate from BikeEntity so regression checks can
 * run without bootstrapping Minecraft's entity and registry singletons.
 */
public final class BikePassengerPose {
    private BikePassengerPose() {
    }

    public static Vec3 calculate(Vec3 bikePosition, float yawDegrees,
                                 float pitchDegrees, float leanAngle,
                                 boolean dirtJump) {
        double wheelRadius = dirtJump ? 0.330D : 0.255D;
        double wheelbase = dirtJump ? 1.30D : 1.12D;
        double saddleY = dirtJump ? 0.725D : 0.625D;
        double saddleZ = dirtJump ? 0.310D : 0.285D;
        // Transform the saddle/pelvis target with the bicycle first, then
        // subtract the vanilla rider's upright hip-to-feet offset in world Y.
        double riderHipOffset = 0.90D;
        double localY = wheelRadius + saddleY;
        double localZ = saddleZ - wheelbase * 0.5D;
        double pitch = Math.toRadians(pitchDegrees);
        double pitchedY = localY * Math.cos(pitch) - localZ * Math.sin(pitch);
        double pitchedZ = localY * Math.sin(pitch) + localZ * Math.cos(pitch);
        double leanedX = -pitchedY * Math.sin(leanAngle);
        double leanedY = pitchedY * Math.cos(leanAngle);
        double yaw = -Math.toRadians(yawDegrees);
        double worldX = leanedX * Math.cos(yaw) + pitchedZ * Math.sin(yaw);
        double worldZ = -leanedX * Math.sin(yaw) + pitchedZ * Math.cos(yaw);
        return bikePosition.add(worldX, leanedY - riderHipOffset, worldZ);
    }
}
