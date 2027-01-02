package com.ascensore.people;

/** What can be wrong with somebody who still looks human. */
public enum Tell {
    OCCHI("occhi"),
    OCCHI_BIANCHI("occhi_bianchi"),
    TESTA_STORTA("testa_storta"),
    TESTA_GIRATA("testa_girata"),
    RIGIDO("rigido"),
    SCATTI("scatti"),
    FLUTTUA("fluttua"),
    SORRISO("sorriso"),
    BRACCIO_SU("braccio_su"),
    INDIETRO("indietro"),
    TREMA("trema"),
    SANGUE("sangue"),
    ZOPPO("zoppo"),
    FISSA("fissa"),
    OMBRA("ombra");

    private static final Tell[] ALL = values();

    public final String id;

    Tell(String id) {
        this.id = id;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    public boolean in(int mask) {
        return (mask & this.bit()) != 0;
    }

    public static int bit(String id) {
        for (Tell t : ALL) {
            if (t.id.equals(id)) {
                return t.bit();
            }
        }
        return 0;
    }
}
