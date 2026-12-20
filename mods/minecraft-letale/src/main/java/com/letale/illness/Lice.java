package com.letale.illness;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.effect.ModEffects;
import com.letale.hazard.Hazards;
import com.letale.util.Fx;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jspecify.annotations.Nullable;

/**
 * Lice. They pass head to head (two heads close together for a couple of seconds; a helmet helps), with
 * a hat worn by someone who has them, and from the beds of the villages. The head itches: every twenty
 * seconds or so you scratch, and while you scratch your hands do nothing. They do not go by themselves
 * (only after a long while): shears do it, from a friend or by yourself (crouch and use them).
 */
public final class Lice {
    private Lice() {
    }

    public static final int TICKS = 18000;
    /** A bed in a village. */
    public static final float BED_CHANCE = 0.3F;
    /** Head to head: closer than this, for this many seconds, then this chance (times {@link #HELMET} with a helmet). */
    public static final double HEAD_DISTANCE = 0.75;
    public static final int HEAD_SECONDS = 2;
    public static final float HEAD_CHANCE = 0.35F;
    public static final float HELMET = 0.3F;
    /** A hat worn by someone with lice keeps them this long, and passes them on with this chance. */
    public static final int HAT_TICKS = 12000;
    public static final float HAT_CHANCE = 0.6F;
    public static final String HAT = "letale_lice";
    /** On average a scratch every this many seconds; a scratch lasts this many ticks. */
    public static final int SCRATCH_EVERY = 22;
    public static final int SCRATCH_TICKS = 40;
    private static final Identifier BUSY = Letale.id("scratching");

    public static boolean give(ServerPlayer p, net.minecraft.network.chat.@Nullable Component from, boolean force) {
        if (p.hasEffect(ModEffects.LICE) || (!force && !Contagion.open(p))) {
            return false;
        }
        p.addEffect(ModEffects.quiet(ModEffects.LICE, TICKS, 0));
        if (from == null) {
            Hazards.warn(p, "letale.lice.caught");
        } else {
            Hazards.warn(p, "letale.lice.caught_from", from);
        }
        return true;
    }

    public static boolean cure(ServerPlayer p) {
        if (!p.hasEffect(ModEffects.LICE)) {
            return false;
        }
        p.removeEffect(ModEffects.LICE);
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.1F);
        Fx.send(level, Fx.SNIP, p, 0.0F);
        return true;
    }

    /** Scratching: for a moment the hands are busy (no blows, slow digging). {@code head}: lice; otherwise chickenpox. */
    public static void scratch(ServerPlayer p, boolean head) {
        Sick.State st = Sick.of(p);
        st.scratchUntil = p.level().getGameTime() + SCRATCH_TICKS;
        busy(p, true);
        ServerLevel level = p.level();
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.ITCH, SoundSource.PLAYERS, 0.8F, 0.9F + level.getRandom().nextFloat() * 0.3F);
        Fx.send(level, Fx.SCRATCH, p, head ? SCRATCH_TICKS : -SCRATCH_TICKS);
        Hazards.note(p, head ? "letale.lice.itch" : "letale.pox.itch");
    }

    private static void busy(Player p, boolean on) {
        AttributeInstance attack = p.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance dig = p.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (attack == null || dig == null) {
            return;
        }
        attack.removeModifier(BUSY);
        dig.removeModifier(BUSY);
        if (on) {
            attack.addTransientModifier(new AttributeModifier(BUSY, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            dig.addTransientModifier(new AttributeModifier(BUSY, -0.85, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    static void tick(ServerPlayer p, Sick.State st, long now) {
        if (st.scratchUntil > 0L && now >= st.scratchUntil) {
            st.scratchUntil = 0L;
            busy(p, false);
        }
    }

    static void second(ServerPlayer p, Sick.State st, long now) {
        if (!p.hasEffect(ModEffects.LICE)) {
            st.heads.clear();
            return;
        }
        ServerLevel level = p.level();
        if (st.scratchUntil == 0L && level.getRandom().nextInt(SCRATCH_EVERY) == 0) {
            scratch(p, true);
        }
        // the hat on the head gets lice too
        ItemStack hat = p.getItemBySlot(EquipmentSlot.HEAD);
        if (!hat.isEmpty() && now % 400 < 20) {
            long until = now + HAT_TICKS;
            CustomData.update(DataComponents.CUSTOM_DATA, hat, tag -> tag.putLong(HAT, until));
        }
        // head to head
        for (ServerPlayer o : Contagion.near(level, p.getEyePosition(), HEAD_DISTANCE, p)) {
            if (o.hasEffect(ModEffects.LICE)) {
                continue;
            }
            int n = st.heads.merge(o.getUUID(), 1, Integer::sum);
            if (n >= HEAD_SECONDS) {
                st.heads.remove(o.getUUID());
                float chance = HEAD_CHANCE * (o.getItemBySlot(EquipmentSlot.HEAD).isEmpty() ? 1.0F : HELMET);
                if (Contagion.roll(level, chance)) {
                    give(o, p.getName(), false);
                }
            }
        }
        for (Iterator<Map.Entry<UUID, Integer>> it = st.heads.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            Player o = level.getPlayerByUUID(e.getKey());
            if (o == null || o.getEyePosition().distanceToSqr(p.getEyePosition()) > HEAD_DISTANCE * HEAD_DISTANCE) {
                it.remove();
            }
        }
    }

    /** A hat goes on a head: if someone with lice wore it lately, they come along. */
    public static void hatOn(ServerPlayer p, ItemStack hat) {
        CustomData data = hat.get(DataComponents.CUSTOM_DATA);
        if (data == null || p.hasEffect(ModEffects.LICE)) {
            return;
        }
        long until = data.copyTag().getLongOr(HAT, 0L);
        if (until > p.level().getGameTime() && Contagion.roll(p.level(), HAT_CHANCE)) {
            give(p, null, false);
        }
    }

    /** Sleeping in a bed of a village. */
    public static void slept(ServerPlayer p, BlockPos bed) {
        if (p.level().isVillage(bed) && Contagion.roll(p.level(), BED_CHANCE)) {
            if (give(p, null, false)) {
                Hazards.warn(p, "letale.lice.bed");
            }
        }
    }
}
