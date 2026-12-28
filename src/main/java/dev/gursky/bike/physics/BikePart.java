package dev.gursky.bike.physics;

/** Replaceable bicycle components with deterministic wear characteristics. */
public enum BikePart {
    FRAME(100.0F, 0.30F),
    FORK(100.0F, 0.22F),
    WHEELS(100.0F, 0.28F),
    BRAKES(100.0F, 0.12F),
    DRIVETRAIN(100.0F, 0.18F);

    private final float maximumCondition;
    private final float crashWearShare;

    BikePart(float maximumCondition, float crashWearShare) {
        this.maximumCondition = maximumCondition;
        this.crashWearShare = crashWearShare;
    }

    public float maximumCondition() {
        return maximumCondition;
    }

    /** Fraction of a crash's total wear assigned to this component. */
    public float crashWearShare() {
        return crashWearShare;
    }
}
