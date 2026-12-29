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
        // The passenger position is the player's feet, not the pelvis. The
        // vanilla player torso extends 18 model pixels above that origin; its
        // lower edge is 1.125 blocks above the feet. Anchor that lower edge to
        // the saddle so the rider's pelvis actually contacts the seat.
        // The padded saddle crown sits 0.041 blocks above the modeled center.
        // The player's torso lower edge is 1.125 blocks above passenger feet.
        double riderHipOffset = 1.125D;
        double localY = wheelRadius + saddleY + 0.041D;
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
