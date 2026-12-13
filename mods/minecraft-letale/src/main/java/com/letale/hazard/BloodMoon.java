package com.letale.hazard;

import com.letale.ModSounds;
import com.letale.net.Net;
import com.letale.run.Run;
import com.letale.server.ModRules;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Some nights (from the second of an attempt) the moon is red: the sky goes red, and many more monsters
 * come, faster and stronger.
 */
public final class BloodMoon {
    private BloodMoon() {
    }

    public static final float CHANCE = 0.25F;
    public static final int DUSK = 12600;
    public static final int DAWN = 23400;
    /** Extra monsters round each player every this many ticks, as long as there are fewer than {@link #CROWD} nearby. */
    public static final int SPAWN_EVERY = 120;
    public static final int CROWD = 16;

    private static long checkedDay = -1;

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BloodMoon::tick);
    }

    public static boolean active(MinecraftServer server) {
        return Run.get(server).bloodUntil > server.overworld().getGameTime();
    }

    public static void reset(MinecraftServer server) {
        Run run = Run.get(server);
        if (run.bloodUntil != 0) {
            run.bloodUntil = 0;
            run.changed();
        }
        checkedDay = -1;
        sendAll(server);
    }

    public static void sendTo(ServerPlayer p) {
        Net.send(p, new Net.BloodMoon(Math.max(0, Run.get(p.level().getServer()).bloodUntil)));
    }

    private static void sendAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            sendTo(p);
        }
    }

    /** Starts a blood moon now, until the next dawn (also from the command). */
    public static void start(MinecraftServer server) {
        ServerLevel over = server.overworld();
        long time = over.getOverworldClockTime();
        long day = Math.floorMod(time, 24000L);
        long left = day < DAWN && day >= DUSK - 200 ? DAWN - day : 11000;
        Run run = Run.get(server);
        run.bloodUntil = over.getGameTime() + left;
        run.changed();
        sendAll(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 30));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("letale.blood_moon.title").withStyle(ChatFormatting.DARK_RED)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("letale.blood_moon.sub").withStyle(ChatFormatting.RED)));
            // to each player only: with level.playSound everybody would hear one horn per player nearby
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(ModSounds.holder(ModSounds.BLOOD_MOON), SoundSource.AMBIENT,
                    p.getX(), p.getY(), p.getZ(), 1.0F, 1.0F, over.getRandom().nextLong()));
        }
    }

    private static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) {
            return;
        }
        ServerLevel over = server.overworld();
        Run run = Run.get(server);
        long now = over.getGameTime();
        if (run.bloodUntil != 0 && now >= run.bloodUntil) {
            run.bloodUntil = 0;
            run.changed();
            sendAll(server);
        }
        long time = over.getOverworldClockTime();
        long dayNumber = Math.floorDiv(time, 24000L);
        long day = Math.floorMod(time, 24000L);
        if (day >= DUSK && day < DUSK + 400 && checkedDay != dayNumber) {
            checkedDay = dayNumber;
            boolean secondNight = run.runStart >= 0 && now - run.runStart > 18000;
            if (ModRules.on(server, ModRules.BLOOD_MOON) && ModRules.on(server, ModRules.HAZARDS) && secondNight && !active(server)
                    && over.getRandom().nextFloat() < CHANCE) {
                start(server);
            }
        }
        if (active(server) && server.getTickCount() % SPAWN_EVERY == 0) {
            for (ServerPlayer p : over.players()) {
                if (Hazards.exposed(p)) {
                    spawnNear(over, p);
                }
            }
        }
    }

    private static final EntityType<?>[] HORDE = {EntityTypes.ZOMBIE, EntityTypes.ZOMBIE, EntityTypes.SKELETON, EntityTypes.SPIDER, EntityTypes.CREEPER};

    private static void spawnNear(ServerLevel level, ServerPlayer p) {
        int crowd = level.getEntitiesOfClass(Monster.class, new AABB(p.blockPosition()).inflate(48)).size();
        if (crowd >= CROWD) {
            return;
        }
        int n = 1 + level.getRandom().nextInt(2);
        for (int i = 0; i < n; i++) {
            double a = level.getRandom().nextDouble() * Math.PI * 2;
            double d = 20 + level.getRandom().nextDouble() * 14;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) || !level.getFluidState(pos).isEmpty()
                    || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) {
                continue;
            }
            EntityType<?> type = HORDE[level.getRandom().nextInt(HORDE.length)];
            if (type.create(level, EntitySpawnReason.EVENT) instanceof Mob mob) {
                mob.snapTo(x + 0.5, y, z + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
                mob.addEffect(new MobEffectInstance(MobEffects.SPEED, -1, 0, false, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.STRENGTH, -1, 0, false, false, false));
                mob.setTarget(p);
                level.addFreshEntityWithPassengers(mob);
            }
        }
    }
}
