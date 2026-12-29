package dev.gursky.bike.client.model;

import java.util.List;

/**
 * Immutable, renderer-independent 3D layout for the two bike families.
 *
 * Coordinates are in model-space blocks: X is left/right, Y is up, and Z is
 * front/back. Tubes are center-line segments with a world-space radius.
 * Keeping this description independent from the renderer makes the geometry
 * reusable by the entity renderer, inventory preview, and future customization.
 */
public record BikeModelGeometry(
        float wheelbase,
        float wheelRadius,
        float wheelWidth,
        int wheelSpokes,
        List<Tube> frame,
        List<Tube> fork,
        List<Tube> cockpit,
        List<Tube> drivetrain,
        List<Tube> seat,
        Wheel frontWheel,
        Wheel rearWheel
) {
    public BikeModelGeometry {
        if (!Float.isFinite(wheelbase) || wheelbase <= 0.0F
                || !Float.isFinite(wheelRadius) || wheelRadius <= 0.0F
                || !Float.isFinite(wheelWidth) || wheelWidth <= 0.0F
                || wheelSpokes < 3) {
            throw new IllegalArgumentException("Invalid bike wheel or frame dimensions");
        }
        frame = List.copyOf(frame);
        fork = List.copyOf(fork);
        cockpit = List.copyOf(cockpit);
        drivetrain = List.copyOf(drivetrain);
        seat = List.copyOf(seat);
        if (frontWheel == null || rearWheel == null) {
            throw new IllegalArgumentException("Bike geometry must define both wheel assemblies");
        }
        float axleSpacing = frontWheel.center().z() - rearWheel.center().z();
        if (Math.abs(axleSpacing - wheelbase) > 1.0E-3F
                || Math.abs(frontWheel.radius() - wheelRadius) > 1.0E-3F
                || Math.abs(rearWheel.radius() - wheelRadius) > 1.0E-3F
                || Math.abs(frontWheel.width() - wheelWidth) > 1.0E-3F
                || Math.abs(rearWheel.width() - wheelWidth) > 1.0E-3F
                || frontWheel.spokes() != wheelSpokes
                || rearWheel.spokes() != wheelSpokes) {
            throw new IllegalArgumentException("Bike geometry wheel dimensions do not match its chassis specification");
        }
    }

    /** Compact BMX proportions: short rear triangle and responsive front end. */
    public static BikeModelGeometry bmx() {
        Vec3 rearAxle = new Vec3(0.0F, 0.0F, 0.0F);
        Vec3 frontAxle = new Vec3(0.0F, 0.0F, 1.18F);
        Vec3 bottomBracket = new Vec3(0.0F, 0.30F, 0.34F);
        Vec3 seatCluster = new Vec3(0.0F, 0.78F, 0.27F);
        Vec3 headTop = new Vec3(0.0F, 0.72F, 0.91F);
        Vec3 headBottom = new Vec3(0.0F, 0.48F, 0.88F);
        Vec3 handlebar = new Vec3(0.0F, 0.94F, 1.00F);
        Vec3 seatTip = new Vec3(0.0F, 0.91F, 0.20F);

        return new BikeModelGeometry(
                1.18F, 0.34F, 0.10F, 48,
                List.of(
                        new Tube("top_tube", seatCluster, headTop, 0.035F),
                        new Tube("down_tube", bottomBracket, headBottom, 0.040F),
                        new Tube("seat_tube", bottomBracket, seatCluster, 0.034F),
                        new Tube("chainstay_left", rearAxle.offset(-0.075F, 0.0F, 0.0F),
                                bottomBracket.offset(-0.075F, 0.0F, 0.0F), 0.018F),
                        new Tube("chainstay_right", rearAxle.offset(0.075F, 0.0F, 0.0F),
                                bottomBracket.offset(0.075F, 0.0F, 0.0F), 0.018F),
                        new Tube("seatstay_left", rearAxle.offset(-0.075F, 0.0F, 0.0F),
                                seatCluster.offset(-0.075F, 0.0F, 0.0F), 0.016F),
                        new Tube("seatstay_right", rearAxle.offset(0.075F, 0.0F, 0.0F),
                                seatCluster.offset(0.075F, 0.0F, 0.0F), 0.016F),
                        new Tube("rear_dropout_left", rearAxle.offset(-0.075F, 0.0F, 0.0F),
                                rearAxle.offset(-0.0425F, 0.0F, 0.0F), 0.025F),
                        new Tube("rear_dropout_right", rearAxle.offset(0.075F, 0.0F, 0.0F),
                                rearAxle.offset(0.0425F, 0.0F, 0.0F), 0.025F),
                        new Tube("rear_peg_left", rearAxle.offset(-0.075F, 0.0F, 0.0F),
                                rearAxle.offset(-0.23F, 0.0F, 0.0F), 0.018F),
                        new Tube("rear_peg_right", rearAxle.offset(0.075F, 0.0F, 0.0F),
                                rearAxle.offset(0.23F, 0.0F, 0.0F), 0.018F),
                        new Tube("head_tube", headBottom, headTop, 0.052F)
                ),
                List.of(
                        new Tube("fork_left", headBottom.offset(-0.075F, 0.0F, 0.0F),
                                frontAxle.offset(-0.075F, 0.0F, 0.0F), 0.022F),
                        new Tube("fork_right", headBottom.offset(0.075F, 0.0F, 0.0F),
                                frontAxle.offset(0.075F, 0.0F, 0.0F), 0.022F),
                        new Tube("front_dropout_left", frontAxle.offset(-0.075F, 0.0F, 0.0F),
                                frontAxle.offset(-0.0425F, 0.0F, 0.0F), 0.025F),
                        new Tube("front_dropout_right", frontAxle.offset(0.075F, 0.0F, 0.0F),
                                frontAxle.offset(0.0425F, 0.0F, 0.0F), 0.025F)
                ),
                List.of(
                        new Tube("handlebar", handlebar.offset(-0.34F, 0.0F, 0.0F),
                                handlebar.offset(0.34F, 0.0F, 0.0F), 0.022F),
                        new Tube("stem", headTop, handlebar, 0.035F),
                        new Tube("grip_left", handlebar.offset(-0.22F, 0.0F, 0.0F),
                                handlebar.offset(-0.36F, 0.0F, 0.0F), 0.032F),
                        new Tube("grip_right", handlebar.offset(0.22F, 0.0F, 0.0F),
                                handlebar.offset(0.36F, 0.0F, 0.0F), 0.032F),
                        new Tube("brake_lever_left", handlebar.offset(-0.22F, 0.0F, 0.0F),
                                handlebar.offset(-0.24F, -0.10F, 0.045F), 0.009F),
                        new Tube("brake_lever_right", handlebar.offset(0.22F, 0.0F, 0.0F),
                                handlebar.offset(0.24F, -0.10F, 0.045F), 0.009F)
                ),
                List.of(
                        new Tube("crank_spindle", bottomBracket.offset(-0.10F, 0.0F, 0.0F),
                                bottomBracket.offset(0.10F, 0.0F, 0.0F), 0.045F),
                        new Tube("crank_left", bottomBracket.offset(-0.11F, 0.0F, 0.0F),
                                bottomBracket.offset(-0.11F, -0.18F, 0.0F), 0.018F),
                        new Tube("crank_right", bottomBracket.offset(0.11F, 0.0F, 0.0F),
                                bottomBracket.offset(0.11F, 0.18F, 0.0F), 0.018F)
                ),
                List.of(
                        new Tube("seat_post", seatCluster, seatTip, 0.026F),
                        new Tube("saddle", seatTip.offset(-0.13F, 0.025F, -0.04F),
                                seatTip.offset(0.13F, 0.025F, -0.04F), 0.055F)
                ),
                new Wheel(frontAxle, 0.34F, 0.085F, 48),
                new Wheel(rearAxle, 0.34F, 0.085F, 48)
        );
    }

    /** Dirt-jump proportions: longer wheelbase and a taller, more stable front end. */
    public static BikeModelGeometry dirtJump() {
        Vec3 rearAxle = new Vec3(0.0F, 0.0F, 0.0F);
        Vec3 frontAxle = new Vec3(0.0F, 0.0F, 1.34F);
        Vec3 bottomBracket = new Vec3(0.0F, 0.30F, 0.40F);
        Vec3 seatCluster = new Vec3(0.0F, 0.84F, 0.30F);
        Vec3 headTop = new Vec3(0.0F, 0.83F, 1.05F);
        Vec3 headBottom = new Vec3(0.0F, 0.55F, 1.01F);
        Vec3 handlebar = new Vec3(0.0F, 1.05F, 1.14F);
        Vec3 seatTip = new Vec3(0.0F, 0.97F, 0.22F);

        return new BikeModelGeometry(
                1.34F, 0.37F, 0.105F, 48,
                List.of(
                        new Tube("top_tube", seatCluster, headTop, 0.039F),
                        new Tube("down_tube", bottomBracket, headBottom, 0.046F),
                        new Tube("seat_tube", bottomBracket, seatCluster, 0.038F),
                        new Tube("chainstay_left", rearAxle.offset(-0.078F, 0.0F, 0.0F),
                                bottomBracket.offset(-0.078F, 0.0F, 0.0F), 0.020F),
                        new Tube("chainstay_right", rearAxle.offset(0.078F, 0.0F, 0.0F),
                                bottomBracket.offset(0.078F, 0.0F, 0.0F), 0.020F),
                        new Tube("seatstay_left", rearAxle.offset(-0.078F, 0.0F, 0.0F),
                                seatCluster.offset(-0.078F, 0.0F, 0.0F), 0.018F),
                        new Tube("seatstay_right", rearAxle.offset(0.078F, 0.0F, 0.0F),
                                seatCluster.offset(0.078F, 0.0F, 0.0F), 0.018F),
                        new Tube("rear_dropout_left", rearAxle.offset(-0.078F, 0.0F, 0.0F),
                                rearAxle.offset(-0.045F, 0.0F, 0.0F), 0.027F),
                        new Tube("rear_dropout_right", rearAxle.offset(0.078F, 0.0F, 0.0F),
                                rearAxle.offset(0.045F, 0.0F, 0.0F), 0.027F),
                        new Tube("rear_peg_left", rearAxle.offset(-0.078F, 0.0F, 0.0F),
                                rearAxle.offset(-0.24F, 0.0F, 0.0F), 0.020F),
                        new Tube("rear_peg_right", rearAxle.offset(0.078F, 0.0F, 0.0F),
                                rearAxle.offset(0.24F, 0.0F, 0.0F), 0.020F),
                        new Tube("head_tube", headBottom, headTop, 0.057F)
                ),
                List.of(
                        new Tube("fork_left", headBottom.offset(-0.078F, 0.0F, 0.0F),
                                frontAxle.offset(-0.078F, 0.0F, 0.0F), 0.024F),
                        new Tube("fork_right", headBottom.offset(0.078F, 0.0F, 0.0F),
                                frontAxle.offset(0.078F, 0.0F, 0.0F), 0.024F),
                        new Tube("front_dropout_left", frontAxle.offset(-0.078F, 0.0F, 0.0F),
                                frontAxle.offset(-0.045F, 0.0F, 0.0F), 0.027F),
                        new Tube("front_dropout_right", frontAxle.offset(0.078F, 0.0F, 0.0F),
                                frontAxle.offset(0.045F, 0.0F, 0.0F), 0.027F)
                ),
                List.of(
                        new Tube("handlebar", handlebar.offset(-0.38F, 0.0F, 0.0F),
                                handlebar.offset(0.38F, 0.0F, 0.0F), 0.025F),
                        new Tube("stem", headTop, handlebar, 0.039F),
                        new Tube("grip_left", handlebar.offset(-0.25F, 0.0F, 0.0F),
                                handlebar.offset(-0.40F, 0.0F, 0.0F), 0.035F),
                        new Tube("grip_right", handlebar.offset(0.25F, 0.0F, 0.0F),
                                handlebar.offset(0.40F, 0.0F, 0.0F), 0.035F),
                        new Tube("brake_lever_left", handlebar.offset(-0.25F, 0.0F, 0.0F),
                                handlebar.offset(-0.27F, -0.11F, 0.05F), 0.010F),
                        new Tube("brake_lever_right", handlebar.offset(0.25F, 0.0F, 0.0F),
                                handlebar.offset(0.27F, -0.11F, 0.05F), 0.010F)
                ),
                List.of(
                        new Tube("crank_spindle", bottomBracket.offset(-0.11F, 0.0F, 0.0F),
                                bottomBracket.offset(0.11F, 0.0F, 0.0F), 0.048F),
                        new Tube("crank_left", bottomBracket.offset(-0.12F, 0.0F, 0.0F),
                                bottomBracket.offset(-0.12F, -0.19F, 0.0F), 0.020F),
                        new Tube("crank_right", bottomBracket.offset(0.12F, 0.0F, 0.0F),
                                bottomBracket.offset(0.12F, 0.19F, 0.0F), 0.020F)
                ),
                List.of(
                        new Tube("seat_post", seatCluster, seatTip, 0.028F),
                        new Tube("saddle", seatTip.offset(-0.15F, 0.025F, -0.045F),
                                seatTip.offset(0.15F, 0.025F, -0.045F), 0.060F)
                ),
                new Wheel(frontAxle, 0.37F, 0.09F, 48),
                new Wheel(rearAxle, 0.37F, 0.09F, 48)
        );
    }

    public record Vec3(float x, float y, float z) {
        public Vec3 offset(float x, float y, float z) {
            return new Vec3(this.x + x, this.y + y, this.z + z);
        }
    }

    /** A cylindrical tube between two model-space points. */
    public record Tube(String partId, Vec3 start, Vec3 end, float radius) {
        public Tube {
            if (partId == null || partId.isBlank() || start == null || end == null
                    || !Float.isFinite(radius) || radius <= 0.0F) {
                throw new IllegalArgumentException("Invalid bike tube");
            }
        }

        private Tube shiftLongitudinal(float startZ, float endZ) {
            return new Tube(partId,
                    start.offset(0.0F, 0.0F, startZ),
                    end.offset(0.0F, 0.0F, endZ),
                    radius);
        }
    }

    /** Wheel dimensions and spoke layout, ready for procedural mesh generation. */
    public record Wheel(Vec3 center, float radius, float width, int spokes) {
        public Wheel {
            if (center == null || !Float.isFinite(radius) || radius <= 0.0F
                    || !Float.isFinite(width) || width <= 0.0F || spokes < 3) {
                throw new IllegalArgumentException("Invalid bike wheel");
            }
        }
    }
}
