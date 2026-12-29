package dev.gursky.bike.client.model;

import java.util.List;

/**
 * Unified, wheel-grounded bicycle geometry. Model origin is the rear axle at
 * ground level; X is axle width, Y is vertical, and Z points toward the front.
 * The renderer applies one shared wheel-radius lift and one shared chassis yaw.
 */
public record BikeModelGeometry(
        float wheelbase, float wheelRadius, float wheelWidth, int wheelSpokes,
        List<Tube> frame, List<Tube> fork, List<Tube> cockpit,
        List<Tube> drivetrain, List<Tube> seat, Wheel frontWheel, Wheel rearWheel
) {
    public BikeModelGeometry {
        if (!Float.isFinite(wheelbase) || wheelbase <= 0.0F
                || !Float.isFinite(wheelRadius) || wheelRadius <= 0.0F
                || !Float.isFinite(wheelWidth) || wheelWidth <= 0.0F || wheelSpokes < 3)
            throw new IllegalArgumentException("Invalid bicycle dimensions");
        frame = List.copyOf(frame); fork = List.copyOf(fork); cockpit = List.copyOf(cockpit);
        drivetrain = List.copyOf(drivetrain); seat = List.copyOf(seat);
        if (frontWheel == null || rearWheel == null) throw new IllegalArgumentException("Both wheels are required");
        if (Math.abs(frontWheel.center().z() - rearWheel.center().z() - wheelbase) > 1.0E-3F
                || Math.abs(frontWheel.radius() - wheelRadius) > 1.0E-3F
                || Math.abs(rearWheel.radius() - wheelRadius) > 1.0E-3F
                || Math.abs(frontWheel.width() - wheelWidth) > 1.0E-3F
                || Math.abs(rearWheel.width() - wheelWidth) > 1.0E-3F
                || frontWheel.spokes() != wheelSpokes || rearWheel.spokes() != wheelSpokes)
            throw new IllegalArgumentException("Wheel assemblies must match the chassis specification");
    }


    /**
     * All pivots below are expressed in the original rear-axle model space.
     * BikeEntityRenderer applies the centering translation exactly once at
     * the root; subtracting half the wheelbase here would double-offset them.
     */
    public float frontWheelPivotZ() {
        return frontWheel.center().z();
    }

    public float rearWheelPivotZ() {
        return rearWheel.center().z();
    }

    public float steeringPivotY() {
        return (headTube().start().y() + headTube().end().y()) * 0.5F;
    }

    public float steeringPivotZ() {
        return (headTube().start().z() + headTube().end().z()) * 0.5F;
    }

    public float crankPivotY() {
        return (crankSpindle().start().y() + crankSpindle().end().y()) * 0.5F;
    }

    public float crankPivotZ() {
        return (crankSpindle().start().z() + crankSpindle().end().z()) * 0.5F;
    }

    private Tube headTube() {
        return frame.stream().filter(t -> t.partId().equals("head_tube")).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing head tube"));
    }

    private Tube crankSpindle() {
        return drivetrain.stream().filter(t -> t.partId().equals("crank_spindle")).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing crank spindle"));
    }

    /** 20-inch BMX: short, compact rear triangle, low pivotal saddle and high-rise bars. */
    public static BikeModelGeometry bmx() {
        Vec3 rear = new Vec3(0, 0, 0), front = new Vec3(0, 0, 1.12F);
        Vec3 bb = new Vec3(0, .285F, .34F);
        Vec3 seatCluster = new Vec3(0, .58F, .36F);
        Vec3 headTop = new Vec3(0, .70F, .83F);
        Vec3 headBottom = new Vec3(0, .48F, .80F);
        Vec3 bar = new Vec3(0, .87F, .88F);
        Vec3 seatTip = new Vec3(0, .60F, .32F);
        float half = .082F;
        return new BikeModelGeometry(
                1.12F, .255F, .092F, 36,
                List.of(
                        new Tube("top_tube", seatCluster, headTop, .041F),
                        new Tube("down_tube", bb, headBottom, .049F),
                        new Tube("seat_tube", bb, seatCluster, .041F),
                        new Tube("chainstay_left", rear.offset(-half,0,0), bb.offset(-.075F,0,0), .021F),
                        new Tube("chainstay_right", rear.offset(half,0,0), bb.offset(.075F,0,0), .021F),
                        new Tube("seatstay_left", rear.offset(-half,0,0), seatCluster.offset(-.065F,0,0), .019F),
                        new Tube("seatstay_right", rear.offset(half,0,0), seatCluster.offset(.065F,0,0), .019F),
                        new Tube("rear_dropout_left", rear.offset(-half,0,0), rear.offset(-.046F,0,0), .022F),
                        new Tube("rear_dropout_right", rear.offset(half,0,0), rear.offset(.046F,0,0), .022F),
                        // Full-width axle pegs sit outboard of the dropout, as on a real street BMX.
                        new Tube("rear_peg_left", rear.offset(-half,0,0), rear.offset(-.235F,0,0), .020F),
                        new Tube("rear_peg_right", rear.offset(half,0,0), rear.offset(.235F,0,0), .020F),
                        new Tube("head_tube", headBottom, headTop, .056F)
                ),
                List.of(
                        new Tube("steerer", headBottom, headTop, .026F),
                        new Tube("crown_crossbar", headBottom.offset(-.085F,0,0), headBottom.offset(.085F,0,0), .026F),
                        new Tube("fork_left", headBottom.offset(-.085F,0,0), front.offset(-.085F,0,0), .025F),
                        new Tube("fork_right", headBottom.offset(.085F,0,0), front.offset(.085F,0,0), .025F),
                        new Tube("front_dropout_left", front.offset(-.085F,0,0), front.offset(-.046F,0,0), .022F),
                        new Tube("front_dropout_right", front.offset(.085F,0,0), front.offset(.046F,0,0), .022F),
                        new Tube("front_peg_left", front.offset(-.085F,0,0), front.offset(-.235F,0,0), .020F),
                        new Tube("front_peg_right", front.offset(.085F,0,0), front.offset(.235F,0,0), .020F)
                ),
                List.of(
                        // Three-piece swept BMX bar: shallow backsweep and a padded centre
                        // crossbar create a visibly different cockpit silhouette.
                        new Tube("handlebar_left", bar.offset(-.075F,0,0), bar.offset(-.31F,0,-.055F), .020F),
                        new Tube("handlebar_center", bar.offset(-.075F,0,0), bar.offset(.075F,0,0), .020F),
                        new Tube("handlebar_right", bar.offset(.075F,0,0), bar.offset(.31F,0,-.055F), .020F),
                        new Tube("stem", headTop, bar, .036F),
                        new Tube("bar_crossbar_pad", bar.offset(-.085F,0,0), bar.offset(.085F,0,0), .050F),
                        new Tube("grip_left", bar.offset(-.22F,0,-.039F), bar.offset(-.32F,0,-.055F), .030F),
                        new Tube("grip_right", bar.offset(.22F,0,-.039F), bar.offset(.32F,0,-.055F), .030F),
                        new Tube("brake_lever_left", bar.offset(-.22F,0,-.039F), bar.offset(-.24F,-.075F,-.020F), .008F),
                        new Tube("brake_lever_right", bar.offset(.22F,0,-.039F), bar.offset(.24F,-.075F,-.020F), .008F)
                ),
                List.of(
                        new Tube("crank_spindle", bb.offset(-.095F,0,0), bb.offset(.095F,0,0), .038F),
                        new Tube("crank_left", bb.offset(-.105F,0,0), bb.offset(-.105F,-.16F,0), .016F),
                        new Tube("crank_right", bb.offset(.105F,0,0), bb.offset(.105F,.16F,0), .016F)
                ),
                List.of(
                        new Tube("seat_post", seatCluster, seatTip, .023F),
                        new Tube("saddle", seatTip.offset(-.075F,.025F,-.13F),
                                seatTip.offset(.075F,.025F,.06F), .045F)
                ),
                new Wheel(front,.255F,.092F,36), new Wheel(rear,.255F,.092F,36)
        );
    }

    /** 26-inch dirt jumper: longer front triangle, taller saddle and slacker fork. */
    public static BikeModelGeometry dirtJump() {
        Vec3 rear = new Vec3(0,0,0), front = new Vec3(0,0,1.30F);
        Vec3 bb = new Vec3(0,.31F,.39F);
        Vec3 seatCluster = new Vec3(0,.68F,.40F);
        Vec3 headTop = new Vec3(0,.83F,.99F);
        Vec3 headBottom = new Vec3(0,.57F,.95F);
        Vec3 bar = new Vec3(0,.97F,1.00F);
        Vec3 seatTip = new Vec3(0,.70F,.35F);
        float half = .086F;
        return new BikeModelGeometry(
                1.30F,.330F,.105F,36,
                List.of(
                        new Tube("top_tube",seatCluster,headTop,.046F),
                        new Tube("down_tube",bb,headBottom,.058F),
                        new Tube("seat_tube",bb,seatCluster,.046F),
                        new Tube("chainstay_left",rear.offset(-half,0,0),bb.offset(-.078F,0,0),.021F),
                        new Tube("chainstay_right",rear.offset(half,0,0),bb.offset(.078F,0,0),.021F),
                        new Tube("seatstay_left",rear.offset(-half,0,0),seatCluster.offset(-.068F,0,0),.021F),
                        new Tube("seatstay_right",rear.offset(half,0,0),seatCluster.offset(.068F,0,0),.021F),
                        new Tube("rear_dropout_left",rear.offset(-half,0,0),rear.offset(-.048F,0,0),.024F),
                        new Tube("rear_dropout_right",rear.offset(half,0,0),rear.offset(.048F,0,0),.024F),

                        new Tube("head_tube",headBottom,headTop,.062F)
                ),
                List.of(
                        new Tube("steerer",headBottom,headTop,.030F),
                        new Tube("crown_crossbar",headBottom.offset(-.095F,0,0),headBottom.offset(.095F,0,0),.030F),
                        // A dirt-jump fork has exposed stanchions, chunky lowers and an arch.
                        new Tube("fork_stanchion_left",headBottom.offset(-.095F,0,0),
                                new Vec3(-.095F,.40F,1.23F),.019F),
                        new Tube("fork_stanchion_right",headBottom.offset(.095F,0,0),
                                new Vec3(.095F,.40F,1.23F),.019F),
                        new Tube("fork_left",new Vec3(-.095F,.40F,1.23F),front.offset(-.095F,0,0),.027F),
                        new Tube("fork_right",new Vec3(.095F,.40F,1.23F),front.offset(.095F,0,0),.027F),
                        new Tube("fork_arch",new Vec3(-.095F,.40F,1.23F),
                                new Vec3(.095F,.40F,1.23F),.024F),
                        new Tube("front_dropout_left",front.offset(-.095F,0,0),front.offset(-.0525F,0,0),.025F),
                        new Tube("front_dropout_right",front.offset(.095F,0,0),front.offset(.0525F,0,0),.025F)
                ),
                List.of(
                        // Wider, slightly backswept riser bar for the Dirt Jump.
                        new Tube("handlebar_left",bar.offset(-.085F,0,0),bar.offset(-.36F,0,-.065F),.023F),
                        new Tube("handlebar_center",bar.offset(-.085F,0,0),bar.offset(.085F,0,0),.023F),
                        new Tube("handlebar_right",bar.offset(.085F,0,0),bar.offset(.36F,0,-.065F),.023F),
                        new Tube("stem",headTop,bar,.041F),
                        new Tube("grip_left",bar.offset(-.25F,0,-.042F),bar.offset(-.37F,0,-.065F),.033F),
                        new Tube("grip_right",bar.offset(.25F,0,-.042F),bar.offset(.37F,0,-.065F),.033F),
                        new Tube("brake_lever_left",bar.offset(-.25F,0,-.042F),bar.offset(-.27F,-.09F,-.020F),.009F),
                        new Tube("brake_lever_right",bar.offset(.25F,0,-.042F),bar.offset(.27F,-.09F,-.020F),.009F)
                ),
                List.of(
                        new Tube("crank_spindle",bb.offset(-.105F,0,0),bb.offset(.105F,0,0),.043F),
                        new Tube("crank_left",bb.offset(-.115F,0,0),bb.offset(-.115F,-.18F,0),.018F),
                        new Tube("crank_right",bb.offset(.115F,0,0),bb.offset(.115F,.18F,0),.018F)
                ),
                List.of(
                        new Tube("seat_post",seatCluster,seatTip,.026F),
                        new Tube("saddle",seatTip.offset(-.080F,.025F,-.15F),
                                seatTip.offset(.080F,.025F,.07F),.052F)
                ),
                new Wheel(front,.330F,.105F,36),new Wheel(rear,.330F,.105F,36)
        );
    }

    public record Vec3(float x,float y,float z) {
        public Vec3 offset(float x,float y,float z) { return new Vec3(this.x+x,this.y+y,this.z+z); }
    }
    public record Tube(String partId,Vec3 start,Vec3 end,float radius) {
        public Tube {
            if(partId==null||partId.isBlank()||start==null||end==null||!Float.isFinite(radius)||radius<=0)
                throw new IllegalArgumentException("Invalid bicycle tube");
        }
    }
    public record Wheel(Vec3 center,float radius,float width,int spokes) {
        public Wheel {
            if(center==null||!Float.isFinite(radius)||radius<=0||!Float.isFinite(width)||width<=0||spokes<3)
                throw new IllegalArgumentException("Invalid bicycle wheel");
        }
    }
}
