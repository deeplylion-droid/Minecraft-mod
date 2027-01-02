package com.ascensore.world;

/** What the corridor of a floor looks like. */
public enum Theme {
    ALBERGO("albergo", "aria_albergo", 0.07F),
    OSPEDALE("ospedale", "aria_ospedale", 0.085F),
    PIETRA("pietra", "aria_pietra", 0.16F),
    UFFICI("uffici", "aria_ospedale", 0.065F),
    SCUOLA("scuola", "aria_albergo", 0.07F),
    CANTINE("cantine", "aria_pietra", 0.11F),
    CONDOMINIO("condominio", "aria_albergo", 0.09F),
    ASILO("asilo", "aria_ospedale", 0.065F),
    PARCHEGGIO("parcheggio", "aria_pietra", 0.17F),
    BIBLIOTECA("biblioteca", "aria_albergo", 0.11F),
    PRIGIONE("prigione", "aria_pietra", 0.10F),
    METRO("metro", "aria_ospedale", 0.06F),
    CARNE("carne", "aria_carne", 0.095F),
    HALL("hall", "aria_hall", 0.2F);

    private static final Theme[] ALL = values();

    public final String id;
    /** The sound of the place. */
    public final String air;
    /** The light that is everywhere, lamps or no lamps: dark materials need more of it. */
    public final float ambient;

    Theme(String id, String air, float ambient) {
        this.id = id;
        this.air = air;
        this.ambient = ambient;
    }

    public static Theme of(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : ALBERGO;
    }

    public static Theme byId(String id) {
        for (Theme t : ALL) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }
}
