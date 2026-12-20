package com.letale.run;

import com.letale.Letale;
import com.letale.ModSounds;
import com.letale.data.ModData;
import com.letale.data.Vitals;
import com.letale.guide.Guide;
import com.letale.net.Net;
import com.letale.server.ModRules;
import com.letale.world.FastWorld;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The attempts. When a player dies everybody stops: the cinematic of the death for everybody, then
 * black; meanwhile the world moves on to a new zone, everybody loses everything (inventory, ender
 * chest, levels, hearts, illnesses, bed) and wakes up lying on the ground in the new zone, at dawn.
 * Who was offline is started again when they come back. The dragon dead = the run is won.
 */
public final class Runs {
    private Runs() {
    }

    /** The cinematic of a death, until everything goes black and the world moves on. */
    public static final int DYING_TICKS = 150;
    /** The wake up: black, the eyes open, lying on the ground, up. */
    public static final int WAKE_TICKS = 250;
    /** Lying on the ground in the wake up (cannot move). */
    public static final int LYING_TICKS = 190;

    private static final Identifier FROZEN = Letale.id("frozen");
    /** Players in their wake up: the game time it ends. */
    private static final Map<UUID, Long> WAKING = new HashMap<>();
    /** Players who died in the cinematic in course. */
    private static final List<UUID> VICTIMS = new ArrayList<>();
    /** Dragons seen alive in the End (to notice /kill, which removes them at once). */
    private static final Set<EnderDragon> DRAGONS = new HashSet<>();
    /** When each player arrived in the End (the End is put back a moment later, when its chunks are there). */
    private static final Map<UUID, Long> IN_END = new HashMap<>();

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DEATH.register(Runs::allowDeath);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p) || !safe(p));
        ServerTickEvents.END_SERVER_TICK.register(Runs::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            WAKING.clear();
            VICTIMS.clear();
            DRAGONS.clear();
            IN_END.clear();
        });
        // no hands while dying, while the others die, or lying on the ground at the wake up
        AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> stuck(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> stuck(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> stuck(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> stuck(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) -> stuck(player) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    public static Run run(MinecraftServer server) {
        return Run.get(server);
    }

    // ------------------------------------------------------------------ who can be hurt

    /** True if nothing can hurt this player now (the cinematic, the wake up, before the first attempt). */
    public static boolean safe(ServerPlayer p) {
        Run.Phase phase = run(p.level().getServer()).phase;
        return phase == Run.Phase.DYING || phase == Run.Phase.NEW || WAKING.containsKey(p.getUUID());
    }

    /** True if this player cannot use their hands now. */
    private static boolean stuck(Player player) {
        if (!(player instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) {
            return false;
        }
        Run run = run(p.level().getServer());
        if (run.phase == Run.Phase.DYING) {
            return true;
        }
        Long end = WAKING.get(p.getUUID());
        return end != null && p.level().getGameTime() < end - (WAKE_TICKS - LYING_TICKS);
    }

    /** The attempt in course, for every client (also when they join). */
    public static void sendState(MinecraftServer server, @Nullable ServerPlayer only) {
        Run run = run(server);
        Net.RunState state = new Net.RunState(run.phase.ordinal(), run.attempt, run.runStart, run.best, run.deaths, run.wonTicks, run.zone,
                ModRules.get(server, ModRules.BASE_HEARTS), ModRules.get(server, ModRules.LEVELS_PER_HEART), ModRules.get(server, ModRules.LEVEL_HEARTS),
                ModRules.get(server, ModRules.CRAFTED_HEARTS));
        if (only != null) {
            Net.send(only, state);
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Net.send(p, state);
        }
    }

    // ------------------------------------------------------------------ the death

    private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer p) || p.isSpectator() || p.isCreative()) {
            return true;
        }
        MinecraftServer server = p.level().getServer();
        if (!ModRules.on(server, ModRules.SHARED_DEATH)) {
            return true;
        }
        Run run = run(server);
        if (run.phase == Run.Phase.WON) {
            return true;
        }
        // a totem of undying saves you, as in vanilla
        if (p.getMainHandItem().has(DataComponents.DEATH_PROTECTION) || p.getOffhandItem().has(DataComponents.DEATH_PROTECTION)) {
            return true;
        }
        p.setHealth(1.0F);
        if (run.phase == Run.Phase.DYING) {
            if (!VICTIMS.contains(p.getUUID())) {
                died(server, run, p, true);
            }
            return false;
        }
        if (run.phase == Run.Phase.NEW) {
            return false;
        }
        died(server, run, p, false);
        return false;
    }

    private static void died(MinecraftServer server, Run run, ServerPlayer p, boolean extra) {
        long now = server.overworld().getGameTime();
        Component cause = p.getCombatTracker().getDeathMessage();
        String name = p.getGameProfile().name();
        long survived = run.elapsed(now);
        VICTIMS.add(p.getUUID());
        run.deaths++;
        if (!extra) {
            run.phase = Run.Phase.DYING;
            run.phaseStart = now;
            run.best = Math.max(run.best, survived);
        }
        run.remember(new Run.Death(run.attempt, name, cause.getString(), survived));
        run.changed();
        p.setAttached(ModData.DEAD, now);
        p.clearFire();
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        // the death in the chat, then the cinematic for everybody
        Component line = Component.literal("☠ ").withStyle(ChatFormatting.DARK_RED)
                .append(cause.copy().withStyle(ChatFormatting.RED))
                .append(Component.translatable(extra ? "letale.chat.also_died" : "letale.chat.died", run.attempt, Clock.format(survived))
                        .withStyle(ChatFormatting.GRAY));
        server.getPlayerList().broadcastSystemMessage(line, false);
        Net.Death packet = new Net.Death(p.getId(), name, cause, run.attempt, survived, run.best, run.deaths, extra);
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            Net.send(other, packet);
            if (!extra) {
                freeze(other, true);
                other.closeContainer();
            }
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.DEATH_HIT, SoundSource.PLAYERS, 2.0F, 0.9F);
        if (!extra) {
            WAKING.clear();
            sendState(server, null);
        }
        Letale.LOG.info("{} died in attempt {} after {}: {}", name, run.attempt, Clock.format(survived), cause.getString());
    }

    // ------------------------------------------------------------------ everybody starts again

    /**
     * The world moves on: the next zone (or the same one), dawn, clear sky, the guide from the start,
     * everybody with empty hands lying on the ground. {@code fromScratch} = attempt 1 again (command).
     */
    public static void startAgain(MinecraftServer server, boolean fromScratch) {
        Run run = run(server);
        ServerLevel over = server.overworld();
        if (!run.originSet) {
            BlockPos spawn = server.getRespawnData().pos();
            run.originX = spawn.getX();
            run.originZ = spawn.getZ();
            run.originSet = true;
        }
        if (fromScratch) {
            run.attempt = 0;
            run.deaths = 0;
            run.best = 0;
            run.history.clear();
        }
        boolean first = run.phase == Run.Phase.NEW;
        if (!first) {
            run.attempt++;
            if (ModRules.on(server, ModRules.NEW_ZONE)) {
                run.zone = nextZone(server, run);
            }
        } else if (run.attempt < 1) {
            run.attempt = 1;
        }
        // the End waits to be put back until somebody goes there
        run.endAttempt = 0;
        // dawn and clear sky
        over.registryAccess().get(WorldClocks.OVERWORLD).ifPresent(clock -> morning(server, clock));
        server.setWeatherParameters(6000 + over.getRandom().nextInt(6000), 0, false, false);
        for (ServerLevel level : server.getAllLevels()) {
            for (ItemEntity item : level.getEntities(EntityTypes.ITEM, e -> e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(server.getRespawnData().pos())) < 64 * 64)) {
                item.discard();
            }
        }
        Guide.reset(server);
        // the dangers of the last attempt go away with it
        com.letale.mob.Nuke.clear();
        com.letale.util.TempBlocks.clearAll(server);
        com.letale.hazard.Mines.reset();
        com.letale.hazard.Storms.reset();
        com.letale.hazard.BloodMoon.reset(server);
        com.letale.leprosy.Leprosy.clearPieces(server);
        LevelData.RespawnData spawn = server.getRespawnData();
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isSpectator() && !p.isCreative()) {
                players.add(p);
            }
        }
        for (int i = 0; i < players.size(); i++) {
            ServerPlayer p = players.get(i);
            BlockPos at = Zones.bed(over, spawn.pos(), i, players.size());
            resetPlayer(p, run, over, at, spawn.yaw());
            wake(p, run, false);
        }
        VICTIMS.clear();
        long now = over.getGameTime();
        run.phase = Run.Phase.PLAYING;
        run.phaseStart = now;
        run.runStart = now + WAKE_TICKS;
        run.changed();
        sendState(server, null);
        Letale.LOG.info("Attempt {} starts in zone {} at {}", run.attempt, run.zone, spawn.pos().toShortString());
    }

    private static void morning(MinecraftServer server, Holder<WorldClock> clock) {
        long ticks = server.clockManager().getInstance(clock).totalTicks();
        long next = (Math.floorDiv(ticks, 24000L) + 1) * 24000L + 300L;
        server.clockManager().setTotalTicks(clock, next);
    }

    /** The next zone with land (the fast world plans it all again there). */
    private static int nextZone(MinecraftServer server, Run run) {
        ServerLevel over = server.overworld();
        boolean fast = FastWorld.plan(server) != null || FastWorld.active;
        for (int k = run.zone + 1; k <= run.zone + 10; k++) {
            BlockPos c = Zones.center(run.originX, run.originZ, k);
            BlockPos land = Zones.land(over, c);
            if (land == null) {
                continue;
            }
            if (fast) {
                try {
                    if (FastWorld.prepare(server, land, k, false)) {
                        return k;
                    }
                } catch (RuntimeException e) {
                    Letale.LOG.error("Could not prepare zone {}", k, e);
                }
                continue;
            }
            BlockPos home = FastWorld.ground(over, land.getX(), land.getZ());
            server.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, home, over.getRandom().nextFloat() * 360.0F, 0.0F));
            return k;
        }
        Letale.LOG.warn("No new zone found: the attempt starts in the same zone");
        return run.zone;
    }

    /** Everything of the last attempt goes away. */
    private static void resetPlayer(ServerPlayer p, Run run, ServerLevel over, BlockPos at, float yaw) {
        p.stopRiding();
        p.ejectPassengers();
        p.closeContainer();
        p.getInventory().clearContent();
        p.getEnderChestInventory().clearContent();
        p.inventoryMenu.getCraftSlots().clearContent();
        p.containerMenu.setCarried(ItemStack.EMPTY);
        p.removeAllEffects();
        p.clearFire();
        p.setTicksFrozen(0);
        p.resetFallDistance();
        p.setAirSupply(p.getMaxAirSupply());
        p.setExperienceLevels(0);
        p.setExperiencePoints(0);
        p.totalExperience = 0;
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(5.0F);
        p.setAttached(ModData.VITALS, new Vitals(0, 0, run.attempt));
        p.setAttached(ModData.ATTEMPT, run.attempt);
        p.removeAttached(ModData.LOOK);
        p.removeAttached(ModData.DEAD);
        // the illnesses go with the attempt; the leper is whole again (the pieces start falling again)
        com.letale.illness.Illnesses.reset(p);
        com.letale.leprosy.Leprosy.regrow(p);
        Hearts.apply(p, false);
        p.setHealth(p.getMaxHealth());
        p.setRespawnPosition(null, false);
        p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        p.teleportTo(over, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), yaw, -60.0F, true);
        p.setDeltaMovement(0, 0, 0);
    }

    /** The eyes open: lying on the ground (cannot move, cannot be hurt), then up. */
    private static void wake(ServerPlayer p, Run run, boolean alone) {
        long now = p.level().getGameTime();
        WAKING.put(p.getUUID(), now + WAKE_TICKS);
        p.setAttached(ModData.LYING, now + LYING_TICKS);
        freeze(p, true);
        Net.send(p, new Net.Wake(run.attempt, alone));
    }

    /** A player arrived (and has the mod): the first attempt starts, or they are started again if they missed it. */
    public static void joined(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Run run = run(server);
        sendState(server, p);
        com.letale.hazard.BloodMoon.sendTo(p);
        if (p.isSpectator() || p.isCreative()) {
            return;
        }
        if (run.phase == Run.Phase.NEW) {
            startAgain(server, false);
            return;
        }
        if (run.phase == Run.Phase.DYING) {
            freeze(p, true);
            return;
        }
        freeze(p, false);
        int seen = p.getAttachedOrElse(ModData.ATTEMPT, 0);
        if (seen != run.attempt && run.phase == Run.Phase.PLAYING) {
            ServerLevel over = server.overworld();
            LevelData.RespawnData spawn = server.getRespawnData();
            BlockPos at = Zones.bed(over, spawn.pos(), over.getRandom().nextInt(8), 8);
            resetPlayer(p, run, over, at, spawn.yaw());
            wake(p, run, true);
            server.getPlayerList().broadcastSystemMessage(Component.translatable("letale.chat.joined_late", p.getDisplayName(), run.attempt)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        Hearts.apply(p, false);
    }

    // ------------------------------------------------------------------ every tick

    private static void tick(MinecraftServer server) {
        Run run = run(server);
        ServerLevel over = server.overworld();
        long now = over.getGameTime();
        if (run.phase == Run.Phase.DYING && now - run.phaseStart >= DYING_TICKS) {
            startAgain(server, false);
            now = over.getGameTime();
        }
        if (!WAKING.isEmpty()) {
            for (Iterator<Map.Entry<UUID, Long>> it = WAKING.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Long> e = it.next();
                ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
                if (p == null) {
                    it.remove();
                    continue;
                }
                long end = e.getValue();
                if (now >= end - (WAKE_TICKS - LYING_TICKS) && p.getAttached(ModData.LYING) != null) {
                    p.removeAttached(ModData.LYING);
                    freeze(p, false);
                    p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.RUN_START, SoundSource.PLAYERS, 0.8F, 1.0F);
                }
                if (now >= end) {
                    it.remove();
                    title(p, Component.translatable("letale.title.attempt", run.attempt).withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                            Component.translatable("letale.title.good_luck").withStyle(ChatFormatting.GRAY));
                }
            }
        }
        if (now % 10 == 0) {
            endTick(server, run, now);
        }
    }

    private static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 20));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    // ------------------------------------------------------------------ the End

    /** The End is put back for the new attempt (dragon healed, crystals back) when somebody gets there; the dragon dead = won. */
    private static void endTick(MinecraftServer server, Run run, long now) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) {
            return;
        }
        if (end.players().isEmpty()) {
            IN_END.clear();
        } else if (run.endAttempt != run.attempt && run.phase == Run.Phase.PLAYING) {
            for (ServerPlayer p : end.players()) {
                long since = IN_END.computeIfAbsent(p.getUUID(), u -> now);
                if (now - since >= 40) {
                    restoreEnd(end);
                    run.endAttempt = run.attempt;
                    run.changed();
                    break;
                }
            }
        }
        // the victory: the dragon dies (or is removed with /kill)
        for (Iterator<EnderDragon> it = DRAGONS.iterator(); it.hasNext(); ) {
            EnderDragon d = it.next();
            if (d.isRemoved()) {
                it.remove();
                if (d.getRemovalReason() == Entity.RemovalReason.KILLED) {
                    victory(server, run, now);
                }
            }
        }
        for (EnderDragon d : end.getDragons()) {
            if (d.isDeadOrDying()) {
                DRAGONS.remove(d);
                victory(server, run, now);
            } else {
                DRAGONS.add(d);
            }
        }
    }

    private static void restoreEnd(ServerLevel end) {
        EnderDragonFight fight = end.getDragonFight();
        if (fight == null || fight.hasPreviouslyKilledDragon()) {
            return;
        }
        for (EnderDragon d : end.getDragons()) {
            if (d.isAlive()) {
                d.setHealth(d.getMaxHealth());
            }
        }
        int back = 0;
        for (EndSpikeFeature.EndSpike spike : EndSpikeFeature.getSpikesForLevel(end)) {
            BlockPos top = new BlockPos(spike.getCenterX(), spike.getHeight() + 1, spike.getCenterZ());
            end.getChunk(top);
            if (!end.getEntitiesOfClass(EndCrystal.class, new AABB(top).inflate(2.0)).isEmpty()) {
                continue;
            }
            EndCrystal crystal = EntityTypes.END_CRYSTAL.create(end, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
            if (crystal == null) {
                continue;
            }
            crystal.snapTo(spike.getCenterX() + 0.5, spike.getHeight() + 1, spike.getCenterZ() + 0.5, end.getRandom().nextFloat() * 360.0F, 0.0F);
            end.addFreshEntity(crystal);
            end.setBlock(top.below(), Blocks.BEDROCK.defaultBlockState(), 3);
            end.setBlock(top, FireBlock.getState(end, top), 3);
            back++;
        }
        Letale.LOG.info("The End is put back for the new attempt: dragon healed, {} crystals back", back);
    }

    private static void victory(MinecraftServer server, Run run, long now) {
        if (run.phase != Run.Phase.PLAYING) {
            return;
        }
        run.wonTicks = run.elapsed(now);
        run.phase = Run.Phase.WON;
        run.best = Math.max(run.best, run.wonTicks);
        run.changed();
        Guide.dragonDown(server);
        sendState(server, null);
        Component chat = Component.translatable("letale.chat.victory", run.attempt, Clock.format(run.wonTicks), run.deaths)
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        server.getPlayerList().broadcastSystemMessage(chat, false);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            title(p, Component.translatable("letale.title.victory").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.translatable("letale.title.victory_sub", run.attempt, Clock.format(run.wonTicks)).withStyle(ChatFormatting.YELLOW));
        }
        Letale.LOG.info("The dragon is dead: attempt {} won in {}", run.attempt, Clock.format(run.wonTicks));
    }

    // ------------------------------------------------------------------ helpers

    /** Cannot walk, jump or break anything (the cinematic, lying on the ground). */
    public static void freeze(ServerPlayer p, boolean on) {
        set(p.getAttribute(Attributes.MOVEMENT_SPEED), on);
        set(p.getAttribute(Attributes.JUMP_STRENGTH), on);
        set(p.getAttribute(Attributes.BLOCK_BREAK_SPEED), on);
    }

    private static void set(@Nullable AttributeInstance attribute, boolean on) {
        if (attribute == null) {
            return;
        }
        if (on) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(FROZEN, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else {
            attribute.removeModifier(FROZEN);
        }
    }

    public static boolean waking(ServerPlayer p) {
        return WAKING.containsKey(p.getUUID());
    }
}
