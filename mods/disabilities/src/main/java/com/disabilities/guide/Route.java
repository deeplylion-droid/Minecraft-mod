package com.disabilities.guide;

/** The steps the guide shows, in order: the way to the dragon (the same route as Quattro Limiti's guide). */
public enum Route {
    DRAGON(Step.WOOD, Step.STONE, Step.IRON, Step.NETHER, Step.FORTRESS, Step.BLAZE, Step.PEARLS, Step.EYES, Step.STRONGHOLD, Step.END,
            Step.DRAGON);

    private final Step[] steps;

    Route(Step... steps) {
        this.steps = steps;
    }

    /** Number of steps; it is also the position reached when the last one (the boss) is done. */
    public int size() {
        return this.steps.length;
    }

    public int victory() {
        return this.steps.length;
    }

    /** The step at a position, or null (victory or out of range). */
    public Step step(int i) {
        return i >= 0 && i < this.steps.length ? this.steps[i] : null;
    }

    /** The last step: the boss, also used as the trophy icon. */
    public Step last() {
        return this.steps[this.steps.length - 1];
    }

    public int indexOf(Step step) {
        for (int i = 0; i < this.steps.length; i++) {
            if (this.steps[i] == step) {
                return i;
            }
        }
        return -1;
    }

    public static Route byId(int id) {
        Route[] all = values();
        return id >= 0 && id < all.length ? all[id] : DRAGON;
    }
}
