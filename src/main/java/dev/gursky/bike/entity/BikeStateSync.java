package dev.gursky.bike.entity;

import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartTier;

/**
 * Compact network representation of durable bicycle workshop state.
 *
 * One synchronized long carries overall condition, all five component
 * conditions, and all five installed grades. Conditions are quantized to
 * whole percentage points; that is more than sufficient for rendering and
 * remote handling reconstruction while avoiding eleven separate data slots.
 */
public final class BikeStateSync {
    private static final int CONDITION_BITS = 7;
    private static final int TIER_BITS = 2;
    private static final long CONDITION_MASK = (1L << CONDITION_BITS) - 1L;
    private static final long TIER_MASK = (1L << TIER_BITS) - 1L;
    private static final BikePart[] PARTS = BikePart.values();
    private static final int PART_COUNT = PARTS.length;
    private static final int TIER_BASE_SHIFT = CONDITION_BITS * (PART_COUNT + 1);
    private static final long PRISTINE_STATE = createPristineState();

    private BikeStateSync() {
    }

    public static long pristine() {
        return PRISTINE_STATE;
    }

    private static long createPristineState() {
        float[] conditions = new float[PART_COUNT];
        int[] tiers = new int[PART_COUNT];
        for (int i = 0; i < PART_COUNT; i++) {
            conditions[i] = 100.0F;
            tiers[i] = BikePartTier.STOCK.id();
        }
        return pack(100.0F, conditions, tiers);
    }

    public static long pack(float overallCondition, float[] partConditions, int[] partTiers) {
        if (partConditions == null || partTiers == null
                || partConditions.length != PART_COUNT || partTiers.length != PART_COUNT) {
            throw new IllegalArgumentException("Bike sync arrays must match the BikePart count");
        }
        long packed = quantize(overallCondition);
        for (int i = 0; i < PART_COUNT; i++) {
            packed |= (long) quantize(partConditions[i]) << (CONDITION_BITS * (i + 1));
        }
        for (int i = 0; i < PART_COUNT; i++) {
            int tier = Math.max(0, Math.min(3, partTiers[i]));
            packed |= (long) tier << (TIER_BASE_SHIFT + TIER_BITS * i);
        }
        return packed;
    }

    public static float overallCondition(long packed) {
        return (float) (packed & CONDITION_MASK);
    }

    public static float partCondition(long packed, BikePart part) {
        if (part == null) {
            return 0.0F;
        }
        int shift = CONDITION_BITS * (part.ordinal() + 1);
        return (float) ((packed >>> shift) & CONDITION_MASK);
    }

    public static BikePartTier partTier(long packed, BikePart part) {
        if (part == null) {
            return BikePartTier.STOCK;
        }
        int shift = TIER_BASE_SHIFT + TIER_BITS * part.ordinal();
        return BikePartTier.fromId((int) ((packed >>> shift) & TIER_MASK));
    }

    private static int quantize(float value) {
        if (!Float.isFinite(value)) {
            return 0;
        }
        return Math.round(Math.max(0.0F, Math.min(100.0F, value)));
    }
}
