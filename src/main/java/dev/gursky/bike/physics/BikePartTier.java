package dev.gursky.bike.physics;

/** Performance grade installed on a bicycle component. */
public enum BikePartTier {
    STOCK(1.00F, 1.00F),
    SPORT(1.06F, 1.12F),
    PRO(1.12F, 1.25F);

    private final float performance;
    private final float durability;

    BikePartTier(float performance, float durability) {
        this.performance = performance;
        this.durability = durability;
    }

    public float performance() {
        return performance;
    }

    public float durability() {
        return durability;
    }

    public static BikePartTier fromId(int id) {
        BikePartTier[] values = values();
        return id < 0 || id >= values.length ? STOCK : values[id];
    }

    public int id() {
        return ordinal();
    }
}