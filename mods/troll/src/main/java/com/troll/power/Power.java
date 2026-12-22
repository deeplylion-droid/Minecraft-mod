package com.troll.power;

import java.util.Locale;

/**
 * The king's eight tricks, in the order of the wheel (clockwise from the top). The id is the name used
 * in the character file and in the commands; the numbers are the defaults written into a new file.
 */
public enum Power {
    SCAMBIO("scambio", true, 20, 0, "Scambio di posto", "Prendi il suo posto e lui il tuo"),
    LAG("lag", true, 25, 0, "Lag", "Lo riporta dov'era 5 secondi fa"),
    INVERTITI("invertiti", true, 30, 10, "Comandi invertiti", "Avanti è indietro, destra è sinistra"),
    FANTASMA("fantasma", true, 35, 10, "Blocchi fantasma", "I blocchi non lo reggono più: sprofonda"),
    RIMESCOLA("rimescola", true, 20, 0, "Barra rimescolata", "Gli oggetti cambiano posto"),
    COPIA("copia", false, 45, 90, "Copia finta", "Un altro te: sparisce se lo colpiscono"),
    INVISIBILE("invisibile", false, 60, 20, "Invisibile", "Sparisci, ma lasci una scia"),
    FLUTTUA("fluttua", true, 30, 5, "Fluttua", "Lo fa volare per qualche secondo");

    public static final Power[] ALL = values();

    public final String id;
    public final boolean needsTarget;
    public final int defaultCooldown;
    public final int defaultDuration;
    public final String defaultName;
    public final String defaultHint;

    Power(String id, boolean needsTarget, int cooldown, int duration, String name, String hint) {
        this.id = id;
        this.needsTarget = needsTarget;
        this.defaultCooldown = cooldown;
        this.defaultDuration = duration;
        this.defaultName = name;
        this.defaultHint = hint;
    }

    public static Power byId(String id) {
        String key = id.toLowerCase(Locale.ROOT);
        for (Power p : ALL) {
            if (p.id.equals(key)) {
                return p;
            }
        }
        return null;
    }

    public static Power byIndex(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : null;
    }
}
