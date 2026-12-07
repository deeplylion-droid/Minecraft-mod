package com.natale.boss;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.natale.entity.Gift;
import com.natale.role.ModData;
import com.natale.role.Role;
import com.natale.server.NataleCommand;
import com.natale.sound.ModSounds;
import com.natale.util.Fx;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The server side of the Giant Reindeer (the Ender Dragon of this mod), on top of the vanilla fight: gift
 * bombs thrown from the sack, blizzards under the players' feet (and its breath, see
 * DragonSittingFlamingPhaseMixin) that freeze whoever stays inside, and "BUON NATALE!" when it dies.
 * The poop it drops instead of the fireball is in PoopBomb.
 */
public final class GiantReindeer {
    private GiantReindeer() {
    }

    /** The clouds of the blizzard carry this tag. */
    public static final String BLIZZARD_TAG = "natale.blizzard";
    /** Gift bombs: a volley every this many ticks (plus a random part), at up to {@link #GIFT_TARGETS} players. */
    private static final int GIFT_EVERY = 240, GIFT_RANDOM = 160, GIFT_TARGETS = 3;
    /** Blizzards under the players: every this many ticks (plus a random part), at up to {@link #STORM_TARGETS}. */
    private static final int STORM_EVERY = 300, STORM_RANDOM = 200, STORM_TARGETS = 2;
    /** Only the players this close to the reindeer get its presents. */
    private static final double RANGE = 110.0;
    /** A gift bomb lands this many ticks after it leaves the sack (never quicker, never slower)... */
    private static final int GIFT_MIN_FLIGHT = 28, GIFT_MAX_FLIGHT = 44;
    /** ...and goes off this many ticks after landing, if nobody opens it. */
    private static final int GIFT_FUSE_AFTER = 45;
    /** How much a blizzard freezes per tick (vanilla thaws 2 per tick: 4 means 2 net, frozen in 3.5 s). */
    private static final int FREEZE_PER_TICK = 4;
    /** The victory title comes a little before the reindeer vanishes (vanilla removes it at dragonDeathTime 200). */
    private static final int VICTORY_AT = 170;

    private static final class State {
        int gifts;
        int storm;
        boolean won;

        State(RandomSource r) {
            this.gifts = 160 + r.nextInt(120);
            this.storm = 260 + r.nextInt(160);
        }
    }

    private static final Map<EnderDragon, State> STATES = new WeakHashMap<>();
    private static final List<AreaEffectCloud> BLIZZARDS = new ArrayList<>();

    private static final List<String> ACTIONS = List.of("regali", "bufera", "cacca", "posati", "soffio", "stato");
    private static final SuggestionProvider<CommandSourceStack> ACTION_NAMES = (c, b) -> SharedSuggestionProvider.suggest(ACTIONS, b);
    private static final SimpleCommandExceptionType NO_REINDEER = new SimpleCommandExceptionType(Component.translatable("natale.command.no_reindeer"));
    private static final SimpleCommandExceptionType UNKNOWN = new SimpleCommandExceptionType(Component.translatable("natale.command.unknown"));

    public static void init() {
        ServerTickEvents.END_LEVEL_TICK.register(GiantReindeer::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            BLIZZARDS.clear();
            STATES.clear();
        });
        NataleCommand.EXTRA.add(root -> root.then(Commands.literal("renna").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("cosa", StringArgumentType.word()).suggests(ACTION_NAMES)
                        .executes(c -> command(c.getSource(), StringArgumentType.getString(c, "cosa"))))));
    }

    // ------------------------------------------------------------------ every tick

    private static void tick(ServerLevel level) {
        if (level.dimension() != Level.END) {
            return;
        }
        freeze(level);
        // /kill removes the dragon at once (EnderDragon.kill: no death animation, dragonDeathTime never grows):
        // the party comes all the same
        for (Map.Entry<EnderDragon, State> e : STATES.entrySet()) {
            EnderDragon gone = e.getKey();
            if (!e.getValue().won && gone.level() == level && gone.getRemovalReason() == Entity.RemovalReason.KILLED) {
                e.getValue().won = true;
                victory(level.getServer(), gone);
            }
        }
        for (EnderDragon dragon : level.getDragons()) {
            State state = STATES.computeIfAbsent(dragon, d -> new State(level.getRandom()));
            if (dragon.isDeadOrDying()) {
                if (!state.won && dragon.dragonDeathTime >= VICTORY_AT) {
                    state.won = true;
                    victory(level.getServer(), dragon);
                }
                continue;
            }
            if (dragon.isNoAi()) {
                continue;
            }
            List<ServerPlayer> targets = targets(level, dragon);
            if (targets.isEmpty()) {
                continue;
            }
            RandomSource r = level.getRandom();
            if (--state.gifts <= 0) {
                state.gifts = GIFT_EVERY + r.nextInt(GIFT_RANDOM);
                giftBombs(level, dragon, targets);
            }
            if (--state.storm <= 0) {
                state.storm = STORM_EVERY + r.nextInt(STORM_RANDOM);
                storm(level, dragon, targets);
            }
        }
    }

    /** The players the reindeer can see: alive, playing, not too far. */
    private static List<ServerPlayer> targets(ServerLevel level, EnderDragon dragon) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isAlive() && !p.isSpectator() && !p.isCreative() && p.distanceToSqr(dragon) < RANGE * RANGE) {
                out.add(p);
            }
        }
        return out;
    }

    private static float tilt(EnderDragon dragon) {
        return ReindeerShape.tilt(dragon.flightHistory.get(5).y(), dragon.flightHistory.get(10).y());
    }

    private static float perch(EnderDragon dragon) {
        return dragon instanceof ReindeerBoss boss ? boss.natale$perch(1.0F) : 0.0F;
    }

    // ------------------------------------------------------------------ gift bombs

    /** A volley of ticking gifts from the sack, each one landing a couple of blocks from a player. */
    public static void giftBombs(ServerLevel level, EnderDragon dragon, List<ServerPlayer> targets) {
        RandomSource r = level.getRandom();
        List<ServerPlayer> shuffled = new ArrayList<>(targets);
        Collections.shuffle(shuffled, new java.util.Random(r.nextLong()));
        Vec3 sack = dragon.position().add(ReindeerShape.bodyPoint(ReindeerShape.SACK_Y, ReindeerShape.SACK_Z, dragon.getYRot(), tilt(dragon), perch(dragon)));
        int n = Math.min(GIFT_TARGETS, shuffled.size());
        for (int i = 0; i < n; i++) {
            ServerPlayer p = shuffled.get(i);
            double a = r.nextDouble() * Mth.TWO_PI;
            double off = 1.2 + r.nextDouble() * 2.0;
            Vec3 to = p.position().add(Math.cos(a) * off, 0.0, Math.sin(a) * off);
            Vec3 from = sack.add(0.0, 0.8, 0.0);
            int ticks = Mth.clamp((int) Math.round(from.distanceTo(to) / 1.3), GIFT_MIN_FLIGHT, GIFT_MAX_FLIGHT);
            Gift gift = Gift.bomb(level, from, giftVelocity(from, to, ticks), dragon).withFuse(ticks + GIFT_FUSE_AFTER);
            level.addFreshEntity(gift);
            Fx.send(level, Fx.CONFETTI, null, null, from, gift.wrap(), 128.0);
        }
        level.playSound(null, sack.x, sack.y, sack.z, ModSounds.SACK_DING, SoundSource.HOSTILE, 4.0F, 0.7F);
        level.playSound(null, sack.x, sack.y, sack.z, ModSounds.GIFT_THROW, SoundSource.HOSTILE, 4.0F, 0.6F);
    }

    /**
     * The speed that takes a gift from {@code from} to {@code to} in {@code ticks} ticks. A gift falls 0.04 per
     * tick before moving and keeps 98% of its speed after (Gift.tick): after n ticks it has moved
     * v S - g G, with S = sum of 0.98^k and G = sum of (1 - 0.98^(k+1)) / 0.02 (k from 0 to n - 1).
     */
    private static Vec3 giftVelocity(Vec3 from, Vec3 to, int ticks) {
        double d = 0.98, g = 0.04;
        double s = 0.0, gs = 0.0, pow = 1.0;
        for (int k = 0; k < ticks; k++) {
            s += pow;
            pow *= d;
            gs += (1.0 - pow) / (1.0 - d);
        }
        return new Vec3((to.x - from.x) / s, (to.y - from.y + g * gs) / s, (to.z - from.z) / s);
    }

    // ------------------------------------------------------------------ blizzards

    /** The perched reindeer's breath (from DragonSittingFlamingPhaseMixin): the purple fire becomes a blizzard. */
    public static void blizzard(ServerLevel level, EnderDragon dragon, AreaEffectCloud flame) {
        flame.setCustomParticle(ParticleTypes.SNOWFLAKE);
        flame.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1, false, false, true));
        startBlizzard(level, flame);
        Vec3 nose = dragon.head.position();
        level.playSound(null, nose.x, nose.y, nose.z, ModSounds.BOSS_ROAR, SoundSource.HOSTILE, 5.0F, 1.1F);
    }

    /** While it flies, it calls a small blizzard under some of the players: get out before it freezes you. */
    public static void storm(ServerLevel level, EnderDragon dragon, List<ServerPlayer> targets) {
        RandomSource r = level.getRandom();
        List<ServerPlayer> shuffled = new ArrayList<>(targets);
        Collections.shuffle(shuffled, new java.util.Random(r.nextLong()));
        int n = Math.min(STORM_TARGETS, shuffled.size());
        for (int i = 0; i < n; i++) {
            ServerPlayer p = shuffled.get(i);
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition());
            double y = Math.min(p.getY(), ground.getY());
            if (p.getY() - ground.getY() > 12.0) {
                // high up on a pillar or in the air: the blizzard comes where the player is
                y = p.getY();
            }
            AreaEffectCloud cloud = new AreaEffectCloud(level, p.getX(), y, p.getZ());
            cloud.setOwner(dragon);
            cloud.setRadius(3.5F);
            cloud.setDuration(160);
            cloud.setWaitTime(20);
            cloud.setRadiusPerTick(1.5F / 160.0F);
            cloud.setCustomParticle(ParticleTypes.SNOWFLAKE);
            cloud.setPotionDurationScale(1.0F);
            cloud.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false, true));
            level.addFreshEntity(cloud);
            startBlizzard(level, cloud);
        }
        level.playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), ModSounds.BOSS_ROAR, SoundSource.HOSTILE, 5.0F, 1.0F);
    }

    private static void startBlizzard(ServerLevel level, AreaEffectCloud cloud) {
        cloud.addTag(BLIZZARD_TAG);
        BLIZZARDS.add(cloud);
        level.playSound(null, cloud.getX(), cloud.getY(), cloud.getZ(), ModSounds.BLIZZARD, SoundSource.HOSTILE, 3.0F, 1.0F);
        Fx.send(level, Fx.FROST, null, null, cloud.position(), cloud.getRadius(), 96.0);
    }

    /** Whoever stands in a blizzard freezes (the vanilla frost: blue screen, slow, then hurt). */
    private static void freeze(ServerLevel level) {
        Iterator<AreaEffectCloud> it = BLIZZARDS.iterator();
        while (it.hasNext()) {
            AreaEffectCloud cloud = it.next();
            if (cloud.isRemoved() || cloud.level() != level) {
                it.remove();
                continue;
            }
            if (cloud.isWaiting()) {
                continue;
            }
            float radius = cloud.getRadius();
            if (cloud.tickCount % 20 == 0) {
                Fx.send(level, Fx.FROST, null, null, cloud.position(), radius, 96.0);
            }
            for (ServerPlayer p : level.players()) {
                double dx = p.getX() - cloud.getX();
                double dz = p.getZ() - cloud.getZ();
                double dy = p.getY() - cloud.getY();
                if (dx * dx + dz * dz > radius * radius || dy < -1.5 || dy > 3.0 || !p.canFreeze()) {
                    continue;
                }
                int required = p.getTicksRequiredToFreeze();
                boolean wasFrozen = p.isFullyFrozen();
                p.setTicksFrozen(Math.min(p.getTicksFrozen() + FREEZE_PER_TICK, required + 40));
                if (!wasFrozen && p.isFullyFrozen()) {
                    level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FREEZE, SoundSource.PLAYERS, 1.5F, 1.0F);
                    p.sendOverlayMessage(Component.translatable("natale.boss.frozen").withStyle(ChatFormatting.AQUA));
                }
            }
        }
    }

    // ------------------------------------------------------------------ the end

    /** "BUON NATALE!" for everybody, fireworks and the jingle. */
    private static void victory(MinecraftServer server, EnderDragon dragon) {
        ServerPlayer santa = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // the chosen role, also if Santa is watching in spectator mode or waiting to respawn
            Role role = ModData.choice(p).get();
            if (role != null && role.isSanta()) {
                santa = p;
                break;
            }
        }
        Component title = Component.translatable("natale.boss.victory_title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        Component subtitle = Component.translatable("natale.boss.victory_subtitle").withStyle(ChatFormatting.GOLD);
        Component chat = santa != null
                ? Component.translatable("natale.boss.victory_chat", santa.getDisplayName()).withStyle(ChatFormatting.GOLD)
                : Component.translatable("natale.boss.victory_chat_nobody").withStyle(ChatFormatting.GOLD);
        server.getPlayerList().broadcastSystemMessage(chat, false);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 120, 30));
            p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            p.connection.send(new ClientboundSetTitleTextPacket(title));
            p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.VICTORY), SoundSource.MASTER,
                    p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F, p.getRandom().nextLong()));
            Fx.send(p.level(), Fx.VICTORY, null, null, p.position(), 0.0F, 0.5);
        }
    }

    // ------------------------------------------------------------------ /natale renna

    private static @Nullable EnderDragon reindeer(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) {
            return null;
        }
        for (EnderDragon d : end.getDragons()) {
            if (d.isAlive()) {
                return d;
            }
        }
        return null;
    }

    private static int command(CommandSourceStack source, String what) throws CommandSyntaxException {
        EnderDragon dragon = reindeer(source.getServer());
        if (dragon == null) {
            throw NO_REINDEER.create();
        }
        ServerLevel level = (ServerLevel) dragon.level();
        List<ServerPlayer> targets = targets(level, dragon);
        switch (what.toLowerCase(Locale.ROOT)) {
            case "regali" -> giftBombs(level, dragon, targets);
            case "bufera" -> storm(level, dragon, targets);
            case "cacca" -> {
                for (ServerPlayer p : targets) {
                    level.addFreshEntity(PoopBomb.lob(level, dragon, p));
                }
                level.playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), ModSounds.BOSS_POOP, SoundSource.HOSTILE, 5.0F, 1.0F);
            }
            case "posati" -> dragon.getPhaseManager().setPhase(EnderDragonPhase.LANDING_APPROACH);
            case "soffio" -> {
                if (dragon.getPhaseManager().getCurrentPhase().isSitting()) {
                    dragon.getPhaseManager().setPhase(EnderDragonPhase.SITTING_FLAMING);
                } else {
                    // in the air it would kneel on nothing: it lands first, and breathes once a player is close
                    dragon.getPhaseManager().setPhase(EnderDragonPhase.LANDING_APPROACH);
                }
            }
            case "stato" -> {
            }
            default -> throw UNKNOWN.create();
        }
        float perch = perch(dragon);
        String phase = dragon.getPhaseManager().getCurrentPhase().getPhase().toString();
        Vec3 head = dragon.head.position();
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Renna: %s, vita %.1f/%.1f, posata %.2f, %d bersagli, %s, testa %.1f %.1f %.1f",
                phase, dragon.getHealth(), dragon.getMaxHealth(), perch, targets.size(), dragon.blockPosition().toShortString(),
                head.x, head.y, head.z)), false);
        return 1;
    }
}
