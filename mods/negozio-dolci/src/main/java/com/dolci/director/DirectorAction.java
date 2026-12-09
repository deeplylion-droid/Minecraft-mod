package com.dolci.director;

import java.util.Locale;
import javax.annotation.Nullable;

/** The buttons of the director's remote. */
public enum DirectorAction {
    QUEUE("queue", "fila"),
    CUSTOMER("customer", "cliente"),
    SICK("sick", "malato"),
    INSPECTOR("inspector", "ispettore"),
    THIEF("thief", "ladro"),
    RICH("rich", "ricco"),
    RIVAL("rival", "rivale"),
    LEAVE("leave", "via"),
    RESET("reset", "riavvolgi");

    /** Icon file in textures/gui/director/ and key of the texts. */
    public final String icon;
    /** Name for the /dolci command. */
    public final String command;

    DirectorAction(String icon, String command) {
        this.icon = icon;
        this.command = command;
    }

    public String key() {
        return "dolci.director." + icon;
    }

    public boolean needsShop() {
        return this != LEAVE && this != RESET;
    }

    public static @Nullable DirectorAction byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }

    public static @Nullable DirectorAction byCommand(String s) {
        String k = s.toLowerCase(Locale.ROOT);
        for (DirectorAction a : values()) {
            if (a.command.equals(k) || a.icon.equals(k)) {
                return a;
            }
        }
        return null;
    }
}
