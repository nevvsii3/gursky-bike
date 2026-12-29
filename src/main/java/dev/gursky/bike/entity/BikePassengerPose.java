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
        // Entity passenger coordinates are the player's feet, while the
        // vanilla PlayerRenderer places the model origin 1.5 blocks above
        // those feet. Subtract the full feet-to-model-origin distance so the
        // pelvis/torso is evaluated around the saddle instead of floating
        // above it. This offset is applied once, here, to the passenger anchor.
        double riderHipOffset = 1.50D;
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
