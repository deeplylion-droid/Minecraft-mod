package com.disabilities.server;

import com.disabilities.condition.Condition;
import com.disabilities.condition.HandAction;
import com.disabilities.condition.ModData;
import com.disabilities.condition.Picks;
import com.disabilities.condition.Status;
import com.disabilities.net.EpisodeKind;
import com.disabilities.net.Net;
import com.disabilities.sound.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Random;

/**
 * Everything the server does over time: sleep attacks, tics, freezes, stumbles, sneezes, bleeding,
 * sunburn, breath and stamina, a giant's steps, a stuck back, the alien hand. Sounds and particles
 * are sent to everyone nearby, so the others see and hear what happens to you.
 */
public final class Ailments {
    private Ailments() {
    }

    /** Obesity: ticks of sprinting before you run out of breath. */
    private static final float STAMINA = 80.0F;
    /** Tourette: harmless words shouted by vocal tics (translation keys disabilities.tic.word.N). */
    public static final int TIC_WORDS = 24;
    /** Tourette: the sounds of the vocal tics, in the same order as {@link ModSounds#VOCAL_TICS}. */
    private static final String[] TIC_SOUNDS = {"hm", "whistle", "hey", "click", "sniff", "grunt"};

    private static final Map<UUID, Tracker> TRACKERS = new HashMap<>();

    /** Server-only bookkeeping for one player. */
    private static final class Tracker {
        long nextSleep;
        long nextTic;
        long nextFreeze;
        long nextDrop;
        long nextShuffle;
        long nextStumble;
        long lastSneeze;
        long lastMessage;
        boolean yawned;
        float stamina = STAMINA;
        boolean breathless;
        int episodes;
        double lastX;
        double lastY;
        double lastZ;
        boolean hasLast;
        boolean moving;
        double dy;
        int caneTimer;
        int sunTicks;
        float allergen;
        double dh;
        // gigantism
        double stride;
        boolean wasOnGround = true;
        double airTop;
        int airTicks;
        long lastBonk;
        // hyperacusis
        long lastNoise;
        // kyphosis
        long nextSpasm;
        // alien hand
        long nextHand;
        int pendingHand = -1;
        long pendingHandAt;
        // analgesia
        long lastCalm;
        // the 1.2.0 conditions that change the body (casts, fainting, headache...)
        int body = -1;
        /** When the last big episode started: with every condition together they keep some distance. */
        long lastEpisode;
    }

    /** Gigantism: blocks walked between two heavy steps. */
    private static final double GIANT_STRIDE = 1.9;
    /** Gigantism: how far the ground shakes when a giant lands. */
    private static final double QUAKE_RANGE = 18.0;
    /** Alien hand: how far it reaches to punch or steal. */
    private static final double HAND_REACH = 3.5;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Ailments::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Chooser.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            TRACKERS.remove(handler.player.getUUID());
            MoreAilments.forget(handler.player);
        });
        MoreAilments.init();
        ServerPlayNetworking.registerGlobalReceiver(Net.Bonk.TYPE, (payload, context) -> bonk(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(Net.Noise.TYPE, (payload, context) -> earPain(context.player()));

        // nobody can hurt you while you are choosing
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !(entity instanceof ServerPlayer player) || !Chooser.isChoosing(player) && !AllAtOnce.choosing(player));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (entity instanceof ServerPlayer player && damage > 0.0F) {
                afterDamage(player, source, damage);
                MoreAilments.afterDamage(player, source, damage);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            TRACKERS.remove(newPlayer.getUUID());
            MoreAilments.forget(newPlayer);
            newPlayer.setAttached(ModData.STATUS, Status.NONE);
            newPlayer.setAttached(ModData.SYMPTOMS, com.disabilities.condition.Symptoms.NONE);
            MinecraftServer server = newPlayer.level().getServer();
            if (AllAtOnce.in(oldPlayer)) {
                // every disability at once: at the end of the tick, when the new player surely has the old one's data
                AllAtOnce.respawned(newPlayer, !alive);
                return;
            }
            if (!alive && server.getGameRules().get(ModRules.REROLL_ON_DEATH) && !ModData.picks(newPlayer).isEmpty()) {
                Chooser.clear(newPlayer, true);
                return;
            }
            Body.refresh(newPlayer);
            if (!alive) {
                Chooser.giveAids(newPlayer, true);
            }
        });
        // right-click a sleeping friend (or a sleepwalker) to wake them up, a fainted one to feed them
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!level.isClientSide() && entity instanceof ServerPlayer target && player instanceof ServerPlayer waker) {
                if (ModData.asleep(target)) {
                    wake(target, waker);
                    return InteractionResult.SUCCESS;
                }
                if (ModData.sleepwalking(target)) {
                    MoreAilments.wakeWalker(target, waker);
                    return InteractionResult.SUCCESS;
                }
                if (ModData.fainted(target) && hand == InteractionHand.MAIN_HAND) {
                    return MoreAilments.feed(target, waker, hand);
                }
            }
            return InteractionResult.PASS;
        });
    }

    /** Resets the timers (new conditions, respawn). */
    public static void forget(ServerPlayer player) {
        TRACKERS.remove(player.getUUID());
        MoreAilments.forget(player);
    }

    private static Tracker tracker(ServerPlayer player) {
        return TRACKERS.computeIfAbsent(player.getUUID(), id -> new Tracker());
    }

    private static int between(RandomSource random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private static boolean episodesOn(ServerPlayer player) {
        return player.level().getServer().getGameRules().get(ModRules.EPISODES);
    }

    /** Players whose inventory another mod has just emptied (a new game: Minecraft Letale). */
    private static final java.util.Set<UUID> WIPED = new java.util.HashSet<>();

    /** From the mixin on Inventory.clearContent: next tick, a fresh start for the conditions and the aids back. */
    public static void afterWipe(ServerPlayer player) {
        WIPED.add(player.getUUID());
    }

    private static void freshStart(MinecraftServer server) {
        if (WIPED.isEmpty()) {
            return;
        }
        for (UUID id : WIPED) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || ModData.picks(player).isEmpty()) {
                continue;
            }
            player.setAttached(ModData.STATUS, Status.NONE);
            player.setAttached(ModData.SYMPTOMS, com.disabilities.condition.Symptoms.NONE);
            forget(player);
            Body.refresh(player);
            Chooser.giveAids(player, false);
        }
        WIPED.clear();
    }

    private static void tick(MinecraftServer server) {
        Chooser.tick(server);
        freshStart(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            Picks picks = ModData.picks(player);
            if (picks.isEmpty()) {
                continue;
            }
            try {
                tickPlayer(player, picks, tracker(player));
            } catch (RuntimeException e) {
                com.disabilities.Disabilities.LOGGER.error("Disabilities: error while ticking {}", player.getGameProfile().name(), e);
            }
        }
    }

    private static void tickPlayer(ServerPlayer player, Picks picks, Tracker t) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        RandomSource random = player.getRandom();
        // Minecraft Letale is holding everybody still (death cinematic, waking up): the conditions wait
        if (com.disabilities.compat.Letale.holding(player)) {
            return;
        }
        boolean episodes = episodesOn(player);

        if (t.hasLast) {
            double dx = player.getX() - t.lastX;
            double dz = player.getZ() - t.lastZ;
            t.dy = player.getY() - t.lastY;
            t.moving = dx * dx + dz * dz > 0.0016;
            t.dh = Math.sqrt(dx * dx + dz * dz);
        }
        t.lastX = player.getX();
        t.lastY = player.getY();
        t.lastZ = player.getZ();
        t.hasLast = true;

        Status status = ModData.status(player);
        boolean asleep = status.asleep(now);

        // attributes follow the episodes: refresh when one starts or ends
        int bits = (asleep ? 1 : 0) | (status.frozen(now) ? 2 : 0) | (status.winded(now) ? 4 : 0) | (t.breathless ? 8 : 0)
                | (status.inPain(now) ? 16 : 0) | (status.spasm(now) ? 32 : 0);
        if (bits != t.episodes) {
            if ((t.episodes & 1) != 0 && !asleep) {
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            t.episodes = bits;
            Body.refresh(player);
        }
        int body = MoreAilments.bodyBits(player, now);
        if (body != t.body) {
            t.body = body;
            Body.refresh(player);
        }
        MoreAilments.tick(player, picks, now, episodes);

        if (picks.has(Condition.BLIND)) {
            tickBlind(player, t);
        }
        if (picks.has(Condition.ALBINISM)) {
            tickAlbinism(player, t, now);
        }
        if (picks.has(Condition.ONE_ARM)) {
            tickOneArm(player);
        }
        if (picks.has(Condition.ONE_LEG) && player.isSprinting()) {
            player.setSprinting(false);
        }
        if (picks.has(Condition.OBESITY)) {
            tickObesity(player, t, now, status);
        }
        if (picks.has(Condition.ASTHMA)) {
            tickAsthma(player, t, now);
        }
        if (status.bleeding(now)) {
            tickBleeding(player, now);
        }
        if (picks.has(Condition.GIGANTISM)) {
            tickGiant(player, t);
        }
        if (picks.has(Condition.KYPHOSIS)) {
            tickHump(player);
        }
        if (picks.has(Condition.ANALGESIA)) {
            tickAnalgesia(player, now);
        }
        if (t.pendingHand >= 0 && now >= t.pendingHandAt) {
            HandAction action = HandAction.byOrdinal(t.pendingHand);
            t.pendingHand = -1;
            if (action != null) {
                handImpact(player, action);
            }
        }
        if (asleep) {
            if (now % 50 == 0) {
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.SNORE, SoundSource.PLAYERS, 1.0F,
                        0.9F + random.nextFloat() * 0.2F);
            }
            if (player.isInWater() || player.isInLava() || player.isOnFire()) {
                wake(player, null);
            }
            player.setSprinting(false);
            if (player.isUsingItem()) {
                player.stopUsingItem();
            }
        }
        if (!episodes) {
            return;
        }
        if (picks.has(Condition.TOURETTE) && !asleep) {
            tickTourette(player, t, now);
        }
        if (tooSoon(player, t, now)) {
            return;
        }
        if (picks.has(Condition.NARCOLEPSY) && !asleep) {
            tickNarcolepsy(player, t, now);
        }
        if (picks.has(Condition.PARKINSON) && !asleep) {
            tickParkinson(player, t, now, status);
        }
        if (picks.has(Condition.AMNESIA)) {
            if (t.nextShuffle == 0) {
                t.nextShuffle = now + between(random, 6000, 10800);
            }
            if (now >= t.nextShuffle) {
                t.nextShuffle = now + between(random, 6000, 10800);
                forgetInventory(player);
            }
        }
        if (picks.has(Condition.VERTIGO) && !asleep) {
            if (t.nextStumble == 0) {
                t.nextStumble = now + between(random, 1200, 3000);
            }
            if (now >= t.nextStumble) {
                if (player.onGround() && t.moving && !status.frozen(now)) {
                    stumble(player);
                    t.nextStumble = now + between(random, 1200, 3000);
                } else {
                    t.nextStumble = now + 60;
                }
            }
        }
        if (picks.has(Condition.ALLERGY) && !asleep && now % 20 == 0) {
            tickAllergy(player, t, now);
        }
        if (picks.has(Condition.KYPHOSIS) && !asleep) {
            if (t.nextSpasm == 0) {
                t.nextSpasm = now + between(random, 2400, 6000);
            }
            if (now >= t.nextSpasm) {
                if (player.onGround() && !status.spasm(now) && !status.frozen(now)) {
                    spasm(player, between(random, 50, 80));
                    t.nextSpasm = now + between(random, 2400, 6000);
                } else {
                    t.nextSpasm = now + 60;
                }
            }
        }
        if (picks.has(Condition.ALIEN_HAND) && !asleep) {
            if (t.nextHand == 0) {
                t.nextHand = now + between(random, 600, 1400);
            }
            if (now >= t.nextHand) {
                if (status.hand(now) < 0 && t.pendingHand < 0) {
                    alienHand(player, null);
                    t.nextHand = now + between(random, 900, 2400);
                } else {
                    t.nextHand = now + 40;
                }
            }
        }
    }

    /** "Every disability at once" (1.3.0): one episode at a time, with a few seconds to breathe in between. */
    private static boolean tooSoon(ServerPlayer player, Tracker t, long now) {
        return AllAtOnce.in(player) && now - t.lastEpisode < com.disabilities.config.AllFile.get().gapTicks();
    }

    /** True if another episode (sleepwalking...) may start now; it counts as the last one. */
    static boolean mayStart(ServerPlayer player, long now) {
        Tracker t = tracker(player);
        if (tooSoon(player, t, now)) {
            return false;
        }
        t.lastEpisode = now;
        return true;
    }

    private static void episode(ServerPlayer player) {
        tracker(player).lastEpisode = player.level().getGameTime();
    }

    /** Conditions that go away while the others stay (1.3.0): whatever they were doing stops. */
    static void dropped(ServerPlayer player, long lost) {
        if (lost == 0L) {
            return;
        }
        long now = player.level().getGameTime();
        if ((lost & Condition.NARCOLEPSY.bit()) != 0 && ModData.asleep(player)) {
            wake(player, null);
        }
        Status s = ModData.status(player);
        Status n = s;
        if ((lost & Condition.PARKINSON.bit()) != 0) {
            n = n.withFreeze(0);
        }
        if ((lost & Condition.KYPHOSIS.bit()) != 0) {
            n = n.withSpasm(0);
        }
        if ((lost & Condition.HYPERACUSIS.bit()) != 0) {
            n = n.withPain(0);
        }
        if ((lost & Condition.HEMOPHILIA.bit()) != 0) {
            n = n.withBleed(0);
        }
        if ((lost & Condition.ALIEN_HAND.bit()) != 0) {
            n = n.withHand(0, -1);
            tracker(player).pendingHand = -1;
        }
        if ((lost & Condition.GIGANTISM.bit()) != 0) {
            n = n.withBonk(0);
        }
        if ((lost & Condition.OBESITY.bit()) != 0) {
            n = n.withWinded(0);
        }
        if ((lost & Condition.AMNESIA.bit()) != 0) {
            n = n.withConfused(0);
        }
        if (!n.equals(s)) {
            player.setAttached(ModData.STATUS, n);
        }
        MoreAilments.dropped(player, lost, now);
    }

    /** Conditions that arrive while the others stay (1.3.0): their first episode comes within their turn. */
    static void gained(ServerPlayer player, long gained) {
        if (gained == 0L || !AllAtOnce.in(player)) {
            return;
        }
        long now = player.level().getGameTime();
        int turn = com.disabilities.config.AllFile.get().turnTicks();
        RandomSource random = player.getRandom();
        Tracker t = tracker(player);
        if ((gained & Condition.NARCOLEPSY.bit()) != 0) {
            t.nextSleep = now + between(random, turn / 6, turn * 2 / 3);
        }
        if ((gained & Condition.KYPHOSIS.bit()) != 0) {
            t.nextSpasm = now + between(random, turn / 6, turn * 2 / 3);
        }
        if ((gained & Condition.ALIEN_HAND.bit()) != 0) {
            t.nextHand = now + between(random, turn / 10, turn / 4);
        }
        MoreAilments.gained(player, gained, now, turn);
    }

    // ---------------------------------------------------------------- senses

    private static void tickBlind(ServerPlayer player, Tracker t) {
        boolean cane = player.getMainHandItem().is(com.disabilities.item.ModItems.WHITE_CANE)
                || player.getOffhandItem().is(com.disabilities.item.ModItems.WHITE_CANE);
        if (!cane || !t.moving || !player.onGround()) {
            t.caneTimer = 0;
            return;
        }
        if (++t.caneTimer >= 11) {
            t.caneTimer = 0;
            Vec3 tip = player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(0.8));
            player.level().playSound(null, tip.x, tip.y, tip.z, ModSounds.CANE_TAP, SoundSource.PLAYERS, 0.55F,
                    0.95F + player.getRandom().nextFloat() * 0.15F);
        }
    }

    private static boolean inSun(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        return level.isBrightOutside() && !level.isRainingAt(head) && level.canSeeSky(head) && !player.isInWater();
    }

    /** Every disability at once (1.3.0): the sun alone does not kill, or everybody would be dead within a minute. */
    private static final float SUN_LEAVES = 4.0F;

    private static void tickAlbinism(ServerPlayer player, Tracker t, long now) {
        if (!inSun(player) || !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            t.sunTicks = 0;
            return;
        }
        t.sunTicks++;
        ServerLevel level = player.level();
        if (t.sunTicks % 6 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + player.getBbHeight() * 0.8, player.getZ(), 2,
                    0.2, 0.15, 0.2, 0.01);
        }
        if (t.sunTicks >= 60 && t.sunTicks % 40 == 0) {
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4F, 1.6F);
            if (!AllAtOnce.in(player) || com.disabilities.config.AllFile.get().sunKills || player.getHealth() > SUN_LEAVES) {
                player.hurtServer(level, level.damageSources().source(ModDamage.SUNBURN), 1.0F);
            }
            send(player, new Net.Episode(EpisodeKind.SUNBURN, 0));
            if (now - t.lastMessage > 600) {
                t.lastMessage = now;
                player.sendOverlayMessage(Component.translatable("disabilities.msg.sunburn").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    // ---------------------------------------------------------------- body

    /** Two-handed items: no bows, crossbows, tridents or spears with one arm. */
    public static boolean twoHanded(ItemStack stack) {
        return stack.is(Items.BOW) || stack.is(Items.CROSSBOW) || stack.is(Items.TRIDENT) || stack.is(ItemTags.SPEARS);
    }

    private static void tickOneArm(ServerPlayer player) {
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()) {
            ItemStack stack = offhand.copy();
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            player.sendOverlayMessage(Component.translatable("disabilities.msg.one_arm").withStyle(ChatFormatting.YELLOW));
        }
        if (player.isUsingItem() && twoHanded(player.getUseItem())) {
            player.stopUsingItem();
        }
    }

    private static void tickObesity(ServerPlayer player, Tracker t, long now, Status status) {
        ServerLevel level = player.level();
        if (status.winded(now)) {
            player.setSprinting(false);
            if (now % 22 == 0) {
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.PANT, SoundSource.PLAYERS, 0.9F,
                        0.95F + player.getRandom().nextFloat() * 0.1F);
            }
            if (now % 8 == 0) {
                level.sendParticles(ParticleTypes.FALLING_WATER, player.getX(), player.getY() + player.getBbHeight() * 0.85, player.getZ(), 2,
                        0.25, 0.1, 0.25, 0.0);
            }
            return;
        }
        if (player.isSprinting()) {
            t.stamina -= 1.0F;
        } else {
            t.stamina = Math.min(STAMINA, t.stamina + 0.5F);
        }
        if (t.stamina <= 0.0F) {
            t.stamina = STAMINA * 0.5F;
            player.setSprinting(false);
            setStatus(player, status.withWinded(now + 140));
            player.sendOverlayMessage(Component.translatable("disabilities.msg.winded").withStyle(ChatFormatting.YELLOW));
        }
    }

    public static boolean isBreathless(ServerPlayer player) {
        Tracker t = TRACKERS.get(player.getUUID());
        return t != null && t.breathless;
    }

    private static void tickAsthma(ServerPlayer player, Tracker t, long now) {
        ServerLevel level = player.level();
        int max = player.getMaxAirSupply();
        int drain = 0;
        if (player.isSprinting()) {
            drain += 3;
        }
        if (player.onClimbable() && t.dy > 0.05) {
            drain += 2;
        }
        if (player.isSwimming()) {
            drain += 1;
        }
        if (drain > 0) {
            player.setAirSupply(Math.max(0, player.getAirSupply() - drain));
        }
        if (!t.breathless && player.getAirSupply() <= max * 0.15F) {
            t.breathless = true;
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 1.1F);
            player.sendOverlayMessage(Component.translatable("disabilities.msg.breathless").withStyle(ChatFormatting.RED));
        } else if (t.breathless && player.getAirSupply() >= max * 0.5F) {
            t.breathless = false;
        }
        if (t.breathless) {
            player.setSprinting(false);
            if (now % 30 == 0) {
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.WHEEZE, SoundSource.PLAYERS, 0.9F,
                        0.95F + player.getRandom().nextFloat() * 0.1F);
            }
        }
    }

    /** True while the asthma rules hold the breath back (no recovery while you run or climb). */
    public static boolean exerting(Player player) {
        return player.isSprinting() || player.isSwimming() || player.onClimbable() && player.getDeltaMovement().y > 0.05;
    }

    /** Inhaler: all the breath back at once. */
    public static void catchBreath(ServerPlayer player) {
        player.setAirSupply(player.getMaxAirSupply());
        Tracker t = tracker(player);
        t.breathless = false;
        t.stamina = STAMINA;
        Status status = ModData.status(player);
        if (status.winded(player.level().getGameTime())) {
            setStatus(player, status.withWinded(0));
        }
    }

    /** Called when a player jumps: asthma and obesity pay for it. */
    public static void onJump(ServerPlayer player) {
        Picks picks = ModData.picks(player);
        if (picks.has(Condition.ASTHMA)) {
            player.setAirSupply(Math.max(0, player.getAirSupply() - 20));
        }
        if (picks.has(Condition.OBESITY)) {
            Tracker t = tracker(player);
            t.stamina -= 12.0F;
        }
    }

    // ---------------------------------------------------------------- health

    private static void afterDamage(ServerPlayer player, DamageSource source, float damage) {
        long now = player.level().getGameTime();
        Picks picks = ModData.picks(player);
        if (picks.has(Condition.HEMOPHILIA) && !source.is(ModDamage.BLEEDING) && !source.is(ModDamage.SUNBURN) && damage >= 0.5F) {
            Status status = ModData.status(player);
            long base = Math.max(now, status.bleedUntil());
            long until = Math.min(now + 1200, base + 160 + (long) (damage * 20));
            if (!status.bleeding(now)) {
                player.sendOverlayMessage(Component.translatable("disabilities.msg.bleeding").withStyle(ChatFormatting.DARK_RED));
            }
            setStatus(player, status.withBleed(until));
        }
        if (picks.has(Condition.NARCOLEPSY) && episodesOn(player) && !ModData.asleep(player) && safe(player)
                && player.getRandom().nextFloat() < 0.12F) {
            fallAsleep(player, 50, true);
        }
        if (picks.has(Condition.ANALGESIA) && damage >= 3.0F && player.isAlive()) {
            Tracker t = tracker(player);
            if (now - t.lastCalm > 100) {
                t.lastCalm = now;
                bubble(player, Component.translatable("disabilities.bubble.calm." + player.getRandom().nextInt(4))
                        .withStyle(ChatFormatting.GREEN), 50);
            }
        }
    }

    private static void tickBleeding(ServerPlayer player, long now) {
        ServerLevel level = player.level();
        if (now % 3 == 0) {
            RandomSource random = player.getRandom();
            double y = player.getY() + player.getBbHeight() * (0.3 + random.nextDouble() * 0.5);
            DustParticleOptions blood = new DustParticleOptions(0x8A0303, 1.1F);
            // the others see the blood on the body; the bleeding player only sees drops at their feet
            for (ServerPlayer viewer : level.players()) {
                if (viewer == player) {
                    level.sendParticles(viewer, blood, false, false, player.getX(), player.getY() + 0.15, player.getZ(), 1, 0.25, 0.05, 0.25, 0.0);
                } else if (viewer.distanceToSqr(player) < 48 * 48) {
                    level.sendParticles(viewer, blood, false, false, player.getX(), y, player.getZ(), 2, 0.22, 0.1, 0.22, 0.0);
                    level.sendParticles(viewer, ParticleTypes.DRIPPING_DRIPSTONE_LAVA, false, false, player.getX(), y, player.getZ(), 1, 0.2, 0.1, 0.2,
                            0.0);
                }
            }
        }
        if (now % 40 == 0) {
            player.hurtServer(level, level.damageSources().source(ModDamage.BLEEDING), 1.0F);
        }
    }

    public static boolean canBandage(Player patient) {
        return patient.getHealth() < patient.getMaxHealth() || ModData.status(patient).bleeding(patient.level().getGameTime());
    }

    public static void bandage(ServerPlayer patient, ServerPlayer nurse) {
        Status status = ModData.status(patient);
        long now = patient.level().getGameTime();
        if (status.bleeding(now)) {
            setStatus(patient, status.withBleed(0));
            patient.sendOverlayMessage(Component.translatable("disabilities.msg.bandaged").withStyle(ChatFormatting.GREEN));
            if (nurse != patient) {
                nurse.sendOverlayMessage(Component.translatable("disabilities.msg.bandaged_other", patient.getDisplayName())
                        .withStyle(ChatFormatting.GREEN));
            }
        }
        patient.heal(2.0F);
        patient.level().playSound(null, patient.getX(), patient.getY() + 1, patient.getZ(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 1.2F);
        patient.level().sendParticles(ParticleTypes.HEART, patient.getX(), patient.getY() + patient.getBbHeight(), patient.getZ(), 2,
                0.3, 0.2, 0.3, 0.0);
    }

    /** Hemophilia: while you bleed nothing heals you, only a bandage. */
    public static boolean blocksHealing(Player player) {
        return ModData.has(player, Condition.HEMOPHILIA) && ModData.status(player).bleeding(player.level().getGameTime());
    }

    // ---------------------------------------------------------------- neuro

    private static boolean safe(ServerPlayer player) {
        return player.onGround() && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying()
                && !player.getAbilities().flying && !player.isOnFire() && !player.isSleeping() && player.isAlive();
    }

    private static void tickNarcolepsy(ServerPlayer player, Tracker t, long now) {
        RandomSource random = player.getRandom();
        if (t.nextSleep == 0) {
            t.nextSleep = now + between(random, 3600, 7200);
        }
        if (!t.yawned && now >= t.nextSleep - 60) {
            t.yawned = true;
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.YAWN, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("disabilities.msg.sleepy").withStyle(ChatFormatting.AQUA));
        }
        if (now >= t.nextSleep) {
            if (safe(player)) {
                fallAsleep(player, between(random, 100, 160), false);
                t.nextSleep = now + between(random, 3600, 7200);
                t.yawned = false;
            } else {
                t.nextSleep = now + 40;
            }
        }
    }

    public static boolean fallAsleep(ServerPlayer player, int ticks, boolean cataplexy) {
        episode(player);
        long now = player.level().getGameTime();
        Status status = ModData.status(player);
        if (status.asleep(now)) {
            return false;
        }
        setStatus(player, status.withSleep(now + ticks));
        player.setSprinting(false);
        player.stopUsingItem();
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1.0F, 0.8F);
        player.sendOverlayMessage(Component.translatable(cataplexy ? "disabilities.msg.cataplexy" : "disabilities.msg.asleep")
                .withStyle(ChatFormatting.AQUA));
        Body.refresh(player);
        return true;
    }

    public static void wake(ServerPlayer player, ServerPlayer waker) {
        Status status = ModData.status(player);
        setStatus(player, status.withSleep(0));
        Body.refresh(player);
        if (waker != null) {
            player.sendOverlayMessage(Component.translatable("disabilities.msg.woken_by", waker.getDisplayName()).withStyle(ChatFormatting.AQUA));
            waker.sendOverlayMessage(Component.translatable("disabilities.msg.woke", player.getDisplayName()).withStyle(ChatFormatting.AQUA));
        }
    }

    private static void tickTourette(ServerPlayer player, Tracker t, long now) {
        RandomSource random = player.getRandom();
        if (t.nextTic == 0) {
            t.nextTic = now + between(random, 100, 300);
        }
        if (now < t.nextTic) {
            return;
        }
        t.nextTic = now + (random.nextFloat() < 0.25F ? between(random, 8, 30) : between(random, 160, 480));
        tic(player, -1);
    }

    /** A tic: {@code kind} -1 for a random one, 0-6 motor, 7 vocal sound, 8 word. */
    public static void tic(ServerPlayer player, int kind) {
        RandomSource random = player.getRandom();
        ServerLevel level = player.level();
        if (kind < 0) {
            float r = random.nextFloat();
            kind = r < 0.55F ? -2 : r < 0.85F ? 7 : 8;
        }
        if (kind == -2) {
            float r = random.nextFloat();
            EpisodeKind motor = r < 0.25F ? EpisodeKind.TIC_HEAD : r < 0.40F ? EpisodeKind.TIC_JUMP : r < 0.60F ? EpisodeKind.TIC_SWING
                    : r < 0.70F ? EpisodeKind.TIC_CROUCH : r < 0.80F ? EpisodeKind.TIC_SPIN : r < 0.95F ? EpisodeKind.TIC_BLINK : EpisodeKind.TIC_HIT;
            send(player, new Net.Episode(motor, random.nextInt(1000)));
        } else if (kind < 7) {
            EpisodeKind motor = EpisodeKind.values()[EpisodeKind.TIC_HEAD.ordinal() + kind];
            send(player, new Net.Episode(motor, random.nextInt(1000)));
        } else if (kind == 7) {
            int i = random.nextInt(ModSounds.VOCAL_TICS.length);
            SoundEvent sound = ModSounds.VOCAL_TICS[i];
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, 1.2F,
                    0.9F + random.nextFloat() * 0.2F);
            bubble(player, Component.translatable("disabilities.tic.sound." + TIC_SOUNDS[i]).withStyle(ChatFormatting.RED), 30);
        } else {
            Component word = Component.translatable("disabilities.tic.word." + random.nextInt(TIC_WORDS));
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.TIC_HEY, SoundSource.PLAYERS, 1.2F,
                    0.8F + random.nextFloat() * 0.4F);
            Component line = Component.translatable("chat.type.text", player.getDisplayName(), word.copy().withStyle(ChatFormatting.RED));
            for (ServerPlayer other : level.players()) {
                if (other.distanceToSqr(player) < 48 * 48) {
                    other.sendSystemMessage(line);
                }
            }
            bubble(player, word.copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD), 50);
        }
    }

    private static void tickParkinson(ServerPlayer player, Tracker t, long now, Status status) {
        RandomSource random = player.getRandom();
        if (t.nextFreeze == 0) {
            t.nextFreeze = now + between(random, 900, 2000);
        }
        if (!status.frozen(now) && now >= t.nextFreeze) {
            if (player.onGround() && t.moving) {
                freeze(player, between(random, 40, 80));
                t.nextFreeze = now + between(random, 900, 2000);
            } else {
                t.nextFreeze = now + 40;
            }
        }
        if (t.nextDrop == 0) {
            t.nextDrop = now + between(random, 2400, 6000);
        }
        if (now >= t.nextDrop) {
            if (!player.getMainHandItem().isEmpty()) {
                dropHeld(player, "disabilities.msg.slipped");
                t.nextDrop = now + between(random, 2400, 6000);
            } else {
                t.nextDrop = now + 200;
            }
        }
    }

    public static void freeze(ServerPlayer player, int ticks) {
        episode(player);
        long now = player.level().getGameTime();
        setStatus(player, ModData.status(player).withFreeze(now + ticks));
        player.setSprinting(false);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.frozen").withStyle(ChatFormatting.YELLOW));
        Body.refresh(player);
    }

    private static void dropHeld(ServerPlayer player, String message) {
        if (player.getMainHandItem().isEmpty()) {
            return;
        }
        player.drop(false);
        player.sendOverlayMessage(Component.translatable(message).withStyle(ChatFormatting.YELLOW));
    }

    /** Amnesia: the main inventory is shuffled. */
    public static void forgetInventory(ServerPlayer player) {
        episode(player);
        Inventory inventory = player.getInventory();
        List<ItemStack> items = new ArrayList<>();
        int filled = 0;
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            ItemStack stack = inventory.getItem(i);
            items.add(stack);
            if (!stack.isEmpty()) {
                filled++;
            }
        }
        if (filled >= 2) {
            Collections.shuffle(items, new Random(player.getRandom().nextLong()));
            for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
                inventory.setItem(i, items.get(i));
            }
            inventory.setChanged();
        }
        long now = player.level().getGameTime();
        setStatus(player, ModData.status(player).withConfused(now + 100));
        send(player, new Net.Episode(EpisodeKind.FORGOT, 0));
        player.sendOverlayMessage(Component.translatable("disabilities.msg.forgot").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Vertigo: you trip sideways. */
    public static void stumble(ServerPlayer player) {
        episode(player);
        RandomSource random = player.getRandom();
        Vec3 look = player.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4) {
            look = new Vec3(0, 0, 1);
        }
        look = look.normalize();
        Vec3 side = new Vec3(-look.z, 0, look.x).scale(random.nextBoolean() ? 1 : -1);
        Vec3 push = side.scale(0.45).add(look.scale(0.15)).add(0, 0.18, 0);
        player.setDeltaMovement(player.getDeltaMovement().add(push));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1.0F, 1.2F);
        send(player, new Net.Episode(EpisodeKind.STUMBLE, random.nextBoolean() ? 1 : -1));
        player.sendOverlayMessage(Component.translatable("disabilities.msg.stumble").withStyle(ChatFormatting.DARK_AQUA));
    }

    /** How much pollen or hay a block gives off (0 = none). */
    private static float allergen(BlockState state) {
        if (state.is(BlockTags.FLOWERS) || state.is(Blocks.HAY_BLOCK)) {
            return 1.0F;
        }
        if (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.BUSH)) {
            return 0.6F;
        }
        return state.is(BlockTags.LEAVES) ? 0.35F : 0.0F;
    }

    private static void tickAllergy(ServerPlayer player, Tracker t, long now) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        BlockPos center = player.blockPosition();
        float found = 0.0F;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 48; i++) {
            pos.set(center.getX() + random.nextInt(11) - 5, center.getY() + random.nextInt(6) - 2, center.getZ() + random.nextInt(11) - 5);
            found += allergen(level.getBlockState(pos));
        }
        int animals = level.getEntitiesOfClass(Animal.class, new AABB(center).inflate(6)).size();
        float exposure = Mth.clamp(found / 8.0F + animals * 0.25F, 0.0F, 1.0F);
        t.allergen = t.allergen * 0.7F + exposure * 0.3F;
        if (t.allergen > 0.12F && now - t.lastSneeze > 80 && random.nextFloat() < t.allergen * 0.14F) {
            t.lastSneeze = now;
            sneeze(player);
        }
    }

    public static void sneeze(ServerPlayer player) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.SNEEZE, SoundSource.PLAYERS, 1.3F,
                0.9F + random.nextFloat() * 0.2F);
        Vec3 look = player.getLookAngle();
        Vec3 nose = player.getEyePosition().add(look.scale(0.5));
        for (int i = 0; i < 10; i++) {
            Vec3 v = look.scale(0.15 + random.nextDouble() * 0.2).add(random.nextGaussian() * 0.03, random.nextGaussian() * 0.03 - 0.02,
                    random.nextGaussian() * 0.03);
            level.sendParticles(ParticleTypes.SNEEZE, nose.x, nose.y, nose.z, 0, v.x, v.y, v.z, 1.0);
        }
        Vec3 back = look.multiply(1, 0, 1).scale(-0.25).add(0, 0.05, 0);
        player.setDeltaMovement(player.getDeltaMovement().add(back));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        send(player, new Net.Episode(EpisodeKind.SNEEZE, 0));
        if (!player.getMainHandItem().isEmpty() && random.nextFloat() < 0.2F) {
            dropHeld(player, "disabilities.msg.sneeze_drop");
        }
    }

    // ---------------------------------------------------------------- gigantism

    private static void tickGiant(ServerPlayer player, Tracker t) {
        boolean ground = player.onGround();
        if (!ground) {
            if (t.wasOnGround) {
                t.airTop = player.getY();
                t.airTicks = 0;
            }
            t.airTop = Math.max(t.airTop, player.getY());
            t.airTicks++;
        } else if (!t.wasOnGround) {
            if (t.airTicks >= 6 && !player.isInWater() && !player.isPassenger()) {
                land(player, t.airTop - player.getY());
            }
            t.stride = 0;
        }
        t.wasOnGround = ground;
        if (ground && t.moving && player.getPose() == Pose.STANDING && !player.isInWater() && !player.isPassenger()) {
            t.stride += t.dh;
            if (t.stride >= GIANT_STRIDE) {
                t.stride = 0;
                giantStep(player, 0.9F);
            }
        }
    }

    private static void giantStep(ServerPlayer player, float volume) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.GIANT_STEP, SoundSource.PLAYERS, volume,
                0.8F + random.nextFloat() * 0.15F);
        BlockState below = level.getBlockState(player.getOnPos());
        if (!below.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), player.getX(), player.getY() + 0.05, player.getZ(), 10,
                    0.35, 0.02, 0.35, 0.08);
        }
    }

    /** A giant lands: the ground shakes for everyone around. */
    public static void land(ServerPlayer player, double drop) {
        ServerLevel level = player.level();
        float strength = Mth.clamp((float) (0.35 + drop * 0.2), 0.35F, 1.0F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.GIANT_LAND, SoundSource.PLAYERS, 0.8F + strength,
                0.8F + player.getRandom().nextFloat() * 0.1F);
        BlockState below = level.getBlockState(player.getOnPos());
        if (!below.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), player.getX(), player.getY() + 0.1, player.getZ(),
                    (int) (16 + 30 * strength), 0.9, 0.05, 0.9, 0.15);
        }
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.1, player.getZ(), (int) (4 + 8 * strength), 0.7, 0.05, 0.7, 0.03);
        for (ServerPlayer other : level.players()) {
            double d = other.distanceTo(player);
            if (d > QUAKE_RANGE || other.isSpectator()) {
                continue;
            }
            int amount = (int) (100 * strength * (1.0 - d / QUAKE_RANGE) * (other == player ? 0.5 : 1.0));
            if (amount > 6) {
                send(other, new Net.Episode(EpisodeKind.QUAKE, amount));
            }
        }
    }

    /** A giant hit their head on the ceiling (their client noticed). */
    public static void bonk(ServerPlayer player) {
        if (ModData.has(player, Condition.GIGANTISM)) {
            bonkNow(player);
        }
    }

    public static void bonkNow(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Tracker t = tracker(player);
        if (now - t.lastBonk < 15) {
            return;
        }
        t.lastBonk = now;
        double top = player.getY() + player.getBbHeight();
        level.playSound(null, player.getX(), top, player.getZ(), ModSounds.BONK, SoundSource.PLAYERS, 1.0F,
                0.9F + player.getRandom().nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.CRIT, player.getX(), top, player.getZ(), 10, 0.35, 0.05, 0.35, 0.25);
        setStatus(player, ModData.status(player).withBonk(now + 40));
        player.hurtServer(level, level.damageSources().source(ModDamage.BONK), 1.0F);
        bubble(player, Component.translatable("disabilities.bubble.bonk").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 35);
        send(player, new Net.Episode(EpisodeKind.BONK, 0));
    }

    // ---------------------------------------------------------------- hyperacusis

    /** Too much noise for an oversensitive ear (its client heard it, or a command): hands on the ears. */
    public static void earPain(ServerPlayer player) {
        if (ModData.has(player, Condition.HYPERACUSIS)) {
            earPainNow(player);
        }
    }

    public static void earPainNow(ServerPlayer player) {
        if (!player.isAlive()) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        Tracker t = tracker(player);
        if (now - t.lastNoise < 60) {
            return;
        }
        t.lastNoise = now;
        setStatus(player, ModData.status(player).withPain(now + 70));
        player.stopUsingItem();
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.GASP, SoundSource.PLAYERS, 1.0F, 1.25F);
        bubble(player, Component.translatable("disabilities.bubble.pain").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 50);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.pain").withStyle(ChatFormatting.GOLD));
        send(player, new Net.Episode(EpisodeKind.EARS, 0));
        Body.refresh(player);
    }

    // ---------------------------------------------------------------- kyphosis

    /** No chestplate or elytra over the hump. */
    private static void tickHump(ServerPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.isEmpty()) {
            return;
        }
        ItemStack stack = chest.copy();
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        player.sendOverlayMessage(Component.translatable("disabilities.msg.hump").withStyle(ChatFormatting.YELLOW));
    }

    /** The back gets stuck: no moving for a few seconds. */
    public static void spasm(ServerPlayer player, int ticks) {
        episode(player);
        ServerLevel level = player.level();
        long now = level.getGameTime();
        setStatus(player, ModData.status(player).withSpasm(now + ticks));
        player.setSprinting(false);
        player.stopUsingItem();
        level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), ModSounds.BACK_CRACK, SoundSource.PLAYERS, 1.0F,
                0.9F + player.getRandom().nextFloat() * 0.2F);
        bubble(player, Component.translatable("disabilities.bubble.back").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), ticks);
        player.sendOverlayMessage(Component.translatable("disabilities.msg.spasm").withStyle(ChatFormatting.LIGHT_PURPLE));
        send(player, new Net.Episode(EpisodeKind.SPASM, ticks));
        Body.refresh(player);
    }

    // ---------------------------------------------------------------- alien hand

    private static LivingEntity nearest(ServerPlayer player, boolean playersOnly, boolean holding) {
        ServerLevel level = player.level();
        AABB box = player.getBoundingBox().inflate(HAND_REACH);
        LivingEntity best = null;
        double bestDist = HAND_REACH * HAND_REACH;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive() && !e.isSpectator()
                && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            if (playersOnly && !(e instanceof ServerPlayer)) {
                continue;
            }
            if (holding && e.getMainHandItem().isEmpty()) {
                continue;
            }
            double d = e.distanceToSqr(player);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    private static HandAction chooseHandAction(ServerPlayer player) {
        List<HandAction> options = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        options.add(HandAction.SLAP);
        weights.add(20);
        options.add(HandAction.WAVE);
        weights.add(10);
        options.add(HandAction.PULL);
        weights.add(10);
        options.add(HandAction.COVER);
        weights.add(15);
        if (!player.getMainHandItem().isEmpty()) {
            options.add(HandAction.THROW);
            weights.add(15);
        }
        if (nearest(player, false, false) != null) {
            options.add(HandAction.PUNCH);
            weights.add(15);
        }
        if (nearest(player, true, true) != null) {
            options.add(HandAction.STEAL);
            weights.add(20);
        }
        int total = 0;
        for (int w : weights) {
            total += w;
        }
        int r = player.getRandom().nextInt(total);
        for (int i = 0; i < options.size(); i++) {
            r -= weights.get(i);
            if (r < 0) {
                return options.get(i);
            }
        }
        return HandAction.SLAP;
    }

    /** The alien hand starts doing something ({@code action} null = whatever it feels like). */
    public static void alienHand(ServerPlayer player, HandAction action) {
        episode(player);
        if (action == null) {
            action = chooseHandAction(player);
        }
        long now = player.level().getGameTime();
        setStatus(player, ModData.status(player).withHand(now + action.duration, action.ordinal()));
        Tracker t = tracker(player);
        t.pendingHand = action.ordinal();
        t.pendingHandAt = now + action.impact;
    }

    private static void handImpact(ServerPlayer player, HandAction action) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        switch (action) {
            case SLAP -> {
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.SLAP, SoundSource.PLAYERS, 1.2F,
                        0.9F + random.nextFloat() * 0.2F);
                player.hurtServer(level, level.damageSources().source(ModDamage.SLAP), 1.0F);
                bubble(player, Component.translatable("disabilities.bubble.slap").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 35);
                player.sendOverlayMessage(Component.translatable("disabilities.msg.hand_slap").withStyle(ChatFormatting.GREEN));
                send(player, new Net.Episode(EpisodeKind.SLAP, random.nextBoolean() ? 1 : -1));
            }
            case THROW -> {
                ItemStack held = player.getMainHandItem();
                if (held.isEmpty()) {
                    return;
                }
                ItemStack stack = held.copy();
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                ItemEntity item = player.drop(stack, true, net.minecraft.util.Prediction.SERVER_ONLY);
                if (item != null) {
                    Vec3 v = item.getDeltaMovement();
                    item.setDeltaMovement(v.x * 2.2, v.y + 0.2, v.z * 2.2);
                }
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), ModSounds.WHOOSH, SoundSource.PLAYERS, 1.0F, 1.1F);
                bubble(player, Component.translatable("disabilities.bubble.throw").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 40);
                player.sendOverlayMessage(Component.translatable("disabilities.msg.hand_throw", stack.getHoverName()).withStyle(ChatFormatting.GREEN));
            }
            case PUNCH -> {
                LivingEntity target = nearest(player, false, false);
                if (target == null) {
                    return;
                }
                level.playSound(null, target.getX(), target.getEyeY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.0F);
                net.minecraft.world.damagesource.DamageSource punch = level.damageSources().playerAttack(player);
                target.hurtServer(level, punch, 2.0F);
                target.knockback(0.5, player.getX() - target.getX(), player.getZ() - target.getZ(), punch, 2.0F);
                if (target instanceof ServerPlayer victim) {
                    victim.connection.send(new ClientboundSetEntityMotionPacket(victim));
                    victim.sendSystemMessage(Component.translatable("disabilities.msg.hand_punched", player.getDisplayName())
                            .withStyle(ChatFormatting.GREEN));
                }
                bubble(player, Component.translatable("disabilities.bubble.sorry").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 50);
            }
            case STEAL -> {
                LivingEntity target = nearest(player, true, true);
                if (!(target instanceof ServerPlayer victim)) {
                    return;
                }
                ItemStack stolen = victim.getMainHandItem().copy();
                // the name first: Inventory.add empties the stack it puts away ("Air" otherwise)
                Component what = stolen.getHoverName().copy();
                victim.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                if (!player.getInventory().add(stolen) && !stolen.isEmpty()) {
                    player.drop(stolen, false, net.minecraft.util.Prediction.SERVER_ONLY);
                }
                level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 0.8F);
                victim.sendSystemMessage(Component.translatable("disabilities.msg.hand_stolen", player.getDisplayName(), what)
                        .withStyle(ChatFormatting.GREEN));
                player.sendSystemMessage(Component.translatable("disabilities.msg.hand_steal", what, victim.getDisplayName())
                        .withStyle(ChatFormatting.GREEN));
                bubble(player, Component.translatable("disabilities.bubble.steal").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 50);
            }
            case WAVE -> bubble(player, Component.translatable("disabilities.bubble.wave").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 40);
            case PULL -> {
                Vec3 look = player.getLookAngle().multiply(1, 0, 1);
                if (look.lengthSqr() < 1.0E-4) {
                    look = new Vec3(0, 0, 1);
                }
                look = look.normalize();
                double angle = (random.nextDouble() - 0.5) * Math.PI * 1.2;
                Vec3 dir = new Vec3(look.x * Math.cos(angle) - look.z * Math.sin(angle), 0, look.x * Math.sin(angle) + look.z * Math.cos(angle));
                player.setDeltaMovement(player.getDeltaMovement().add(dir.scale(0.75)).add(0, 0.22, 0));
                player.connection.send(new ClientboundSetEntityMotionPacket(player));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.WHOOSH, SoundSource.PLAYERS, 0.9F, 0.8F);
                bubble(player, Component.translatable("disabilities.bubble.pull").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 40);
                send(player, new Net.Episode(EpisodeKind.YANK, angle > 0 ? 1 : -1));
            }
            case COVER -> {
                int ticks = action.duration - action.impact - 4;
                bubble(player, Component.translatable("disabilities.bubble.cover").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), ticks);
                player.sendOverlayMessage(Component.translatable("disabilities.msg.hand_cover").withStyle(ChatFormatting.GREEN));
                send(player, new Net.Episode(EpisodeKind.COVER, ticks));
            }
        }
    }

    // ---------------------------------------------------------------- analgesia

    /** No pain: when badly hurt only the others notice the blood. */
    private static void tickAnalgesia(ServerPlayer player, long now) {
        if (now % 6 != 0 || player.getHealth() > player.getMaxHealth() * 0.4F) {
            return;
        }
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        double y = player.getY() + player.getBbHeight() * (0.3 + random.nextDouble() * 0.5);
        DustParticleOptions blood = new DustParticleOptions(0x9A0606, 1.0F);
        for (ServerPlayer viewer : level.players()) {
            if (viewer != player && viewer.distanceToSqr(player) < 48 * 48) {
                level.sendParticles(viewer, blood, false, false, player.getX(), y, player.getZ(), 2, 0.22, 0.12, 0.22, 0.0);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    public static void setStatus(ServerPlayer player, Status status) {
        player.setAttached(ModData.STATUS, status);
    }

    static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (ServerPlayNetworking.canSend(player, payload.type())) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    /** A speech bubble over the player's head, for them and everyone who can see them. */
    public static void bubble(ServerPlayer player, Component text, int ticks) {
        Net.Bubble payload = new Net.Bubble(player.getId(), text, ticks);
        send(player, payload);
        for (ServerPlayer other : PlayerLookup.tracking(player)) {
            if (other != player) {
                send(other, payload);
            }
        }
    }
}
