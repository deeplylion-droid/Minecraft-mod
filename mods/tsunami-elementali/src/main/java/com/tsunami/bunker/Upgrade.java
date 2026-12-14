package com.tsunami.bunker;

/**
 * What the team can buy with the essences. The ones without a floor are bought at the console of the
 * dome; the others on a pad of their floor, where the room then builds itself.
 *
 * <p>The essences of an element pay for what the next tsunami needs: after the water the team prepares
 * for the lava, and so on. {@code pad} is the pad's place on its floor, counted from the door clockwise
 * (0 front, 1 right, 2 back, 3 left); the dome has no pad at the front (there is the console).
 */
public enum Upgrade {
    LUCI("luci", -1, -1, 10, 0, 0, 0, 0, null),
    ALLARME("allarme", -1, -1, 15, 0, 0, 0, 0, null),
    VETRO("vetro", -1, -1, 35, 0, 0, 0, 0, null),
    ASCENSORE("ascensore", -1, -1, 30, 0, 0, 0, 0, null),
    LETTI("letti", 0, 1, 15, 0, 0, 0, 0, null),
    OFFICINA("officina", 0, 2, 20, 0, 0, 0, 0, null),
    RADAR("radar", 0, 3, 20, 0, 0, 0, 0, null),
    INFERMERIA("infermeria", 1, 0, 20, 0, 0, 0, 0, ASCENSORE),
    CUCINA("cucina", 1, 1, 15, 0, 0, 0, 0, ASCENSORE),
    POZIONI("pozioni", 1, 2, 0, 20, 0, 0, 0, ASCENSORE),
    MAGAZZINO("magazzino", 1, 3, 0, 15, 0, 0, 0, ASCENSORE),
    PIANO2("piano2", -1, -1, 0, 30, 0, 0, 0, ASCENSORE),
    TORRETTE("torrette", -1, -1, 0, 30, 0, 0, 0, null),
    FORGIA("forgia", 2, 0, 0, 25, 0, 0, 0, PIANO2),
    GENERATORE("generatore", 2, 1, 0, 20, 0, 0, 0, PIANO2),
    LABORATORIO("laboratorio", 2, 2, 0, 0, 25, 0, 0, PIANO2),
    SERRA("serra", 2, 3, 0, 0, 20, 0, 0, PIANO2),
    PIANO3("piano3", -1, -1, 0, 0, 35, 0, 0, PIANO2),
    TERMINALE("terminale", 3, 0, 0, 0, 0, 15, 0, PIANO3),
    PILASTRI("pilastri", 3, 1, 0, 0, 0, 30, 0, PIANO3),
    REATTORE("reattore", 3, 2, 0, 0, 0, 35, 0, PIANO3),
    SCUDO("scudo", -1, -1, 0, 0, 0, 40, 0, REATTORE);

    public final String id;
    /** The floor of its pad (0 = the dome, 1-3 underground), -1 = bought at the console. */
    public final int floor;
    /** The place of its pad on the floor (see the class), -1 = none. */
    public final int pad;
    /** Essences of every element (water, lava, acid, nature, void). */
    private final int[] cost;
    /** What must be bought first (null = nothing). */
    public final Upgrade needs;

    Upgrade(String id, int floor, int pad, int water, int lava, int acid, int nature, int voidCost, Upgrade needs) {
        this.id = id;
        this.floor = floor;
        this.pad = pad;
        this.cost = new int[] {water, lava, acid, nature, voidCost};
        this.needs = needs;
    }

    public long bit() {
        return 1L << this.ordinal();
    }

    public int cost(int element) {
        return this.cost[element];
    }

    public int[] cost() {
        return this.cost.clone();
    }

    public boolean console() {
        return this.floor < 0;
    }

    /** The pillars stand on two pads (right and left of the core). */
    public int[] pads() {
        if (this == PILASTRI) {
            return new int[] {1, 3};
        }
        return this.pad < 0 ? new int[0] : new int[] {this.pad};
    }

    /** The upgrade with this pad on this floor, or null. */
    public static Upgrade at(int floor, int pad) {
        for (Upgrade u : values()) {
            if (u.floor == floor) {
                for (int p : u.pads()) {
                    if (p == pad) {
                        return u;
                    }
                }
            }
        }
        return null;
    }

    public static Upgrade byId(String id) {
        for (Upgrade u : values()) {
            if (u.id.equals(id)) {
                return u;
            }
        }
        return null;
    }

    public String key() {
        return "upgrade.tsunami." + this.id;
    }
}
