package com.prigioni.vehicle;

import com.prigioni.data.Side;
import com.prigioni.npc.Prisoner;
import java.util.List;
import net.minecraft.util.RandomSource;

/** Who the prisoners are: a striped uniform, a nickname; the bosses and the super criminals of the WGF. */
public final class Names {
    private Names() {
    }

    /** The prisoners' skins (textures/entity/prisoner/prisoner_N): 2 and 9 are slim. */
    public static final int SKINS = 12;

    private static final List<String> FIRST = List.of("Gino", "Totò", "Peppe", "Ciro", "Nino", "Sandro", "Franco", "Mimmo", "Tano", "Rocco", "Enzo",
            "Saverio", "Gigi", "Lello", "Pino", "Michele", "Carmine", "Nicola", "Ugo", "Bruno", "Tonio", "Vito", "Aldo", "Rino");
    private static final List<String> NICK = List.of("il Furbo", "Mani di Fata", "lo Svelto", "Scarpe Rotte", "il Biondo", "Faccia d'Angelo",
            "Cucchiaino", "il Muto", "Dita d'Oro", "il Topo", "Spaccavetri", "il Conte", "Polpetta", "Lampo", "il Nasone", "Tre Dita", "il Gatto",
            "Saponetta", "il Rosso", "Martello", "Caramella", "il Professore", "Bulldozer", "Ciabatta");

    /** The ten super criminals of the WGF: name shown, skin file, slim arms. */
    public record Wgf(String name, String skin, boolean slim) {
    }

    public static final List<Wgf> WGF = List.of(
            new Wgf("LyonWGF", "lyonwgf", false),
            new Wgf("SpinaWGF", "spinawgf", true),
            new Wgf("CicotobbiWGF", "cicotobbiwgf", false),
            new Wgf("PiadinaCalda", "piadinacalda", false),
            new Wgf("Strecatto", "strecatto", false),
            new Wgf("TheBadGeorge", "thebadgeorge", false),
            new Wgf("nameless24", "nameless24", false),
            new Wgf("AlexNauts_", "alexnauts", false),
            new Wgf("piace", "piace", false),
            new Wgf("MetalMavio", "metalmavio", false));

    /** The last nicknames given out: a new prisoner does not get one of them (a bus of three "Cucchiaino" looked wrong). */
    private static final java.util.ArrayDeque<String> RECENT = new java.util.ArrayDeque<>();

    public static String nick(RandomSource r) {
        String first = FIRST.get(r.nextInt(FIRST.size()));
        String nick = NICK.get(r.nextInt(NICK.size()));
        for (int i = 0; i < 12 && RECENT.contains(nick); i++) {
            nick = NICK.get(r.nextInt(NICK.size()));
        }
        RECENT.addLast(nick);
        while (RECENT.size() > 12) {
            RECENT.removeFirst();
        }
        return first + " \"" + nick + "\"";
    }

    /** A new ordinary prisoner. */
    public static void dress(Prisoner pr, Side side, RandomSource r) {
        int n = 1 + r.nextInt(SKINS);
        pr.setSkin("prisoner/prisoner_" + n, n == 2 || n == 9);
        pr.setSide(side);
        pr.setKind(Prisoner.Kind.NORMAL);
        pr.setNick(nick(r));
        // some hide a spoon
        pr.setSpoon(r.nextInt(4) == 0);
    }

    public static void boss(Prisoner pr, Side side) {
        pr.setSkin("boss", false);
        pr.setSide(side);
        pr.setKind(Prisoner.Kind.BOSS);
        pr.setNick("Don Vito \"il Boss\"");
        pr.setSpoon(false);
    }

    public static void wgf(Prisoner pr, Side side, Wgf who) {
        pr.setSkin("wgf/" + who.skin(), who.slim());
        pr.setSide(side);
        pr.setKind(Prisoner.Kind.SUPER);
        pr.setNick(who.name());
        pr.setSpoon(false);
    }
}
