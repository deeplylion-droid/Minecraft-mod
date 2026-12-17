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
    SCUDO("scudo", -1, -1, 0, 0, 0, 40, 0, REATTORE),
    // version 1.1: floor 4 (paid with the storm) and floor 5 (the sand and the gold)
    PIANO4("piano4", -1, -1, PIANO3, com.tsunami.element.Element.TEMPESTA, 35),
    ARMERIA("armeria", 4, 0, PIANO4, com.tsunami.element.Element.TEMPESTA, 20),
    PALESTRA("palestra", 4, 1, PIANO4, com.tsunami.element.Element.TEMPESTA, 25),
    AMPLIFICATORE("amplificatore", 4, 2, PIANO4, com.tsunami.element.Element.TEMPESTA, 30),
    RAFFINERIA("raffineria", 4, 3, PIANO4, com.tsunami.element.Element.TEMPESTA, 20),
    PIANO5("piano5", -1, -1, PIANO4, com.tsunami.element.Element.SABBIA, 35),
    CORAZZERIA("corazzeria", 5, 0, PIANO5, com.tsunami.element.Element.SABBIA, 25),
    BATTERIA("batteria", 5, 1, PIANO5, com.tsunami.element.Element.SABBIA, 25),
    STABILIZZATORE("stabilizzatore", 5, 2, PIANO5, com.tsunami.element.Element.ORO, 30),
    RIGENERATORE("rigeneratore", 5, 3, PIANO5, com.tsunami.element.Element.ORO, 30);

    public final String id;
    /** The floor of its pad (0 = the dome, 1-3 underground), -1 = bought at the console. */
    public final int floor;
    /** The place of its pad on the floor (see the class), -1 = none. */
    public final int pad;
    /** Essences of every element (one per element, in the order of {@link com.tsunami.element.Element}). */
    private final int[] cost;
    /** What must be bought first (null = nothing). */
    public final Upgrade needs;

    Upgrade(String id, int floor, int pad, int water, int lava, int acid, int nature, int voidCost, Upgrade needs) {
        this.id = id;
        this.floor = floor;
        this.pad = pad;
        this.cost = new int[com.tsunami.element.Element.values().length];
        int[] old = {water, lava, acid, nature, voidCost};
        System.arraycopy(old, 0, this.cost, 0, old.length);
        this.needs = needs;
    }

    /** An upgrade paid with one element only. */
    Upgrade(String id, int floor, int pad, Upgrade needs, com.tsunami.element.Element e, int amount) {
        this.id = id;
        this.floor = floor;
        this.pad = pad;
        this.cost = new int[com.tsunami.element.Element.values().length];
        this.cost[e.ordinal()] = amount;
        this.needs = needs;
    }

    /** The upgrade that digs a floor (1-5), or null. */
    public static Upgrade digs(int floor) {
        return switch (floor) {
            case 1 -> ASCENSORE;
            case 2 -> PIANO2;
            case 3 -> PIANO3;
            case 4 -> PIANO4;
            case 5 -> PIANO5;
            default -> null;
        };
    }

    /** The floor this upgrade digs (1-5), or -1. */
    public int digsFloor() {
        for (int f = 1; f <= 5; f++) {
            if (digs(f) == this) {
                return f;
            }
        }
        return -1;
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
