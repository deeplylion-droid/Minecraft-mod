package com.tsunami.client.render;

import com.tsunami.element.Element;
import com.tsunami.entity.AncientGolem;
import com.tsunami.entity.ElementalBoss;
import com.tsunami.entity.ElementalMob;
import com.tsunami.entity.ErrorBoss;
import com.tsunami.entity.GoldKing;
import com.tsunami.entity.IceGolem;
import com.tsunami.entity.MagmaDemon;
import com.tsunami.entity.Sandworm;
import com.tsunami.entity.SlimeKing;
import com.tsunami.entity.StormLord;
import com.tsunami.entity.VoidGod;
import java.util.Map;

/** Which animation each creature plays for each of its actions (the server's numbers, see the entities). */
public final class Specs {
    private Specs() {
    }

    private static Map<Integer, String> mob() {
        return Map.of(ElementalMob.ATTACK, "attack1", ElementalMob.CAST, "cast");
    }

    public static final AnimModel.Spec WATER = new AnimModel.Spec("elementale_acqua", mob(), 9.4F, 0.6F, 0.5F);
    public static final AnimModel.Spec MAGMA = new AnimModel.Spec("elementale_magma", mob(), 10.0F, 0.5F, 0.4F);
    public static final AnimModel.Spec TREE = new AnimModel.Spec("albero_furioso", mob(), 13.0F, 0.3F, 0.3F);
    public static final AnimModel.Spec SHADE = new AnimModel.Spec("ombra_vuoto", mob(), 10.0F, 0.7F, 0.5F);

    public static final AnimModel.Spec ICE_GOLEM = new AnimModel.Spec("golem_ghiaccio",
            Map.of(ElementalBoss.ATTACK, "attack1", IceGolem.SLAM, "slam", IceGolem.BREATH, "breath", IceGolem.SUMMON, "summon"), 22.0F, 0.45F, 0.35F);
    public static final AnimModel.Spec MAGMA_DEMON = new AnimModel.Spec("demone_magma",
            Map.of(ElementalBoss.ATTACK, "attack1", MagmaDemon.BREATH, "breath", MagmaDemon.METEOR, "meteor", MagmaDemon.SLAM, "slam"), 24.0F, 0.45F,
            0.35F);
    public static final AnimModel.Spec SLIME_KING = new AnimModel.Spec("re_melma",
            Map.of(ElementalBoss.ATTACK, "attack1", SlimeKing.JUMP, "jump", SlimeKing.SPIT, "spit", SlimeKing.SPLIT, "split"), 18.0F, 0.2F, 0.2F);
    public static final AnimModel.Spec ANCIENT_GOLEM = new AnimModel.Spec("golem_ancestrale",
            Map.of(ElementalBoss.ATTACK, "attack1", AncientGolem.ROOTS, "roots", AncientGolem.ROAR, "roar", AncientGolem.STOMP, "stomp",
                    AncientGolem.GRAB, "grab"), 28.0F, 0.4F, 0.3F);
    public static final AnimModel.Spec VOID_GOD = new AnimModel.Spec("dio_vuoto",
            Map.of(ElementalBoss.ATTACK, "attack1", VoidGod.CAST, "cast", VoidGod.BEAM, "beam", VoidGod.SUMMON, "summon"), 24.0F, 0.45F, 0.35F);

    // version 1.1
    public static final AnimModel.Spec STORM_SPIRIT = new AnimModel.Spec("spirito_tempesta", mob(), 9.4F, 0.6F, 0.5F);
    public static final AnimModel.Spec SCORPION = new AnimModel.Spec("scorpione_sabbia", mob(), 3.75F, 0.4F, 0.3F);
    public static final AnimModel.Spec GOLD_STATUE = new AnimModel.Spec("statua_oro", mob(), 5.5F, 0.4F, 0.3F);
    public static final AnimModel.Spec GLITCH_FRAGMENT = new AnimModel.Spec("frammento_glitch", mob(), 5.5F, 0.7F, 0.5F);
    /** The Error's fake copies use its model. */
    public static final AnimModel.Spec STORM_LORD = new AnimModel.Spec("signore_tempesta",
            Map.of(ElementalBoss.ATTACK, "attack1", StormLord.LIGHTNING, "lightning", StormLord.TORNADO, "tornado", StormLord.THUNDERCLAP,
                    "thunderclap", StormLord.SUMMON, "summon"), 24.0F, 0.45F, 0.35F);
    public static final AnimModel.Spec SANDWORM = new AnimModel.Spec("verme_sabbie",
            Map.of(ElementalBoss.ATTACK, "attack1", Sandworm.BURROW, "burrow", Sandworm.SANDBLAST, "sandblast", Sandworm.SWALLOW, "swallow",
                    Sandworm.SUMMON, "summon"), 10.0F, 0.3F, 0.3F);
    public static final AnimModel.Spec GOLD_KING = new AnimModel.Spec("re_oro",
            Map.of(ElementalBoss.ATTACK, "attack1", GoldKing.COINS, "coins", GoldKing.MIDAS, "midas", GoldKing.STOMP, "stomp", GoldKing.SUMMON,
                    "summon"), 9.0F, 0.45F, 0.35F);
    public static final AnimModel.Spec ERROR = new AnimModel.Spec("errore",
            Map.of(ElementalBoss.ATTACK, "attack1", ErrorBoss.DELETE, "delete", ErrorBoss.CLONE, "clone", ErrorBoss.LAG, "lag", ErrorBoss.COPY, "copy"),
            24.0F, 0.5F, 0.4F);
    /** The Error's clones: its model, its attack only. */
    public static final AnimModel.Spec ERROR_CLONE = new AnimModel.Spec("errore", mob(), 24.0F, 0.5F, 0.4F);

    public static AnimModel.Spec boss(Element e) {
        return switch (e) {
            case ACQUA -> ICE_GOLEM;
            case LAVA -> MAGMA_DEMON;
            case ACIDO -> SLIME_KING;
            case NATURA -> ANCIENT_GOLEM;
            case VUOTO -> VOID_GOD;
            case TEMPESTA -> STORM_LORD;
            case SABBIA -> SANDWORM;
            case ORO -> GOLD_KING;
            case GLITCH -> ERROR;
        };
    }
}
