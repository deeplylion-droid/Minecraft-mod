package com.soldi.economy;

/** Why money moved: the icon on the receipt and the words next to it ({@code soldi.reason.<id>}). */
public enum Reason {
    EAT("mangiare", true),
    SLEEP("dormire", true),
    CRAFT("fabbricare", true),
    NETHER("portale_nether", true),
    END("portale_end", true),
    RESPAWN("rinascere", true),
    TAX("tassa", true),
    TICKET("biglietto", true, "lotteria"),
    ROBBED("robin_dato", true, "robin"),
    SALE("vendita", false),
    BOUNTY("mostro", false),
    ADVANCEMENT("obiettivo", false),
    PAYDAY("paga", false),
    LOTTERY("lotteria", false),
    ROBIN("robin_avuto", false, "robin"),
    DIRECTOR("regista", false, "moneta"),
    FINE("multa", true, "moneta"),
    CASH_IN("versamento", false, "banconota"),
    CASH_OUT("prelievo", true, "banconota");

    public final String id;
    public final boolean expense;
    /** {@code textures/gui/hud/icone/<icon>.png} */
    public final String icon;

    Reason(String id, boolean expense) {
        this(id, expense, id);
    }

    Reason(String id, boolean expense, String icon) {
        this.id = id;
        this.expense = expense;
        this.icon = icon;
    }

    public static Reason byId(int i) {
        Reason[] all = values();
        return i >= 0 && i < all.length ? all[i] : DIRECTOR;
    }

    /** Moving money between the wallet and the pocket is neither earning nor spending. */
    public boolean counts() {
        return this != CASH_IN && this != CASH_OUT;
    }
}
