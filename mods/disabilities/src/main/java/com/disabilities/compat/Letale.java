package com.disabilities.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * Playing together with Minecraft Letale (no dependency: everything is read from what Letale leaves
 * on the players). While Letale holds a player still (the death cinematic, the waking up) the
 * conditions wait, so nobody burns in the sun or bleeds while lying on the ground with the eyes closed.
 */
public final class Letale {
    private Letale() {
    }

    public static final boolean LOADED = FabricLoader.getInstance().isModLoaded("letale");
    /**
     * Letale lets the players stand up 60 ticks before its waking up ends on screen (its WAKE_TICKS 250
     * and LYING_TICKS 190): the conditions' clock waits that much more.
     */
    public static final int AFTER_HOLD = 60;
    /** The modifier Letale puts on the speed of everybody it holds still. */
    private static final Identifier FROZEN = Identifier.fromNamespaceAndPath("letale", "frozen");

    public static boolean holding(Player player) {
        if (!LOADED) {
            return false;
        }
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.getModifier(FROZEN) != null;
    }
}
