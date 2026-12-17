package com.prigioni.event;

import com.prigioni.ModSounds;
import com.prigioni.data.ModData;
import com.prigioni.data.Side;
import com.prigioni.net.Sync;
import com.prigioni.npc.Prisoner;
import com.prigioni.prison.Census;
import com.prigioni.prison.Complex;
import com.prigioni.prison.Places;
import com.prigioni.prison.Prison;
import com.prigioni.prison.PrisonData;
import com.prigioni.prison.Prisons;
import com.prigioni.server.ModRules;
import com.prigioni.util.Fx;
import com.prigioni.util.Talk;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The prisoners' anger (0..100) and the riots. Hunger and crowded cells make them angry, the gym, the guards
 * and full meals calm them; a fake photo of a feast or a prisoner shouting stirs them up. At 100 they break
 * out of their cells and gather in the yard: the guards knock them down one by one and back they go.
 */
public final class Riots {
    private Riots() {
    }

    /** Anger per second: hungry, and for each prisoner over 80% of the cells. */
    public static final float HUNGRY_PER_SECOND = 0.25F;
    public static final float CROWD_PER_SECOND = 0.02F;
    /** Calm per second: each piece of gym equipment, each guard, and by itself. */
    public static final float GYM_CALM = 0.05F;
    public static final float GUARD_CALM = 0.02F;
    public static final float DECAY = 0.03F;
    /** A shout of a prisoner player (every 10 s at most) and a fake photo. */
    public static final float SHOUT_ANGER = 7.0F;
    public static final float PHOTO_ANGER = 100.0F;
    /** A riot ends by itself after this long (ticks). */
    public static final int RIOT_MAX = 20 * 240;
    private static final Map<UUID, Long> LAST_SHOUT = new HashMap<>();

    public static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % 20 != 0) {
            return;
        }
        PrisonData data = PrisonData.get(server);
        boolean allowed = level.getGameRules().get(ModRules.RIOTS);
        for (Side side : Side.ALL) {
            Prison p = data.prison(side);
            if (p.tier == 0 || p.building()) {
                continue;
            }
            int people = p.occupied() + p.occupiedSupers();
            if (!p.rioting) {
                float d = -DECAY - GYM_CALM * Census.equipment(side).size() - GUARD_CALM * Census.guards(side);
                if (p.hungry) {
                    d += HUNGRY_PER_SECOND;
                }
                int crowd = people - (int) (p.cells.size() * 0.8F);
                if (crowd > 0) {
                    d += CROWD_PER_SECOND * crowd;
                }
                p.anger = Math.max(0.0F, Math.min(100.0F, p.anger + d));
                if (allowed && p.anger >= 100.0F && people >= 2) {
                    start(server, side);
                }
            } else {
                long length = now - p.riotStart;
                int still = countRioters(server, side);
                if (length > 20 * 12 && still == 0 || length > RIOT_MAX) {
                    end(server, side);
                }
            }
            if (now % 100 == 0) {
                data.changed();
                Sync.dirty();
            }
        }
    }

    private static int countRioters(MinecraftServer server, Side side) {
        Complex c = Places.complex(server);
        if (c == null) {
            return 0;
        }
        return server.overworld().getEntitiesOfClass(Prisoner.class, c.plot(side).inflate(16.0), e -> e.side() == side
                && e.state() == Prisoner.State.RIOT).size();
    }

    public static void start(MinecraftServer server, Side side) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        if (p.rioting) {
            return;
        }
        p.rioting = true;
        com.prigioni.Prigioni.LOG.info("Riot in the {} prison", side);
        p.riotStart = server.overworld().getGameTime();
        p.riots++;
        p.anger = 100.0F;
        data.changed();
        Sync.dirty();
        Fx.banner(server, "prigioni.banner.riot", 0xFF5520, 80, Fx.SOUND_RIOT, side.prisonKey());
        Complex c = Places.complex(server);
        // the crowd's roar is a loop every client plays while the riot goes on (client.sound.Loops)
        // the cells of the players open too
        ServerLevel level = server.overworld();
        for (ServerPlayer sp : level.players()) {
            if (ModData.prisonerSide(sp) == side) {
                int cell = p.cellOf(sp.getUUID());
                BlockPos door = Places.cellDoor(server, side, cell, false);
                if (door != null) {
                    Prisoner.setDoor(level, door, true);
                }
                sp.sendSystemMessage(Component.translatable("prigioni.inmate.riot").withStyle(ChatFormatting.GOLD));
            }
        }
    }

    public static void end(MinecraftServer server, Side side) {
        PrisonData data = PrisonData.get(server);
        Prison p = data.prison(side);
        if (!p.rioting) {
            return;
        }
        p.rioting = false;
        com.prigioni.Prigioni.LOG.info("The riot in the {} prison is over", side);
        p.anger = 25.0F;
        data.changed();
        Sync.dirty();
        Fx.banner(server, "prigioni.banner.riot_over", 0x55FF55, 60, Fx.SOUND_NONE, side.prisonKey());
        Complex c = Places.complex(server);
        if (c != null) {
            Vec3 at = Places.centre(c, side);
            server.overworld().playSound(null, at.x, at.y + 6.0, at.z, ModSounds.RIOT_END, SoundSource.HOSTILE, 3.0F, 1.0F);
        }
        // the player prisoners out of their cells are back in, the doors shut
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (ModData.prisonerSide(sp) == side && !ModData.onTheRun(sp)) {
                com.prigioni.prison.Inmates.lockUp(sp, side, false);
            }
        }
    }

    /** A prisoner player shouts (key Z): the others get angrier. */
    public static void shout(ServerPlayer sp) {
        Side side = ModData.prisonerSide(sp);
        if (side == null) {
            return;
        }
        long now = sp.level().getGameTime();
        Long last = LAST_SHOUT.get(sp.getUUID());
        if (last != null && now - last < 200) {
            return;
        }
        LAST_SHOUT.put(sp.getUUID(), now);
        MinecraftServer server = sp.level().getServer();
        Prison p = PrisonData.get(server).prison(side);
        p.anger = Math.min(100.0F, p.anger + SHOUT_ANGER);
        PrisonData.get(server).changed();
        Sync.dirty();
        ServerLevel level = (ServerLevel) sp.level();
        Talk.bubble(level, sp, "prigioni.talk.shout", 50, Talk.STYLE_SHOUT);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.RIOT, SoundSource.PLAYERS, 0.8F, 1.3F);
        for (Prisoner pr : level.getEntitiesOfClass(Prisoner.class, sp.getBoundingBox().inflate(16.0), e -> e.side() == side)) {
            if (pr.getRandom().nextInt(3) == 0) {
                pr.restartAction(Prisoner.SHOUT);
            }
        }
        if (p.anger >= 100.0F && level.getGameRules().get(ModRules.RIOTS)) {
            start(server, side);
        }
    }

    /** The fake photo of a feast, shown near a prison: its prisoners riot at once. */
    public static boolean showPhoto(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Complex c = Places.complex(server);
        if (c == null) {
            return false;
        }
        Side target = null;
        double best = 30.0 * 30.0;
        for (Side side : Side.ALL) {
            double d = c.plot(side).distanceToSqr(sp.position());
            if (d < best) {
                best = d;
                target = side;
            }
        }
        if (target == null) {
            Prisons.denied(sp, "prigioni.photo.too_far");
            return false;
        }
        if (ModData.directorSide(sp) == target && !sp.isCreative()) {
            Prisons.denied(sp, "prigioni.photo.own_prison");
            return false;
        }
        Prison p = PrisonData.get(server).prison(target);
        if (p.occupied() + p.occupiedSupers() < 2 || p.rioting || p.building()) {
            Prisons.denied(sp, "prigioni.photo.nobody");
            return false;
        }
        p.anger = Math.min(100.0F, p.anger + PHOTO_ANGER);
        PrisonData.get(server).changed();
        ServerLevel level = (ServerLevel) sp.level();
        Talk.say(level, sp, "prigioni.talk.photo", 60, Talk.STYLE_SHOUT);
        sp.sendSystemMessage(Component.translatable("prigioni.photo.shown", target.prisonName()).withStyle(ChatFormatting.GOLD));
        start(server, target);
        return true;
    }
}
