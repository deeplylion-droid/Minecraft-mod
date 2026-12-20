package com.letale.leprosy;

/**
 * The pieces that fall off a leper, in the order they fall: the left ear, the nose, the teeth, the
 * fingers of the right hand, the right ear, the left eye, the left arm, the left leg. Cartoon pieces,
 * no blood: where one was there is a smooth hole.
 */
public enum LeperPart {
    EAR_L("ear"), NOSE("nose"), TEETH("teeth"), FINGERS("fingers"), EAR_R("ear"), EYE("eye"), ARM("arm"), LEG("leg");

    /** The model of the piece (item and entity). */
    public final String model;

    LeperPart(String model) {
        this.model = model;
    }

    public int bit() {
        return 1 << this.ordinal();
    }

    /** The piece in a sentence, with its article ("il naso", "i denti"). */
    public String key() {
        return "letale.leper.part." + this.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The piece as a name ("Naso"), for the item. */
    public String nameKey() {
        return "letale.leper.name." + this.name().toLowerCase(java.util.Locale.ROOT);
    }

    public static LeperPart of(int i) {
        LeperPart[] all = values();
        return all[Math.floorMod(i, all.length)];
    }

    public static final int ALL = (1 << values().length) - 1;
}
