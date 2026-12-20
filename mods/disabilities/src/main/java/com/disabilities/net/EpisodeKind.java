package com.disabilities.net;

/** What the server asks a player's client to do to its own body or camera. */
public enum EpisodeKind {
    /** Allergy: head snaps down, eyes water. */
    SNEEZE,
    /** Tourette motor tics, done by the client so they look natural to everyone. */
    TIC_HEAD,
    TIC_JUMP,
    TIC_SWING,
    TIC_CROUCH,
    TIC_SPIN,
    TIC_BLINK,
    TIC_HIT,
    /** Vertigo: the camera lurches as you trip. */
    STUMBLE,
    /** Amnesia: the inventory was shuffled. */
    FORGOT,
    /** Albinism: the sun burns. */
    SUNBURN,
    /** A giant landed nearby: the ground shakes ({@code arg} = strength, 0-100). */
    QUAKE,
    /** Gigantism: head against the ceiling. */
    BONK,
    /** Kyphosis: the back gets stuck. */
    SPASM,
    /** Alien hand: a slap in your own face. */
    SLAP,
    /** Alien hand: it drags you along. */
    YANK,
    /** Alien hand: it covers your eyes ({@code arg} = ticks). */
    COVER,
    /** Hyperacusis: a noise that hurts (also when started by a command). */
    EARS,
    /** Glass bones: a bone broke ({@code arg} = limb, see {@code Symptoms.ARM_R}...). */
    CRACK,
    /** Diabetes: you faint. */
    FAINT,
    /** Claustrophobia: a panic attack. */
    PANIC,
    /** Migraine: the aura starts. */
    AURA,
    /** Motion sickness: you throw up. */
    VOMIT;

    public static EpisodeKind byOrdinal(int ordinal) {
        EpisodeKind[] all = values();
        return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }

    public boolean isTic() {
        return this.name().startsWith("TIC_");
    }
}
