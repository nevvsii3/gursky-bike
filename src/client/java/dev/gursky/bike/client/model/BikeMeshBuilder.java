package dev.gursky.bike.client.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds triangle meshes from the renderer-independent bike layout.
 *
 * The returned triangles are deliberately independent from Minecraft's
 * VertexConsumer API. A client renderer can stream these vertices into the
 * active render pipeline without putting rendering classes in common code.
 */
public final class BikeMeshBuilder {
    private static final int TUBE_SIDES = 10;
    private static final int TIRE_SEGMENTS = 48;
    private static final int TIRE_CROSS_SECTION = 8;
    private static final int TREAD_SEGMENTS = 64;

    private BikeMeshBuilder() {
    }

    public static Mesh build(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.frame());
        addTubes(triangles, geometry.fork());
        addTubes(triangles, geometry.cockpit());
        triangles.addAll(buildDrivetrain(geometry).triangles());
        triangles.addAll(buildChain(geometry).triangles());
        addTubes(triangles, geometry.seat());
        addTire(triangles, geometry.frontWheel());
        addTire(triangles, geometry.rearWheel());
        addWheelStructure(triangles, geometry.frontWheel());
        addWheelStructure(triangles, geometry.rearWheel());
        return new Mesh(triangles);
    }

    /** Static chassis geometry, excluding independently animated wheels. */
    public static Mesh buildFrame(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.frame().stream()
                .filter(tube -> !tube.partId().contains("peg")).toList());
        addTubes(triangles, geometry.seat().stream()
                .filter(tube -> !tube.partId().equals("saddle")).toList());
        return new Mesh(triangles);
    }

    /** Small visible frame details: headset rings, seat clamp and drive-side frame accents. */
    public static Mesh buildFrameDetails(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        BikeModelGeometry.Tube head = findGeometryTube(geometry, "head_tube");
        BikeModelGeometry.Tube top = findGeometryTube(geometry, "top_tube");
        BikeModelGeometry.Tube down = findGeometryTube(geometry, "down_tube");
        BikeModelGeometry.Tube seatPost = findGeometryTube(geometry, "seat_post");

        Vector headTop = vector(head.end());
        Vector headBottom = vector(head.start());
        Vector topStart = vector(top.start());
        Vector topEnd = vector(top.end());
        Vector downStart = vector(down.start());
        Vector downEnd = vector(down.end());

        // Headset cups follow the actual head-tube axis. The previous version
        // made two huge transverse washers across the frame, which looked like
        // detached discs instead of compact bicycle headset hardware.
        Vector headAxis = headTop.subtract(headBottom).normalized();
        float headsetRadius = geometry.wheelRadius() > 0.30F ? 0.034F : 0.030F;
        Vector upperCupEnd = headTop.add(headAxis.scale(0.018F));
        Vector lowerCupStart = headBottom.subtract(headAxis.scale(0.018F));
        addCylinder(triangles,
                new BikeModelGeometry.Vec3(headTop.x(), headTop.y(), headTop.z()),
                new BikeModelGeometry.Vec3(upperCupEnd.x(), upperCupEnd.y(), upperCupEnd.z()),
                headsetRadius, 12);
        addCylinder(triangles,
                new BikeModelGeometry.Vec3(lowerCupStart.x(), lowerCupStart.y(), lowerCupStart.z()),
                new BikeModelGeometry.Vec3(headBottom.x(), headBottom.y(), headBottom.z()),
                headsetRadius, 12);

        // A single narrow collar wraps the seat post near the seat cluster.
        // Its axis follows the post rather than crossing the bicycle laterally.
        Vector seatPostStart = vector(seatPost.start());
        Vector seatPostEnd = vector(seatPost.end());
        Vector seatPostAxis = seatPostEnd.subtract(seatPostStart).normalized();
        Vector seatCollarStart = seatPostStart.add(seatPostAxis.scale(0.010F));
        Vector seatCollarEnd = seatPostStart.add(seatPostAxis.scale(0.028F));
        addCylinder(triangles,
                new BikeModelGeometry.Vec3(seatCollarStart.x(), seatCollarStart.y(), seatCollarStart.z()),
                new BikeModelGeometry.Vec3(seatCollarEnd.x(), seatCollarEnd.y(), seatCollarEnd.z()),
                0.023F, 10);

        // Painted pinstripes sit on both sides of the top and down tubes.
        // They are separate geometry/materials, not flat overlays that vanish
        // when the bike is viewed from the opposite side.
        for (float side : new float[]{-1.0F, 1.0F}) {
            addCylinder(triangles,
                    new BikeModelGeometry.Vec3(side * 0.020F,
                            topStart.y() + (topEnd.y() - topStart.y()) * 0.28F,
                            topStart.z() + (topEnd.z() - topStart.z()) * 0.28F),
                    new BikeModelGeometry.Vec3(side * 0.020F,
                            topStart.y() + (topEnd.y() - topStart.y()) * 0.78F,
                            topStart.z() + (topEnd.z() - topStart.z()) * 0.78F),
                    0.006F, 6);
            addCylinder(triangles,
                    new BikeModelGeometry.Vec3(side * 0.025F,
                            downStart.y() + (downEnd.y() - downStart.y()) * 0.20F,
                            downStart.z() + (downEnd.z() - downStart.z()) * 0.20F),
                    new BikeModelGeometry.Vec3(side * 0.025F,
                            downStart.y() + (downEnd.y() - downStart.y()) * 0.76F,
                            downStart.z() + (downEnd.z() - downStart.z()) * 0.76F),
                    0.007F, 6);
        }

        // Welded head-tube gussets give the two frame variants a solid,
        // manufactured silhouette instead of a collection of floating rods.
        boolean dirtJump = geometry.wheelRadius() > 0.30F;
        float gussetX = dirtJump ? 0.034F : 0.031F;
        BikeModelGeometry.Vec3 gussetTop = new BikeModelGeometry.Vec3(
                0.0F, headTop.y() - 0.055F, headTop.z() - 0.045F);
        BikeModelGeometry.Vec3 gussetNeck = new BikeModelGeometry.Vec3(
                0.0F, headBottom.y() + 0.035F, headBottom.z() - 0.045F);
        BikeModelGeometry.Vec3 gussetDown = new BikeModelGeometry.Vec3(
                0.0F, downStart.y() + (downEnd.y() - downStart.y()) * 0.38F,
                downStart.z() + (downEnd.z() - downStart.z()) * 0.38F);
        for (float side : new float[]{-1.0F, 1.0F}) {
            addTrianglePlate(triangles, gussetX * side,
                    gussetTop, gussetNeck, gussetDown, side);
        }

        return new Mesh(triangles);
    }

    /** Flexible front and rear brake-hose runs, modeled as fine segmented cylinders. */
    public static Mesh buildBrakeCables(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        BikeModelGeometry.Tube head = findGeometryTube(geometry, "head_tube");
        BikeModelGeometry.Tube leftLever = findGeometryTube(geometry, "brake_lever_left");
        BikeModelGeometry.Tube rightLever = findGeometryTube(geometry, "brake_lever_right");
        BikeModelGeometry.Tube seatPost = findGeometryTube(geometry, "seat_post");
        Vector headTop = vector(head.end());
        Vector rearCenter = vector(geometry.rearWheel().center());
        Vector frontCenter = vector(geometry.frontWheel().center());
        Vector rearLever = vector(leftLever.end());
        Vector frontLever = vector(rightLever.end());
        Vector seatTop = vector(seatPost.start());

        // Rear hose follows the top tube/seat cluster before dropping to the
        // rear brake. The front hose loops from the lever around the head tube
        // to the fork-mounted caliper.
        BikeModelGeometry.Vec3 rearA = new BikeModelGeometry.Vec3(
                rearLever.x(), headTop.y() + 0.045F, headTop.z() - 0.10F);
        BikeModelGeometry.Vec3 rearB = new BikeModelGeometry.Vec3(
                0.055F, seatTop.y() + 0.015F, seatTop.z() + 0.015F);
        BikeModelGeometry.Vec3 rearC = new BikeModelGeometry.Vec3(
                -geometry.rearWheel().width() * 0.82F,
                rearCenter.y() + geometry.rearWheel().radius() * 0.52F,
                rearCenter.z() + 0.045F);
        addCylinder(triangles, leftLever.end(), rearA, 0.0045F, 6);
        addCylinder(triangles, rearA, rearB, 0.0045F, 6);
        addCylinder(triangles, rearB, rearC, 0.0045F, 6);

        BikeModelGeometry.Vec3 frontA = new BikeModelGeometry.Vec3(
                frontLever.x(), headTop.y() + 0.055F, headTop.z() + 0.035F);
        BikeModelGeometry.Vec3 frontB = new BikeModelGeometry.Vec3(
                0.075F, headTop.y() - 0.12F, headTop.z() + 0.055F);
        BikeModelGeometry.Vec3 frontC = new BikeModelGeometry.Vec3(
                geometry.frontWheel().width() * 0.82F,
                frontCenter.y() + geometry.frontWheel().radius() * 0.52F,
                frontCenter.z() - 0.045F);
        addCylinder(triangles, rightLever.end(), frontA, 0.0045F, 6);
        addCylinder(triangles, frontA, frontB, 0.0045F, 6);
        addCylinder(triangles, frontB, frontC, 0.0045F, 6);
        return new Mesh(triangles);
    }

    /** Padded saddle shell, separate from the painted metal chassis. */
    public static Mesh buildSaddle(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        BikeModelGeometry.Tube saddle = geometry.seat().stream()
                .filter(tube -> tube.partId().equals("saddle"))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Missing saddle"));
        Vector center = midpoint(saddle);
        boolean dirtJump = geometry.wheelRadius() > 0.30F;
        // A bicycle saddle is narrow across the frame and long front-to-back.
        addEllipsoid(triangles, center,
                dirtJump ? 0.088F : 0.083F, 0.041F,
                dirtJump ? 0.170F : 0.145F);
        return new Mesh(triangles);
    }

    /** Exposed metal saddle rails and seat-post clamp, rendered separately. */
    public static Mesh buildSaddleRails(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        BikeModelGeometry.Tube saddle = geometry.seat().stream()
                .filter(tube -> tube.partId().equals("saddle"))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Missing saddle"));
        Vector center = midpoint(saddle);
        boolean dirtJump = geometry.wheelRadius() > 0.30F;
        float railHalfWidth = dirtJump ? 0.028F : 0.025F;
        float railY = center.y() - 0.035F;
        float railRearZ = center.z() - (dirtJump ? 0.115F : 0.100F);
        float railFrontZ = center.z() + (dirtJump ? 0.095F : 0.080F);
        for (float side : new float[]{-1.0F, 1.0F}) {
            addCylinder(triangles,
                    new BikeModelGeometry.Vec3(side * railHalfWidth, railY, railRearZ),
                    new BikeModelGeometry.Vec3(side * railHalfWidth, railY, railFrontZ),
                    0.0055F, 6);
        }
        BikeModelGeometry.Tube seatPost = findGeometryTube(geometry, "seat_post");
        addCylinder(triangles, seatPost.end(),
                new BikeModelGeometry.Vec3(0.0F, railY - 0.004F, center.z()),
                0.010F, 8);
        addCylinder(triangles,
                new BikeModelGeometry.Vec3(-railHalfWidth, railY, center.z()),
                new BikeModelGeometry.Vec3(railHalfWidth, railY, center.z()),
                0.006F, 8);
        return new Mesh(triangles);
    }

    /** Fork lowers, crown and dropouts; suspension stanchions use polished metal. */
    public static Mesh buildFork(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.fork().stream()
                .filter(tube -> !tube.partId().startsWith("fork_stanchion_")).toList());
        return new Mesh(triangles);
    }

    /** Polished upper stanchions visible above the Dirt Jump fork lowers. */
    public static Mesh buildForkStanchions(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.fork().stream()
                .filter(tube -> tube.partId().startsWith("fork_stanchion_")).toList());
        return new Mesh(triangles);
    }

    /** Metallic BMX axle pegs, deliberately separate from the painted frame. */
    public static Mesh buildPegs(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        List<BikeModelGeometry.Tube> pegs = new ArrayList<>();
        geometry.frame().stream().filter(tube -> tube.partId().contains("peg")).forEach(pegs::add);
        geometry.fork().stream().filter(tube -> tube.partId().contains("peg")).forEach(pegs::add);
        addTubes(triangles, pegs);
        return new Mesh(triangles);
    }

    /** Stem, handlebar and brake levers, excluding independently colored grips. */
    public static Mesh buildCockpit(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.cockpit().stream()
                .filter(tube -> !tube.partId().startsWith("grip_")).toList());
        return new Mesh(triangles);
    }

    /** Steering assembly compatibility mesh, excluding separately rendered grips. */
    public static Mesh buildFrontEnd(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        triangles.addAll(buildFork(geometry).triangles());
        triangles.addAll(buildCockpit(geometry).triangles());
        return new Mesh(triangles);
    }

    /** Rubber grip sleeves, rendered as a separate non-metal material. */
    public static Mesh buildGrips(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.cockpit().stream()
                .filter(tube -> tube.partId().startsWith("grip_")).toList());
        return new Mesh(triangles);
    }

    /** Independently animated crank arms, spindle and chainring. */
    public static Mesh buildDrivetrain(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        addTubes(triangles, geometry.drivetrain());
        // Derive the chainring from this bike's crank spindle. BMX and Dirt
        // Jump have different bottom-bracket positions, so fixed coordinates
        // make the Dirt Jump chainring visibly miss the crank.
        BikeModelGeometry.Tube spindle = findTube(geometry, "crank_spindle");
        Vector crankCenter = midpoint(spindle);
        float chainLine = geometry.wheelRadius() > 0.30F ? 0.060F : 0.055F;
        addCylinder(triangles,
                new BikeModelGeometry.Vec3(chainLine - 0.010F, crankCenter.y(), crankCenter.z()),
                new BikeModelGeometry.Vec3(chainLine, crankCenter.y(), crankCenter.z()),
                0.022F, 10);
        addSprocket(triangles, crankCenter, 0.115F, chainLine);
        return new Mesh(triangles);
    }

    /** Platform pedal bodies, separated for a realistic black composite finish. */
    public static Mesh buildPedals(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        for (String crankId : new String[]{"crank_left", "crank_right"}) {
            BikeModelGeometry.Tube crank = geometry.drivetrain().stream()
                    .filter(tube -> tube.partId().equals(crankId)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Missing " + crankId));
            Vector pedalCenter = vector(crank.end());
            addCylinder(triangles,
                    new BikeModelGeometry.Vec3(pedalCenter.x() - 0.045F, pedalCenter.y(), pedalCenter.z()),
                    new BikeModelGeometry.Vec3(pedalCenter.x() + 0.045F, pedalCenter.y(), pedalCenter.z()),
                    0.024F, 8);
        }
        return new Mesh(triangles);
    }

    /** Static chain runs and rear driver sprockets, attached to the frame/hub. */
    public static Mesh buildChain(BikeModelGeometry geometry) {
        List<Triangle> triangles = new ArrayList<>();
        BikeModelGeometry.Tube spindle = findTube(geometry, "crank_spindle");
        Vector crankCenter = midpoint(spindle);
        Vector rearCenter = vector(geometry.rearWheel().center());
        // A bicycle has one chain line, on the drivetrain side. Keep it aligned
        // with the chainring offset used by buildDrivetrain(), not on both hubs.
        float chainSideOffset = geometry.wheelRadius() > 0.30F ? 0.060F : 0.055F;
        float rearRadius = 0.072F;
        float frontRadius = 0.115F;
        float centerY = crankCenter.y() - rearCenter.y();
        float centerZ = crankCenter.z() - rearCenter.z();
        float centerDistance = (float) Math.sqrt(centerY * centerY + centerZ * centerZ);
        if (centerDistance > Math.abs(frontRadius - rearRadius) + 1.0E-4F) {
            float alongY = centerY / centerDistance;
            float alongZ = centerZ / centerDistance;
            float alongComponent = (rearRadius - frontRadius) / centerDistance;
            float perpendicularComponent = (float) Math.sqrt(
                    Math.max(0.0F, 1.0F - alongComponent * alongComponent));
            for (float sign : new float[]{-1.0F, 1.0F}) {
                float normalY = alongY * alongComponent - sign * alongZ * perpendicularComponent;
                float normalZ = alongZ * alongComponent + sign * alongY * perpendicularComponent;
                BikeModelGeometry.Vec3 rearTangent = new BikeModelGeometry.Vec3(
                        chainSideOffset,
                        rearCenter.y() + normalY * rearRadius,
                        rearCenter.z() + normalZ * rearRadius);
                BikeModelGeometry.Vec3 frontTangent = new BikeModelGeometry.Vec3(
                        chainSideOffset,
                        crankCenter.y() + normalY * frontRadius,
                        crankCenter.z() + normalZ * frontRadius);
                addCylinder(triangles, rearTangent, frontTangent, 0.006F, 6);
            }
        }
        // Bridge the drive-side hub to the rear sprocket. Without this short
        // axle boss the cog sits outboard at x=0.12 with no visible connection
        // to the hub, making the drivetrain look detached.
        float hubOuterFace = geometry.wheelRadius() > 0.30F ? 0.055F : 0.050F;
        addCylinder(triangles,
                new BikeModelGeometry.Vec3(hubOuterFace, rearCenter.y(), rearCenter.z()),
                new BikeModelGeometry.Vec3(chainSideOffset, rearCenter.y(), rearCenter.z()),
                0.020F, 10);
        addSprocket(triangles, rearCenter, rearRadius, chainSideOffset);
        return new Mesh(triangles);
    }

    /** Tire-only mesh; spokes and hub use a separate metallic material. */
    public static Mesh buildWheel(BikeModelGeometry.Wheel wheel) {
        List<Triangle> triangles = new ArrayList<>();
        addTire(triangles, wheel);
        return new Mesh(triangles);
    }

    /** Metallic hub and spokes, separated from the rubber tire material. */
    public static Mesh buildWheelStructure(BikeModelGeometry.Wheel wheel) {
        List<Triangle> triangles = new ArrayList<>();
        addWheelStructure(triangles, wheel);
        return new Mesh(triangles);
    }

    /** Brake rotor detail, kept separate so it can use a darker metal finish. */
    public static Mesh buildBrakeRotor(BikeModelGeometry.Wheel wheel) {
        List<Triangle> triangles = new ArrayList<>();
        Vector center = vector(wheel.center());
        float halfWidth = wheel.width() * 0.5F;
        float rotorRadius = wheel.radius() * 0.47F;
        for (float side : new float[]{-1.0F, 1.0F}) {
            float x = side * (halfWidth * 0.82F);
            addRim(triangles, center, rotorRadius, x, 0.0045F);
            for (int i = 0; i < 6; i++) {
                float angle = (float) (Math.PI * 2.0 * i / 6.0);
                float y = (float) Math.cos(angle);
                float z = (float) Math.sin(angle);
                addCylinder(triangles,
                        new BikeModelGeometry.Vec3(center.x() + x, center.y() + y * 0.035F,
                                center.z() + z * 0.035F),
                        new BikeModelGeometry.Vec3(center.x() + x, center.y() + y * rotorRadius,
                                center.z() + z * rotorRadius),
                        0.0035F, 5);
            }
            // Six fasteners on each rotor face make the brake hardware legible
            // at normal gameplay distance instead of one flat silver ring.
            for (int i = 0; i < 6; i++) {
                float angle = (float) (Math.PI * 2.0 * (i + 0.5F) / 6.0);
                float y = (float) Math.cos(angle) * rotorRadius * 0.78F;
                float z = (float) Math.sin(angle) * rotorRadius * 0.78F;
                addCylinder(triangles,
                        new BikeModelGeometry.Vec3(center.x() + x - 0.003F, center.y() + y, center.z() + z),
                        new BikeModelGeometry.Vec3(center.x() + x + 0.003F, center.y() + y, center.z() + z),
                        0.006F, 6);
            }
        }
        return new Mesh(triangles);
    }

    /** Thin triangular side plate, emitted with outward-facing normals on both sides. */
    private static void addTrianglePlate(List<Triangle> output, float x,
                                         BikeModelGeometry.Vec3 a,
                                         BikeModelGeometry.Vec3 b,
                                         BikeModelGeometry.Vec3 c,
                                         float side) {
        Vector normal = new Vector(side, 0.0F, 0.0F);
        Vertex va = vertex(new Vector(x, a.y(), a.z()), normal);
        Vertex vb = vertex(new Vector(x, b.y(), b.z()), normal);
        Vertex vc = vertex(new Vector(x, c.y(), c.z()), normal);
        addOutwardTriangle(output, va, vb, vc);
    }

    private static BikeModelGeometry.Tube findGeometryTube(BikeModelGeometry geometry, String partId) {
        for (List<BikeModelGeometry.Tube> group : List.of(
                geometry.frame(), geometry.fork(), geometry.cockpit(),
                geometry.drivetrain(), geometry.seat())) {
            for (BikeModelGeometry.Tube tube : group) {
                if (tube.partId().equals(partId)) return tube;
            }
        }
        throw new IllegalArgumentException("Bike geometry is missing part: " + partId);
    }

    private static BikeModelGeometry.Tube findTube(BikeModelGeometry geometry, String partId) {
        for (BikeModelGeometry.Tube tube : geometry.drivetrain()) {
            if (tube.partId().equals(partId)) return tube;
        }
        throw new IllegalArgumentException("Bike geometry is missing drivetrain part: " + partId);
    }

    private static Vector midpoint(BikeModelGeometry.Tube tube) {
        return vector(tube.start()).add(vector(tube.end())).scale(0.5F);
    }

    private static void addSprocket(List<Triangle> output, Vector center, float radius, float xOffset) {
        addRim(output, center, radius, xOffset, 0.008F);
        for (int i = 0; i < 6; i++) {
            float angle = (float) (Math.PI * 2.0 * i / 6.0);
            float y = (float) Math.cos(angle);
            float z = (float) Math.sin(angle);
            addCylinder(output,
                    new BikeModelGeometry.Vec3(center.x() + xOffset, center.y() + y * 0.025F,
                            center.z() + z * 0.025F),
                    new BikeModelGeometry.Vec3(center.x() + xOffset, center.y() + y * radius,
                            center.z() + z * radius),
                    0.006F, 5);
        }
    }

    /** Brake caliper bodies mounted beside each rotor. */
    public static Mesh buildBrakeCaliper(BikeModelGeometry.Wheel wheel) {
        List<Triangle> triangles = new ArrayList<>();
        Vector center = vector(wheel.center());
        float halfWidth = wheel.width() * 0.5F;
        float radialOffset = wheel.radius() * 0.42F;
        for (float side : new float[]{-1.0F, 1.0F}) {
            float x = side * (halfWidth * 0.88F);
            BikeModelGeometry.Vec3 mount = new BikeModelGeometry.Vec3(
                    center.x() + x, center.y() + radialOffset, center.z() + radialOffset * 0.35F);
            BikeModelGeometry.Vec3 outer = new BikeModelGeometry.Vec3(
                    center.x() + x * 1.12F, center.y() + radialOffset * 1.18F,
                    center.z() + radialOffset * 0.35F);
            addCylinder(triangles, mount, outer, 0.018F, 7);
            addCylinder(triangles,
                    new BikeModelGeometry.Vec3(center.x() + x * 0.88F,
                            center.y() + radialOffset * 0.78F, center.z() + radialOffset * 0.35F),
                    new BikeModelGeometry.Vec3(center.x() + x * 1.12F,
                            center.y() + radialOffset * 0.78F, center.z() + radialOffset * 0.35F),
                    0.014F, 7);
        }
        return new Mesh(triangles);
    }

    /** Metallic sidewall rim rings, rendered separately from the tire. */
    public static Mesh buildWheelRims(BikeModelGeometry.Wheel wheel) {
        List<Triangle> triangles = new ArrayList<>();
        Vector center = vector(wheel.center());
        float majorRadius = wheel.radius() * 0.88F;
        float halfWidth = wheel.width() * 0.5F;
        // Put both bright metal rim lips on the outside edge of the tire
        // sidewalls so the silver/white rim remains readable in-game instead
        // of being hidden inside the black rubber torus.
        addRim(triangles, center, majorRadius, halfWidth * 0.95F, 0.009F);
        addRim(triangles, center, majorRadius, -halfWidth * 0.95F, 0.009F);
        return new Mesh(triangles);
    }

    private static void addTubes(List<Triangle> output, List<BikeModelGeometry.Tube> tubes) {
        for (BikeModelGeometry.Tube tube : tubes) {
            // Geometry radii are authored in world-block units. A 1.5x boost
            // made a 40 mm frame tube render over 12 cm thick. Keep frame,
            // cockpit and drivetrain tubing close to real bicycle proportions;
            // axle pegs and suspension lowers retain their heavier hardware.
            float scale = tube.partId().contains("peg") ? 1.0F
                    : tube.partId().startsWith("fork_") ? 0.65F
                    : 0.5F;
            addCylinder(output, tube.start(), tube.end(), tube.radius() * scale, TUBE_SIDES);
        }
    }

    private static void addCylinder(
            List<Triangle> output,
            BikeModelGeometry.Vec3 start,
            BikeModelGeometry.Vec3 end,
            float radius,
            int sides
    ) {
        Vector axis = vector(end).subtract(vector(start));
        if (axis.lengthSquared() < 1.0E-8F) {
            return;
        }

        Vector direction = axis.normalized();
        Vector reference = Math.abs(direction.y()) < 0.9F
                ? new Vector(0.0F, 1.0F, 0.0F)
                : new Vector(1.0F, 0.0F, 0.0F);
        Vector tangent = direction.cross(reference).normalized();
        Vector bitangent = direction.cross(tangent).normalized();

        for (int i = 0; i < sides; i++) {
            float a0 = (float) (Math.PI * 2.0 * i / sides);
            float a1 = (float) (Math.PI * 2.0 * (i + 1) / sides);
            Vector n0 = tangent.scale((float) Math.cos(a0))
                    .add(bitangent.scale((float) Math.sin(a0)));
            Vector n1 = tangent.scale((float) Math.cos(a1))
                    .add(bitangent.scale((float) Math.sin(a1)));
            Vertex s0 = vertex(vector(start).add(n0.scale(radius)), n0);
            Vertex s1 = vertex(vector(start).add(n1.scale(radius)), n1);
            Vertex e0 = vertex(vector(end).add(n0.scale(radius)), n0);
            Vertex e1 = vertex(vector(end).add(n1.scale(radius)), n1);
            quad(output, s0, s1, e1, e0);

            // Close both ends of every structural tube. Open-ended cylinders
            // expose their hollow interior at frame junctions and read as
            // unfinished / transparent geometry in close third-person views.
            Vector startNormal = direction.scale(-1.0F);
            Vector endNormal = direction;
            Vertex startCenter = vertex(vector(start), startNormal);
            Vertex endCenter = vertex(vector(end), endNormal);
            Vertex startCap0 = vertex(vector(start).add(n0.scale(radius)), startNormal);
            Vertex startCap1 = vertex(vector(start).add(n1.scale(radius)), startNormal);
            Vertex endCap0 = vertex(vector(end).add(n0.scale(radius)), endNormal);
            Vertex endCap1 = vertex(vector(end).add(n1.scale(radius)), endNormal);
            addOutwardTriangle(output, startCenter, startCap0, startCap1);
            addOutwardTriangle(output, endCenter, endCap1, endCap0);
        }
    }

    private static void addEllipsoid(List<Triangle> output, Vector center,
                                     float radiusX, float radiusY, float radiusZ) {
        final int rings = 10;
        final int segments = 20;
        for (int ring = 0; ring < rings; ring++) {
            float theta0 = (float) (Math.PI * (ring == 0 ? 0.03D : (double) ring / rings));
            float theta1 = (float) (Math.PI * (ring == rings - 1 ? 0.97D : (double) (ring + 1) / rings));
            for (int segment = 0; segment < segments; segment++) {
                float phi0 = (float) (Math.PI * 2.0 * segment / segments);
                float phi1 = (float) (Math.PI * 2.0 * (segment + 1) / segments);
                Vertex a = ellipsoidVertex(center, radiusX, radiusY, radiusZ, theta0, phi0);
                Vertex b = ellipsoidVertex(center, radiusX, radiusY, radiusZ, theta1, phi0);
                Vertex c = ellipsoidVertex(center, radiusX, radiusY, radiusZ, theta1, phi1);
                Vertex d = ellipsoidVertex(center, radiusX, radiusY, radiusZ, theta0, phi1);
                quad(output, a, b, c, d);
            }
        }
    }

    private static Vertex ellipsoidVertex(Vector center, float rx, float ry, float rz,
                                          float theta, float phi) {
        float sinTheta = (float) Math.sin(theta);
        float nx = sinTheta * (float) Math.cos(phi);
        float ny = (float) Math.cos(theta);
        float nz = sinTheta * (float) Math.sin(phi);
        Vector normal = new Vector(nx / rx, ny / ry, nz / rz).normalized();
        Vector position = center.add(new Vector(nx * rx, ny * ry, nz * rz));
        return vertex(position, normal);
    }

    private static void addTire(List<Triangle> output, BikeModelGeometry.Wheel wheel) {
        Vector center = vector(wheel.center());
        float minorRadius = Math.max(wheel.radius() * 0.16F, wheel.width() * 0.50F);
        float majorRadius = wheel.radius() - minorRadius;
        float halfWidth = wheel.width() * 0.5F;

        // A rounded tire cross-section around the wheel's axle (the X axis).
        for (int i = 0; i < TIRE_SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0 * i / TIRE_SEGMENTS);
            float a1 = (float) (Math.PI * 2.0 * (i + 1) / TIRE_SEGMENTS);
            for (int j = 0; j < TIRE_CROSS_SECTION; j++) {
                float b0 = (float) (Math.PI * 2.0 * j / TIRE_CROSS_SECTION);
                float b1 = (float) (Math.PI * 2.0 * (j + 1) / TIRE_CROSS_SECTION);
                Vertex v00 = tireVertex(center, majorRadius, minorRadius, halfWidth, a0, b0);
                Vertex v10 = tireVertex(center, majorRadius, minorRadius, halfWidth, a1, b0);
                Vertex v11 = tireVertex(center, majorRadius, minorRadius, halfWidth, a1, b1);
                Vertex v01 = tireVertex(center, majorRadius, minorRadius, halfWidth, a0, b1);
                quad(output, v00, v10, v11, v01);
            }
        }

        // Subtle transverse tread ribs on the crown give the rubber tire
        // a real MTB/BMX profile instead of a perfectly smooth torus.
        float treadRadius = majorRadius + minorRadius * 0.96F;
        for (int i = 0; i < TREAD_SEGMENTS; i++) {
            float angle = (float) (Math.PI * 2.0 * i / TREAD_SEGMENTS);
            float y = center.y() + treadRadius * (float) Math.cos(angle);
            float z = center.z() + treadRadius * (float) Math.sin(angle);
            addCylinder(output,
                    new BikeModelGeometry.Vec3(center.x() - halfWidth * 0.78F, y, z),
                    new BikeModelGeometry.Vec3(center.x() + halfWidth * 0.78F, y, z),
                    Math.max(0.0045F, wheel.radius() * 0.018F), 5);
        }

        // Hub and spokes are intentionally omitted here. They are emitted once
        // by buildWheelStructure() with the metallic material, avoiding duplicate
        // geometry and preventing the tire material from tinting the spokes.
    }
    private static void addWheelStructure(List<Triangle> output, BikeModelGeometry.Wheel wheel) {
        Vector center = vector(wheel.center());
        float halfWidth = wheel.width() * 0.5F;
        float hubHalfWidth = wheel.radius() > 0.30F ? 0.055F : 0.050F;
        float majorRadius = wheel.radius() * 0.88F;
        float flangeRadius = wheel.radius() * 0.11F;
        // Hub and spokes use metal, never the rubber tire material.
        addCylinder(output,
                new BikeModelGeometry.Vec3(center.x() - hubHalfWidth, center.y(), center.z()),
                new BikeModelGeometry.Vec3(center.x() + hubHalfWidth, center.y(), center.z()),
                Math.max(wheel.width() * 0.18F, 0.012F), 10);

        // 36 spokes are laced three-cross: 18 per side, with opposite lacing
        // directions on the two hub flanges. Alternating head-in/head-out
        // offsets separate crossing spokes in 3D instead of drawing 36 radial
        // lines in one flat plane. 1.3 mm radius gives a realistic ~2.6 mm spoke.
        int spokesPerSide = wheel.spokes() / 2;
        for (int sideIndex = 0; sideIndex < 2; sideIndex++) {
            float side = sideIndex == 0 ? -1.0F : 1.0F;
            float crossDirection = sideIndex == 0 ? 1.0F : -1.0F;
            for (int i = 0; i < spokesPerSide; i++) {
                float hubAngle = (float) (Math.PI * 2.0 * i / spokesPerSide);
                float rimAngle = hubAngle
                        + crossDirection * (float) (Math.PI * 2.0 * 3.0D / spokesPerSide);
                float hubY = center.y() + (float) Math.cos(hubAngle) * flangeRadius;
                float hubZ = center.z() + (float) Math.sin(hubAngle) * flangeRadius;
                float rimY = center.y() + (float) Math.cos(rimAngle) * majorRadius;
                float rimZ = center.z() + (float) Math.sin(rimAngle) * majorRadius;

                boolean headIn = (i & 1) == 0;
                float hubX = center.x() + side * hubHalfWidth * (headIn ? 0.55F : 0.70F);
                // Spokes must terminate on the visible rim bed, not inside
                // the tire's sidewall. The old 0.70-0.78 offsets buried their
                // outer ends beneath the rubber from normal third-person views.
                float rimX = center.x() + side * halfWidth * 0.95F;
                BikeModelGeometry.Vec3 hub = new BikeModelGeometry.Vec3(hubX, hubY, hubZ);
                BikeModelGeometry.Vec3 rim = new BikeModelGeometry.Vec3(rimX, rimY, rimZ);
                // Keep the spokes fine, but thick enough to survive Minecraft's
                // gameplay-distance rasterization without disappearing into
                // a black aliasing pattern in third-person views.
                addCylinder(output, hub, rim, 0.0022F, 6);
            }
        }
    }


    private static void addRim(
            List<Triangle> output,
            Vector center,
            float radius,
            float xOffset,
            float tubeRadius
    ) {
        for (int i = 0; i < TIRE_SEGMENTS; i++) {
            float a0 = (float) (Math.PI * 2.0 * i / TIRE_SEGMENTS);
            float a1 = (float) (Math.PI * 2.0 * (i + 1) / TIRE_SEGMENTS);
            for (int j = 0; j < TIRE_CROSS_SECTION; j++) {
                float b0 = (float) (Math.PI * 2.0 * j / TIRE_CROSS_SECTION);
                float b1 = (float) (Math.PI * 2.0 * (j + 1) / TIRE_CROSS_SECTION);
                Vertex v00 = rimVertex(center, radius, xOffset, tubeRadius, a0, b0);
                Vertex v10 = rimVertex(center, radius, xOffset, tubeRadius, a1, b0);
                Vertex v11 = rimVertex(center, radius, xOffset, tubeRadius, a1, b1);
                Vertex v01 = rimVertex(center, radius, xOffset, tubeRadius, a0, b1);
                quad(output, v00, v10, v11, v01);
            }
        }
    }

    private static Vertex rimVertex(
            Vector center,
            float radius,
            float xOffset,
            float tubeRadius,
            float wheelAngle,
            float crossAngle
    ) {
        float radial = radius + tubeRadius * (float) Math.cos(crossAngle);
        float x = xOffset + tubeRadius * (float) Math.sin(crossAngle);
        Vector normal = new Vector(
                (float) Math.sin(crossAngle),
                (float) Math.cos(crossAngle) * (float) Math.cos(wheelAngle),
                (float) Math.cos(crossAngle) * (float) Math.sin(wheelAngle)
        ).normalized();
        Vector position = center.add(new Vector(
                x,
                radial * (float) Math.cos(wheelAngle),
                radial * (float) Math.sin(wheelAngle)
        ));
        return vertex(position, normal);
    }

    private static Vertex tireVertex(
            Vector center,
            float majorRadius,
            float minorRadius,
            float halfWidth,
            float wheelAngle,
            float crossAngle
    ) {
        float radial = majorRadius + minorRadius * (float) Math.cos(crossAngle);
        float x = halfWidth * (float) Math.sin(crossAngle);
        Vector normal = new Vector(
                (float) Math.sin(crossAngle),
                (float) Math.cos(crossAngle) * (float) Math.cos(wheelAngle),
                (float) Math.cos(crossAngle) * (float) Math.sin(wheelAngle)
        ).normalized();
        Vector position = center.add(new Vector(
                x,
                radial * (float) Math.cos(wheelAngle),
                radial * (float) Math.sin(wheelAngle)
        ));
        return vertex(position, normal);
    }

    private static void quad(
            List<Triangle> output,
            Vertex a,
            Vertex b,
            Vertex c,
            Vertex d
    ) {
        addOutwardTriangle(output, a, b, c);
        addOutwardTriangle(output, a, c, d);
    }

    /**
     * Procedural tubes and wheel surfaces are assembled from different axis
     * conventions. Align each triangle's winding with its supplied outward
     * vertex normals so opaque, back-face-culled rendering remains reliable.
     */
    private static void addOutwardTriangle(List<Triangle> output, Vertex a, Vertex b, Vertex c) {
        Vector edgeAB = new Vector(b.x() - a.x(), b.y() - a.y(), b.z() - a.z());
        Vector edgeAC = new Vector(c.x() - a.x(), c.y() - a.y(), c.z() - a.z());
        Vector faceNormal = edgeAB.cross(edgeAC);
        Vector expectedNormal = new Vector(
                a.normalX() + b.normalX() + c.normalX(),
                a.normalY() + b.normalY() + c.normalY(),
                a.normalZ() + b.normalZ() + c.normalZ()
        );
        if (faceNormal.x() * expectedNormal.x()
                + faceNormal.y() * expectedNormal.y()
                + faceNormal.z() * expectedNormal.z() < 0.0F) {
            output.add(new Triangle(a, c, b));
        } else {
            output.add(new Triangle(a, b, c));
        }
    }

    private static Vertex vertex(Vector position, Vector normal) {
        return new Vertex(position.x(), position.y(), position.z(),
                normal.x(), normal.y(), normal.z());
    }

    private static Vector vector(BikeModelGeometry.Vec3 value) {
        return new Vector(value.x(), value.y(), value.z());
    }

    public record Vertex(
            float x, float y, float z,
            float normalX, float normalY, float normalZ
    ) {
    }

    public record Triangle(Vertex a, Vertex b, Vertex c) {
    }

    public record Mesh(List<Triangle> triangles) {
        public Mesh {
            triangles = List.copyOf(triangles);
        }

        public int vertexCount() {
            return triangles.size() * 3;
        }
    }

    private record Vector(float x, float y, float z) {
        private Vector add(Vector other) {
            return new Vector(x + other.x, y + other.y, z + other.z);
        }

        private Vector subtract(Vector other) {
            return new Vector(x - other.x, y - other.y, z - other.z);
        }

        private Vector scale(float amount) {
            return new Vector(x * amount, y * amount, z * amount);
        }

        private float lengthSquared() {
            return x * x + y * y + z * z;
        }

        private Vector normalized() {
            float length = (float) Math.sqrt(lengthSquared());
            return length < 1.0E-8F ? new Vector(0.0F, 0.0F, 0.0F) : scale(1.0F / length);
        }

        private Vector cross(Vector other) {
            return new Vector(
                    y * other.z - z * other.y,
                    z * other.x - x * other.z,
                    x * other.y - y * other.x
            );
        }
    }
}
