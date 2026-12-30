package dev.gursky.bike.verification;

import dev.gursky.bike.client.model.BikeAnimationState;
import dev.gursky.bike.client.model.BikeMeshBuilder;
import dev.gursky.bike.client.model.BikeRiderIK;
import dev.gursky.bike.client.model.BikeModelGeometry;
import dev.gursky.bike.entity.BikePassengerPose;
import dev.gursky.bike.entity.BikeStateSync;
import dev.gursky.bike.physics.BikeControlInput;
import dev.gursky.bike.physics.BikeBuildModel;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartConditionModel;
import dev.gursky.bike.physics.BikePartTier;
import dev.gursky.bike.physics.BikeHandlingProfile;
import dev.gursky.bike.physics.BikePhysics;
import net.minecraft.world.phys.Vec3;

/**
 * Dependency-free executable regression checks for the pure bike logic.
 * Runs as part of Gradle check; no game client or world is required.
 */
public final class BikeLogicChecks {
    private static final double EPSILON = 1.0E-6D;

    private BikeLogicChecks() {
    }

    public static void main(String[] args) {
        verifyGeometry(BikeModelGeometry.bmx(), "BMX");
        verifyGeometry(BikeModelGeometry.dirtJump(), "Dirt Jump");
        verifyHandling(BikeHandlingProfile.BMX, "BMX");
        verifyHandling(BikeHandlingProfile.DIRT_JUMP, "Dirt Jump");
        verifySteering(BikeHandlingProfile.BMX, "BMX");
        verifySteering(BikeHandlingProfile.DIRT_JUMP, "Dirt Jump");
        verifyControlInput();
        verifyCollisionResponse();
        verifyAnimation();
        verifyRiderInverseKinematics();
        verifyPassengerAnchor();
        verifyBikeStateSync();
        verifyWorkshopModels();
        System.out.println("GURSKY_BIKE logic verification passed: geometry, meshes, speed limits, braking, reverse, and animation.");
    }

    private static void verifyGeometry(BikeModelGeometry geometry, String name) {
        require(Math.abs(geometry.frontWheel().center().z()
                - geometry.rearWheel().center().z() - geometry.wheelbase()) <= 1.0E-3F,
                name + " wheelbase does not match axle spacing");
        require(Math.abs(geometry.wheelRadius() - (name.equals("BMX") ? 0.255F : 0.330F)) < 1.0E-4F,
                name + " wheel diameter does not match the real-world reference size");
        require(Math.abs(geometry.frontWheel().center().y()) < 1.0E-5F
                        && Math.abs(geometry.rearWheel().center().y()) < 1.0E-5F,
                name + " axle centers must be at the ground-plane origin before wheel-radius lift");

        require(Math.abs(geometry.frontWheelPivotZ() - geometry.frontWheel().center().z()) < 1.0E-6F
                        && Math.abs(geometry.rearWheelPivotZ() - geometry.rearWheel().center().z()) < 1.0E-6F,
                name + " wheel rotation pivots must stay on the actual axle centers");
        require(Math.abs((geometry.frontWheelPivotZ() - geometry.wheelbase() * 0.5F)
                        - geometry.wheelbase() * 0.5F) < 1.0E-5F
                        && Math.abs((geometry.rearWheelPivotZ() - geometry.wheelbase() * 0.5F)
                        + geometry.wheelbase() * 0.5F) < 1.0E-5F,
                name + " centered render transform must place both axles symmetrically");
        require(geometry.frontWheel().spokes() == 36 && geometry.rearWheel().spokes() == 36,
                name + " must have 36 spokes per wheel");
        require(hasTube(geometry, "head_tube"), name + " has no steering pivot tube");
        require(hasTube(geometry, "crank_spindle"), name + " has no crank pivot tube");
        if (geometry.wheelRadius() > 0.30F) {
            require(geometry.fork().stream().anyMatch(tube -> tube.partId().equals("fork_stanchion_left"))
                            && geometry.fork().stream().anyMatch(tube -> tube.partId().equals("fork_arch")),
                    name + " must have a modeled suspension fork with stanchions and arch");
            require(geometry.frame().stream().noneMatch(tube -> tube.partId().contains("peg")),
                    name + " Dirt Jump must not inherit BMX stunt pegs");
        } else {
            require(geometry.cockpit().stream().anyMatch(tube -> tube.partId().equals("bar_crossbar_pad")),
                    name + " BMX cockpit must include its padded crossbar");
            require(geometry.frame().stream().anyMatch(tube -> tube.partId().equals("rear_peg_left"))
                            && geometry.fork().stream().anyMatch(tube -> tube.partId().equals("front_peg_left")),
                    name + " BMX must have front and rear axle pegs");
        }
        verifyWheelClearance(geometry, name);
        verifyCrankAndTireProportions(geometry, name);
        verifyRiderReach(geometry, name);
        BikeModelGeometry.Tube saddle = geometry.seat().stream()
                .filter(tube -> tube.partId().equals("saddle")).findFirst()
                .orElseThrow(() -> new IllegalStateException(name + " saddle geometry is missing"));
        require(Math.abs(saddle.end().x() + saddle.start().x()) < 1.0E-5F
                        && Math.abs(saddle.end().z() - saddle.start().z()) > 0.18F,
                name + " saddle must be narrow across the axle and elongated along the frame");
        BikeModelGeometry.Tube leftGrip = geometry.cockpit().stream()
                .filter(tube -> tube.partId().equals("grip_left")).findFirst()
                .orElseThrow(() -> new IllegalStateException(name + " left grip is missing"));
        BikeModelGeometry.Tube rightGrip = geometry.cockpit().stream()
                .filter(tube -> tube.partId().equals("grip_right")).findFirst()
                .orElseThrow(() -> new IllegalStateException(name + " right grip is missing"));
        BikeModelGeometry.Tube barCenter = geometry.cockpit().stream()
                .filter(tube -> tube.partId().equals("handlebar_center")).findFirst()
                .orElseThrow(() -> new IllegalStateException(name + " swept handlebar is missing"));
        require(leftGrip.end().x() < 0.0F && rightGrip.end().x() > 0.0F
                        && leftGrip.end().z() < barCenter.end().z()
                        && rightGrip.end().z() < barCenter.end().z(),
                name + " swept handlebar grips must remain symmetric and backswept");

        verifyMesh(BikeMeshBuilder.buildFrame(geometry), name + " frame");
        BikeMeshBuilder.Mesh frameDetails = BikeMeshBuilder.buildFrameDetails(geometry);
        verifyMesh(frameDetails, name + " frame hardware and accents");
        verifyFrameDetailFootprint(frameDetails, name);
        verifyMesh(BikeMeshBuilder.buildBrakeCables(geometry), name + " front/rear brake cables");
        verifyMesh(BikeMeshBuilder.buildSaddle(geometry), name + " padded saddle");
        verifyMesh(BikeMeshBuilder.buildSaddleRails(geometry), name + " metallic saddle rails and clamp");
        verifyMesh(BikeMeshBuilder.buildFork(geometry), name + " fork finish");
        if (geometry.wheelRadius() > 0.30F) {
            verifyMesh(BikeMeshBuilder.buildForkStanchions(geometry), name + " polished fork stanchions");
            require(BikeMeshBuilder.buildPegs(geometry).vertexCount() == 0,
                    name + " must not render BMX axle pegs");
        } else {
            verifyMesh(BikeMeshBuilder.buildPegs(geometry), name + " polished axle pegs");
            require(BikeMeshBuilder.buildForkStanchions(geometry).vertexCount() == 0,
                    name + " rigid BMX fork must not render suspension stanchions");
        }
        verifyMesh(BikeMeshBuilder.buildCockpit(geometry), name + " cockpit finish");
        verifyMesh(BikeMeshBuilder.buildFrontEnd(geometry), name + " fork/cockpit");
        verifyMesh(BikeMeshBuilder.buildGrips(geometry), name + " rubber grips");
        verifyFrontEndGripSeparation(geometry, name);
        verifyMesh(BikeMeshBuilder.buildDrivetrain(geometry), name + " metallic crankset");
        verifyMesh(BikeMeshBuilder.buildPedals(geometry), name + " black platform pedals");
        verifyPedalPlacement(geometry, name);
        verifyMesh(BikeMeshBuilder.buildChain(geometry), name + " chain");
        verifyMesh(BikeMeshBuilder.buildWheel(geometry.frontWheel()), name + " front tire");
        verifyMesh(BikeMeshBuilder.buildWheel(geometry.rearWheel()), name + " rear tire");
        BikeMeshBuilder.Mesh frontWheelStructure = BikeMeshBuilder.buildWheelStructure(geometry.frontWheel());
        BikeMeshBuilder.Mesh rearWheelStructure = BikeMeshBuilder.buildWheelStructure(geometry.rearWheel());
        verifyMesh(frontWheelStructure, name + " front spokes/hub");
        verifyMesh(rearWheelStructure, name + " rear spokes/hub");
        verifySpokeCount(frontWheelStructure, geometry.frontWheel(), name + " front wheel");
        verifySpokeCount(rearWheelStructure, geometry.rearWheel(), name + " rear wheel");
        BikeMeshBuilder.Mesh frontRims = BikeMeshBuilder.buildWheelRims(geometry.frontWheel());
        BikeMeshBuilder.Mesh rearRims = BikeMeshBuilder.buildWheelRims(geometry.rearWheel());
        verifyMesh(frontRims, name + " front rims");
        verifyMesh(rearRims, name + " rear rims");
        verifyRimSidewallVisibility(frontRims, geometry.frontWheel(), name + " front rim");
        verifyRimSidewallVisibility(rearRims, geometry.rearWheel(), name + " rear rim");
        verifyMesh(BikeMeshBuilder.buildBrakeRotor(geometry.frontWheel()), name + " front rotor");
        verifyMesh(BikeMeshBuilder.buildBrakeRotor(geometry.rearWheel()), name + " rear rotor");
        verifyMesh(BikeMeshBuilder.buildBrakeCaliper(geometry.frontWheel()), name + " front caliper");
        verifyMesh(BikeMeshBuilder.buildBrakeCaliper(geometry.rearWheel()), name + " rear caliper");
    }

    /** Metallic rim lips must extend beyond the rubber sidewall so they are visible in-game. */
    private static void verifyRimSidewallVisibility(BikeMeshBuilder.Mesh rims,
                                                    BikeModelGeometry.Wheel wheel,
                                                    String name) {
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        for (BikeMeshBuilder.Triangle triangle : rims.triangles()) {
            for (BikeMeshBuilder.Vertex vertex : new BikeMeshBuilder.Vertex[]{
                    triangle.a(), triangle.b(), triangle.c()}) {
                minX = Math.min(minX, vertex.x());
                maxX = Math.max(maxX, vertex.x());
            }
        }
        float centerX = wheel.center().x();
        float halfTireWidth = wheel.width() * 0.5F;
        require(minX < centerX - halfTireWidth - 0.005F
                        && maxX > centerX + halfTireWidth + 0.005F,
                name + " must protrude from both tire sidewalls instead of being buried inside the rubber");
    }

    /** Ensure both black platform pedals are centered on their crank-arm ends. */
    private static void verifyPedalPlacement(BikeModelGeometry geometry, String name) {
        BikeMeshBuilder.Mesh pedals = BikeMeshBuilder.buildPedals(geometry);
        // Two capped 8-sided cylinders each produce side quads and two end caps.
        require(pedals.vertexCount() == 192,
                name + " must render exactly two independent 8-sided platform pedals");

        float expectedMinX = Float.POSITIVE_INFINITY;
        float expectedMaxX = Float.NEGATIVE_INFINITY;
        for (String crankId : new String[]{"crank_left", "crank_right"}) {
            BikeModelGeometry.Tube crank = geometry.drivetrain().stream()
                    .filter(tube -> tube.partId().equals(crankId))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(name + " is missing " + crankId));
            expectedMinX = Math.min(expectedMinX, crank.end().x() - 0.045F);
            expectedMaxX = Math.max(expectedMaxX, crank.end().x() + 0.045F);
        }

        float actualMinX = Float.POSITIVE_INFINITY;
        float actualMaxX = Float.NEGATIVE_INFINITY;
        for (BikeMeshBuilder.Triangle triangle : pedals.triangles()) {
            for (BikeMeshBuilder.Vertex vertex : new BikeMeshBuilder.Vertex[]{
                    triangle.a(), triangle.b(), triangle.c()}) {
                require(Float.isFinite(vertex.x()) && Float.isFinite(vertex.y())
                                && Float.isFinite(vertex.z()),
                        name + " platform pedal contains a non-finite vertex");
                actualMinX = Math.min(actualMinX, vertex.x());
                actualMaxX = Math.max(actualMaxX, vertex.x());
            }
        }
        require(Math.abs(actualMinX - expectedMinX) < 1.0E-4F
                        && Math.abs(actualMaxX - expectedMaxX) < 1.0E-4F,
                name + " platform pedals are not centered on both crank-arm ends");
    }

    private static void verifyFrontEndGripSeparation(BikeModelGeometry geometry, String name) {
        long gripCount = geometry.cockpit().stream()
                .filter(tube -> tube.partId().startsWith("grip_")).count();
        long cockpitTubeCount = geometry.cockpit().size() - gripCount;
        long paintedForkTubeCount = geometry.fork().stream()
                .filter(tube -> !tube.partId().startsWith("fork_stanchion_")).count();
        int expectedForkVertices = Math.toIntExact(paintedForkTubeCount * 120L);
        int expectedCockpitVertices = Math.toIntExact(cockpitTubeCount * 120L);
        int expectedFrontEndVertices = expectedForkVertices + expectedCockpitVertices;
        int expectedGripVertices = Math.toIntExact(gripCount * 120L);
        require(BikeMeshBuilder.buildFork(geometry).vertexCount() == expectedForkVertices,
                name + " fork finish mesh must contain only fork tubes");
        require(BikeMeshBuilder.buildCockpit(geometry).vertexCount() == expectedCockpitVertices,
                name + " cockpit finish mesh must exclude rubber grip sleeves");
        require(BikeMeshBuilder.buildFrontEnd(geometry).vertexCount() == expectedFrontEndVertices,
                name + " front-end mesh must not duplicate separately rendered rubber grips");
        require(BikeMeshBuilder.buildGrips(geometry).vertexCount() == expectedGripVertices,
                name + " rubber grip mesh must contain only grip sleeves");
    }

    /**
     * Ensure both bike variants place grips and pedals inside a comfortable
     * two-segment rider reach after the real passenger-seat transform.
     */
    private static void verifyRiderReach(BikeModelGeometry geometry, String name) {
        boolean dirtJump = geometry.wheelRadius() > 0.30F;
        Vec3 passenger = BikePassengerPose.calculate(Vec3.ZERO, 0.0F, 0.0F, 0.0F, dirtJump);
        Vec3 rightGrip = riderModelPoint(geometry, passenger, tubeMidpoint(geometry.cockpit(), "grip_left"));
        Vec3 leftGrip = riderModelPoint(geometry, passenger, tubeMidpoint(geometry.cockpit(), "grip_right"));
        Vec3 rightPedal = riderModelPoint(geometry, passenger, tubeEnd(geometry.drivetrain(), "crank_left"));
        Vec3 leftPedal = riderModelPoint(geometry, passenger, tubeEnd(geometry.drivetrain(), "crank_right"));
        require(rightGrip.x < 0.0D && leftGrip.x > 0.0D,
                name + " rider's right and left hands must not be crossed over the handlebar");
        require(rightGrip.distanceTo(new Vec3(-5.0D, 2.0D, 0.0D)) < 13.25D
                        && leftGrip.distanceTo(new Vec3(5.0D, 2.0D, 0.0D)) < 13.25D,
                name + " handlebar grips must remain inside a comfortable bent-arm reach");
        require(rightPedal.x < 0.0D && leftPedal.x > 0.0D,
                name + " rider's right and left feet must stay on their matching pedal sides");
        require(rightPedal.distanceTo(new Vec3(-1.9D, 12.0D, 0.0D)) < 13.25D
                        && leftPedal.distanceTo(new Vec3(1.9D, 12.0D, 0.0D)) < 13.25D,
                name + " pedals must remain inside a natural bent-leg reach");
    }

    private static Vec3 riderModelPoint(BikeModelGeometry geometry, Vec3 passenger,
                                        BikeModelGeometry.Vec3 bikePoint) {
        Vec3 world = new Vec3(bikePoint.x(),
                geometry.wheelRadius() + bikePoint.y(),
                bikePoint.z() - geometry.wheelbase() * 0.5D);
        // Simulate vanilla's additional -0.60 passenger offset, followed by
        // PlayerRenderer's +1.50 model-origin translation.
        Vec3 modelOrigin = passenger.add(0.0D, 0.90D, 0.0D);
        Vec3 delta = world.subtract(modelOrigin);
        return BikeRiderIK.toPlayerModelCoordinates(
                delta.x * 16.0D, -delta.y * 16.0D, delta.z * 16.0D);
    }

    private static BikeModelGeometry.Vec3 tubeMidpoint(
            java.util.List<BikeModelGeometry.Tube> tubes, String id) {
        BikeModelGeometry.Tube tube = tubes.stream().filter(value -> value.partId().equals(id))
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing rider target " + id));
        return new BikeModelGeometry.Vec3(
                (tube.start().x() + tube.end().x()) * 0.5F,
                (tube.start().y() + tube.end().y()) * 0.5F,
                (tube.start().z() + tube.end().z()) * 0.5F);
    }

    private static BikeModelGeometry.Vec3 tubeEnd(
            java.util.List<BikeModelGeometry.Tube> tubes, String id) {
        return tubes.stream().filter(value -> value.partId().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing rider target " + id)).end();
    }

    private static void verifyCrankAndTireProportions(BikeModelGeometry geometry, String name) {
        require(geometry.wheelWidth() >= 0.055F && geometry.wheelWidth() <= 0.070F,
                name + " tire width must match a BMX/Dirt Jump tire, not a fat-bike tire");
        BikeModelGeometry.Tube spindle = geometry.drivetrain().stream()
                .filter(tube -> tube.partId().equals("crank_spindle")).findFirst()
                .orElseThrow(() -> new IllegalStateException(name + " crank spindle is missing"));
        require(Math.abs(spindle.start().x() + spindle.end().x()) < 1.0E-5F
                        && Math.max(Math.abs(spindle.start().x()), Math.abs(spindle.end().x())) <= 0.040F,
                name + " bottom-bracket spindle must stay narrow around the frame");
        for (String crankId : new String[]{"crank_left", "crank_right"}) {
            BikeModelGeometry.Tube crank = geometry.drivetrain().stream()
                    .filter(tube -> tube.partId().equals(crankId)).findFirst()
                    .orElseThrow(() -> new IllegalStateException(name + " is missing " + crankId));
            require(Math.abs(crank.start().x() - crank.end().x()) < 1.0E-5F,
                    name + " crank arm must stay in its own pedal plane instead of flaring outward");
        }
    }

    private static void verifyWheelClearance(BikeModelGeometry geometry, String name) {
        float rearHalfWidth = geometry.rearWheel().width() * 0.5F;
        float frontHalfWidth = geometry.frontWheel().width() * 0.5F;
        for (BikeModelGeometry.Tube tube : geometry.frame()) {
            if (tube.partId().startsWith("chainstay_")) {
                float clearance = Math.abs(tube.start().x()) - rearHalfWidth - tube.radius() * 0.5F;
                require(clearance > 0.001F, name + " chainstay intersects rear tire sidewall");
            }
        }
        for (BikeModelGeometry.Tube tube : geometry.fork()) {
            if (tube.partId().startsWith("fork_")) {
                float clearance = Math.abs(tube.start().x()) - frontHalfWidth - tube.radius() * 0.65F;
                require(clearance > 0.001F, name + " fork leg intersects front tire sidewall");
            }
        }
    }

    private static boolean hasTube(BikeModelGeometry geometry, String id) {
        return geometry.frame().stream().anyMatch(tube -> tube.partId().equals(id))
                || geometry.drivetrain().stream().anyMatch(tube -> tube.partId().equals(id));
    }

    private static void verifySpokeCount(BikeMeshBuilder.Mesh mesh,
                                          BikeModelGeometry.Wheel wheel, String label) {
        // Each six-sided spoke cylinder contributes at least 72 vertices.
        // The hub contributes additional vertices, so this lower bound catches
        // accidental loss of spokes without coupling the test to hub detail.
        require(mesh.vertexCount() >= wheel.spokes() * 72,
                label + " must render every one of its " + wheel.spokes() + " crossed spokes");
        float maximumHubExtent = 0.0F;
        for (BikeMeshBuilder.Triangle triangle : mesh.triangles()) {
            for (BikeMeshBuilder.Vertex vertex : new BikeMeshBuilder.Vertex[]{
                    triangle.a(), triangle.b(), triangle.c()}) {
                maximumHubExtent = Math.max(maximumHubExtent, Math.abs(vertex.x()));
            }
        }
        require(maximumHubExtent >= wheel.width() * 0.5F + 0.015F,
                label + " hub must retain its wider axle/flange spacing independently of tire width");
    }

    private static void verifyFrameDetailFootprint(BikeMeshBuilder.Mesh mesh, String name) {
        float maximumLateralExtent = 0.0F;
        for (BikeMeshBuilder.Triangle triangle : mesh.triangles()) {
            for (BikeMeshBuilder.Vertex vertex : new BikeMeshBuilder.Vertex[]{
                    triangle.a(), triangle.b(), triangle.c()}) {
                maximumLateralExtent = Math.max(maximumLateralExtent, Math.abs(vertex.x()));
            }
        }
        require(maximumLateralExtent <= 0.050F,
                name + " headset/seat hardware must stay compact around the frame plane");
    }

    private static void verifyMesh(BikeMeshBuilder.Mesh mesh, String label) {
        require(mesh != null && !mesh.triangles().isEmpty(), label + " mesh is empty");
        for (BikeMeshBuilder.Triangle triangle : mesh.triangles()) {
            verifyVertex(triangle.a(), label);
            verifyVertex(triangle.b(), label);
            verifyVertex(triangle.c(), label);

            double abX = triangle.b().x() - triangle.a().x();
            double abY = triangle.b().y() - triangle.a().y();
            double abZ = triangle.b().z() - triangle.a().z();
            double acX = triangle.c().x() - triangle.a().x();
            double acY = triangle.c().y() - triangle.a().y();
            double acZ = triangle.c().z() - triangle.a().z();
            double faceX = abY * acZ - abZ * acY;
            double faceY = abZ * acX - abX * acZ;
            double faceZ = abX * acY - abY * acX;
            double faceLengthSquared = faceX * faceX + faceY * faceY + faceZ * faceZ;
            require(faceLengthSquared > 1.0E-12D,
                    label + " contains a degenerate triangle");

            double expectedX = triangle.a().normalX() + triangle.b().normalX() + triangle.c().normalX();
            double expectedY = triangle.a().normalY() + triangle.b().normalY() + triangle.c().normalY();
            double expectedZ = triangle.a().normalZ() + triangle.b().normalZ() + triangle.c().normalZ();
            double winding = faceX * expectedX + faceY * expectedY + faceZ * expectedZ;
            require(winding > 0.0D,
                    label + " contains a triangle with inward or inconsistent winding");
        }
    }

    private static void verifyVertex(BikeMeshBuilder.Vertex vertex, String label) {
        require(Float.isFinite(vertex.x()) && Float.isFinite(vertex.y()) && Float.isFinite(vertex.z()),
                label + " contains a non-finite vertex position");
        require(Float.isFinite(vertex.normalX()) && Float.isFinite(vertex.normalY())
                        && Float.isFinite(vertex.normalZ()),
                label + " contains a non-finite vertex normal");
        double normalLengthSquared = vertex.normalX() * vertex.normalX()
                + vertex.normalY() * vertex.normalY() + vertex.normalZ() * vertex.normalZ();
        require(normalLengthSquared > 0.90D && normalLengthSquared < 1.10D,
                label + " contains a zero-length or unnormalized vertex normal");
    }

    private static void verifyHandling(BikeHandlingProfile profile, String name) {
        Vec3 forward = Vec3.ZERO;
        BikeControlInput accelerate = new BikeControlInput(1.0F, 0.0F, false, false, false);
        for (int i = 0; i < 500; i++) {
            forward = BikePhysics.applyRiderInput(forward, 0.0F, accelerate, true, profile);
        }
        double forwardSpeed = forward.z;
        require(forwardSpeed <= profile.maximumSpeed() + EPSILON,
                name + " forward speed exceeds configured maximum");
        require(forwardSpeed >= profile.maximumSpeed() - EPSILON,
                name + " forward acceleration never reaches configured maximum");
        double expectedMaximumKmh = name.equals("BMX") ? 25.0D : 30.0D;
        require(Math.abs(profile.maximumSpeed() * 72.0D - expectedMaximumKmh) < 0.05D,
                name + " maximum speed must match the requested " + expectedMaximumKmh + " km/h cap");

        Vec3 reverse = Vec3.ZERO;
        BikeControlInput reverseInput = new BikeControlInput(-1.0F, 0.0F, false, false, false);
        for (int i = 0; i < 500; i++) {
            reverse = BikePhysics.applyRiderInput(reverse, 0.0F, reverseInput, true, profile);
        }
        double reverseLimit = Math.min(profile.maximumSpeed() * 0.20D, 0.06944D);
        require(reverseLimit * 72.0D <= 5.0D + 0.01D,
                name + " reverse speed must remain limited to approximately 5 km/h");
        require(-reverse.z <= reverseLimit + EPSILON,
                name + " reverse speed exceeds the 5 km/h cap");
        require(-reverse.z >= reverseLimit - EPSILON,
                name + " reverse acceleration never reaches its configured cap");

        Vec3 beforeBrake = new Vec3(0.0D, 0.0D, profile.maximumSpeed() * 0.75D);
        Vec3 afterBrake = BikePhysics.applyRiderInput(beforeBrake, 0.0F,
                new BikeControlInput(0.0F, 0.0F, true, false, false), true, profile);
        double beforeBrakeSpeedSquared = beforeBrake.x * beforeBrake.x + beforeBrake.z * beforeBrake.z;
        double afterBrakeSpeedSquared = afterBrake.x * afterBrake.x + afterBrake.z * afterBrake.z;
        require(afterBrakeSpeedSquared < beforeBrakeSpeedSquared,
                name + " braking does not reduce horizontal speed");
    }

    private static void verifySteering(BikeHandlingProfile profile, String name) {
        BikeControlInput left = new BikeControlInput(1.0F, 1.0F, false, false, false);
        float forwardYaw = BikePhysics.applySteeringYaw(0.0F,
                new Vec3(0.0D, 0.0D, 0.20D), left, true, profile);
        float reverseYaw = BikePhysics.applySteeringYaw(0.0F,
                new Vec3(0.0D, 0.0D, -0.20D), left, true, profile);
        require(forwardYaw < 0.0F,
                name + " left steering must rotate toward +X while moving forward");
        require(reverseYaw > 0.0F,
                name + " left steering must reverse yaw response while moving backward");

        float stoppedYaw = BikePhysics.applySteeringYaw(12.0F, Vec3.ZERO,
                left, true, profile);
        require(Math.abs(stoppedYaw - 12.0F) <= EPSILON,
                name + " steering must not rotate a stationary bike");

        float slowYaw = BikePhysics.applySteeringYaw(0.0F,
                new Vec3(0.0D, 0.0D, 0.05D), left, true, profile);
        require(Math.abs(slowYaw) < Math.abs(forwardYaw),
                name + " steering must ramp smoothly with speed");

        float airborneYaw = BikePhysics.applySteeringYaw(0.0F,
                new Vec3(0.0D, 0.0D, 0.20D), left, false, profile);
        require(Math.abs(airborneYaw) < Math.abs(forwardYaw),
                name + " airborne steering must respect reduced air control");
    }

    private static void verifyControlInput() {
        BikeControlInput clamped = new BikeControlInput(3.0F, -4.0F, false, false, false);
        require(Math.abs(clamped.throttle() - 1.0F) <= EPSILON,
                "Throttle input must be clamped to the normalized range");
        require(Math.abs(clamped.steering() + 1.0F) <= EPSILON,
                "Steering input must be clamped to the normalized range");
        BikeControlInput exclusiveTrick = new BikeControlInput(0.0F, 0.0F,
                false, true, true);
        require(exclusiveTrick.manual() && !exclusiveTrick.wheelie(),
                "Manual and wheelie controls must not be active simultaneously");
        boolean rejectedNaN = false;
        try {
            new BikeControlInput(Float.NaN, 0.0F, false, false, false);
        } catch (IllegalArgumentException expected) {
            rejectedNaN = true;
        }
        require(rejectedNaN, "Non-finite network throttle must be rejected");
    }

    private static void verifyCollisionResponse() {
        Vec3 attempted = new Vec3(0.12D, 0.0D, 0.08D);
        Vec3 glancingDisplacement = new Vec3(0.0D, 0.0D, 0.08D);
        Vec3 glancing = BikePhysics.resolveCollisionVelocity(
                attempted, attempted, glancingDisplacement, true, false);
        require(Math.abs(glancing.x) <= EPSILON && glancing.z > 0.0D,
                "A side collision must stop only the blocked axis and preserve wall sliding");

        Vec3 corner = BikePhysics.resolveCollisionVelocity(
                attempted, attempted, Vec3.ZERO, true, false);
        require(Math.abs(corner.x) <= EPSILON && Math.abs(corner.z) <= EPSILON,
                "A corner collision must stop both blocked horizontal axes");

        Vec3 falling = new Vec3(0.0D, -0.42D, 0.0D);
        Vec3 landing = BikePhysics.resolveCollisionVelocity(
                falling, falling, Vec3.ZERO, false, true);
        require(Math.abs(landing.y) <= EPSILON,
                "A vertical collision must remove the clipped vertical velocity");

        Vec3 unobstructed = BikePhysics.resolveCollisionVelocity(
                attempted, attempted, attempted, false, false);
        require(Math.abs(unobstructed.x - attempted.x) <= EPSILON
                        && Math.abs(unobstructed.z - attempted.z) <= EPSILON,
                "Collision resolution must preserve velocity when no collision occurs");
    }

    private static void verifyAnimation() {
        BikeAnimationState forward = BikeAnimationState.advance(BikeAnimationState.REST,
                0.20D, 1.0F, false, false, true, true, 0.255F);
        BikeAnimationState reverse = BikeAnimationState.advance(BikeAnimationState.REST,
                -0.20D, 1.0F, false, false, true, true, 0.34F);
        require(forward.steeringAngle() > 0.0F, "Forward left steering has the wrong sign");
        require(reverse.steeringAngle() < 0.0F, "Reverse left steering is not mirrored");
        require(BikeAnimationState.cameraYaw(0.0F, forward.steeringAngle()) < 0.0F,
                "Camera heading must follow the front wheel into a forward left turn");
        require(BikeAnimationState.cameraYaw(0.0F, reverse.steeringAngle()) > 0.0F,
                "Camera heading must mirror the handlebar direction while reversing");
        require(Math.abs(BikeAnimationState.cameraYaw(90.0F, 0.0F) - 90.0F) <= EPSILON,
                "A centered handlebar must keep the camera aligned with the chassis");
        require(forward.leanAngle() < 0.0F,
                "A forward left turn must lean the bicycle into the turn");
        require(reverse.leanAngle() > 0.0F,
                "A reverse left turn must mirror the bicycle lean into the turn");
        BikeAnimationState stopped = BikeAnimationState.advance(BikeAnimationState.REST,
                0.0D, 1.0F, false, false, false, true, 0.255F);
        require(Math.abs(stopped.leanAngle()) <= EPSILON,
                "A stationary bicycle must not lean from steering input alone");
        BikeAnimationState airborne = BikeAnimationState.advance(forward,
                0.20D, 1.0F, false, false, false, false, 0.255F);
        require(airborne.leanAngle() > forward.leanAngle(),
                "Airborne lean target must smoothly return toward neutral");
        require(signedAngleDelta(0.0F, forward.frontWheelRotation()) > 0.0F
                        && signedAngleDelta(0.0F, reverse.frontWheelRotation()) < 0.0F,
                "Wheel rotation does not follow signed travel speed");
        float wrappedHeading = BikeAnimationState.smoothHeading(179.0F, -179.0F, 0.5F);
        require(Math.abs(wrappedHeading - 180.0F) < 1.0E-3F
                        || Math.abs(wrappedHeading + 180.0F) < 1.0E-3F,
                "Camera heading smoothing must cross the 180-degree seam by the short path");
        float easedHeading = BikeAnimationState.smoothHeading(10.0F, 30.0F, 0.25F);
        require(Math.abs(easedHeading - 15.0F) < 1.0E-3F,
                "Camera heading smoothing must apply the configured response factor");
        BikeAnimationState interpolated = BikeAnimationState.interpolate(
                BikeAnimationState.REST, forward, 0.5F);
        require(interpolated.steeringAngle() > 0.0F
                        && interpolated.steeringAngle() < forward.steeringAngle(),
                "Steering interpolation is not smooth");
    }

    private static void verifyBikeStateSync() {
        float[] conditions = {91.4F, 82.6F, 73.2F, 64.8F, 55.1F};
        int[] tiers = {
                BikePartTier.SPORT.id(),
                BikePartTier.PRO.id(),
                BikePartTier.STOCK.id(),
                BikePartTier.SPORT.id(),
                BikePartTier.PRO.id()
        };
        long packed = BikeStateSync.pack(97.6F, conditions, tiers);
        require(Math.abs(BikeStateSync.overallCondition(packed) - 98.0F) <= EPSILON,
                "Synchronized overall condition must round to whole percentages");
        for (BikePart part : BikePart.values()) {
            require(Math.abs(BikeStateSync.partCondition(packed, part)
                            - Math.round(conditions[part.ordinal()])) <= EPSILON,
                    "Synchronized component condition was packed into the wrong field: " + part);
            require(BikeStateSync.partTier(packed, part).id() == tiers[part.ordinal()],
                    "Synchronized component grade was packed into the wrong field: " + part);
        }
        long pristine = BikeStateSync.pristine();
        require(Math.abs(BikeStateSync.overallCondition(pristine) - 100.0F) <= EPSILON,
                "New bikes must synchronize as fully repaired");
        for (BikePart part : BikePart.values()) {
            require(Math.abs(BikeStateSync.partCondition(pristine, part) - 100.0F) <= EPSILON
                            && BikeStateSync.partTier(pristine, part) == BikePartTier.STOCK,
                    "New bikes must synchronize pristine stock components: " + part);
        }
        float[] invalidConditions = {-10.0F, 110.0F, Float.NaN, 0.0F, 50.0F};
        long clamped = BikeStateSync.pack(Float.POSITIVE_INFINITY, invalidConditions, tiers);
        require(BikeStateSync.overallCondition(clamped) == 0.0F
                        && BikeStateSync.partCondition(clamped, BikePart.FRAME) == 0.0F
                        && BikeStateSync.partCondition(clamped, BikePart.FORK) == 100.0F,
                "Synchronized conditions must clamp out-of-range and non-finite values safely");
    }

    private static void verifyRiderInverseKinematics() {
        Vec3 forwardDepth = BikeRiderIK.toPlayerModelCoordinates(0.0D, 0.0D, 1.0D);
        require(forwardDepth.z() < 0.0D,
                "Bike forward direction must map to vanilla player-model -Z (in front of rider)");
        Vec3 rearDepth = BikeRiderIK.toPlayerModelCoordinates(0.0D, 0.0D, -1.0D);
        require(rearDepth.z() > 0.0D,
                "Bike rear direction must map to vanilla player-model +Z (behind rider)");
        require(BikeRiderIK.forwardRiderLean(false) > BikeRiderIK.forwardRiderLean(true)
                        && BikeRiderIK.forwardRiderLean(true) > 0.0F,
                "BMX posture must lean farther forward than Dirt Jump, with both riders leaning toward the handlebar");

        float bmxLean = BikeRiderIK.forwardRiderLean(false);
        Vec3 transformedHead = BikeRiderIK.rotateAroundPelvis(Vec3.ZERO, bmxLean, 0.0F, 0.0F);
        Vec3 expectedHead = new Vec3(0.0D,
                12.0D - 12.0D * Math.cos(bmxLean),
                -12.0D * Math.sin(bmxLean));
        require(transformedHead.distanceTo(expectedHead) < 1.0E-6D,
                "Rider head must rotate once around the pelvis, without applying torso pivot translation twice");

        Vec3 transformedShoulder = BikeRiderIK.rotateAroundPelvis(
                new Vec3(-5.0D, 2.0D, 0.0D), bmxLean, 0.0F, 0.0F);
        Vec3 expectedShoulder = new Vec3(-5.0D,
                12.0D - 10.0D * Math.cos(bmxLean),
                -10.0D * Math.sin(bmxLean));
        require(transformedShoulder.distanceTo(expectedShoulder) < 1.0E-6D,
                "Rider shoulder must follow the torso's pelvis-centered rotation exactly once");

        Vec3 transformedHip = BikeRiderIK.rotateAroundPelvis(
                new Vec3(-2.0D, 12.0D, 0.0D), bmxLean, 0.0F, 0.0F);
        require(transformedHip.distanceTo(new Vec3(-2.0D, 12.0D, 0.0D)) < 1.0E-6D,
                "Pelvis/hip pivot must remain fixed on the saddle while torso leans");

        // Match the current smoke-world BMX coordinates. These checks ensure
        // the rendered shoulder and hip anchors can actually reach the grips
        // and pedals after the same torso rotation that is used by PlayerModel.
        Vec3 rightSmokeGrip = new Vec3(-4.32D, 8.736D, -8.768D);
        Vec3 leftSmokeGrip = new Vec3(4.32D, 8.736D, -8.768D);
        Vec3 rightSmokePedal = new Vec3(-0.64D, 20.656D, -0.88D);
        Vec3 leftSmokePedal = new Vec3(0.64D, 15.536D, -0.88D);
        Vec3 rightSmokeShoulder = BikeRiderIK.rotateAroundPelvis(
                new Vec3(-5.0D, 2.0D, 0.0D), bmxLean, 0.0F, 0.0F);
        Vec3 leftSmokeShoulder = BikeRiderIK.rotateAroundPelvis(
                new Vec3(5.0D, 2.0D, 0.0D), bmxLean, 0.0F, 0.0F);
        double rightElbowBendDistance = rightSmokeShoulder.distanceTo(rightSmokeGrip);
        double leftElbowBendDistance = leftSmokeShoulder.distanceTo(leftSmokeGrip);
        require(rightElbowBendDistance >= 6.5D && rightElbowBendDistance <= 7.5D
                        && leftElbowBendDistance >= 6.5D && leftElbowBendDistance <= 7.5D,
                "BMX elbows must stay naturally bent toward the grips instead of folding into the chest or locking straight");
        Vec3 rightSmokeHip = BikeRiderIK.rotateAroundPelvis(
                new Vec3(-2.0D, 12.0D, 0.0D), bmxLean, 0.0F, 0.0F);
        Vec3 leftSmokeHip = BikeRiderIK.rotateAroundPelvis(
                new Vec3(2.0D, 12.0D, 0.0D), bmxLean, 0.0F, 0.0F);
        require(BikeRiderIK.solve(rightSmokeShoulder, rightSmokeGrip, 6.0D, 6.0D,
                        new Vec3(-0.65D, 0.0D, -0.75D)).reachableTarget().distanceTo(rightSmokeGrip) < 1.0E-4D
                        && BikeRiderIK.solve(leftSmokeShoulder, leftSmokeGrip, 6.0D, 6.0D,
                        new Vec3(0.65D, 0.0D, -0.75D)).reachableTarget().distanceTo(leftSmokeGrip) < 1.0E-4D,
                "Both rendered BMX shoulders must reach their grips after pelvis rotation");
        require(BikeRiderIK.solve(rightSmokeHip, rightSmokePedal, 6.0D, 6.0D,
                        BikeRiderIK.forwardKneeBendHint(-0.25D)).reachableTarget().distanceTo(rightSmokePedal) < 1.0E-4D
                        && BikeRiderIK.solve(leftSmokeHip, leftSmokePedal, 6.0D, 6.0D,
                        BikeRiderIK.forwardKneeBendHint(0.25D)).reachableTarget().distanceTo(leftSmokePedal) < 1.0E-4D,
                "Both rendered BMX hips must reach their pedals after pelvis rotation");
        Vec3 rightKneeBend = BikeRiderIK.forwardKneeBendHint(-0.25D);
        Vec3 leftKneeBend = BikeRiderIK.forwardKneeBendHint(0.25D);
        require(rightKneeBend.z() < 0.0D && leftKneeBend.z() < 0.0D
                        && rightKneeBend.x() < 0.0D && leftKneeBend.x() > 0.0D,
                "Both knees must bend forward while preserving left/right leg identity");
        Vec3 shoulder = new Vec3(-5.0D, 2.0D, 0.0D);
        Vec3 grip = new Vec3(-4.6D, 8.0D, 9.5D);
        BikeRiderIK.Solution arm = BikeRiderIK.solve(
                shoulder, grip, 6.5D, 6.5D, new Vec3(-1.0D, 0.0D, 0.15D));
        require(Math.abs(arm.joint().distanceTo(shoulder) - 6.5D) < 1.0E-4D,
                "Rider upper arm IK must preserve its segment length");
        require(Math.abs(arm.reachableTarget().distanceTo(arm.joint()) - 6.5D) < 1.0E-4D,
                "Rider forearm IK must preserve its segment length");
        require(arm.reachableTarget().distanceTo(grip) < 1.0E-4D,
                "Handlebar grip target must remain reachable without stretching");
        verifyIkAngles(arm.upperDirection(), "upper arm");
        verifyIkAngles(arm.lowerDirection(), "forearm");

        Vec3 hip = new Vec3(1.9D, 12.0D, 0.0D);
        Vec3 pedal = new Vec3(1.7D, 6.5D, -0.9D);
        BikeRiderIK.Solution leg = BikeRiderIK.solve(
                hip, pedal, 6.5D, 6.5D, BikeRiderIK.forwardKneeBendHint(0.35D));
        require(leg.reachableTarget().distanceTo(pedal) < 1.0E-4D,
                "Pedal target must remain reachable through a bent knee");
        require(leg.joint().z() < 0.0D,
                "Knee joint must bend toward the front of the bicycle, not behind the rider");
        verifyIkAngles(leg.upperDirection(), "thigh");
        verifyIkAngles(leg.lowerDirection(), "shin");

        BikeRiderIK.Solution extended = BikeRiderIK.solve(
                Vec3.ZERO, new Vec3(0.0D, 0.0D, 30.0D),
                6.5D, 6.5D, new Vec3(1.0D, 0.0D, 0.0D));
        require(Math.abs(extended.reachableTarget().length() - 12.9999D) < 1.0E-3D,
                "Unreachable rider targets must clamp to the maximum limb reach");
        BikeRiderIK.Solution collapsed = BikeRiderIK.solve(
                Vec3.ZERO, Vec3.ZERO, 6.5D, 6.5D, Vec3.ZERO);
        verifyIkAngles(collapsed.upperDirection(), "collapsed IK upper segment");
        verifyIkAngles(collapsed.lowerDirection(), "collapsed IK lower segment");
    }

    private static void verifyIkAngles(Vec3 direction, String name) {
        BikeRiderIK.Angles angles = BikeRiderIK.angles(direction);
        require(Float.isFinite(angles.pitch()) && Float.isFinite(angles.yaw()),
                name + " IK angles must stay finite");
        double horizontal = Math.sqrt(direction.x() * direction.x() + direction.z() * direction.z());
        Vec3 reconstructed = new Vec3(
                Math.sin(angles.yaw()) * Math.sin(angles.pitch()),
                Math.cos(angles.pitch()),
                Math.cos(angles.yaw()) * Math.sin(angles.pitch()));
        require(reconstructed.distanceTo(direction.normalize()) < 1.0E-4D,
                name + " IK angles must reconstruct the solved segment direction");
    }

    private static void verifyPassengerAnchor() {
        Vec3 origin = Vec3.ZERO;
        Vec3 upright = BikePassengerPose.calculate(origin, 0.0F, 0.0F, 0.0F, false);
        Vec3 leanedLeft = BikePassengerPose.calculate(origin, 0.0F, 0.0F, -0.30F, false);
        Vec3 leanedRight = BikePassengerPose.calculate(origin, 0.0F, 0.0F, 0.30F, false);
        require(Math.abs(leanedLeft.x) > 0.10D && leanedLeft.x > 0.0D,
                "A left-leaning BMX must move the rider anchor with the saddle");
        require(Math.abs(leanedRight.x) > 0.10D && leanedRight.x < 0.0D,
                "A right-leaning BMX must mirror the rider anchor");
        require(Math.abs(upright.x) <= EPSILON,
                "An upright bicycle must not add lateral rider-anchor offset");
        require(Math.abs(upright.y + 0.15D - 0.921D) <= EPSILON,
                "BMX rider pelvis (torso lower edge) must align with the saddle after vanilla passenger and renderer offsets");
        Vec3 dirtJumpSeat = BikePassengerPose.calculate(origin, 0.0F, 0.0F, 0.0F, true);
        require(Math.abs(dirtJumpSeat.y + 0.15D - 1.096D) <= EPSILON
                        && dirtJumpSeat.y > upright.y,
                "Dirt Jump pelvis must contact its taller saddle above the BMX seat");
        Vec3 turned = BikePassengerPose.calculate(origin, 90.0F, 0.0F, 0.30F, false);
        require(Math.abs(turned.z) > 0.10D,
                "Rider lean offset must rotate with the bicycle's world yaw");
        Vec3 pitched = BikePassengerPose.calculate(origin, 0.0F, 12.0F, 0.0F, false);
        require(Math.abs(pitched.z - upright.z) > 0.01D,
                "Rider anchor must follow bicycle pitch as well as lean");
    }

    private static void verifyWorkshopModels() {
        float repairedPart = BikePartConditionModel.repair(35.0F, 40.0F);
        require(Math.abs(repairedPart - 75.0F) < 1.0E-5F,
                "A component repair kit must restore 40 condition points");
        require(Math.abs(BikePartConditionModel.repair(95.0F, 40.0F) - 100.0F) < 1.0E-5F,
                "Component repairs must clamp to pristine condition");

        BikeBuildModel build = new BikeBuildModel();
        double stockSpeed = build.speedFactor();
        build.install(BikePart.WHEELS, BikePartTier.PRO);
        require(build.speedFactor() > stockSpeed,
                "A PRO wheel upgrade must improve the bicycle speed factor");
        build.install(BikePart.DRIVETRAIN, BikePartTier.SPORT);
        require(build.accelerationFactor() > 1.0D,
                "A SPORT drivetrain upgrade must improve acceleration");

        BikeBuildModel brakingBuild = new BikeBuildModel();
        brakingBuild.install(BikePart.BRAKES, BikePartTier.PRO);
        require(brakingBuild.brakingFactor() > 1.0D,
                "A PRO brake upgrade must improve braking response");

        BikeBuildModel steeringBuild = new BikeBuildModel();
        steeringBuild.install(BikePart.FRAME, BikePartTier.SPORT);
        steeringBuild.install(BikePart.WHEELS, BikePartTier.SPORT);
        require(steeringBuild.steeringFactor() > 1.0D,
                "SPORT frame and wheel upgrades must improve steering response");

        BikeBuildModel airBuild = new BikeBuildModel();
        airBuild.install(BikePart.FORK, BikePartTier.PRO);
        airBuild.install(BikePart.FRAME, BikePartTier.PRO);
        require(airBuild.airControlFactor() > 1.0D,
                "PRO fork and frame upgrades must improve airborne control");

        require(BikePartTier.PRO.durability() > BikePartTier.STOCK.durability(),
                "PRO components must have a durability advantage over stock parts");
        require(BikePartTier.fromId(-1) == BikePartTier.STOCK
                        && BikePartTier.fromId(99) == BikePartTier.STOCK,
                "Invalid saved upgrade IDs must safely fall back to stock components");
    }

    private static float signedAngleDelta(float from, float to) {
        float fullTurn = (float) (Math.PI * 2.0D);
        float delta = (to - from) % fullTurn;
        if (delta > Math.PI) delta -= fullTurn;
        if (delta < -Math.PI) delta += fullTurn;
        return delta;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException("GURSKY_BIKE verification failed: " + message);
        }
    }
}
