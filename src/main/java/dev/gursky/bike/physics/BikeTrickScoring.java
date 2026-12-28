package dev.gursky.bike.physics;

/** Deterministic landing score calculation shared by trick gameplay systems. */
public final class BikeTrickScoring {
    private BikeTrickScoring() {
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
        double landingMultiplier;
        if (verticalImpact <= 0.30D) {
            landingMultiplier = 1.0D;
        } else if (verticalImpact <= 0.55D) {
            landingMultiplier = 0.75D;
        } else if (verticalImpact <= 0.80D) {
            landingMultiplier = 0.40D;
        } else {
            landingMultiplier = 0.0D;
        }
        return (int) Math.round(base * landingMultiplier);
    }
}
