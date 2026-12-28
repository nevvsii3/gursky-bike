package dev.gursky.bike.physics;

/** Deterministic landing score calculation shared by trick gameplay systems. */
public final class BikeTrickScoring {
    private BikeTrickScoring() {
    }

    /** Combo multiplier: +0.25 per consecutive scored trick, capped at 3x. */
    public static double comboMultiplier(int comboCount) {
        if (comboCount <= 1) {
            return 1.0D;
        }
        return Math.min(3.0D, 1.0D + (comboCount - 1) * 0.25D);
    }

    /** Applies a validated combo multiplier without allowing negative scores. */
    public static int applyComboMultiplier(int baseScore, int comboCount) {
        if (baseScore <= 0) {
            return 0;
        }
        return (int) Math.round(baseScore * comboMultiplier(comboCount));
    }

    /** Scores a bunny hop completed with a controlled landing. */
    public static int scoreBunnyHopLanding(double verticalImpact) {
        if (!Double.isFinite(verticalImpact)) {
            return 0;
        }
        return (int) Math.round(40.0D * landingQualityMultiplier(verticalImpact));
    }

    /** Scores a held manual or wheelie when the rider exits the trick. */
    public static int scoreBalanceHold(int heldTicks) {
        if (heldTicks < 10) {
            return 0;
        }
        return Math.min(60, (heldTicks / 10) * 10);
    }

    /**
     * Scores a completed spin when the bike lands.
     *
     * @param spinDegrees absolute completed rotation in degrees
     * @param verticalImpact absolute downward velocity immediately before landing
     * @return points, or zero when no supported spin was completed
     */
    public static int scoreSpinLanding(float spinDegrees, double verticalImpact) {
        if (!Float.isFinite(spinDegrees) || !Double.isFinite(verticalImpact)
                || spinDegrees < 179.0F) {
            return 0;
        }

        int base = spinDegrees >= 359.0F ? 250 : 100;
        return (int) Math.round(base * landingQualityMultiplier(verticalImpact));
    }

    private static double landingQualityMultiplier(double verticalImpact) {
        if (verticalImpact < 0.0D) {
            return 0.0D;
        }
        if (verticalImpact <= 0.30D) {
            return 1.0D;
        }
        if (verticalImpact <= 0.55D) {
            return 0.75D;
        }
        if (verticalImpact <= 0.80D) {
            return 0.40D;
        }
        return 0.0D;
    }
}
