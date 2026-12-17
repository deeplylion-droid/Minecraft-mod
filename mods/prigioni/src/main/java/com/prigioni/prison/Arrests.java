package com.prigioni.prison;

import com.prigioni.ModSounds;
import com.prigioni.Prigioni;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.npc.Prisoner;
import com.prigioni.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jspecify.annotations.Nullable;

/** Stunning and cuffing: the baton, the handcuffs, the guards' arrests, for NPC prisoners and players alike. */
public final class Arrests {
    private Arrests() {
    }

    private static final Identifier FREEZE = Prigioni.id("stunned");

    /** A director uses the handcuffs on {@code target}. */
    public static boolean cuff(ServerPlayer sp, Entity target) {
        Side side = ModData.directorSide(sp);
        if (side == null) {
            Prisons.denied(sp, "prigioni.cuffs.not_director");
            return false;
        }
        ServerLevel level = (ServerLevel) sp.level();
        if (target instanceof Prisoner p) {
            if (p.side() != side) {
                Prisons.denied(sp, "prigioni.cuffs.not_yours");
                return false;
            }
            if (!p.isOut() && !p.isStunned()) {
                Prisons.denied(sp, "prigioni.cuffs.not_out");
                return false;
            }
            p.cuff(sp);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.CUFFS, SoundSource.PLAYERS, 1.0F, 1.0F);
            return true;
        }
        if (target instanceof ServerPlayer victim && ModData.prisonerSide(victim) == side) {
            if (!ModData.onTheRun(victim)) {
                Prisons.denied(sp, "prigioni.cuffs.not_out");
                return false;
            }
            if (!ModData.stunned(victim)) {
                Prisons.denied(sp, "prigioni.cuffs.stun_first");
                return false;
            }
            cuffPlayer(victim, sp);
            return true;
        }
        Prisons.denied(sp, "prigioni.cuffs.nobody");
        return false;
    }

    /** A player prisoner caught: straight back into the cell. */
    public static void cuffPlayer(ServerPlayer victim, @Nullable Entity by) {
        Side side = ModData.prisonerSide(victim);
        if (side == null) {
            return;
        }
        MinecraftServer server = victim.level().getServer();
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.CUFFS, SoundSource.PLAYERS, 1.0F, 1.0F);
        boolean wasOut = ModData.onTheRun(victim);
        com.prigioni.Prigioni.LOG.info("{} caught by {} (was out: {})", victim.getScoreboardName(), by == null ? "nobody" : by.getName().getString(), wasOut);
        victim.setAttached(ModData.ON_THE_RUN, 0L);
        unfreeze(victim);
        victim.removeAttached(ModData.STUNNED);
        Inmates.lockUp(victim, side, false);
        victim.sendSystemMessage(Component.translatable("prigioni.inmate.caught").withStyle(ChatFormatting.RED));
        if (wasOut) {
            Prisons.caught(server, side, victim, by);
        }
    }

    /** Down for a while (a baton, a bullet, a laser): can't move, stars over the head. */
    public static void stunPlayer(ServerPlayer sp, int ticks) {
        com.prigioni.Prigioni.LOG.info("{} stunned for {} ticks", sp.getScoreboardName(), ticks);
        long until = sp.level().getGameTime() + ticks;
        Long now = sp.getAttached(ModData.STUNNED);
        sp.setAttached(ModData.STUNNED, now == null ? until : Math.max(now, until));
        freeze(sp);
        Fx.stun((ServerLevel) sp.level(), sp);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.BATON, SoundSource.PLAYERS, 1.0F, 0.8F);
    }

    private static void freeze(LivingEntity e) {
        AttributeInstance speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(FREEZE) == null) {
            speed.addTransientModifier(new AttributeModifier(FREEZE, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        AttributeInstance jump = e.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null && jump.getModifier(FREEZE) == null) {
            jump.addTransientModifier(new AttributeModifier(FREEZE, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static void unfreeze(LivingEntity e) {
        AttributeInstance speed = e.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(FREEZE);
        }
        AttributeInstance jump = e.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(FREEZE);
        }
    }

    /** Every half second: the stun ends. */
    public static void tickStun(ServerPlayer sp) {
        Long until = sp.getAttached(ModData.STUNNED);
        if (until == null) {
            return;
        }
        if (until <= sp.level().getGameTime()) {
            sp.removeAttached(ModData.STUNNED);
            unfreeze(sp);
        } else {
            freeze(sp);
            if (sp.level().getGameTime() % 20 == 0) {
                Fx.stun((ServerLevel) sp.level(), sp);
            }
        }
    }
}
