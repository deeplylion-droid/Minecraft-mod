package com.elementi.rule;

import com.elementi.Elementi;
import com.elementi.ModSounds;
import com.elementi.element.Exclusive;
import com.elementi.game.Match;
import com.elementi.game.MatchData;
import com.elementi.game.Member;
import com.elementi.net.Fx;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The things only one element can do: who tries without being him is stopped, and told whom to call. */
public final class Exclusives {
    private Exclusives() {
    }

    /** Obsidian, ancient debris and the ores of the deep: only for earth (data/elementi/tags/block). */
    public static final TagKey<Block> DEEP = TagKey.create(Registries.BLOCK, Elementi.id("solo_terra"));

    /** Told by the client: what to do when its own player cannot (a message, and the server hears of it). */
    public static @Nullable Consumer<Exclusive> onClient;

    private static final Map<UUID, Long> TOLD = new HashMap<>();
    /** The first time each thing is done everybody is told. */
    private static final Set<Exclusive> SAID = EnumSet.noneOf(Exclusive.class);
    /** Who is lighting a fire right now. */
    private static @Nullable Entity igniter;

    public static void init() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (!player.isSpectator() && level.getBlockState(pos).is(DEEP) && !Rules.can(player, Exclusive.DEEP)) {
                cannot(player, Exclusive.DEEP);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            if (state.is(DEEP) && !Rules.can(player, Exclusive.DEEP)) {
                cannot(player, Exclusive.DEEP);
                return false;
            }
            return true;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
            if (state.is(DEEP) && player instanceof ServerPlayer p) {
                done(p, Exclusive.DEEP);
            }
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            ItemStack stack = player.getItemInHand(hand);
            BlockState state = level.getBlockState(hit.getBlockPos());
            if (!player.isSpectator() && stack.is(Items.ENDER_EYE) && state.is(Blocks.END_PORTAL_FRAME) && !state.getValue(EndPortalFrameBlock.HAS_EYE)) {
                if (!Rules.can(player, Exclusive.EYES)) {
                    cannot(player, Exclusive.EYES);
                    return InteractionResult.FAIL;
                }
                if (player instanceof ServerPlayer p) {
                    done(p, Exclusive.EYES);
                }
            }
            return InteractionResult.PASS;
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            TOLD.clear();
            SAID.clear();
            igniter = null;
        });
    }

    /** A new match: everything is a first time again. */
    public static void reset() {
        TOLD.clear();
        SAID.clear();
    }

    // ------------------------------------------------------------------ telling

    /** He tried what is not his. */
    public static void cannot(Player player, Exclusive x) {
        if (player.level().isClientSide()) {
            if (onClient != null) {
                onClient.accept(x);
            }
        } else if (player instanceof ServerPlayer p) {
            tried(p, x, true);
        }
    }

    /** On the server: counted, heard by who is near, at most once a second. */
    public static void tried(ServerPlayer p, Exclusive x, boolean tell) {
        long now = p.level().getGameTime();
        Long last = TOLD.get(p.getUUID());
        if (last != null && now >= last && now - last < 20) {
            return;
        }
        TOLD.put(p.getUUID(), now);
        MatchData d = MatchData.get(p.level().getServer());
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.denied++;
            d.changed();
        }
        Bodies.sound(p, ModSounds.CANNOT, 0.8F, 1.0F);
        if (tell) {
            Fx.to(p, Fx.CANNOT, x.ordinal(), d.missing(x.element) ? 1 : 0, Match.who(d, x));
        }
    }

    /** He did what only he can do. */
    public static void done(ServerPlayer p, Exclusive x) {
        MatchData d = MatchData.get(p.level().getServer());
        if (d.phase != MatchData.Phase.RUNNING || (Rules.locks(p.level().getServer()) & x.bit()) == 0) {
            return;
        }
        Member m = d.member(p.getUUID());
        if (m != null) {
            m.exclusives++;
            d.changed();
        }
        if (SAID.add(x)) {
            Elementi.LOG.info("{} did what only {} can do: {}", p.getGameProfile().name(), x.element.id, x.id);
            if (x != Exclusive.DRAGON) {
                Fx.all(p.level().getServer(), Fx.DONE, x.ordinal(), 0, p.getGameProfile().name());
                Bodies.sound(p, ModSounds.EXCLUSIVE, 2.0F, 1.0F);
            }
        }
    }

    // ------------------------------------------------------------------ the portal of the Nether

    /** Everything that lights a fire for somebody goes through here. */
    public static <T> T by(@Nullable Entity who, Supplier<T> action) {
        Entity before = igniter;
        igniter = who;
        try {
            return action.get();
        } finally {
            igniter = before;
        }
    }

    /** A fire is about to become a portal: may it? */
    public static boolean portal(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel s) || (Rules.locks(s.getServer()) & Exclusive.PORTAL.bit()) == 0) {
            return true;
        }
        if (igniter instanceof ServerPlayer p) {
            if (Rules.can(p, Exclusive.PORTAL)) {
                done(p, Exclusive.PORTAL);
                return true;
            }
            cannot(p, Exclusive.PORTAL);
        }
        s.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.02);
        s.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
        return false;
    }

    // ------------------------------------------------------------------ the crystals of the End

    public static boolean crystal(ServerLevel level, DamageSource source) {
        if ((Rules.locks(level.getServer()) & Exclusive.CRYSTAL.bit()) == 0 || !(source.getEntity() instanceof ServerPlayer p)) {
            return true;
        }
        if (Rules.can(p, Exclusive.CRYSTAL)) {
            done(p, Exclusive.CRYSTAL);
            return true;
        }
        cannot(p, Exclusive.CRYSTAL);
        return false;
    }
}
